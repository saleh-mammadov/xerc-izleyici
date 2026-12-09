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
        kind: String = ExpenseKind.EXPENSE,
        myShare: Long? = null,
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
        kind = kind,
        myShareMinor = myShare,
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
    fun total_excludesNonExpenseKinds() = runTest {
        dao.insert(e(1000))
        dao.insert(e(500, kind = ExpenseKind.OWN_TRANSFER))
        dao.insert(e(300, kind = ExpenseKind.CASH_WITHDRAWAL))
        dao.insert(e(200, kind = ExpenseKind.NOT_EXPENSE))
        dao.insert(e(100, kind = ExpenseKind.INCOMING))
        dao.insert(e(700, kind = ExpenseKind.OTHER_TRANSFER))
        assertEquals(1000L, dao.observeTotal(0, 10_000).first())
        assertEquals(
            mapOf(CategoryIds.ERZAQ to 1000L),
            dao.observeCategoryTotals(0, 10_000).first().associate { it.categoryId to it.totalMinor },
        )
    }

    @Test
    fun total_usesMyShare() = runTest {
        dao.insert(e(3600, myShare = 1200))
        assertEquals(1200L, dao.observeTotal(0, 10_000).first())
        assertEquals(
            mapOf(CategoryIds.ERZAQ to 1200L),
            dao.observeCategoryTotals(0, 10_000).first().associate { it.categoryId to it.totalMinor },
        )
    }

    @Test
    fun excluded_listsTransfersCashNotExpenseAndSplit() = runTest {
        dao.insert(e(1000, at = 1_000))
        dao.insert(e(500, at = 1_001, kind = ExpenseKind.OWN_TRANSFER))
        dao.insert(e(300, at = 1_002, kind = ExpenseKind.CASH_WITHDRAWAL))
        dao.insert(e(200, at = 1_003, kind = ExpenseKind.NOT_EXPENSE))
        dao.insert(e(100, at = 1_004, kind = ExpenseKind.INCOMING))
        dao.insert(e(700, at = 1_005, kind = ExpenseKind.OTHER_TRANSFER))
        dao.insert(e(3600, at = 1_006, myShare = 1200))
        val rows = dao.observeExcluded(0, 10_000).first()
        assertEquals(listOf(3600L, 200L, 300L, 500L), rows.map { it.amountMinor })
    }

    @Test
    fun bankKindBetween_joinsPackageName() = runTest {
        val rawId = db.rawNotificationDao().insert(
            RawNotification(
                packageName = "com.ftfarm.leo", notificationKey = "k", postTime = 1, channelId = null,
                category = null, title = null, text = null, bigText = null, subText = null,
                tickerText = null, titleBig = null, summaryText = null, infoText = null,
                textLines = null, capturedAt = 1,
            ),
        )
        dao.insert(e(500, at = 1_000, source = ExpenseSource.BANK, kind = ExpenseKind.OWN_TRANSFER).copy(rawNotificationId = rawId))
        dao.insert(e(600, at = 1_001, source = ExpenseSource.BANK, kind = ExpenseKind.OWN_TRANSFER))
        dao.insert(e(700, at = 1_002, source = ExpenseSource.BANK))
        val rows = dao.bankKindBetween(listOf(ExpenseKind.OWN_TRANSFER), 0, 10_000)
        assertEquals(listOf(600L, 500L), rows.map { it.expense.amountMinor })
        assertEquals(listOf(null, "com.ftfarm.leo"), rows.map { it.packageName })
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
        assertEquals(listOf(100L), dao.autoBetween(0, 5_000).map { it.amountMinor })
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
