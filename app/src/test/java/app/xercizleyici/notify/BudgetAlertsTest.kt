package app.xercizleyici.notify

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.repo.BudgetRepository
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.settings.AppSettings
import app.xercizleyici.settings.SettingsStore
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class BudgetAlertsTest {
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsStore
    private lateinit var budget: BudgetRepository
    private lateinit var expenses: ExpenseRepository
    private var today = LocalDate.of(2026, 1, 15)
    private val zone = ZoneId.of("Asia/Baku")
    private val fired = mutableListOf<BudgetAlerts.Level>()

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsStore(context)
        settings.update { AppSettings() }
        budget = BudgetRepository(db, settings, today = { today })
        expenses = ExpenseRepository(db, zone = zone)
        db.categoryDao().insertAllIgnore(app.xercizleyici.data.CategorySeeds)
        budget.setInitialBudget(100_000)
        fired.clear()
    }

    @After
    fun tearDown() = db.close()

    private suspend fun spend(minor: Long) {
        val at = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        expenses.addManual(minor, CategoryIds.ERZAQ, null, at, emptyList())
    }

    private suspend fun check() = BudgetAlerts.evaluate(budget, expenses, settings) { level, _, _ -> fired += level }

    @Test
    fun firesOncePerPeriodAt80And100() = runTest {
        spend(79_000); check()
        assertEquals(emptyList<BudgetAlerts.Level>(), fired)

        spend(1_000); check(); check()
        assertEquals(listOf(BudgetAlerts.Level.P80), fired)

        spend(20_000); check(); check()
        assertEquals(listOf(BudgetAlerts.Level.P80, BudgetAlerts.Level.P100), fired)

        // next period: fires again
        today = LocalDate.of(2026, 2, 3)
        spend(80_000); check(); check()
        assertEquals(listOf(BudgetAlerts.Level.P80, BudgetAlerts.Level.P100, BudgetAlerts.Level.P80), fired)
    }

    @Test
    fun jumpPast100_firesOnly100() = runTest {
        spend(110_000); check()
        assertEquals(listOf(BudgetAlerts.Level.P100), fired)
    }

    @Test
    fun disabled_noAlert() = runTest {
        settings.update { it.copy(budgetAlertsEnabled = false) }
        spend(90_000); check()
        assertEquals(emptyList<BudgetAlerts.Level>(), fired)
    }
}
