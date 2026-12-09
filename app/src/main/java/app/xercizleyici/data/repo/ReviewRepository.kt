package app.xercizleyici.data.repo

import android.util.Log
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.Expense
import app.xercizleyici.data.Debt
import app.xercizleyici.data.DebtDirection
import app.xercizleyici.data.ExpenseKind
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.ExpenseStatus
import app.xercizleyici.data.MerchantRule
import app.xercizleyici.data.RawNotification
import app.xercizleyici.data.ReviewItem
import app.xercizleyici.data.ReviewReason
import app.xercizleyici.domain.MerchantKey
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.domain.ParsedPayment
import app.xercizleyici.domain.WalletParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * An open review item with what the screen needs: the raw notification, the stored expense (duplicate /
 * foreign currency) and, for a duplicate, the earlier expense it repeats.
 */
data class ReviewEntry(
    val item: ReviewItem,
    val raw: RawNotification?,
    val expense: Expense?,
    val original: Expense?,
    /** Amount of a refund notification, as a starting value for "Xərc kimi saxla". */
    val suggested: ParsedPayment?,
)

/** The "Yoxlanmalı" list (spec 7.2): unparsed, possible duplicate, foreign currency, refund. */
class ReviewRepository(
    private val db: AppDatabase,
    private val now: () -> Long = System::currentTimeMillis,
    private val onChanged: suspend () -> Unit = {},
) {
    private val reviews get() = db.reviewItemDao()
    private val expenses get() = db.expenseDao()

    fun observeOpenCount(): Flow<Int> = reviews.observeOpenCount()

    fun observeOpen(): Flow<List<ReviewEntry>> = reviews.observeOpen().map { items -> items.map { load(it) } }

    private suspend fun load(item: ReviewItem): ReviewEntry {
        val raw = item.rawNotificationId?.let { db.rawNotificationDao().getById(it) }
        val expense = item.expenseId?.let { expenses.getById(it) }
        val original = if (item.reason == ReviewReason.POSSIBLE_DUPLICATE && expense != null) {
            expenses.autoBetween(expense.occurredAt - WINDOW_MS, expense.occurredAt + WINDOW_MS + 1).firstOrNull {
                it.kind == ExpenseKind.EXPENSE && it.id != expense.id && it.amountMinor == expense.amountMinor && it.currency == expense.currency &&
                    MerchantKey.normalize(it.merchant.orEmpty()) == MerchantKey.normalize(expense.merchant.orEmpty())
            }
        } else null
        val suggested = if (item.reason == ReviewReason.REFUND && raw != null) {
            WalletParser.parseIgnoringRefund(raw)?.takeIf { it.currency == "AZN" }
        } else null
        return ReviewEntry(item, raw, expense, original, suggested)
    }

    /** UNPARSED / REFUND: "Xərc kimi əlavə et" — writes a Wallet expense and learns the merchant's category. */
    suspend fun addAsExpense(reviewId: Long, amountMinor: Long, categoryId: Long): Long? = db.withTransaction {
        val item = open(reviewId) ?: return@withTransaction null
        if (amountMinor <= 0) return@withTransaction null
        val raw = item.rawNotificationId?.let { db.rawNotificationDao().getById(it) }
        val merchant = raw?.let(WalletParser::merchantGuess)
        val id = expenses.insert(
            Expense(
                amountMinor = amountMinor,
                categoryId = categoryId,
                merchant = merchant,
                note = null,
                occurredAt = raw?.postTime ?: now(),
                source = ExpenseSource.WALLET,
                rawNotificationId = item.rawNotificationId,
                createdAt = now(),
            ),
        )
        merchant?.let(MerchantKey::normalize)?.takeIf { it.isNotEmpty() }?.let {
            db.merchantRuleDao().upsert(MerchantRule(it, categoryId))
        }
        resolve(item)
        id
    }.also { changed() }

    /** POSSIBLE_DUPLICATE "Saxla": the second payment was real. */
    suspend fun keepDuplicate(reviewId: Long) = db.withTransaction {
        val item = open(reviewId) ?: return@withTransaction
        item.expenseId?.let { expenses.getById(it) }?.let { expenses.update(it.copy(status = ExpenseStatus.OK)) }
        resolve(item)
    }.also { changed() }

    /** NEEDS_AZN "Təsdiqlə": the entered ₼ amount replaces the foreign one (kept in the note). */
    suspend fun setAznAmount(reviewId: Long, aznMinor: Long): Boolean = db.withTransaction {
        val item = open(reviewId) ?: return@withTransaction false
        val e = item.expenseId?.let { expenses.getById(it) } ?: return@withTransaction false
        if (aznMinor <= 0) return@withTransaction false
        val original = "${MoneyFormat.formatPlain(e.amountMinor)} ${e.currency}"
        expenses.update(
            e.copy(
                amountMinor = aznMinor,
                currency = "AZN",
                status = ExpenseStatus.OK,
                note = e.note ?: original,
            ),
        )
        resolve(item)
        true
    }.also { changed() }

    /**
     * "Sil": a duplicate / foreign-currency expense is deleted; unparsed and refund notifications are
     * only dismissed (the raw row stays in the debug list).
     */
    suspend fun dismiss(reviewId: Long) = db.withTransaction {
        val item = open(reviewId) ?: return@withTransaction
        if (item.reason == ReviewReason.POSSIBLE_DUPLICATE || item.reason == ReviewReason.NEEDS_AZN) {
            item.expenseId?.let { expenses.getById(it) }?.let { expenses.delete(it) }
        }
        resolve(item)
    }.also { changed() }

    /** UNCONFIRMED_BANK "Düzdür": the expense stays, the review is resolved. */
    suspend fun confirm(reviewId: Long) = db.withTransaction {
        val item = open(reviewId) ?: return@withTransaction
        resolve(item)
    }.also { changed() }

    /** "Xərc deyil": the row stays but no longer counts. */
    suspend fun markNotExpense(reviewId: Long) = setKind(reviewId, ExpenseKind.NOT_EXPENSE)

    /** OTHER_TRANSFER "Xərc": the transfer counts as an expense. */
    suspend fun transferAsExpense(reviewId: Long) = setKind(reviewId, ExpenseKind.EXPENSE)

    /** OTHER_TRANSFER "Borc": the money was lent to [person]; the row stops counting as an expense. */
    suspend fun transferAsDebt(reviewId: Long, person: String) = db.withTransaction {
        val item = open(reviewId) ?: return@withTransaction
        val e = item.expenseId?.let { expenses.getById(it) }
        if (e != null) {
            db.debtDao().insert(
                Debt(
                    person = person.trim(),
                    amountMinor = e.amountMinor,
                    direction = DebtDirection.LENT,
                    occurredAt = e.occurredAt,
                    note = e.toAccount,
                ),
            )
            expenses.update(e.copy(kind = ExpenseKind.NOT_EXPENSE, note = DEBT_NOTE_PREFIX + person.trim()))
        }
        resolve(item)
    }.also { changed() }

    private suspend fun setKind(reviewId: Long, kind: String) = db.withTransaction {
        val item = open(reviewId) ?: return@withTransaction
        item.expenseId?.let { expenses.getById(it) }?.let { expenses.update(it.copy(kind = kind)) }
        resolve(item)
    }.also { changed() }

    private suspend fun changed() {
        try {
            onChanged()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("ReviewRepository", "change hook failed", e)
        }
    }

    private suspend fun open(id: Long): ReviewItem? = reviews.getById(id)?.takeIf { !it.resolved }

    private suspend fun resolve(item: ReviewItem) = reviews.update(item.copy(resolved = true))

    companion object {
        /** Note of a row turned into a debt by "Borc"; such a row cannot be counted as an expense again. */
        const val DEBT_NOTE_PREFIX = "Borc: "
        private const val WINDOW_MS = 120_000L
    }
}
