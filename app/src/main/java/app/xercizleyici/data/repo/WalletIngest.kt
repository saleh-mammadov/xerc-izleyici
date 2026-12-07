package app.xercizleyici.data.repo

import androidx.room.withTransaction
import app.xercizleyici.capture.CapturedPackages
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.ExpenseStatus
import app.xercizleyici.data.RawNotification
import app.xercizleyici.data.ReviewItem
import app.xercizleyici.data.ReviewReason
import app.xercizleyici.data.Subscription
import app.xercizleyici.domain.MerchantKey
import app.xercizleyici.domain.SubscriptionMatch
import app.xercizleyici.domain.WalletParser
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** Subscription price changed (spec 7.12e.3): "Spotify 9,99 → 11,99 ₼. Yenilənsin?". */
data class PriceChange(val subscriptionId: Long, val name: String, val oldMinor: Long, val newMinor: Long)

sealed interface WalletOutcome {
    /** An expense was written (or a scheduled subscription expense was converted). */
    data class Recorded(
        val expenseId: Long,
        val categoryId: Long,
        val merchant: String?,
        val amountMinor: Long,
        val currency: String,
        /** True when a merchant rule or a matching subscription chose the category. */
        val knownMerchant: Boolean,
        val priceChange: PriceChange?,
    ) : WalletOutcome

    /** Stored for the review list (unparsed, refund, possible duplicate, foreign currency). */
    data class NeedsReview(val reviewId: Long) : WalletOutcome

    /** Nothing to record (a non-payment Play services notification). */
    data object NotPayment : WalletOutcome
}

