package app.xercizleyici.data.repo

import android.util.Log
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.Debt
import app.xercizleyici.data.DebtDirection
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseKind
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.ExpenseStatus
import app.xercizleyici.data.ExpenseTag
import app.xercizleyici.data.MerchantRule
import app.xercizleyici.data.RawNotification
import app.xercizleyici.data.Tag
import app.xercizleyici.domain.DateRange
import app.xercizleyici.domain.MerchantKey
import app.xercizleyici.domain.QuickPick
import app.xercizleyici.domain.QuickPickSource
import app.xercizleyici.domain.QuickPicks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId

data class ExpenseWithTags(val expense: Expense, val tags: List<String>)

/** Everything needed to undo a delete ("Geri al"). */
data class DeletedExpense(val expense: Expense, val tags: List<String>)

enum class ExcludedType { TRANSFER, CASH, NOT_EXPENSE, SPLIT_OTHERS }

/** A row of the home "Xərcə daxil deyil" block; [amountMinor] of a split is the others' share. */
data class ExcludedRow(
    val expenseId: Long,
    val type: ExcludedType,
    val amountMinor: Long,
    val title: String,
    val occurredAt: Long,
    /** False for a lent-money row ("Borc"): counting it as an expense too would double count. */
    val canMarkExpense: Boolean = true,
)

/**
 * Expenses with their tags. Totals exclude `NEEDS_AZN` and non-AZN rows (see [app.xercizleyici.data.ExpenseDao]).
 * [DateRange]s are converted to epoch millis at the start of day in [zone].
 */
