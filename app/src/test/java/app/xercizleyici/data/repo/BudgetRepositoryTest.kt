package app.xercizleyici.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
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

@RunWith(RobolectricTestRunner::class)
class BudgetRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsStore
    private lateinit var repo: BudgetRepository
    private var today: LocalDate = LocalDate.of(2026, 1, 15)

    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day).toEpochDay()

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settings = SettingsStore(context)
        settings.update { AppSettings() }
        repo = BudgetRepository(db, settings, today = { today })
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun noBudget_noPeriod() = runTest {
        assertNull(repo.currentPeriod())
    }

    @Test
    fun currentPeriod_createsNextPeriodWithSameBudget() = runTest {
        repo.setInitialBudget(50_000)
        val jan = repo.currentPeriod()!!
        assertEquals(d(2026, 1, 1), jan.startEpochDay)
        assertEquals(d(2026, 2, 1), jan.endEpochDayExclusive)
        assertEquals(50_000L, jan.budgetMinor)

        today = LocalDate.of(2026, 3, 4) // skipped all of February
        val mar = repo.currentPeriod()!!
        assertEquals(d(2026, 3, 1), mar.startEpochDay)
        assertEquals(d(2026, 4, 1), mar.endEpochDayExclusive)
        assertEquals(50_000L, mar.budgetMinor)

        val feb = repo.previousOf(mar)!!
        assertEquals(d(2026, 2, 1), feb.startEpochDay)
        assertEquals(50_000L, feb.budgetMinor)
        assertEquals(jan, repo.previousOf(feb))
        assertEquals(feb, repo.nextOf(jan))
        assertNull(repo.nextOf(mar))
        assertEquals(feb, repo.periodContaining(LocalDate.of(2026, 2, 28)))
        assertNull(repo.periodContaining(LocalDate.of(2025, 12, 31)))
    }

    @Test
    fun setStartDay_appliesFromNextPeriod() = runTest {
        repo.setInitialBudget(50_000)
        repo.setStartDay(10)

        val jan = repo.currentPeriod()!!
        assertEquals(d(2026, 1, 1), jan.startEpochDay)
        assertEquals(d(2026, 2, 1), jan.endEpochDayExclusive)
        assertEquals(1, settings.current().periodStartDay)
        assertEquals(10, settings.current().pendingPeriodStartDay)

        today = LocalDate.of(2026, 2, 5)
        val transitional = repo.currentPeriod()!!
        assertEquals(d(2026, 2, 1), transitional.startEpochDay)
        assertEquals(d(2026, 2, 10), transitional.endEpochDayExclusive)
        assertEquals(50_000L, transitional.budgetMinor)
        assertEquals(10, settings.current().periodStartDay)
        assertNull(settings.current().pendingPeriodStartDay)

        today = LocalDate.of(2026, 2, 12)
        val regular = repo.currentPeriod()!!
        assertEquals(d(2026, 2, 10), regular.startEpochDay)
        assertEquals(d(2026, 3, 10), regular.endEpochDayExclusive)
    }

    @Test
    fun setStartDay_beforeAnyPeriod_appliesImmediately() = runTest {
        repo.setStartDay(10)
        assertEquals(10, settings.current().periodStartDay)
        assertNull(settings.current().pendingPeriodStartDay)
        repo.setInitialBudget(30_000)
        val p = repo.currentPeriod()!!
        assertEquals(d(2026, 1, 10), p.startEpochDay)
        assertEquals(d(2026, 2, 10), p.endEpochDayExclusive)
    }

    @Test
    fun setCurrentBudget_doesNotChangePastPeriods() = runTest {
        repo.setInitialBudget(50_000)
        today = LocalDate.of(2026, 2, 3)
        repo.setCurrentBudget(70_000)

        val feb = repo.currentPeriod()!!
        assertEquals(70_000L, feb.budgetMinor)
        assertEquals(50_000L, repo.previousOf(feb)!!.budgetMinor)

        today = LocalDate.of(2026, 3, 2)
        assertEquals(70_000L, repo.currentPeriod()!!.budgetMinor)
    }
}
