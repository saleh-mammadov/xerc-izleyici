package app.xercizleyici.ui.onboarding

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.repo.BudgetRepository
import app.xercizleyici.settings.AppSettings
import app.xercizleyici.settings.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class OnboardingViewModelTest {
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsStore
    private lateinit var budget: BudgetRepository

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsStore(context)
        settings.update { AppSettings() }
        budget = BudgetRepository(db, settings, today = { LocalDate.of(2026, 1, 15) })
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun start_savesBudgetAndMarksStep() = runTest {
        val vm = OnboardingViewModel(budget)
        assertFalse(vm.state.value.canStart)

        vm.onKey('7'); vm.onKey('5'); vm.onKey('0'); vm.onKey(','); vm.onKey('5')
        assertEquals(75_050L, vm.state.value.amountMinor)
        assertTrue(vm.state.value.canStart)

        vm.start()
        val done = withContext(Dispatchers.Default.limitedParallelism(1)) {
            withTimeout(5_000) { vm.state.filter { it.started }.first() }
        }
        assertTrue(done.started)
        assertEquals(75_050L, budget.currentPeriod()!!.budgetMinor)
        // Onboarding is not finished yet: the setup guide follows.
        assertFalse(settings.current().onboardingDone)
    }

    @Test
    fun preset_replacesInputAndIsSelected() {
        val vm = OnboardingViewModel(budget)
        vm.onKey('9')
        vm.onPreset(120_000L)
        assertEquals("1200", vm.state.value.input)
        assertEquals(120_000L, vm.state.value.selectedPreset)
        vm.onKey('5')
        assertNull(vm.state.value.selectedPreset)
    }

    @Test
    fun invalidOrZeroAmount_cannotStart() {
        val vm = OnboardingViewModel(budget)
        vm.onKey('0')
        assertFalse(vm.state.value.canStart)
        vm.onBackspace()
        vm.onKey('5'); vm.onKey('+')
        assertFalse(vm.state.value.canStart)
        vm.onKey('5')
        assertEquals(1_000L, vm.state.value.amountMinor)
        assertTrue(vm.state.value.canStart)
    }
}