class ExpenseRepository(
    private val db: AppDatabase,
    private val now: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    private val expenses get() = db.expenseDao()
    private val tagDao get() = db.tagDao()

    /** Called after every insert/update/delete/restore (budget alerts, widget). Must not throw. */
    var onExpensesChanged: (suspend () -> Unit)? = null

    internal suspend fun notifyChanged() {
        try {
            onExpensesChanged?.invoke()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("ExpenseRepository", "change hook failed", e)
        }
    }

    suspend fun addManual(
        amountMinor: Long,
        categoryId: Long,
        note: String?,
        occurredAt: Long,
        tags: List<String>,
        source: String = ExpenseSource.CASH,
    ): Long = db.withTransaction {
        val id = expenses.insert(
            Expense(
                amountMinor = amountMinor,
                categoryId = categoryId,
                merchant = null,
                note = note?.trim()?.takeIf { it.isNotEmpty() },
                occurredAt = occurredAt,
                source = source,
                createdAt = now(),
            ),
        )
        linkTags(id, tags)
        id
    }.also { notifyChanged() }

    /** Saves [expense] (by id) and replaces its tags with [tags]. Clears `myShareMinor` when the amount is not above it. */
    suspend fun update(expense: Expense, tags: List<String>) = db.withTransaction {
        // A split share must stay below the amount; an edit that makes it cover everything clears it.
        val share = expense.myShareMinor
        expenses.update(if (share != null && expense.amountMinor <= share) expense.copy(myShareMinor = null) else expense)
        tagDao.unlinkAll(expense.id)
        linkTags(expense.id, tags)
    }.also { notifyChanged() }

    /** Deletes the expense; returns what [restore] needs, or null if it did not exist. */
    suspend fun delete(id: Long): DeletedExpense? = db.withTransaction {
        val expense = expenses.getById(id) ?: return@withTransaction null
        val tags = tagDao.tagsForExpense(id).map { it.name }
        expenses.delete(expense) // expense_tag rows cascade
        DeletedExpense(expense, tags)
    }.also { notifyChanged() }

    /** Re-inserts a deleted expense with its original id and tags. */
    suspend fun restore(d: DeletedExpense): Long = db.withTransaction {
        val id = expenses.insert(d.expense)
        linkTags(id, d.tags)
        id
    }.also { notifyChanged() }

    /**
     * Turns a stored raw Wallet notification ([rawId]) into an expense or a review item
     * (see [AutoIngest]); call only for newly inserted raw rows.
     */
    suspend fun addFromWallet(rawId: Long, raw: RawNotification): WalletOutcome =
        AutoIngest(db, now, zone).ingest(rawId, raw).also { notifyChanged() }

    /**
     * Splits a payment so that only [myShareMinor] counts as spending. Returns false (nothing changed)
     * unless `myShareMinor` is in `1..amountMinor`; a share equal to the total clears the split. A
     * non-blank [person] gets a LENT debt for the rest.
     */
    suspend fun split(expenseId: Long, myShareMinor: Long, person: String?): Boolean {
        val ok = db.withTransaction {
            val expense = expenses.getById(expenseId) ?: return@withTransaction false
            if (myShareMinor !in 1..expense.amountMinor) return@withTransaction false
            val share = if (myShareMinor == expense.amountMinor) null else myShareMinor
            expenses.update(expense.copy(myShareMinor = share))
            val name = person?.trim().orEmpty()
            if (name.isNotEmpty() && share != null) {
                db.debtDao().insert(
                    Debt(
                        person = name,
                        amountMinor = expense.amountMinor - myShareMinor,
                        direction = DebtDirection.LENT,
                        occurredAt = expense.occurredAt,
                        note = expense.merchant ?: expense.note,
                    ),
                )
            }
            true
        }
        if (ok) notifyChanged()
        return ok
    }

    /** Removes a split: the full amount counts again. An already created debt is left alone. */
    suspend fun unsplit(expenseId: Long) {
        db.withTransaction {
            val expense = expenses.getById(expenseId) ?: return@withTransaction
            if (expense.myShareMinor != null) expenses.update(expense.copy(myShareMinor = null))
        }
        notifyChanged()
    }

    /** Changes the category and, when the expense has a merchant, learns a merchant rule. */
    suspend fun setCategory(expenseId: Long, categoryId: Long) = db.withTransaction {
        val expense = expenses.getById(expenseId) ?: return@withTransaction
        expenses.update(expense.copy(categoryId = categoryId))
        val merchant = expense.merchant
        if (!merchant.isNullOrBlank()) {
            val key = MerchantKey.normalize(merchant)
            if (key.isNotEmpty()) db.merchantRuleDao().upsert(MerchantRule(key, categoryId))
        }
    }.also { notifyChanged() }

    /** Expenses in [range] (newest first), optionally of one category, with their tag names. */
    fun observeExpenses(range: DateRange, categoryId: Long? = null): Flow<List<ExpenseWithTags>> {
        val from = range.start.toMillis()
        val to = range.endExclusive.toMillis()
        val rows = if (categoryId == null) expenses.observeExpensesBetween(from, to)
        else expenses.observeByCategoryBetween(categoryId, from, to)
        return combine(rows, tagDao.observeTagNamesBetween(from, to)) { list, tagRows ->
            val byExpense = tagRows.groupBy({ it.expenseId }, { it.name })
            list.map { ExpenseWithTags(it, byExpense[it.id].orEmpty()) }
        }
    }

    /** Rows in [range] that do not (fully) count as spending: own transfers, cash, not-expense, split shares. */
    fun observeExcluded(range: DateRange): Flow<List<ExcludedRow>> =
        expenses.observeExcluded(range.start.toMillis(), range.endExclusive.toMillis()).map { list -> list.map(::toExcludedRow) }

    /** Changes only the kind (e.g. "Bu xərcdir" moves an excluded row back to `EXPENSE`). */
    suspend fun setKind(expenseId: Long, kind: String) {
        val expense = expenses.getById(expenseId) ?: return
        expenses.update(expense.copy(kind = kind))
        notifyChanged()
    }

    private fun toExcludedRow(e: Expense): ExcludedRow {
        val account = e.fromAccount?.takeIf { it.isNotBlank() } ?: e.toAccount?.takeIf { it.isNotBlank() }.orEmpty()
        val store = e.merchant?.takeIf { it.isNotBlank() } ?: account
        return when (e.kind) {
            ExpenseKind.OWN_TRANSFER -> ExcludedRow(
                e.id, ExcludedType.TRANSFER, e.amountMinor,
                listOfNotNull(e.fromAccount, e.toAccount).filter { it.isNotBlank() }
                    .joinToString(" → ").ifBlank { store },
                e.occurredAt,
            )
            ExpenseKind.CASH_WITHDRAWAL -> ExcludedRow(e.id, ExcludedType.CASH, e.amountMinor, store, e.occurredAt)
            ExpenseKind.NOT_EXPENSE -> ExcludedRow(
                e.id, ExcludedType.NOT_EXPENSE, e.amountMinor, store, e.occurredAt,
                canMarkExpense = e.note?.startsWith(ReviewRepository.DEBT_NOTE_PREFIX) != true,
            )
            else -> ExcludedRow(e.id, ExcludedType.SPLIT_OTHERS, e.amountMinor - (e.myShareMinor ?: 0L), store, e.occurredAt)
        }
    }

    /** Date of the oldest expense in [zone], or null when there is none. */
    suspend fun earliestDate(): LocalDate? =
        expenses.earliestOccurredAt()?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }

    fun observeCategoryTotals(range: DateRange): Flow<Map<Long, Long>> =
        expenses.observeCategoryTotals(range.start.toMillis(), range.endExclusive.toMillis())
            .map { rows -> rows.associate { it.categoryId to it.totalMinor } }

    fun observeSpent(range: DateRange): Flow<Long> =
        expenses.observeTotal(range.start.toMillis(), range.endExclusive.toMillis())

    /**
     * Top 4 expenses of the last 30 days from any source (spec 7.12d.1), labelled by `note ?: merchant`.
     * Blank labels and `NEEDS_AZN` rows are skipped.
     */
    suspend fun quickPicks(): List<QuickPick> {
        val t = now()
        val sources = expenses.sinceForQuickPicks(t - QUICK_PICK_WINDOW_MS)
            .filter { it.status != ExpenseStatus.NEEDS_AZN }
            .mapNotNull { e ->
                (e.note?.takeIf { it.isNotBlank() } ?: e.merchant)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { QuickPickSource(it, e.amountMinor, e.categoryId, e.occurredAt) }
            }
        return QuickPicks.top(sources, t)
    }

    private suspend fun linkTags(expenseId: Long, tags: List<String>) {
        for (name in TagRepository.normalizeAll(tags)) {
            val inserted = tagDao.insertIgnore(Tag(name = name))
            val tagId = if (inserted > 0) inserted else tagDao.getByName(name)?.id ?: continue
            tagDao.link(ExpenseTag(expenseId, tagId))
        }
    }

    private fun LocalDate.toMillis(): Long = atStartOfDay(zone).toInstant().toEpochMilli()

    private companion object {
        const val QUICK_PICK_WINDOW_MS = 30L * 24 * 60 * 60 * 1000
    }
}
