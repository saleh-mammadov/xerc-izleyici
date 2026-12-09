package app.xercizleyici.data.repo

import androidx.room.withTransaction
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseKind
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.Subscription
import app.xercizleyici.domain.SubscriptionMatch
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Monthly subscriptions (spec 7.5). A subscription is due on its day of the current month, clamped
 * to the month's last day; [chargeDue] writes at most one expense per subscription per month and
 * never when a matching Wallet payment already exists within ±[MATCH_DAYS] days of the due date.
 */
class SubscriptionRepository(
    private val db: AppDatabase,
    private val today: () -> LocalDate = LocalDate::now,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val dao get() = db.subscriptionDao()
    private val expenses get() = db.expenseDao()

    fun observeAll(): Flow<List<Subscription>> = dao.observeAll()

    suspend fun get(id: Long): Subscription? = dao.getById(id)

    /**
     * Inserts or updates (by id); the name is trimmed and the day clamped to 1–31. Returns the id.
     * A subscription that was never charged starts from its next due date: if this month's due date
     * is today or earlier it is marked as already charged (the user has usually paid it already).
     */
    suspend fun upsert(s: Subscription): Long {
        var clean = s.copy(name = s.name.trim(), dayOfMonth = s.dayOfMonth.coerceIn(1, 31))
        if (clean.lastChargedEpochDay == null) {
            val day = today()
            val due = SubscriptionMatch.dueDate(YearMonth.from(day), clean.dayOfMonth)
            if (!due.isAfter(day)) clean = clean.copy(lastChargedEpochDay = due.toEpochDay())
        }
        val result = dao.upsert(clean)
        return if (clean.id != 0L) clean.id else result
    }

    suspend fun delete(id: Long) {
        dao.getById(id)?.let { dao.delete(it) }
    }

    /** "Yenilə" on a price change (spec 7.12e.3): future charges use [newMinor]. */
    suspend fun applyPriceChange(id: Long, newMinor: Long) {
        val s = dao.getById(id) ?: return
        dao.upsert(s.copy(amountMinor = newMinor))
    }

    /**
     * Charges every active subscription whose due date this month is today or earlier and that has
     * not been charged for it yet. A Wallet expense whose merchant matches the name (any amount)
     * within ±3 days of the due date, or an expense already linked to the subscription, counts as
     * the payment: the subscription is only marked charged. Returns the ids of inserted expenses.
     * Only the current month is charged; months missed while the app did not run are not backfilled.
     */
    suspend fun chargeDue(): List<Long> = db.withTransaction {
        val day = today()
        val inserted = mutableListOf<Long>()
        for (sub in dao.activeAll()) {
            val month = YearMonth.from(day)
            val due = SubscriptionMatch.dueDate(month, sub.dayOfMonth)
            if (due.isAfter(day)) continue
            val dueDay = due.toEpochDay()
            // One charge per month, even if the day was moved after this month's charge.
            val last = sub.lastChargedEpochDay
            if (last != null && YearMonth.from(LocalDate.ofEpochDay(last)) >= month) continue

            if (!alreadyPaid(sub, due)) {
                inserted += expenses.insert(
                    Expense(
                        amountMinor = sub.amountMinor,
                        categoryId = sub.categoryId,
                        merchant = sub.name,
                        note = null,
                        occurredAt = due.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(),
                        source = ExpenseSource.SUBSCRIPTION,
                        subscriptionId = sub.id,
                        createdAt = now(),
                    ),
                )
            }
            dao.upsert(sub.copy(lastChargedEpochDay = dueDay))
        }
        inserted
    }

    /** Active subscriptions due tomorrow (for the reminder one day before, spec 7.5). */
    suspend fun dueTomorrow(): List<Subscription> {
        val tomorrow = today().plusDays(1)
        return dao.activeAll().filter {
            SubscriptionMatch.dueDate(YearMonth.from(tomorrow), it.dayOfMonth) == tomorrow
        }
    }

    /**
     * Amount of the most recent Wallet payment for [id] in the last [LOOKBACK_DAYS] days (linked to it
     * or with a merchant matching its name). Our own scheduled charges are ignored: they only repeat
     * the saved amount. Null when there is none.
     */
    suspend fun latestPaymentAmount(id: Long): Long? {
        val sub = dao.getById(id) ?: return null
        val to = today().plusDays(1).startMillis()
        val from = today().minusDays(LOOKBACK_DAYS).startMillis()
        return expenses.autoBetween(from, to)
            .filter { it.kind == ExpenseKind.EXPENSE }
            .filter { it.subscriptionId == sub.id || SubscriptionMatch.nameMatches(sub.name, it.merchant) }
            .maxByOrNull { it.occurredAt }
            ?.amountMinor
    }

    private suspend fun alreadyPaid(sub: Subscription, due: LocalDate): Boolean {
        val from = due.minusDays(MATCH_DAYS).startMillis()
        val to = due.plusDays(MATCH_DAYS + 1).startMillis()
        if (expenses.bySubscriptionBetween(sub.id, from, to).isNotEmpty()) return true
        return expenses.autoBetween(from, to).any { it.kind == ExpenseKind.EXPENSE && SubscriptionMatch.nameMatches(sub.name, it.merchant) }
    }

    private fun LocalDate.startMillis(): Long = atStartOfDay(zone).toInstant().toEpochMilli()

    private companion object {
        const val MATCH_DAYS = 3L
        const val LOOKBACK_DAYS = 35L
    }
}
