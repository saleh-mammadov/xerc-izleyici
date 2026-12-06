package app.xercizleyici.data.repo

import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.BudgetPeriod
import app.xercizleyici.domain.DateRange
import app.xercizleyici.domain.PeriodMath
import app.xercizleyici.settings.SettingsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId

/**
 * Monthly budget periods (spec 7.1). Each period is a stored row (bounds + budget). Periods are created
 * lazily: the next one starts where the latest ends, with the latest budget and the current start day.
 * A start-day change is stored as `pendingPeriodStartDay` and applied when the next period is created.
 */
class BudgetRepository(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val today: () -> LocalDate = { LocalDate.now(ZoneId.systemDefault()) },
) {
    private val dao get() = db.budgetPeriodDao()
    private val mutex = Mutex()

    /** The period containing today, creating missing periods; null before the first budget is set. */
    suspend fun currentPeriod(): BudgetPeriod? = periodContaining(today())

    /** Never creates periods after today; null before the first period. */
    suspend fun periodContaining(date: LocalDate): BudgetPeriod? {
        ensurePeriodsUpTo(minOf(date, today()))
        return dao.containing(date.toEpochDay())
    }

    /**
     * Observes the stored period containing [date]. Never creates periods: callers call [currentPeriod] or
     * [ensurePeriodsUpTo] first.
     */
    fun observePeriodContaining(date: LocalDate): Flow<BudgetPeriod?> = dao.observeContaining(date.toEpochDay())

    suspend fun previousOf(p: BudgetPeriod): BudgetPeriod? = dao.before(p.startEpochDay)

    suspend fun nextOf(p: BudgetPeriod): BudgetPeriod? = dao.after(p.startEpochDay)

    /** Onboarding: creates the current period with [minor]; if periods already exist, same as [setCurrentBudget]. */
    suspend fun setInitialBudget(minor: Long) {
        if (!insertFirstPeriod(minor)) setCurrentBudget(minor)
    }

    /** Changes the budget of the current period (and so of later ones); past periods keep theirs. */
    suspend fun setCurrentBudget(minor: Long) {
        val current = currentPeriod()
        if (current == null) {
            insertFirstPeriod(minor)
            return
        }
        mutex.withLock { dao.update(current.copy(budgetMinor = minor)) }
    }

    /** [day] (coerced to 1..28) applies from the next period; with no period yet it applies at once. */
    suspend fun setStartDay(day: Int) {
        val d = day.coerceIn(1, 28)
        mutex.withLock {
            val hasPeriods = dao.latest() != null
            settings.update { s ->
                when {
                    !hasPeriods -> s.copy(periodStartDay = d, pendingPeriodStartDay = null)
                    d == s.periodStartDay -> s.copy(pendingPeriodStartDay = null)
                    else -> s.copy(pendingPeriodStartDay = d)
                }
            }
        }
    }

    /** Creates consecutive periods until one contains [date]; does nothing before the first budget. */
    suspend fun ensurePeriodsUpTo(date: LocalDate) = mutex.withLock {
        val target = date.toEpochDay()
        var latest = dao.latest() ?: return@withLock
        while (latest.endEpochDayExclusive <= target) {
            val s = settings.current()
            val pending = s.pendingPeriodStartDay
            val next = PeriodMath.next(latest.toRange(), pending ?: s.periodStartDay)
            val created = next.toPeriod(latest.budgetMinor)
            latest = created.copy(id = dao.insert(created))
            if (pending != null) {
                settings.update { it.copy(periodStartDay = pending, pendingPeriodStartDay = null) }
            }
        }
    }

    /** Inserts the period containing today when there is none yet; false if periods already exist. */
    private suspend fun insertFirstPeriod(minor: Long): Boolean = mutex.withLock {
        if (dao.latest() != null) return@withLock false
        val range = PeriodMath.periodContaining(today(), settings.current().periodStartDay)
        dao.insert(range.toPeriod(minor))
        true
    }

    private fun BudgetPeriod.toRange() =
        DateRange(LocalDate.ofEpochDay(startEpochDay), LocalDate.ofEpochDay(endEpochDayExclusive))

    private fun DateRange.toPeriod(budgetMinor: Long) = BudgetPeriod(
        startEpochDay = start.toEpochDay(),
        endEpochDayExclusive = endExclusive.toEpochDay(),
        budgetMinor = budgetMinor,
    )
}
