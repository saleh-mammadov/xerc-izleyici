package app.xercizleyici.notify

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.CategorySeeds
import app.xercizleyici.data.repo.BudgetRepository
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.settings.AppSettings
import app.xercizleyici.settings.SettingsStore
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class MonthSummaryTest {
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var budget: BudgetRepository
    private lateinit var expenses: ExpenseRepository
    private var today = LocalDate.of(2026, 11, 15)
    private val zone = ZoneId.of("Asia/Baku")

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        val settings = SettingsStore(context)
        settings.update { AppSettings() }
        budget = BudgetRepository(db, settings, today = { today })
        expenses = ExpenseRepository(db, zone = zone)
        db.categoryDao().insertAllIgnore(CategorySeeds)
        budget.setInitialBudget(80_000)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun spend(day: LocalDate, minor: Long, cat: Long) {
        expenses.addManual(minor, cat, null, day.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), emptyList())
    }

    @Test
    fun textForPreviousPeriod() = runTest {
        spend(LocalDate.of(2026, 11, 2), 50_000, CategoryIds.ERZAQ)
        spend(LocalDate.of(2026, 11, 20), 14_200, CategoryIds.ERZAQ)
        spend(LocalDate.of(2026, 11, 21), 10_000, CategoryIds.KAFE)
        today = LocalDate.of(2026, 12, 1)
        val current = budget.currentPeriod()!!
        val data = MonthSummary.forPeriodBefore(current, budget, expenses, db, zone)!!
        assertEquals(
            "Noyabr: 742,00 ₼ xərcləndi, büdcədən 58,00 ₼ qaldı, ən çox Ərzaq",
            MonthSummary.text(context, data),
        )
    }

    @Test
    fun overBudget_andNoSpending() = runTest {
        spend(LocalDate.of(2026, 11, 2), 90_000, CategoryIds.KAFE)
        today = LocalDate.of(2026, 12, 1)
        val d = MonthSummary.forPeriodBefore(budget.currentPeriod()!!, budget, expenses, db, zone)!!
        assertEquals(
            "Noyabr: 900,00 ₼ xərcləndi, büdcəni 100,00 ₼ aşdın, ən çox Kafe və restoran",
            MonthSummary.text(context, d),
        )
        today = LocalDate.of(2027, 1, 1)
        val empty = MonthSummary.forPeriodBefore(budget.currentPeriod()!!, budget, expenses, db, zone)!!
        assertEquals("Dekabr: 0,00 ₼ xərcləndi, büdcədən 800,00 ₼ qaldı", MonthSummary.text(context, empty))
    }

    @Test
    fun firstPeriod_hasNoSummary() = runTest {
        assertNull(MonthSummary.forPeriodBefore(budget.currentPeriod()!!, budget, expenses, db, zone))
    }
}
