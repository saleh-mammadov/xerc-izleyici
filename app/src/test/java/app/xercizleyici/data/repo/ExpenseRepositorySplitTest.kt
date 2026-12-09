package app.xercizleyici.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.DebtDirection
import app.xercizleyici.domain.DateRange
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class ExpenseRepositorySplitTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: ExpenseRepository
    private val zone = ZoneOffset.UTC
    private val jan = DateRange(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 1))
    private val at = LocalDate.of(2026, 1, 10).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback)
            .allowMainThreadQueries()
            .build()
        CategoryRepository(db).ensureSeeded()
        repo = ExpenseRepository(db, now = { at }, zone = zone)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun add(amount: Long) = repo.addManual(amount, CategoryIds.ERZAQ, "Market", at, emptyList())
    private suspend fun get(id: Long) = db.expenseDao().getById(id)!!
    private suspend fun debts() = db.debtDao().observeAll().first()

    @Test
    fun split_twentyEight() = runTest {
        val id = add(2000)
        assertTrue(repo.split(id, 800, null))
        assertEquals(800L, get(id).myShareMinor)
        assertEquals(800L, repo.observeSpent(jan).first())
        val excluded = db.expenseDao().observeExcluded(at - 1000, at + 1000).first().single()
        assertEquals(1200L, excluded.amountMinor - excluded.myShareMinor!!)
    }

    @Test
    fun split_overTotalRejected() = runTest {
        val id = add(2000)
        assertFalse(repo.split(id, 2001, "Əli"))
        assertNull(get(id).myShareMinor)
        assertTrue(debts().isEmpty())
    }

    @Test
    fun split_fullShareClears() = runTest {
        val id = add(3600)
        assertTrue(repo.split(id, 1200, null))
        assertTrue(repo.split(id, 3600, null))
        assertNull(get(id).myShareMinor)
    }

    @Test
    fun split_zeroRejected() = runTest {
        val id = add(2000)
        assertFalse(repo.split(id, 0, null))
        assertNull(get(id).myShareMinor)
    }

    @Test
    fun split_withPerson_createsLentDebt() = runTest {
        val id = add(3600)
        assertTrue(repo.split(id, 1200, "  Əli "))
        val d = debts().single()
        assertEquals("Əli", d.person)
        assertEquals(2400L, d.amountMinor)
        assertEquals(DebtDirection.LENT, d.direction)
        assertEquals(at, d.occurredAt)
        assertEquals("Market", d.note)
    }

    @Test
    fun split_withoutPerson_noDebt() = runTest {
        val id = add(3600)
        assertTrue(repo.split(id, 1200, "   "))
        assertTrue(debts().isEmpty())
    }

    @Test
    fun unsplit_restoresFullAmount() = runTest {
        val id = add(2000)
        repo.split(id, 800, null)
        repo.unsplit(id)
        assertNull(get(id).myShareMinor)
        assertEquals(2000L, repo.observeSpent(jan).first())
    }
}