/** Turns a stored raw Wallet notification into an expense or a review item (spec 7.2, 7.5, 7.12e.3). */
internal class WalletIngest(
    private val db: AppDatabase,
    private val now: () -> Long,
    private val zone: ZoneId,
) {
    private val expenses get() = db.expenseDao()
    private val reviews get() = db.reviewItemDao()

    suspend fun ingest(rawId: Long, raw: RawNotification): WalletOutcome = db.withTransaction {
        val parsed = WalletParser.parse(raw)
        if (parsed == null) {
            val isWallet = raw.packageName == CapturedPackages.WALLET
            return@withTransaction when {
                WalletParser.isRefund(raw) &&
                    (isWallet || WalletParser.parseIgnoringRefund(raw) != null) ->
                    review(rawId, null, ReviewReason.REFUND)
                isWallet -> review(rawId, null, ReviewReason.UNPARSED)
                else -> WalletOutcome.NotPayment
            }
        }
        val at = raw.postTime
        val merchant = parsed.merchant
        val key = merchant?.let(MerchantKey::normalize).orEmpty()
        val isAzn = parsed.currency == "AZN"

        if (isDuplicate(parsed.amountMinor, parsed.currency, key, at)) {
            val id = expenses.insert(
                newExpense(parsed.amountMinor, parsed.currency, CategoryIds.KATEQORIYASIZ, merchant, at, rawId)
                    .copy(status = ExpenseStatus.POSSIBLE_DUPLICATE),
            )
            return@withTransaction review(rawId, id, ReviewReason.POSSIBLE_DUPLICATE)
        }

        val sub = matchSubscription(merchant, at)

        if (!isAzn) {
            val id = if (sub != null) {
                applySubscription(
                    sub.first, sub.second, parsed.amountMinor, parsed.currency, ExpenseStatus.NEEDS_AZN,
                    merchant, at, rawId,
                ).first
            } else {
                expenses.insert(
                    newExpense(parsed.amountMinor, parsed.currency, categoryFor(key).first, merchant, at, rawId)
                        .copy(status = ExpenseStatus.NEEDS_AZN),
                )
            }
            return@withTransaction review(rawId, id, ReviewReason.NEEDS_AZN)
        }

        if (sub != null) return@withTransaction recordForSubscription(sub.first, sub.second, parsed.amountMinor, merchant, at, rawId)

        val (categoryId, known) = categoryFor(key)
        val id = expenses.insert(newExpense(parsed.amountMinor, "AZN", categoryId, merchant, at, rawId))
        WalletOutcome.Recorded(id, categoryId, merchant, parsed.amountMinor, "AZN", known, null)
    }

    private suspend fun review(rawId: Long, expenseId: Long?, reason: String): WalletOutcome.NeedsReview {
        val id = reviews.insert(
            ReviewItem(rawNotificationId = rawId, expenseId = expenseId, reason = reason, createdAt = now()),
        )
        return WalletOutcome.NeedsReview(id)
    }

    private fun newExpense(
        amountMinor: Long,
        currency: String,
        categoryId: Long,
        merchant: String?,
        at: Long,
        rawId: Long,
    ) = Expense(
        amountMinor = amountMinor,
        currency = currency,
        categoryId = categoryId,
        merchant = merchant,
        note = null,
        occurredAt = at,
        source = ExpenseSource.WALLET,
        rawNotificationId = rawId,
        createdAt = now(),
    )

    /** (category, known) from the learned merchant rule, else uncategorised. */
    private suspend fun categoryFor(key: String): Pair<Long, Boolean> {
        val rule = if (key.isEmpty()) null else db.merchantRuleDao().get(key)
        return if (rule != null) rule.categoryId to true else CategoryIds.KATEQORIYASIZ to false
    }

    private suspend fun isDuplicate(amountMinor: Long, currency: String, key: String, at: Long): Boolean =
        expenses.walletBetween(at - DUPLICATE_MS, at + DUPLICATE_MS + 1).any {
            it.amountMinor == amountMinor && it.currency == currency &&
                MerchantKey.normalize(it.merchant.orEmpty()) == key
        }

    /** Active subscription whose name matches [merchant] and whose due date is within ±3 days of [at]. */
    private suspend fun matchSubscription(merchant: String?, at: Long): Pair<Subscription, LocalDate>? {
        if (merchant == null) return null
        val date = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
        return db.subscriptionDao().activeAll()
            .filter { SubscriptionMatch.nameMatches(it.name, merchant) }
            .mapNotNull { sub ->
                val due = (-1L..1L)
                    .map { SubscriptionMatch.dueDate(YearMonth.from(date).plusMonths(it), sub.dayOfMonth) }
                    .minBy { abs(ChronoUnit.DAYS.between(it, date)) }
                if (SubscriptionMatch.isNear(due, date, MATCH_DAYS.toInt())) sub to due else null
            }
            .minByOrNull { (_, due) -> abs(ChronoUnit.DAYS.between(due, date)) }
    }

    private suspend fun recordForSubscription(
        sub: Subscription,
        due: LocalDate,
        amountMinor: Long,
        merchant: String?,
        at: Long,
        rawId: Long,
    ): WalletOutcome.Recorded {
        val priceChange = if (amountMinor != sub.amountMinor) {
            PriceChange(sub.id, sub.name, sub.amountMinor, amountMinor)
        } else null
        val (id, categoryId) = applySubscription(sub, due, amountMinor, "AZN", ExpenseStatus.OK, merchant, at, rawId)
        return WalletOutcome.Recorded(id, categoryId, merchant, amountMinor, "AZN", true, priceChange)
    }

    /**
     * Writes a Wallet payment for [sub] (any currency): converts a scheduled charge of the window, or inserts
     * a new row (linked to the subscription and marking it charged unless this month already has a payment).
     * Returns (expense id, category id).
     */
    private suspend fun applySubscription(
        sub: Subscription,
        due: LocalDate,
        amountMinor: Long,
        currency: String,
        status: String,
        merchant: String?,
        at: Long,
        rawId: Long,
    ): Pair<Long, Long> {
        val from = due.minusDays(MATCH_DAYS).startMillis()
        val to = due.plusDays(MATCH_DAYS + 1).startMillis()
        val linked = expenses.bySubscriptionBetween(sub.id, from, to)
        val scheduled = linked.firstOrNull { it.source == ExpenseSource.SUBSCRIPTION }
        return when {
            scheduled != null -> {
                // The scheduled charge already counted this payment: turn it into the Wallet expense.
                expenses.update(
                    scheduled.copy(
                        source = ExpenseSource.WALLET,
                        rawNotificationId = rawId,
                        merchant = merchant,
                        amountMinor = amountMinor,
                        currency = currency,
                        status = status,
                        occurredAt = at,
                    ),
                )
                scheduled.id to scheduled.categoryId
            }
            linked.isNotEmpty() -> {
                // This month's payment is already recorded: a further payment is a separate expense.
                val id = expenses.insert(
                    newExpense(amountMinor, currency, sub.categoryId, merchant, at, rawId).copy(status = status),
                )
                id to sub.categoryId
            }
            else -> {
                val id = expenses.insert(
                    newExpense(amountMinor, currency, sub.categoryId, merchant, at, rawId)
                        .copy(subscriptionId = sub.id, status = status),
                )
                val dueDay = due.toEpochDay()
                if ((sub.lastChargedEpochDay ?: Long.MIN_VALUE) < dueDay) {
                    db.subscriptionDao().upsert(sub.copy(lastChargedEpochDay = dueDay))
                }
                id to sub.categoryId
            }
        }
    }

    private fun LocalDate.startMillis(): Long = atStartOfDay(zone).toInstant().toEpochMilli()

    private companion object {
        const val DUPLICATE_MS = 120_000L
        const val MATCH_DAYS = 3L
    }
}
