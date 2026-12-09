package app.xercizleyici.ui.home

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.xercizleyici.data.BudgetPeriod
import app.xercizleyici.data.Category
import app.xercizleyici.data.ExpenseKind
import app.xercizleyici.data.repo.DebtTotals
import app.xercizleyici.data.repo.ExcludedRow
import app.xercizleyici.domain.BudgetMath
import app.xercizleyici.domain.DateRange
import app.xercizleyici.domain.PeriodMath
import app.xercizleyici.graph
import app.xercizleyici.settings.AppSettings
import app.xercizleyici.ui.kit.DonutSlice
import app.xercizleyici.ui.kit.Period
import app.xercizleyici.ui.theme.XercColors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

sealed interface DonutCenter {
    /** "Qalan / X / büdcənin N%-i" (MONTH, nothing selected). */
    data class Remaining(val amountMinor: Long, val percentOfBudget: Int, val negative: Boolean) : DonutCenter

    /** "Cəmi / X" (WEEK and ALL). */
    data class Total(val amountMinor: Long) : DonutCenter

    /** Selected slice: category name, amount, percent of the spent total. */
    data class Selected(val name: String, val amountMinor: Long, val percentOfSpent: Int) : DonutCenter
}

/** [changePercent] is null when hidden (previous period 0, or not MONTH). */
data class CategoryRow(val id: Long, val name: String, val color: Color, val amountMinor: Long, val changePercent: Int?)

data class HomeUiState(
    val loading: Boolean = true,
    /** Header: always the viewed monthly period, whatever chip is selected. */
    val budgetMinor: Long = 0,
    val spentMinor: Long = 0,
    val remainingMinor: Long = 0,
    val remainingNegative: Boolean = false,
    /** Start of the viewed monthly period (switcher label is its month and year). */
    val monthStart: LocalDate? = null,
    val canGoNext: Boolean = false,
    val period: Period = Period.MONTH,
    /** Range behind the selected chip (MONTH = viewed period, WEEK = that week, ALL = first expense to tomorrow). */
    val categoryRange: DateRange? = null,
    val slices: List<DonutSlice> = emptyList(),
    val center: DonutCenter = DonutCenter.Total(0),
    val selectedKey: Long? = null,
    val categories: List<CategoryRow> = emptyList(),
    /** Null when no debt is open (the debts line is hidden). */
    val debts: DebtTotals? = null,
    val listenerOff: Boolean = false,
    /** Notification access is granted but the listener is not connected ("Avtomatik qeyd dayanıb"). */
    val listenerDisconnected: Boolean = false,
    /** "Xərcə daxil deyil" rows of the selected chip range. */
    val excluded: List<ExcludedRow> = emptyList(),
    val reviewCount: Int = 0,
    /** Smallest skipped setup step, or null when none is skipped (banner hidden). */
    val setupSkippedStep: Int? = null,
    val backupFailed: Boolean = false,
)

/** The viewed monthly period and its neighbours. */
private data class MonthContext(
    val period: BudgetPeriod?,
    val range: DateRange,
    val previousRange: DateRange,
    val isCurrent: Boolean,
)

private data class ChipData(
    val period: Period,
    val totals: Map<Long, Long>,
    val previousTotals: Map<Long, Long>,
    val range: DateRange,
    val excluded: List<ExcludedRow>,
)

