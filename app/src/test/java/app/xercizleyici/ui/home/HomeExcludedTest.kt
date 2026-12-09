package app.xercizleyici.ui.home

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseKind
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.repo.CategoryRepository
import app.xercizleyici.data.repo.ExcludedType
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.domain.DateRange
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class HomeExcludedTest {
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

    private suspend fun insert(amount: Long, kind: String, merchant: String? = null, from: String? = null, to: String? = null): Long =
        db.expenseDao().insert(
            Expense(
                amountMinor = amount, categoryId = CategoryIds.KATEQORIYASIZ, merchant = merchant, note = null,
                occurredAt = at, source = ExpenseSource.BANK, createdAt = at, kind = kind, fromAccount = from, toAccount = to,
            ),
        )

    @Test
    fun home_excludedListedAndNotInSpent() = runTest {
        insert(100, ExpenseKind.OWN_TRANSFER, from = "5501", to = "5504")
        insert(500, ExpenseKind.EXPENSE, merchant = "Market")

        assertEquals(500L, repo.observeSpent(jan).first())
        val rows = repo.observeExcluded(jan).first()
        assertEquals(1, rows.size)
        assertEquals(ExcludedType.TRANSFER, rows.single().type)
        assertEquals(100L, rows.single().amountMinor)
        assertEquals("5501 → 5504", rows.single().title)
    }

    @Test
    fun home_splitShowsOthersShare() = runTest {
        val id = repo.addManual(3600, CategoryIds.ERZAQ, "Market", at, emptyList())
        assertTrue(repo.split(id, 1200, null))

        val row = repo.observeExcluded(jan).first().single()
        assertEquals(ExcludedType.SPLIT_OTHERS, row.type)
        assertEquals(2400L, row.amountMinor)
        assertEquals(id, row.expenseId)
        assertEquals(1200L, repo.observeSpent(jan).first())
    }

    @Test
    fun home_cashAndNotExpense_titles() = runTest {
        insert(5000, ExpenseKind.CASH_WITHDRAWAL, merchant = "ATM", from = "5501")
        insert(700, ExpenseKind.NOT_EXPENSE, from = "5502")

        val rows = repo.observeExcluded(jan).first().associateBy { it.type }
        assertEquals("ATM", rows.getValue(ExcludedType.CASH).title)
        assertEquals("5502", rows.getValue(ExcludedType.NOT_EXPENSE).title)
    }

    @Test
    fun excluded_isExpense_movesBack() = runTest {
        val id = insert(100, ExpenseKind.OWN_TRANSFER, from = "5501", to = "5504")
        assertEquals(0L, repo.observeSpent(jan).first())

        repo.setKind(id, ExpenseKind.EXPENSE)

        assertEquals(100L, repo.observeSpent(jan).first())
        assertTrue(repo.observeExcluded(jan).first().isEmpty())
    }


    @Test
    fun ownTransfer_missingSide_hasNoDanglingArrow() = runTest {
        insert(1000, ExpenseKind.OWN_TRANSFER, from = "Leobank", to = null)
        assertEquals("Leobank", repo.observeExcluded(jan).first().single().title)
    }
}
