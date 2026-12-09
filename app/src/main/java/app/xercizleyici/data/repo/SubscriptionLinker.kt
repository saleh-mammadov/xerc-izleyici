package app.xercizleyici.data.repo

import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.ExpenseStatus
import app.xercizleyici.data.Subscription
import app.xercizleyici.domain.SubscriptionMatch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** Matches an automatically captured payment (Wallet or bank app) to a scheduled subscription (spec 7.12e.3). */
internal class SubscriptionLinker(
    private val db: AppDatabase,
    private val now: () -> Long,
    private val zone: ZoneId,
) {
    private val expenses get() = db.expenseDao()

    /** Active subscription whose name matches [merchant] and whose due date is within ±3 days of [at]. */
    suspend fun match(merchant: String?, at: Long): Pair<Subscription, LocalDate>? {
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

    /** An AZN payment for [sub]: writes/converts the expense and reports a price change. */
    suspend fun recordAzn(
        sub: Subscription,
        due: LocalDate,
        amountMinor: Long,
        merchant: String?,
        at: Long,
        rawId: Long,
        source: String,
    ): WalletOutcome.Recorded {
        val priceChange = if (amountMinor != sub.amountMinor) {
            PriceChange(sub.id, sub.name, sub.amountMinor, amountMinor)
        } else null
        val (id, categoryId) = apply(sub, due, amountMinor, "AZN", ExpenseStatus.OK, merchant, at, rawId, source)
        return WalletOutcome.Recorded(id, categoryId, merchant, amountMinor, "AZN", true, priceChange)
    }

    /**
     * Writes a payment for [sub] (any currency): converts a scheduled charge of the window, or inserts
     * a new row (linked to the subscription and marking it charged unless this month already has a payment).
     * Returns (expense id, category id).
     */
    suspend fun apply(
        sub: Subscription,
        due: LocalDate,
        amountMinor: Long,
        currency: String,
        status: String,
        merchant: String?,
        at: Long,
        rawId: Long,
        source: String,
    ): Pair<Long, Long> {
        val from = due.minusDays(MATCH_DAYS).startMillis()
        val to = due.plusDays(MATCH_DAYS + 1).startMillis()
        val linked = expenses.bySubscriptionBetween(sub.id, from, to)
        val scheduled = linked.firstOrNull { it.source == ExpenseSource.SUBSCRIPTION }
        return when {
            scheduled != null -> {
                // The scheduled charge already counted this payment: turn it into the captured expense.
                expenses.update(
                    scheduled.copy(
                        source = source,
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
                val id = expenses.insert(newExpense(amountMinor, currency, sub.categoryId, merchant, at, rawId, source, status))
                id to sub.categoryId
            }
            else -> {
                val id = expenses.insert(
                    newExpense(amountMinor, currency, sub.categoryId, merchant, at, rawId, source, status)
                        .copy(subscriptionId = sub.id),
                )
                val dueDay = due.toEpochDay()
                if ((sub.lastChargedEpochDay ?: Long.MIN_VALUE) < dueDay) {
                    db.subscriptionDao().upsert(sub.copy(lastChargedEpochDay = dueDay))
                }
                id to sub.categoryId
            }
        }
    }

    private fun newExpense(
        amountMinor: Long,
        currency: String,
        categoryId: Long,
        merchant: String?,
        at: Long,
        rawId: Long,
        source: String,
        status: String,
    ) = Expense(
        amountMinor = amountMinor,
        currency = currency,
        categoryId = categoryId,
        merchant = merchant,
        note = null,
        occurredAt = at,
        source = source,
        status = status,
        rawNotificationId = rawId,
        createdAt = now(),
    )

    private fun LocalDate.startMillis(): Long = atStartOfDay(zone).toInstant().toEpochMilli()

    private companion object {
        const val MATCH_DAYS = 3L
    }
}
