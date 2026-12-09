package app.xercizleyici.ui.review

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.DebtDirection
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseKind
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.ReviewItem
import app.xercizleyici.data.ReviewReason
import app.xercizleyici.data.repo.CategoryRepository
import app.xercizleyici.data.repo.ReviewRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ReviewViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var vm: ReviewViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback)
            .allowMainThreadQueries()
            .build()
        vm = ReviewViewModel(ReviewRepository(db, now = { 5_000L }), CategoryRepository(db))
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun reviewFor(kind: String, reason: String): Pair<Long, Long> {
        val expenseId = db.expenseDao().insert(
            Expense(
                amountMinor = 2000, categoryId = CategoryIds.KATEQORIYASIZ, merchant = null, note = null,
                occurredAt = 1_000L, source = ExpenseSource.BANK, createdAt = 1_000L, kind = kind,
                fromAccount = "5501", toAccount = "Əli Əliyev",
            ),
        )
        val reviewId = db.reviewItemDao().insert(
            ReviewItem(rawNotificationId = null, expenseId = expenseId, reason = reason, createdAt = 1_000L),
        )
        return reviewId to expenseId
    }

    @Test
    fun review_otherTransfer_debt() = runTest(dispatcher) {
        val (reviewId, expenseId) = reviewFor(ExpenseKind.OTHER_TRANSFER, ReviewReason.OTHER_TRANSFER)
        backgroundScope.launch(dispatcher) { vm.state.collect {} }

        vm.transferAsDebt(reviewId, "  Əli ")

        val debt = db.debtDao().observeAll().first().single()
        assertEquals("Əli", debt.person)
        assertEquals(DebtDirection.LENT, debt.direction)
        assertEquals(2000L, debt.amountMinor)
        assertEquals(ExpenseKind.NOT_EXPENSE, db.expenseDao().getById(expenseId)!!.kind)
        assertTrue(vm.state.value.entries.isEmpty())
    }

    @Test
    fun review_otherTransfer_blankPersonIgnored() = runTest(dispatcher) {
        val (reviewId, expenseId) = reviewFor(ExpenseKind.OTHER_TRANSFER, ReviewReason.OTHER_TRANSFER)
        assertTrue(!vm.transferAsDebt(reviewId, "   "))
        assertTrue(db.debtDao().observeAll().first().isEmpty())
        assertEquals(ExpenseKind.OTHER_TRANSFER, db.expenseDao().getById(expenseId)!!.kind)
    }

    @Test
    fun review_otherTransfer_expense() = runTest(dispatcher) {
        val (reviewId, expenseId) = reviewFor(ExpenseKind.OTHER_TRANSFER, ReviewReason.OTHER_TRANSFER)
        assertTrue(vm.transferAsExpense(reviewId))
        assertEquals(ExpenseKind.EXPENSE, db.expenseDao().getById(expenseId)!!.kind)
    }

    @Test
    fun review_unconfirmed_notExpense() = runTest(dispatcher) {
        val (reviewId, expenseId) = reviewFor(ExpenseKind.EXPENSE, ReviewReason.UNCONFIRMED_BANK)
        assertTrue(vm.markNotExpense(reviewId))
        assertEquals(ExpenseKind.NOT_EXPENSE, db.expenseDao().getById(expenseId)!!.kind)
        assertTrue(db.reviewItemDao().getById(reviewId)!!.resolved)
    }

    @Test
    fun review_unconfirmed_confirmKeepsExpense() = runTest(dispatcher) {
        val (reviewId, expenseId) = reviewFor(ExpenseKind.EXPENSE, ReviewReason.UNCONFIRMED_BANK)
        assertTrue(vm.confirm(reviewId))
        assertEquals(ExpenseKind.EXPENSE, db.expenseDao().getById(expenseId)!!.kind)
        assertTrue(db.reviewItemDao().getById(reviewId)!!.resolved)
    }
}
