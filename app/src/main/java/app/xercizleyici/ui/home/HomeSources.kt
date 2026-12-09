package app.xercizleyici.ui.home

import android.content.Context
import app.xercizleyici.AppGraph
import app.xercizleyici.capture.ListenerStatus
import app.xercizleyici.data.BudgetPeriod
import app.xercizleyici.data.Category
import app.xercizleyici.data.repo.DebtTotals
import app.xercizleyici.data.repo.ExcludedRow
import app.xercizleyici.domain.DateRange
import app.xercizleyici.settings.AppSettings
import app.xercizleyici.ui.setup.SetupPermissions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import java.time.ZoneId

/** Number of Wallet notifications waiting in the review list ("N Wallet bildirişi yoxlanmalıdır"). */
fun interface ReviewCountSource {
    fun observe(): Flow<Int>
}

/** Everything the home screen reads; the app wires it to [AppGraph], tests use fakes. */
interface HomeSources {
    fun today(): LocalDate

    /** Creates missing periods up to today; returns the current one (null before the first budget). */
    suspend fun ensureCurrentPeriod(): BudgetPeriod?

    fun observePeriodContaining(date: LocalDate): Flow<BudgetPeriod?>

    suspend fun previousOf(p: BudgetPeriod): BudgetPeriod?

    suspend fun nextOf(p: BudgetPeriod): BudgetPeriod?

    fun categories(): Flow<List<Category>>

    fun categoryTotals(range: DateRange): Flow<Map<Long, Long>>

    fun spent(range: DateRange): Flow<Long>

    fun debtTotals(): Flow<DebtTotals>

    fun settings(): Flow<AppSettings>

    fun reviewCount(): Flow<Int>

    /** Date of the oldest expense, to bound the "Hamısı" range; null when unknown or none. */
    suspend fun earliestExpenseDate(): LocalDate? = null

    /** Rows of the "Xərcə daxil deyil" block in [range]. */
    fun excluded(range: DateRange): Flow<List<ExcludedRow>> = flowOf(emptyList())

    /** "Bu xərcdir": moves an excluded row back to the spending. */
    suspend fun setKind(expenseId: Long, kind: String) {}

    /** Not observable: re-read on every resume (spec 7.8). */
    fun listenerEnabled(): Boolean

    /** Notification access is on but the listener service is not bound. Re-read on every resume. */
    fun listenerConnected(): Boolean = true

    /** Whether the permission of setup [step] (1-3) is granted now; re-read on every resume. */
    fun setupStepGranted(step: Int): Boolean = false

    /** Removes [steps] from the skipped setup steps (they were granted later in system settings). */
    suspend fun dropSkippedSteps(steps: Set<Int>) {}

    /** Asks the system to rebind the listener when access is granted but it is not connected. */
    fun healIfNeeded() {}
}

class GraphHomeSources(
    context: Context,
    private val graph: AppGraph,
    private val review: ReviewCountSource = ReviewCountSource { graph.review.observeOpenCount() },
) : HomeSources {
    private val appContext = context.applicationContext

    override fun today(): LocalDate = LocalDate.now(ZoneId.systemDefault())
    override suspend fun ensureCurrentPeriod() = graph.budget.currentPeriod()
    override fun observePeriodContaining(date: LocalDate) = graph.budget.observePeriodContaining(date)
    override suspend fun previousOf(p: BudgetPeriod) = graph.budget.previousOf(p)
    override suspend fun nextOf(p: BudgetPeriod) = graph.budget.nextOf(p)
    override fun categories() = graph.categories.observeAll()
    override fun categoryTotals(range: DateRange) = graph.expenses.observeCategoryTotals(range)
    override fun spent(range: DateRange) = graph.expenses.observeSpent(range)
    override fun debtTotals() = graph.debts.observeTotals()
    override fun settings() = graph.settings.settings
    override fun reviewCount() = review.observe()
    override suspend fun earliestExpenseDate(): LocalDate? = graph.expenses.earliestDate()
    override fun excluded(range: DateRange) = graph.expenses.observeExcluded(range)
    override suspend fun setKind(expenseId: Long, kind: String) = graph.expenses.setKind(expenseId, kind)
    override fun listenerEnabled(): Boolean = ListenerStatus.isListenerEnabled(appContext)
    override fun listenerConnected(): Boolean = ListenerStatus.isConnected(appContext)
    override fun healIfNeeded() { ListenerStatus.healIfNeeded(appContext) }
    override fun setupStepGranted(step: Int) = SetupPermissions.isGranted(appContext, step)
    override suspend fun dropSkippedSteps(steps: Set<Int>) {
        graph.settings.update { it.copy(setupStepsSkipped = it.setupStepsSkipped - steps) }
    }
}
