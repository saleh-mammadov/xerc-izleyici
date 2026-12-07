package app.xercizleyici.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.capture.CapturedPackages
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.ExpenseStatus
import app.xercizleyici.data.MerchantRule
import app.xercizleyici.data.RawNotification
import app.xercizleyici.data.ReviewReason
import app.xercizleyici.data.Subscription
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class WalletIngestTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private lateinit var subs: SubscriptionRepository
    private val zone = ZoneOffset.ofHours(4)
    private var today: LocalDate = LocalDate.of(2026, 12, 6)
    private var keySeq = 0

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        expenses = ExpenseRepository(db, now = { 1_000L }, zone = zone)
        subs = SubscriptionRepository(db, today = { today }, zone = zone, now = { 1_000L })
    }

    @After
    fun tearDown() = db.close()

    private fun at(date: LocalDate, hour: Int = 12, minute: Int = 0, second: Int = 0): Long =
        date.atTime(hour, minute, second).atZone(zone).toInstant().toEpochMilli()

    private suspend fun insertRaw(
        title: String?,
        text: String?,
        postTime: Long,
        pkg: String = CapturedPackages.WALLET,
    ): Pair<Long, RawNotification> {
        val raw = RawNotification(
            packageName = pkg, notificationKey = "k${keySeq++}", postTime = postTime, channelId = null,
            category = null, title = title, text = text, bigText = null, subText = null, tickerText = null,
            capturedAt = postTime,
        )
        val id = db.rawNotificationDao().insert(raw)
        return id to raw.copy(id = id)
    }

    private suspend fun ingest(title: String?, text: String?, postTime: Long, pkg: String = CapturedPackages.WALLET): WalletOutcome {
        val (id, raw) = insertRaw(title, text, postTime, pkg)
        return expenses.addFromWallet(id, raw)
    }

    private suspend fun all(): List<Expense> = db.expenseDao().observeBetween(0, Long.MAX_VALUE).first()

    @Test
    fun aznPayment_recordedWithLearnedCategory() = runTest {
        db.merchantRuleDao().upsert(MerchantRule("bravo", CategoryIds.ERZAQ))
        val t = at(today)

        val outcome = ingest("Bravo", "23,40 ₼", t)

        outcome as WalletOutcome.Recorded
        assertEquals(2340L, outcome.amountMinor)
        assertEquals(CategoryIds.ERZAQ, outcome.categoryId)
        assertTrue(outcome.knownMerchant)
        assertEquals("Bravo", outcome.merchant)
        assertNull(outcome.priceChange)
        val e = all().single()
        assertEquals(ExpenseSource.WALLET, e.source)
        assertEquals(ExpenseStatus.OK, e.status)
        assertEquals(t, e.occurredAt)
        assertNotNull(e.rawNotificationId)
        assertEquals(outcome.expenseId, e.id)
    }

    @Test
    fun unknownMerchant_uncategorized() = runTest {
        val outcome = ingest("Google Wallet", "AZN 16.50 at Araz Market", at(today)) as WalletOutcome.Recorded

        assertEquals(CategoryIds.KATEQORIYASIZ, outcome.categoryId)
        assertFalse(outcome.knownMerchant)
        assertEquals("Araz Market", outcome.merchant)
    }

    @Test
    fun usd_needsAznAndExcludedFromTotals() = runTest {
        val outcome = ingest("Netflix", "$9.99", at(today))

        outcome as WalletOutcome.NeedsReview
        val e = all().single()
        assertEquals("USD", e.currency)
        assertEquals(ExpenseStatus.NEEDS_AZN, e.status)
        val item = db.reviewItemDao().getById(outcome.reviewId)!!
        assertEquals(ReviewReason.NEEDS_AZN, item.reason)
        assertEquals(e.id, item.expenseId)
        val total = db.expenseDao().observeTotal(0, Long.MAX_VALUE).first()
        assertEquals(0L, total)
    }

    @Test
    fun duplicateWithinTwoMinutes_flagged() = runTest {
        val t = at(today)
        ingest("Bravo", "23,40 ₼", t)

        val second = ingest("Bravo", "23,40 ₼", t + 90_000) as WalletOutcome.NeedsReview

        val rows = all().sortedBy { it.occurredAt }
        assertEquals(2, rows.size)
        assertEquals(ExpenseStatus.OK, rows[0].status)
        assertEquals(ExpenseStatus.POSSIBLE_DUPLICATE, rows[1].status)
        val item = db.reviewItemDao().getById(second.reviewId)!!
        assertEquals(ReviewReason.POSSIBLE_DUPLICATE, item.reason)
        assertEquals(rows[1].id, item.expenseId)
    }

    @Test
    fun sameAmountAfterTwoMinutes_notFlagged() = runTest {
        val t = at(today)
        ingest("Bravo", "23,40 ₼", t)

        val second = ingest("Bravo", "23,40 ₼", t + 3 * 60_000)

        assertTrue(second is WalletOutcome.Recorded)
        assertTrue(all().all { it.status == ExpenseStatus.OK })
    }

    @Test
    fun subscriptionChargedFirst_thenWallet_convertsNotDuplicates() = runTest {
        today = LocalDate.of(2026, 12, 1)
        val subId = subs.upsert(Subscription(name = "Spotify", amountMinor = 999, dayOfMonth = 5))
        today = LocalDate.of(2026, 12, 6)
        subs.chargeDue()
        val charged = all().single()
        assertEquals(ExpenseSource.SUBSCRIPTION, charged.source)

        val outcome = ingest("Spotify", "9,99 ₼", at(LocalDate.of(2026, 12, 6), 9)) as WalletOutcome.Recorded

        val rows = all()
        assertEquals(1, rows.size)
        val e = rows.single()
        assertEquals(charged.id, e.id)
        assertEquals(outcome.expenseId, e.id)
        assertEquals(ExpenseSource.WALLET, e.source)
        assertNotNull(e.rawNotificationId)
        assertEquals(subId, e.subscriptionId)
        assertEquals("Spotify", e.merchant)
        assertEquals(999L, e.amountMinor)
        assertNull(outcome.priceChange)
        assertTrue(db.reviewItemDao().observeOpen().first().isEmpty())
    }

    @Test
    fun walletFirst_thenChargeDue_noSecondExpense() = runTest {
        today = LocalDate.of(2026, 12, 1)
        val subId = subs.upsert(Subscription(name = "Spotify", amountMinor = 999, dayOfMonth = 5))

        val outcome = ingest("Spotify", "9,99 ₼", at(LocalDate.of(2026, 12, 5), 8)) as WalletOutcome.Recorded
        today = LocalDate.of(2026, 12, 6)
        val charged = subs.chargeDue()

        assertTrue(charged.isEmpty())
        val e = all().single()
        assertEquals(outcome.expenseId, e.id)
        assertEquals(ExpenseSource.WALLET, e.source)
        assertEquals(subId, e.subscriptionId)
        assertEquals(CategoryIds.ABUNELIK, e.categoryId)
        assertTrue(outcome.knownMerchant)
        assertNotNull(db.subscriptionDao().getById(subId)!!.lastChargedEpochDay)
    }

    @Test
    fun usdSubscription_afterScheduledCharge_convertsNotDuplicates() = runTest {
        today = LocalDate.of(2026, 12, 1)
        val subId = subs.upsert(Subscription(name = "Netflix", amountMinor = 1500, dayOfMonth = 5))
        today = LocalDate.of(2026, 12, 6)
        subs.chargeDue()
        val charged = all().single()
        assertEquals(ExpenseSource.SUBSCRIPTION, charged.source)

        val outcome = ingest("Netflix", "$9.99", at(LocalDate.of(2026, 12, 6), 9))

        outcome as WalletOutcome.NeedsReview
        val e = all().single()
        assertEquals(charged.id, e.id)
        assertEquals(ExpenseSource.WALLET, e.source)
        assertEquals("USD", e.currency)
        assertEquals(999L, e.amountMinor)
        assertEquals(ExpenseStatus.NEEDS_AZN, e.status)
        assertNotNull(e.rawNotificationId)
        assertEquals(subId, e.subscriptionId)
        assertEquals(e.id, db.reviewItemDao().getById(outcome.reviewId)!!.expenseId)
    }

    @Test
    fun usdSubscription_first_thenChargeDue_noSecond() = runTest {
        today = LocalDate.of(2026, 12, 1)
        val subId = subs.upsert(Subscription(name = "Netflix", amountMinor = 1500, dayOfMonth = 5))

        val outcome = ingest("Netflix", "$9.99", at(LocalDate.of(2026, 12, 5), 8))
        today = LocalDate.of(2026, 12, 6)
        val charged = subs.chargeDue()

        outcome as WalletOutcome.NeedsReview
        assertTrue(charged.isEmpty())
        val e = all().single()
        assertEquals(ExpenseStatus.NEEDS_AZN, e.status)
        assertEquals(subId, e.subscriptionId)
        assertNotNull(db.subscriptionDao().getById(subId)!!.lastChargedEpochDay)
    }

    @Test
    fun priceChange_detected() = runTest {
        today = LocalDate.of(2026, 12, 1)
        val subId = subs.upsert(Subscription(name = "Spotify", amountMinor = 999, dayOfMonth = 5))
        today = LocalDate.of(2026, 12, 6)

        val outcome = ingest("Spotify", "11,99 ₼", at(today)) as WalletOutcome.Recorded

        val change = outcome.priceChange!!
        assertEquals(subId, change.subscriptionId)
        assertEquals("Spotify", change.name)
        assertEquals(999L, change.oldMinor)
        assertEquals(1199L, change.newMinor)
        assertEquals(1, all().size)
        assertEquals(1199L, all().single().amountMinor)
    }

    @Test
    fun refund_goesToReview() = runTest {
        val outcome = ingest("Refund from Bravo", "23,40 ₼", at(today)) as WalletOutcome.NeedsReview

        assertTrue(all().isEmpty())
        val item = db.reviewItemDao().getById(outcome.reviewId)!!
        assertEquals(ReviewReason.REFUND, item.reason)
        assertNotNull(item.rawNotificationId)
        assertNull(item.expenseId)
    }

    @Test
    fun gmsNonPayment_ignored() = runTest {
        val outcome = ingest("Find Hub network", "This device is now part of the network", at(today), CapturedPackages.GMS)

        assertEquals(WalletOutcome.NotPayment, outcome)
        assertTrue(all().isEmpty())
        assertTrue(db.reviewItemDao().observeOpen().first().isEmpty())
    }

    @Test
    fun walletUnparsed_goesToReview() = runTest {
        val outcome = ingest("Google Wallet", "Ödəniş təsdiqləndi", at(today)) as WalletOutcome.NeedsReview

        assertEquals(ReviewReason.UNPARSED, db.reviewItemDao().getById(outcome.reviewId)!!.reason)
        assertTrue(all().isEmpty())
    }

    @Test
    fun zeroAmount_goesToReviewAsUnparsed() = runTest {
        val outcome = ingest("Bravo", "0,00 ₼", at(today)) as WalletOutcome.NeedsReview

        assertEquals(ReviewReason.UNPARSED, db.reviewItemDao().getById(outcome.reviewId)!!.reason)
        assertTrue(all().isEmpty())
    }
}
