package app.xercizleyici.data.repo

import app.xercizleyici.capture.CapturedPackages
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseKind
import app.xercizleyici.data.RawNotification
import java.time.ZoneId

/** Pairing window for own transfers (outgoing vs incoming side), 5 minutes. */
internal const val PAIR_WINDOW_MS = 300_000L

/** Window for the same payment reported by two different apps, 2 minutes. */
internal const val CROSS_PACKAGE_WINDOW_MS = 120_000L

/**
 * Routes a stored raw notification to [WalletIngest] (Google Wallet / Play services) or [BankIngest]
 * (every other captured app).
 */
internal class AutoIngest(
    private val db: AppDatabase,
    private val now: () -> Long,
    private val zone: ZoneId,
) {
    suspend fun ingest(rawId: Long, raw: RawNotification): WalletOutcome =
        when (raw.packageName) {
            CapturedPackages.WALLET, CapturedPackages.GMS -> WalletIngest(db, now, zone).ingest(rawId, raw)
            else -> BankIngest(db, now, zone).ingest(rawId, raw)
        }
}

/** (category, known) from the learned merchant rule, else uncategorised. */
internal suspend fun AppDatabase.categoryForMerchant(key: String): Pair<Long, Boolean> {
    val rule = if (key.isEmpty()) null else merchantRuleDao().get(key)
    return if (rule != null) rule.categoryId to true else CategoryIds.KATEQORIYASIZ to false
}

/**
 * A counted expense (kind EXPENSE) of the same amount and currency as [amountMinor]/[currency], written within
 * [CROSS_PACKAGE_WINDOW_MS] of [at] by an app other than [packageName]: the same payment seen twice.
 */
internal suspend fun AppDatabase.crossPackageTwin(
    packageName: String,
    amountMinor: Long,
    currency: String,
    at: Long,
): Expense? =
    expenseDao().autoBetween(at - CROSS_PACKAGE_WINDOW_MS, at + CROSS_PACKAGE_WINDOW_MS + 1)
        .filter {
            it.kind == ExpenseKind.EXPENSE && it.amountMinor == amountMinor && it.currency == currency
        }
        .sortedBy { kotlin.math.abs(it.occurredAt - at) }
        .firstOrNull { e ->
            val pkg = e.rawNotificationId?.let { rawNotificationDao().getById(it) }?.packageName
            pkg != null && pkg != packageName
        }
