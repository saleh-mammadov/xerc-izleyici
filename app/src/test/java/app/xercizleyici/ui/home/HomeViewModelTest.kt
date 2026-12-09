package app.xercizleyici.ui.home

import app.xercizleyici.data.BudgetPeriod
import app.xercizleyici.data.Category
import app.xercizleyici.data.CategorySeeds
import app.xercizleyici.data.repo.DebtTotals
import app.xercizleyici.data.repo.ExcludedRow
import app.xercizleyici.data.repo.ExcludedType
import app.xercizleyici.domain.DateRange
import app.xercizleyici.settings.AppSettings
import app.xercizleyici.ui.kit.Period
import app.xercizleyici.ui.theme.XercColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private val today = LocalDate.of(2026, 12, 6)
    private val dec = period(1, LocalDate.of(2026, 12, 1), 80_000)
    private val nov = period(2, LocalDate.of(2026, 11, 1), 80_000)

    @Test
    fun monthState_hasRemainingSlice() = runTest(dispatcher) {
        val fake = FakeSources(listOf(nov, dec))
        fake.totals[dec.range()] = mapOf(1L to 10_000L, 2L to 5_000L)
        val s = state(fake)

        assertEquals(Period.MONTH, s.period)
        val remaining = s.slices.single { it.key == HomeViewModel.REMAINING_KEY }
        assertEquals(65_000L, remaining.value)
        assertEquals(XercColors.DonutRemaining, remaining.color)
        assertEquals(listOf(1L, 2L), s.slices.filter { it.key != HomeViewModel.REMAINING_KEY }.map { it.key })
        assertEquals(DonutCenter.Remaining(65_000, 81, negative = false), s.center)
        assertEquals(80_000L, s.budgetMinor)
        assertEquals(15_000L, s.spentMinor)
        assertEquals(LocalDate.of(2026, 12, 1), s.monthStart)
        assertFalse(s.canGoNext)
        assertEquals(dec.range(), s.categoryRange)
    }

    @Test
    fun weekState_noRemainingSlice() = runTest(dispatcher) {
        val fake = FakeSources(listOf(nov, dec))
        fake.totals[dec.range()] = mapOf(1L to 10_000L)
        // ISO week of Sun 6 Dec 2026: Mon 30 Nov .. Mon 7 Dec.
        fake.totals[DateRange(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 7))] = mapOf(1L to 3_000L, 3L to 1_000L)
        val vm = HomeViewModel(fake)
        collect(vm)
        vm.selectPeriod(Period.WEEK)
        advanceUntilIdle()
        val s = vm.state.value

        assertTrue(s.slices.none { it.key == HomeViewModel.REMAINING_KEY })
        assertEquals(listOf(1L, 3L), s.slices.map { it.key })
        assertEquals(DonutCenter.Total(4_000), s.center)
        // Header still shows the monthly numbers; change % is MONTH only.
        assertEquals(10_000L, s.spentMinor)
        assertTrue(s.categories.all { it.changePercent == null })
        assertEquals(DateRange(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 7)), s.categoryRange)
    }

    @Test
    fun negativeRemaining_isRed() = runTest(dispatcher) {
        val fake = FakeSources(listOf(nov, dec))
        fake.totals[dec.range()] = mapOf(1L to 90_000L)
        val s = state(fake)

        assertEquals(-10_000L, s.remainingMinor)
        assertTrue(s.remainingNegative)
        assertEquals(0L, s.slices.single { it.key == HomeViewModel.REMAINING_KEY }.value)
        assertEquals(DonutCenter.Remaining(-10_000, 0, negative = true), s.center)
    }

    @Test
    fun changePercent_hiddenWhenNoPrevious() = runTest(dispatcher) {
        val fake = FakeSources(listOf(nov, dec))
        fake.totals[nov.range()] = mapOf(1L to 10_000L)
        fake.totals[dec.range()] = mapOf(1L to 11_500L, 2L to 4_000L)
        val s = state(fake)

        assertEquals(15, s.categories.single { it.id == 1L }.changePercent)
        assertNull(s.categories.single { it.id == 2L }.changePercent)
    }

    @Test
    fun selectingSlice_showsCategoryInCenter_andTappingAgainClears() = runTest(dispatcher) {
        val fake = FakeSources(listOf(nov, dec))
        fake.totals[dec.range()] = mapOf(1L to 6_000L, 2L to 2_000L)
        val vm = HomeViewModel(fake)
        collect(vm)
        vm.onSliceTap(1L)
        assertEquals(DonutCenter.Selected("Ərzaq", 6_000, 75), vm.state.value.center)
        assertEquals(1L, vm.state.value.selectedKey)
        vm.onSliceTap(1L)
        assertTrue(vm.state.value.center is DonutCenter.Remaining)
        vm.onSliceTap(HomeViewModel.REMAINING_KEY)
        assertNull(vm.state.value.selectedKey)
    }

    @Test
    fun banners_andDebts() = runTest(dispatcher) {
        val fake = FakeSources(listOf(nov, dec))
        fake.listener = false
        fake.review.value = 2
        fake.settings.value = AppSettings(lastBackupFailed = true)
        fake.debts.value = DebtTotals(lentOpen = 2_000, borrowedOpen = 0)
        val vm = HomeViewModel(fake)
        collect(vm)
        val s = vm.state.value
        assertTrue(s.listenerOff)
        assertEquals(2, s.reviewCount)
        assertTrue(s.backupFailed)
        assertEquals(DebtTotals(2_000, 0), s.debts)

        fake.listener = true
        vm.refreshListener()
        assertFalse(vm.state.value.listenerOff)
        fake.debts.value = DebtTotals(0, 0)
        assertNull(vm.state.value.debts)
    }

    @Test
    fun home_setupBanner_showsSmallestSkippedStep() = runTest(dispatcher) {
        val fake = FakeSources(listOf(nov, dec))
        fake.settings.value = AppSettings(onboardingDone = true, setupStepsSkipped = setOf(4, 2))
        assertEquals(2, state(fake).setupSkippedStep)
        fake.settings.value = AppSettings(onboardingDone = true, setupStepsSkipped = setOf(4))
        assertEquals(4, state(fake).setupSkippedStep)
    }

    @Test
    fun setupBanner_dropsStepsGrantedLater() = runTest(dispatcher) {
        val fake = FakeSources(listOf(nov, dec))
        fake.grantedSteps = setOf(1, 2)
        fake.settings.value = AppSettings(onboardingDone = true, setupStepsSkipped = setOf(1, 2, 3, 4))
        val s = state(fake)
        assertEquals(3, s.setupSkippedStep)
        assertEquals(setOf(3, 4), fake.settings.value.setupStepsSkipped)
        fake.grantedSteps = setOf(1, 2, 3)
        fake.settings.value = fake.settings.value.copy(setupStepsSkipped = setOf(1, 4))
        assertEquals(4, state(fake).setupSkippedStep) // step 4 stays until its own step completes it
    }

    @Test
    fun setupBanner_hiddenWhenListenerOff() = runTest(dispatcher) {
        val fake = FakeSources(listOf(nov, dec))
        fake.listener = false
        fake.settings.value = AppSettings(onboardingDone = true, setupStepsSkipped = setOf(2))
        val s = state(fake)
        assertTrue(s.listenerOff)
        assertNull(s.setupSkippedStep)
    }

    @Test
    fun home_setupBanner_hiddenWhenNoneSkipped() = runTest(dispatcher) {
        val fake = FakeSources(listOf(nov, dec))
        assertNull(state(fake).setupSkippedStep)
    }

    @Test
    fun listenerDisconnected_notShown_whenServiceBindsDuringWait() = runTest(dispatcher) {
        val fake = FakeSources(listOf(nov, dec))
        fake.connected = false
        val vm = HomeViewModel(fake)
        backgroundScope.launch(dispatcher) { vm.state.collect {} }
        fake.connected = true // the system bound the service after the rebind request
        advanceTimeBy(HomeViewModel.REBIND_WAIT_MS + 100)
        assertFalse(vm.state.value.listenerDisconnected)
    }

    @Test
    fun listenerDisconnected_onlyWhenEnabledButNotBound() = runTest(dispatcher) {
        val fake = FakeSources(listOf(nov, dec))
        fake.connected = false
        val vm = HomeViewModel(fake)
        backgroundScope.launch(dispatcher) { vm.state.collect {} } // no advanceUntilIdle: the wait must elapse by itself
        // Cold start: not shown at once; a rebind is requested first.
        assertFalse(vm.state.value.listenerDisconnected)
        assertEquals(1, fake.healCalls)
        advanceTimeBy(HomeViewModel.REBIND_WAIT_MS + 100)
        assertTrue(vm.state.value.listenerDisconnected)
        assertFalse(vm.state.value.listenerOff)

        fake.listener = false
        vm.refreshListener()
        assertFalse(vm.state.value.listenerDisconnected)
        assertTrue(vm.state.value.listenerOff)
    }

    @Test
    fun excludedRows_reachState() = runTest(dispatcher) {
        val fake = FakeSources(listOf(nov, dec))
        val row = ExcludedRow(7, ExcludedType.TRANSFER, 100, "5501 → 5504", 1L)
        fake.excluded.value = listOf(row)
        assertEquals(listOf(row), state(fake).excluded)
    }

    @Test
    fun monthSwitcher_movesBetweenStoredPeriods() = runTest(dispatcher) {
        val fake = FakeSources(listOf(nov, dec))
        fake.totals[nov.range()] = mapOf(1L to 1_000L)
        val vm = HomeViewModel(fake)
        collect(vm)
        vm.previousMonth()
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 11, 1), vm.state.value.monthStart)
        assertTrue(vm.state.value.canGoNext)
        assertEquals(1_000L, vm.state.value.spentMinor)
        vm.previousMonth() // no earlier period: stays
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 11, 1), vm.state.value.monthStart)
        vm.nextMonth()
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 12, 1), vm.state.value.monthStart)
        assertFalse(vm.state.value.canGoNext)
    }

    private fun TestScope.collect(vm: HomeViewModel) {
        backgroundScope.launch(dispatcher) { vm.state.collect {} }
        advanceUntilIdle()
    }

    private fun TestScope.state(fake: FakeSources): HomeUiState {
        val vm = HomeViewModel(fake)
        collect(vm)
        return vm.state.value
    }

    private fun period(id: Long, start: LocalDate, budget: Long) =
        BudgetPeriod(id, start.toEpochDay(), start.plusMonths(1).toEpochDay(), budget)

    private fun BudgetPeriod.range() =
        DateRange(LocalDate.ofEpochDay(startEpochDay), LocalDate.ofEpochDay(endEpochDayExclusive))

    private inner class FakeSources(periods: List<BudgetPeriod>) : HomeSources {
        val periods = MutableStateFlow(periods.sortedBy { it.startEpochDay })
        val totals = mutableMapOf<DateRange, Map<Long, Long>>()
        val debts = MutableStateFlow(DebtTotals(0, 0))
        val settings = MutableStateFlow(AppSettings(onboardingDone = true))
        val review = MutableStateFlow(0)
        var listener = true
        var connected = true
        var healCalls = 0
        var grantedSteps = setOf<Int>()
        val excluded = MutableStateFlow<List<ExcludedRow>>(emptyList())

        override fun today() = this@HomeViewModelTest.today
        override suspend fun ensureCurrentPeriod() = periods.value.lastOrNull()
        override fun observePeriodContaining(date: LocalDate): Flow<BudgetPeriod?> = periods.map { list ->
            list.firstOrNull { date.toEpochDay() in it.startEpochDay until it.endEpochDayExclusive }
        }
        override suspend fun previousOf(p: BudgetPeriod) = periods.value.lastOrNull { it.startEpochDay < p.startEpochDay }
        override suspend fun nextOf(p: BudgetPeriod) = periods.value.firstOrNull { it.startEpochDay > p.startEpochDay }
        override fun categories(): Flow<List<Category>> = MutableStateFlow(CategorySeeds)
        override fun categoryTotals(range: DateRange): Flow<Map<Long, Long>> = MutableStateFlow(totals[range].orEmpty())
        override fun spent(range: DateRange): Flow<Long> = MutableStateFlow(totals[range].orEmpty().values.sum())
        override fun debtTotals() = debts
        override fun settings() = settings
        override fun reviewCount() = review
        override fun listenerEnabled() = listener
        override fun listenerConnected() = connected
        override fun healIfNeeded() { healCalls++ }
        override fun setupStepGranted(step: Int) = step in grantedSteps
        override suspend fun dropSkippedSteps(steps: Set<Int>) {
            settings.value = settings.value.copy(setupStepsSkipped = settings.value.setupStepsSkipped - steps)
        }
        override fun excluded(range: DateRange): Flow<List<ExcludedRow>> = excluded
    }
}
