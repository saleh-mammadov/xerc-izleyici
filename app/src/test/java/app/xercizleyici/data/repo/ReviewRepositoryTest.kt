package app.xercizleyici.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.capture.CapturedPackages
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.ExpenseStatus
import app.xercizleyici.data.RawNotification
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class ReviewRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private lateinit var review: ReviewRepository
    private var seq = 0

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        expenses = ExpenseRepository(db, now = { 5_000L }, zone = ZoneOffset.UTC)
        review = ReviewRepository(db, now = { 5_000L })
    }

    @After
    fun tearDown() = db.close()

    private suspend fun ingest(title: String, text: String, t: Long): WalletOutcome {
        val raw = RawNotification(
            packageName = CapturedPackages.WALLET, notificationKey = "k${seq++}", postTime = t, channelId = null,
            category = null, title = title, text = text, bigText = null, subText = null, tickerText = null,
            capturedAt = t,
        )
        val id = db.rawNotificationDao().insert(raw)
        return expenses.addFromWallet(id, raw.copy(id = id))
    }

    private suspend fun allExpenses() = db.expenseDao().observeBetween(0, Long.MAX_VALUE).first()

    @Test
    fun unparsed_addAsExpense_createsExpenseAndLearnsRule() = runTest {
        val out = ingest("Terminal #4021", "Ödəniş təsdiqləndi", 100_000L) as WalletOutcome.NeedsReview

        val entry = review.observeOpen().first().single()
        assertNotNull(entry.raw)
        val id = review.addAsExpense(out.reviewId, 1840, CategoryIds.KAFE)

        assertNotNull(id)
        val e = allExpenses().single()
        assertEquals(1840L, e.amountMinor)
        assertEquals(CategoryIds.KAFE, e.categoryId)
        assertEquals(100_000L, e.occurredAt)
        assertEquals(0, review.observeOpenCount().first())
        assertEquals(CategoryIds.KAFE, db.merchantRuleDao().get("terminal4021")!!.categoryId)
    }

    @Test
    fun duplicate_keepAndDelete() = runTest {
        ingest("Bravo", "23,40 ₼", 100_000L)
        val dup1 = ingest("Bravo", "23,40 ₼", 130_000L) as WalletOutcome.NeedsReview
        val entry = review.observeOpen().first().single()
        assertNotNull(entry.original)

        review.keepDuplicate(dup1.reviewId)
        assertTrue(allExpenses().all { it.status == ExpenseStatus.OK })
        assertEquals(2, allExpenses().size)

        val dup2 = ingest("Bravo", "23,40 ₼", 160_000L) as WalletOutcome.NeedsReview
        review.dismiss(dup2.reviewId)
        assertEquals(2, allExpenses().size)
        assertEquals(0, review.observeOpenCount().first())
    }

    @Test
    fun needsAzn_setAmount_countsInTotals() = runTest {
        val out = ingest("Netflix", "$9.99", 100_000L) as WalletOutcome.NeedsReview

        assertTrue(review.setAznAmount(out.reviewId, 1698))

        val e = allExpenses().single()
        assertEquals(ExpenseStatus.OK, e.status)
        assertEquals("AZN", e.currency)
        assertEquals(1698L, e.amountMinor)
        assertEquals(1698L, db.expenseDao().observeTotal(0, Long.MAX_VALUE).first())
    }

    @Test
    fun refund_dismissAndKeepSuggestion() = runTest {
        val out = ingest("Refund from Bravo", "23,40 ₼", 100_000L) as WalletOutcome.NeedsReview
        val entry = review.observeOpen().first().single()
        assertEquals(2340L, entry.suggested?.amountMinor)

        review.dismiss(out.reviewId)

        assertEquals(0, review.observeOpenCount().first())
        assertTrue(allExpenses().isEmpty())
    }

    private suspend fun bankPurchase(t: Long): Long {
        val raw = RawNotification(
            packageName = "az.kapitalbank.mbanking", notificationKey = "k${seq++}", postTime = t, channelId = null,
            category = null, title = "Alış", text = "Kart: ****5501\nMəbləğ: 11.51 AZN\nARAZ", bigText = null,
            subText = null, tickerText = null, capturedAt = t,
        )
        val id = db.rawNotificationDao().insert(raw)
        expenses.addFromWallet(id, raw.copy(id = id)) as WalletOutcome.Recorded
        return review.observeOpen().first().single().item.id
    }

    @Test
    fun confirm_keepsExpense_resolvesReview() = runTest {
        val out = bankPurchase(100_000L)

        review.confirm(out)

        assertEquals(0, review.observeOpenCount().first())
        assertEquals(app.xercizleyici.data.ExpenseKind.EXPENSE, allExpenses().single().kind)
        assertEquals(1151L, db.expenseDao().observeTotal(0, Long.MAX_VALUE).first())
    }

    @Test
    fun transferAsExpense_countsTransfer() = runTest {
        val raw = RawNotification(
            packageName = "az.kapitalbank.mbanking", notificationKey = "t", postTime = 100_000L, channelId = null,
            category = null, title = "Köçürmə", text = "Kart: 411111******5503\nMəbləğ: 5.0 AZN\nKöçürməni alan X・1234",
            bigText = null, subText = null, tickerText = null, capturedAt = 1,
        )
        val id = db.rawNotificationDao().insert(raw)
        val out = expenses.addFromWallet(id, raw.copy(id = id)) as WalletOutcome.NeedsReview
        assertEquals(0L, db.expenseDao().observeTotal(0, Long.MAX_VALUE).first())

        review.transferAsExpense(out.reviewId)

        assertEquals(500L, db.expenseDao().observeTotal(0, Long.MAX_VALUE).first())
        assertEquals(0, review.observeOpenCount().first())
    }
}
