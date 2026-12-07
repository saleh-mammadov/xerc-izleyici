package app.xercizleyici.work

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.CategorySeeds
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.settings.AppSettings
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
class EveningWorkerTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private val zone = ZoneId.of("Asia/Baku")
    private val today = LocalDate.of(2026, 3, 10)

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        expenses = ExpenseRepository(db, zone = zone)
        db.categoryDao().insertAllIgnore(CategorySeeds)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun add(day: LocalDate, source: String) {
        expenses.addManual(
            100, CategoryIds.ERZAQ, null, day.atTime(10, 0).atZone(zone).toInstant().toEpochMilli(), emptyList(), source,
        )
    }

    private suspend fun should(s: AppSettings = AppSettings()) = EveningWorker.shouldRemind(s, db, today, zone)

    @Test
    fun noReminderWhenCashExists() = runTest {
        add(today, ExpenseSource.CASH)
        assertFalse(should())
    }

    @Test
    fun reminderWhenNoCashToday() = runTest {
        assertTrue(should())
        add(today.minusDays(1), ExpenseSource.CASH) // yesterday does not count
        add(today, ExpenseSource.WALLET) // wallet does not count
        assertTrue(should())
    }

    @Test
    fun noReminderWhenDisabled() = runTest {
        assertFalse(should(AppSettings(eveningReminderEnabled = false)))
    }

    @Test
    fun initialDelay_untilNextOccurrence() {
        val now = ZonedDateTime.of(LocalDateTime.of(2026, 3, 10, 20, 0), ZoneId.of("Asia/Baku"))
        assertEquals(60L, Scheduler.delayMinutes(now, 21 * 60))
        assertEquals(23L * 60, Scheduler.delayMinutes(now, 19 * 60))
        assertEquals(24L * 60, Scheduler.delayMinutes(now, 20 * 60))
    }

    @Test
    fun delay_laterToday_andEarlierMeansTomorrow() {
        val now = ZonedDateTime.of(LocalDateTime.of(2026, 3, 10, 10, 30), ZoneId.of("Asia/Baku"))
        assertEquals(90L, Scheduler.delayMinutes(now, 12 * 60))
        assertEquals(22L * 60 + 30, Scheduler.delayMinutes(now, 9 * 60))
    }

    @Test
    fun delay_isDstAware() {
        // Europe/Berlin springs forward on 2026-03-29 at 02:00: from 01:00 to 09:00 is 7 real hours.
        val now = ZonedDateTime.of(LocalDateTime.of(2026, 3, 29, 1, 0), ZoneId.of("Europe/Berlin"))
        assertEquals(7L * 60, Scheduler.delayMinutes(now, 9 * 60))
    }
}
