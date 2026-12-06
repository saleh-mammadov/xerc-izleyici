package app.xercizleyici.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.DebtDirection
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DebtRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: DebtRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = DebtRepository(db, now = { 9_000L })
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun debtTotals_ignoreSettled() = runTest {
        assertEquals(DebtTotals(0, 0), repo.observeTotals().first())

        repo.add(" Anar ", 2_000, DebtDirection.LENT, 1_000, null)
        repo.add("Leyla", 500, DebtDirection.LENT, 2_000, "nahar")
        repo.add("Kamran", 1_200, DebtDirection.BORROWED, 3_000, null)
        assertEquals(DebtTotals(lentOpen = 2_500, borrowedOpen = 1_200), repo.observeTotals().first())

        val leyla = repo.observe(DebtDirection.LENT).first().first { it.person == "Leyla" }
        repo.settle(leyla.id)
        assertEquals(DebtTotals(lentOpen = 2_000, borrowedOpen = 1_200), repo.observeTotals().first())

        val lent = repo.observe(DebtDirection.LENT).first()
        assertEquals(listOf("Leyla", "Anar"), lent.map { it.person })
        assertEquals(9_000L, lent.first { it.person == "Leyla" }.settledAt)
        assertNotNull(lent)
        assertEquals(listOf("Kamran"), repo.observe(DebtDirection.BORROWED).first().map { it.person })
    }
}
