package app.xercizleyici.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExpenseDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: ExpenseDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.expenseDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun e(
        amount: Long,
        category: Long = CategoryIds.ERZAQ,
        at: Long = 1_000,
        currency: String = "AZN",
        status: String = ExpenseStatus.OK,
        source: String = ExpenseSource.CASH,
    ) = Expense(
        amountMinor = amount,
        currency = currency,
        categoryId = category,
        merchant = null,
        note = null,
        occurredAt = at,
        source = source,
        status = status,
        createdAt = at,
    )

    @Test
    fun categoryTotals_excludeNeedsAzn() = runTest {
        dao.insert(e(1000, CategoryIds.ERZAQ))
        dao.insert(e(250, CategoryIds.ERZAQ))
        dao.insert(e(700, CategoryIds.KAFE))
        dao.insert(e(9999, CategoryIds.KAFE, currency = "USD", status = ExpenseStatus.NEEDS_AZN))
        dao.insert(e(5000, CategoryIds.GEYIM, currency = "EUR"))
        dao.insert(e(300, CategoryIds.KAFE, status = ExpenseStatus.POSSIBLE_DUPLICATE))

        val totals = dao.observeCategoryTotals(0, 10_000).first()
            .associate { it.categoryId to it.totalMinor }
        assertEquals(mapOf(CategoryIds.ERZAQ to 1250L, CategoryIds.KAFE to 1000L), totals)
        assertEquals(2250L, dao.observeTotal(0, 10_000).first())
    }

    @Test
    fun observeTotal_onlyRange() = runTest {
        assertEquals(0L, dao.observeTotal(1_000, 2_000).first())
        dao.insert(e(100, at = 999))
        dao.insert(e(200, at = 1_000))
        dao.insert(e(300, at = 1_999))
        dao.insert(e(400, at = 2_000))
        assertEquals(500L, dao.observeTotal(1_000, 2_000).first())
        assertEquals(
            listOf(1_999L, 1_000L),
            dao.observeBetween(1_000, 2_000).first().map { it.occurredAt },
        )
    }

    @Test
    fun walletAndCashQueries_filterBySource() = runTest {
        dao.insert(e(100, at = 1_000, source = ExpenseSource.WALLET))
        dao.insert(e(200, at = 1_100, source = ExpenseSource.CASH))
        dao.insert(e(300, at = 1_200, source = ExpenseSource.CASH))
        assertEquals(listOf(100L), dao.walletBetween(0, 5_000).map { it.amountMinor })
        assertEquals(2, dao.countCashBetween(0, 5_000))
        assertEquals(1, dao.countCashBetween(1_150, 5_000))
    }

    @Test
    fun expenseTag_cascadeOnDelete() = runTest {
        val tagDao = db.tagDao()
        val expenseId = dao.insert(e(100))
        val otherId = dao.insert(e(200))
        val tagId = tagDao.insertIgnore(Tag(name = "sefer"))
        assertTrue(tagId > 0)
        tagDao.link(ExpenseTag(expenseId, tagId))
        tagDao.link(ExpenseTag(otherId, tagId))
        assertEquals(listOf("sefer"), tagDao.tagsForExpense(expenseId).map { it.name })
        assertEquals(2, tagDao.observeExpensesForTag("sefer").first().size)

        dao.delete(dao.getById(expenseId)!!)

        assertEquals(emptyList<Tag>(), tagDao.tagsForExpense(expenseId))
        assertEquals(
            listOf(otherId),
            tagDao.observeExpensesForTag("sefer").first().map { it.id },
        )
    }
}