private data class Extras(
    val categories: List<Category>,
    val debts: DebtTotals,
    val settings: AppSettings,
    val reviewCount: Int,
    val listenerEnabled: Boolean,
    val listenerConnected: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(private val sources: HomeSources) : ViewModel() {
    private val ready = MutableStateFlow(false)

    /** Any date inside the viewed period; null = the period containing today. */
    private val viewedDate = MutableStateFlow<LocalDate?>(null)
    private val chip = MutableStateFlow(Period.MONTH)
    private val selected = MutableStateFlow<Long?>(null)
    private val listenerEnabled = MutableStateFlow(sources.listenerEnabled())
    /** Assumed true until [verifyListener] has seen the service unbound after a rebind attempt. */
    private val listenerConnected = MutableStateFlow(true)
    private var verifyJob: Job? = null

    /** Bumped on every resume so "today" and the current period are re-evaluated (month rollover). */
    private val resumeTick = MutableStateFlow(0)

    /** Forgets skipped setup steps 1-3 whose permission was granted later (step 4 is only cleared by its own step). */
    private fun pruneGrantedSteps() {
        viewModelScope.launch {
            runCatching {
                val granted = sources.settings().first().setupStepsSkipped
                    .filter { it != SETUP_BACKGROUND_STEP && sources.setupStepGranted(it) }.toSet()
                if (granted.isNotEmpty()) sources.dropSkippedSteps(granted)
            }
        }
    }

    init {
        verifyListener()
        pruneGrantedSteps()
        viewModelScope.launch {
            // observePeriodContaining never creates periods: create up to today first.
            runCatching { sources.ensureCurrentPeriod() }
            ready.value = true
        }
    }

    private val month: Flow<MonthContext> = combine(
        ready.filter { it },
        viewedDate,
        sources.settings().map { it.periodStartDay }.distinctUntilChanged(),
        resumeTick,
    ) { _, date, startDay, _ -> (date ?: sources.today()) to startDay }
        .flatMapLatest { (date, startDay) ->
            sources.observePeriodContaining(date).mapLatest { p -> monthContext(p, date, startDay) }
        }
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private val chipData: Flow<ChipData> = combine(month, chip) { m, c -> m to c }
        .flatMapLatest { (m, c) ->
            val range = chipRange(m, c)
            val previous = if (c == Period.MONTH) sources.categoryTotals(m.previousRange) else flowOf(emptyMap())
            val shown = if (c == Period.ALL) {
                val first = runCatching { sources.earliestExpenseDate() }.getOrNull()
                DateRange(first?.takeIf { it < range.endExclusive } ?: m.range.start, range.endExclusive)
            } else {
                range
            }
            combine(sources.categoryTotals(range), previous, sources.excluded(shown)) { now, prev, excluded ->
                ChipData(c, now, prev, shown, excluded)
            }
        }

    private val monthSpent: Flow<Long> = month.flatMapLatest { sources.spent(it.range) }

    private val extras: Flow<Extras> = combine(
        sources.categories(),
        sources.debtTotals(),
        sources.settings(),
        sources.reviewCount(),
        combine(listenerEnabled, listenerConnected) { enabled, connected -> enabled to connected },
    ) { cats, debts, settings, review, listener -> Extras(cats, debts, settings, review, listener.first, listener.second) }

    val state: StateFlow<HomeUiState> = combine(month, monthSpent, chipData, extras, selected) { m, spent, data, x, sel ->
        build(m, spent, data, x, sel)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun selectPeriod(p: Period) {
        chip.value = p
        selected.value = null
    }

    /** Same slice again, the white remaining slice, or empty space → back to the default centre. */
    fun onSliceTap(key: Long?) {
        selected.value = if (key == null || key == REMAINING_KEY || key == selected.value) null else key
    }

    /** Called on every resume: re-reads notification access and creates a new period after a month change. */
    fun refreshListener() {
        listenerEnabled.value = sources.listenerEnabled()
        verifyListener()
        pruneGrantedSteps()
        if (ready.value) {
            viewModelScope.launch {
                runCatching { sources.ensureCurrentPeriod() }
                resumeTick.value++
            }
        }
    }

    /**
     * The in-process "bound" flag is false on a cold start until the system binds the service, so a
     * disconnected reading first triggers a rebind and is re-read after [REBIND_WAIT_MS] before the banner shows.
     */
    private fun verifyListener() {
        verifyJob?.cancel()
        if (!sources.listenerEnabled() || sources.listenerConnected()) {
            listenerConnected.value = true
            return
        }
        verifyJob = viewModelScope.launch {
            runCatching { sources.healIfNeeded() }
            delay(REBIND_WAIT_MS)
            listenerConnected.value = sources.listenerConnected()
        }
    }

    /** "Bu xərcdir": the excluded row counts as spending again. */
    fun markAsExpense(expenseId: Long) {
        viewModelScope.launch { runCatching { sources.setKind(expenseId, ExpenseKind.EXPENSE) } }
    }

    /** Shows the period containing [date] (e.g. from the month summary notification). */
    fun showPeriodContaining(date: LocalDate) {
        viewedDate.value = if (date >= sources.today()) null else date
        selected.value = null
    }

    fun previousMonth() = viewModelScope.launch {
        val p = currentViewedPeriod() ?: return@launch
        val prev = sources.previousOf(p) ?: return@launch
        viewedDate.value = LocalDate.ofEpochDay(prev.startEpochDay)
        selected.value = null
    }

    fun nextMonth() = viewModelScope.launch {
        val p = currentViewedPeriod() ?: return@launch
        val next = sources.nextOf(p) ?: return@launch
        val start = LocalDate.ofEpochDay(next.startEpochDay)
        if (start.isAfter(sources.today())) return@launch
        viewedDate.value = if (sources.today().toEpochDay() < next.endEpochDayExclusive) null else start
        selected.value = null
    }

    private suspend fun currentViewedPeriod(): BudgetPeriod? {
        val date = viewedDate.value ?: sources.today()
        return runCatching { sources.observePeriodContaining(date).first() }.getOrNull()
    }

    private suspend fun monthContext(p: BudgetPeriod?, date: LocalDate, startDay: Int): MonthContext {
        val today = sources.today()
        val range = p?.toRange() ?: PeriodMath.periodContaining(date, startDay)
        val previousRange = p?.let { runCatching { sources.previousOf(it) }.getOrNull() }?.toRange()
            ?: PeriodMath.previous(range, startDay)
        return MonthContext(p, range, previousRange, isCurrent = today in range)
    }

    private fun chipRange(m: MonthContext, c: Period): DateRange {
        val today = sources.today()
        return when (c) {
            Period.MONTH -> m.range
            Period.WEEK -> {
                val ref = if (m.isCurrent) today else m.range.endExclusive.minusDays(1)
                val monday = ref.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                DateRange(monday, monday.plusDays(7))
            }
            Period.ALL -> DateRange(ALL_START, today.plusDays(1))
        }
    }

    private fun build(m: MonthContext, spent: Long, data: ChipData, x: Extras, sel: Long?): HomeUiState {
        val budget = m.period?.budgetMinor ?: 0L
        val remaining = BudgetMath.remaining(budget, spent)
        val byId = x.categories.associateBy { it.id }
        val spentCategories = data.totals.filterValues { it > 0 }.entries
            .sortedWith(compareByDescending<Map.Entry<Long, Long>> { it.value }.thenBy { byId[it.key]?.sortOrder ?: Int.MAX_VALUE })
        val chipTotal = spentCategories.sumOf { it.value }

        val rows = spentCategories.map { (id, amount) ->
            val cat = byId[id]
            CategoryRow(
                id = id,
                name = cat?.name.orEmpty(),
                color = XercColors.categoryColor(id),
                amountMinor = amount,
                changePercent = if (data.period == Period.MONTH) {
                    BudgetMath.changePercent(amount, data.previousTotals[id] ?: 0L)
                } else {
                    null
                },
            )
        }
        val categorySlices = rows.map { DonutSlice(it.id, it.color, it.amountMinor) }
        val slices = if (data.period == Period.MONTH) {
            listOf(DonutSlice(REMAINING_KEY, XercColors.DonutRemaining, remaining.coerceAtLeast(0))) + categorySlices
        } else {
            categorySlices
        }

        val selectedRow = rows.firstOrNull { it.id == sel }
        val center = when {
            selectedRow != null -> DonutCenter.Selected(
                selectedRow.name,
                selectedRow.amountMinor,
                BudgetMath.percentUsed(chipTotal, selectedRow.amountMinor),
            )
            data.period == Period.MONTH -> DonutCenter.Remaining(
                remaining,
                BudgetMath.percentUsed(budget, remaining.coerceAtLeast(0)),
                negative = remaining < 0,
            )
            else -> DonutCenter.Total(chipTotal)
        }

        return HomeUiState(
            loading = false,
            budgetMinor = budget,
            spentMinor = spent,
            remainingMinor = remaining,
            remainingNegative = remaining < 0,
            monthStart = m.range.start,
            canGoNext = !m.isCurrent && m.range.endExclusive <= sources.today(),
            period = data.period,
            categoryRange = data.range,
            slices = slices,
            center = center,
            selectedKey = selectedRow?.id,
            categories = rows,
            debts = x.debts.takeIf { it.lentOpen > 0 || it.borrowedOpen > 0 },
            listenerOff = !x.listenerEnabled,
            listenerDisconnected = x.listenerEnabled && !x.listenerConnected,
            excluded = data.excluded,
            reviewCount = x.reviewCount,
            // Steps 1-3 granted later in system settings no longer count; no setup banner next to a listener banner.
            setupSkippedStep = if (!x.listenerEnabled || !x.listenerConnected) {
                null
            } else {
                x.settings.setupStepsSkipped.filter { it == SETUP_BACKGROUND_STEP || !sources.setupStepGranted(it) }.minOrNull()
            },
            backupFailed = x.settings.lastBackupFailed,
        )
    }

    private fun BudgetPeriod.toRange() =
        DateRange(LocalDate.ofEpochDay(startEpochDay), LocalDate.ofEpochDay(endEpochDayExclusive))

    companion object {
        /** How long a rebind gets before "Avtomatik qeyd dayanıb" is shown. */
        const val REBIND_WAIT_MS = 3_000L
        private const val SETUP_BACKGROUND_STEP = 4
        /** Donut key of the white "remaining" slice (category ids are positive). */
        const val REMAINING_KEY = -1L
        private val ALL_START: LocalDate = LocalDate.of(1970, 1, 1)

        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return viewModelFactory {
                initializer { HomeViewModel(GraphHomeSources(appContext, appContext.graph)) }
            }
        }
    }
}
