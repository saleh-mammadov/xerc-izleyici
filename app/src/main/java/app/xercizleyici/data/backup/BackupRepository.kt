package app.xercizleyici.data.backup

import android.util.Log
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.settings.SettingsStore
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.io.InputStream
import java.io.OutputStream

/**
 * JSON backup of every user table (spec 7.10). Raw notifications are not part of it. Import validates the
 * whole file first, then replaces all tables in one transaction, so a bad file never changes the data.
 */
class BackupRepository(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val dao get() = db.backupDao()

    /** Called after a successful [import] (budget alerts, widget). Must not throw. */
    var onImported: (suspend () -> Unit)? = null

    /** Writes the JSON to [out]; the caller closes the stream. */
    suspend fun export(out: OutputStream) {
        val file = db.withTransaction {
            val s = settings.current()
            BackupFile(
                exportedAt = now(),
                sourceApps = dao.sourceApps().map { SourceAppDto(it.packageName, it.state, it.label, it.decidedAt) },
                ownCards = dao.ownCards().map { OwnCardDto(it.last4, it.bankLabel, it.auto, it.addedAt) },
                bankSettings = BankSettingsDto(s.autoDetectBanks, s.manualBankPick),
                categories = dao.categories().map { CategoryDto(it.id, it.name, it.colorArgb, it.sortOrder) },
                expenses = dao.expenses().map {
                    ExpenseDto(
                        it.id, it.amountMinor, it.currency, it.categoryId, it.merchant, it.note, it.occurredAt,
                        it.source, it.status, it.rawNotificationId, it.subscriptionId, it.createdAt,
                        it.kind, it.fromAccount, it.toAccount, it.myShareMinor,
                    )
                },
                merchantRules = dao.merchantRules().map { MerchantRuleDto(it.merchantKey, it.categoryId) },
                subscriptions = dao.subscriptions().map {
                    SubscriptionDto(
                        it.id, it.name, it.amountMinor, it.dayOfMonth, it.categoryId, it.active, it.lastChargedEpochDay,
                    )
                },
                budgetPeriods = dao.budgetPeriods().map {
                    BudgetPeriodDto(it.id, it.startEpochDay, it.endEpochDayExclusive, it.budgetMinor)
                },
                debts = dao.debts().map {
                    DebtDto(it.id, it.person, it.amountMinor, it.direction, it.occurredAt, it.note, it.settledAt)
                },
                tags = dao.tags().map { TagDto(it.id, it.name) },
                expenseTags = dao.expenseTags().map { ExpenseTagDto(it.expenseId, it.tagId) },
                reviewItems = dao.reviewItems().map {
                    ReviewItemDto(it.id, it.rawNotificationId, it.expenseId, it.reason, it.createdAt, it.resolved)
                },
            )
        }
        out.write(writer.encodeToString(BackupFile.serializer(), file).toByteArray(Charsets.UTF_8))
        out.flush()
    }

    /** @throws IllegalArgumentException when the file is not a readable backup of a known format. */
    suspend fun import(input: InputStream) {
        val text = input.readBytes().toString(Charsets.UTF_8)
        val file = parse(text)
        db.withTransaction {
            // Children first: expense_tag has foreign keys to expense and tag.
            dao.clearExpenseTags()
            dao.clearReviewItems()
            dao.clearExpenses()
            dao.clearTags()
            dao.clearMerchantRules()
            dao.clearSubscriptions()
            dao.clearBudgetPeriods()
            dao.clearDebts()
            dao.clearCategories()

            dao.insertCategories(file.categories.map { it.toEntity() })
            dao.insertTags(file.tags.map { it.toEntity() })
            dao.insertMerchantRules(file.merchantRules.map { it.toEntity() })
            dao.insertSubscriptions(file.subscriptions.map { it.toEntity() })
            dao.insertBudgetPeriods(file.budgetPeriods.map { it.toEntity() })
            dao.insertDebts(file.debts.map { it.toEntity() })
            dao.insertExpenses(file.expenses.map { it.toEntity() })
            dao.insertExpenseTags(file.expenseTags.map { it.toEntity() })
            dao.insertReviewItems(file.reviewItems.map { it.toEntity() })
            // Format 1 has no banks/cards: keep the current (seeded) rows instead of wiping them.
            if (file.sourceApps.isNotEmpty()) {
                dao.clearSourceApps()
                dao.insertSourceApps(file.sourceApps.map { it.toEntity() })
            }
            if (file.ownCards.isNotEmpty()) {
                dao.clearOwnCards()
                dao.insertOwnCards(file.ownCards.map { it.toEntity() })
            }
        }
        file.bankSettings?.let { b ->
            settings.update { it.copy(autoDetectBanks = b.autoDetect, manualBankPick = b.manualPick) }
        }
        try {
            onImported?.invoke()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BackupRepository", "post-import hook failed", e)
        }
    }

    /** Remembers the outcome of an automatic backup for the settings screen and the home banner. */
    suspend fun recordBackupResult(success: Boolean) {
        val at = now()
        settings.update { s ->
            if (success) s.copy(lastBackupAt = at, lastBackupFailed = false) else s.copy(lastBackupFailed = true)
        }
    }

    private fun parse(text: String): BackupFile {
        val root = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (e: SerializationException) {
            null
        } ?: throw IllegalArgumentException("Not a backup file")
        val format = (root["format"] as? JsonPrimitive)?.intOrNull
        require(format != null && format in BackupFormat.MIN_FORMAT..BackupFormat.FORMAT) { "Unknown backup format: $format" }
        return try {
            lenient.decodeFromJsonElement(BackupFile.serializer(), root)
        } catch (e: SerializationException) {
            throw IllegalArgumentException("Corrupt backup file", e)
        }
    }

    private companion object {
        val lenient = Json { ignoreUnknownKeys = true }
        val writer = Json { encodeDefaults = true }
    }
}
