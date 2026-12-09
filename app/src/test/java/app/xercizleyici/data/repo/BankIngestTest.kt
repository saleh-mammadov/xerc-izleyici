package app.xercizleyici.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.capture.CapturedPackages
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.MerchantRule
import app.xercizleyici.data.Subscription
import app.xercizleyici.data.DebtDirection
import app.xercizleyici.data.ExpenseKind
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.OwnCard
import app.xercizleyici.data.RawNotification
import app.xercizleyici.data.ReviewReason
import app.xercizleyici.data.SourceApp
import app.xercizleyici.data.SourceState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import app.xercizleyici.domain.DateRange
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class BankIngestTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private lateinit var review: ReviewRepository
    private var seq = 0

    private val birbank = "az.kapitalbank.mbanking"
    private val leobank = "com.ftfarm.leo"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        expenses = ExpenseRepository(db, now = { 5_000L }, zone = ZoneOffset.UTC)
        review = ReviewRepository(db, now = { 5_000L })
    }

    @After
    fun tearDown() = db.close()

    private suspend fun labels() {
        db.sourceAppDao().upsert(SourceApp(birbank, SourceState.ALLOWED, "Birbank", 0))
        db.sourceAppDao().upsert(SourceApp(leobank, SourceState.ALLOWED, "Leobank", 0))
    }

    private suspend fun ownCards(vararg last4: String) =
        last4.forEach { db.ownCardDao().insertIgnore(OwnCard(it, null, false, 0)) }

    private suspend fun ingest(pkg: String, title: String, text: String, t: Long): WalletOutcome {
        val raw = RawNotification(
            packageName = pkg, notificationKey = "k${seq++}", postTime = t, channelId = null,
            category = null, title = title, text = text, bigText = null, subText = null, tickerText = null,
            capturedAt = t,
        )
        val id = db.rawNotificationDao().insert(raw)
        return expenses.addFromWallet(id, raw.copy(id = id))
    }

    private suspend fun birTransfer(t: Long) = ingest(
        birbank, "Köçürmə",
        "Kart: 411111******5503\nMəbləğ: 1.0 AZN\nKöçürməni alan Leobank・5504\nBalans: 150.0 AZN", t,
    )

    private suspend fun leoIncoming(t: Long) = ingest(leobank, "\u200E🤑 1 ₼", "\u200EGoogle Pay \nBalans 50.00 ₼", t)

    private suspend fun birPurchase(t: Long, amount: String = "11.51", merchant: String? = null) = ingest(
        birbank, "Alış", "Kart: ****5501\nMəbləğ: $amount AZN" + (merchant?.let { "\n$it" } ?: ""), t,
    )

    private suspend fun total() = db.expenseDao().observeTotal(0, Long.MAX_VALUE).first()
    private suspend fun all() = db.expenseDao().observeBetween(0, Long.MAX_VALUE).first()
    private suspend fun openReviews() = db.reviewItemDao().observeOpen().first()

    @Test
    fun ownTransfer_notCounted() = runTest {
        labels(); ownCards("5503", "5504")
        val out = birTransfer(100_000L)
        assertTrue(out is WalletOutcome.Excluded)
        assertEquals(ExpenseKind.OWN_TRANSFER, (out as WalletOutcome.Excluded).kind)
        assertEquals(0L, total())
        val row = all().single()
        assertEquals("Birbank ••5503", row.fromAccount)
        assertEquals("Leobank ••5504", row.toAccount)
        assertEquals(ExpenseSource.BANK, row.source)
        assertTrue(openReviews().isEmpty())
    }

    @Test
    fun pair_incomingFirst() = runTest {
        labels()
        assertTrue(leoIncoming(100_000L) is WalletOutcome.Excluded)
        val out = birTransfer(111_000L)
        assertTrue(out is WalletOutcome.Excluded)
        assertEquals(0L, total())
        assertTrue(openReviews().isEmpty())
        val outgoing = all().single { it.fromAccount != null }
        assertEquals(ExpenseKind.OWN_TRANSFER, outgoing.kind)
        assertEquals("Birbank ••5503", outgoing.fromAccount)
        assertEquals("Leobank ••5504", outgoing.toAccount)
    }

    @Test
    fun pair_incomingFirst_unknownTarget() = runTest {
        labels()
        leoIncoming(100_000L)
        ingest(birbank, "Köçürmə", "Kart: 411111******5503\nMəbləğ: 1.0 AZN\nBalans: 150.0 AZN", 111_000L)
        assertEquals(0L, total())
        assertTrue(openReviews().isEmpty())
        val outgoing = all().single { it.fromAccount != null }
        assertEquals(ExpenseKind.OWN_TRANSFER, outgoing.kind)
        assertEquals("Leobank", outgoing.toAccount)
    }

    @Test
    fun pair_outgoingFirst() = runTest {
        labels()
        assertTrue(birPurchase(100_000L, "1.0") is WalletOutcome.Recorded)
        assertEquals(100L, total())
        assertEquals(1, openReviews().size)

        assertTrue(leoIncoming(130_000L) is WalletOutcome.Excluded)

        val converted = all().single { it.kind == ExpenseKind.OWN_TRANSFER }
        assertEquals(ExpenseSource.BANK, converted.source)
        assertEquals("Leobank", converted.toAccount)
        assertEquals(0L, total())
        assertTrue(openReviews().isEmpty())
    }

    @Test
    fun pair_outsideWindow() = runTest {
        labels()
        birPurchase(100_000L, "1.0")
        leoIncoming(100_000L + 6 * 60_000L)
        assertEquals(100L, total())
        assertEquals(1, all().count { it.kind == ExpenseKind.EXPENSE })
        assertEquals(1, openReviews().size)
    }

    @Test
    fun purchase_unconfirmed_countedAndFlagged() = runTest {
        labels()
        val out = birPurchase(100_000L, merchant = "ARAZ MARKET")
        assertTrue(out is WalletOutcome.Recorded)
        assertEquals(1151L, total())
        val item = openReviews().single()
        assertEquals(ReviewReason.UNCONFIRMED_BANK, item.reason)
        val e = all().single()
        assertEquals(item.expenseId, e.id)
        assertEquals("ARAZ MARKET", e.merchant)
        assertEquals(ExpenseSource.BANK, e.source)
    }

    @Test
    fun crossPackage_dedup_walletEnriches() = runTest {
        labels()
        birPurchase(100_000L)
        val out = ingest(CapturedPackages.WALLET, "Google Wallet", "Araz Supermarket 11,51 ₼", 160_000L)
        assertTrue(out is WalletOutcome.Recorded)
        val e = all().single()
        assertEquals("Araz Supermarket", e.merchant)
        assertEquals(1151L, total())
        assertEquals((out as WalletOutcome.Recorded).expenseId, e.id)
    }

    @Test
    fun crossPackage_dedup_bankAfterWallet() = runTest {
        labels()
        ingest(CapturedPackages.WALLET, "Google Wallet", "Araz Supermarket 11,51 ₼", 100_000L)
        val out = birPurchase(150_000L)
        assertTrue(out is WalletOutcome.Merged)
        assertEquals(1, all().size)
        assertEquals(1151L, total())
    }

    @Test
    fun crossPackage_dedup_bankFillsMissingMerchant() = runTest {
        labels()
        birPurchase(100_000L)
        // Another bank app reports the same payment with a merchant name.
        ingest(leobank, "Ödəniş", "Məbləğ: 11.51 AZN\nATMOSFER", 120_000L)
        val e = all().single()
        assertEquals("ATMOSFER", e.merchant)
    }

    @Test
    fun crossPackage_outsideWindow_notDeduped() = runTest {
        labels()
        birPurchase(100_000L)
        ingest(CapturedPackages.WALLET, "Google Wallet", "Araz Supermarket 11,51 ₼", 100_000L + 3 * 60_000L)
        assertEquals(2, all().size)
    }

    @Test
    fun incomingRow_doesNotMakeWalletPaymentDuplicate() = runTest {
        labels()
        ingest(leobank, "\u200E🤑 11.51 ₼", "\u200EBalans 50.00 ₼", 100_000L)
        val out = ingest(CapturedPackages.WALLET, "Google Wallet", "Araz Supermarket 11,51 ₼", 130_000L)
        assertTrue(out is WalletOutcome.Recorded)
        assertEquals(1151L, total())
        assertEquals(1, all().count { it.kind == ExpenseKind.EXPENSE })
    }

    @Test
    fun otherTransfer_pendingNotCounted_thenDebt() = runTest {
        labels()
        val out = birTransfer(100_000L) as WalletOutcome.NeedsReview
        assertEquals(0L, total())
        val item = openReviews().single()
        assertEquals(ReviewReason.OTHER_TRANSFER, item.reason)
        assertEquals(out.reviewId, item.id)
        assertEquals(ExpenseKind.OTHER_TRANSFER, all().single().kind)

        review.transferAsDebt(out.reviewId, "Əli")

        val debt = db.debtDao().observeAll().first().single()
        assertEquals("Əli", debt.person)
        assertEquals(100L, debt.amountMinor)
        assertEquals(DebtDirection.LENT, debt.direction)
        assertEquals("Leobank ••5504", debt.note)
        assertEquals(ExpenseKind.NOT_EXPENSE, all().single().kind)
        assertEquals(0L, total())
        assertTrue(openReviews().isEmpty())
    }

    @Test
    fun cash_notCounted() = runTest {
        labels()
        val out = ingest(birbank, "Nağdlaşdırma", "Kart: ****5501\nMəbləğ: 50.0 AZN", 100_000L)
        assertTrue(out is WalletOutcome.Excluded)
        assertEquals(0L, total())
        val row = all().single()
        assertEquals(ExpenseKind.CASH_WITHDRAWAL, row.kind)
        assertEquals("Birbank ••5501", row.fromAccount)
        assertNull(row.toAccount)
        assertTrue(openReviews().isEmpty())
    }

    @Test
    fun sourceCard_learned() = runTest {
        labels()
        birPurchase(100_000L).also { }
        ingest(birbank, "Alış", "Kart: ****1111\nMəbləğ: 3.0 AZN\nCafe", 500_000L)
        val card = db.ownCardDao().all().single { it.last4 == "1111" }
        assertTrue(card.auto)
        assertEquals("Birbank", card.bankLabel)
    }

    @Test
    fun markNotExpense_removesFromTotal() = runTest {
        labels()
        birPurchase(100_000L) as WalletOutcome.Recorded
        assertEquals(1151L, total())
        review.markNotExpense(openReviews().single().id)
        assertEquals(0L, total())
        assertEquals(ExpenseKind.NOT_EXPENSE, all().single().kind)
        assertTrue(openReviews().isEmpty())
    }

    @Test
    fun nonPayment_ignored() = runTest {
        labels()
        assertTrue(ingest(birbank, "Xoş gəldiniz", "Yeni kampaniya", 100_000L) is WalletOutcome.NotPayment)
        assertTrue(all().isEmpty())
    }

    @Test
    fun purchase_returnsRecorded_withKnownMerchantFlag_andStillOpensReview() = runTest {
        labels()
        db.merchantRuleDao().upsert(MerchantRule("arazmarket", CategoryIds.ERZAQ))
        val known = birPurchase(100_000L, merchant = "ARAZ MARKET") as WalletOutcome.Recorded
        assertTrue(known.knownMerchant)
        assertEquals(CategoryIds.ERZAQ, known.categoryId)
        val unknown = birPurchase(900_000L, "3.0", merchant = "Yeni Yer") as WalletOutcome.Recorded
        assertEquals(false, unknown.knownMerchant)
        assertEquals(2, openReviews().size)
        assertTrue(openReviews().all { it.reason == ReviewReason.UNCONFIRMED_BANK })
    }

    @Test
    fun bankAfterWallet_isMerged_notRecorded() = runTest {
        labels()
        ingest(CapturedPackages.WALLET, "Google Wallet", "Araz Supermarket 11,51 ₼", 100_000L)
        val out = birPurchase(150_000L)
        assertTrue(out is WalletOutcome.Merged)
        assertEquals(all().single().id, (out as WalletOutcome.Merged).expenseId)
    }

    @Test
    fun walletAfterBank_resolvesUnconfirmedReview() = runTest {
        labels()
        birPurchase(100_000L)
        assertEquals(1, openReviews().size)
        ingest(CapturedPackages.WALLET, "Google Wallet", "Araz Supermarket 11,51 ₼", 160_000L)
        assertTrue(openReviews().isEmpty())
    }

    @Test
    fun twin_merchantAdded_appliesMerchantRule_bankSide() = runTest {
        labels()
        db.merchantRuleDao().upsert(MerchantRule("atmosfer", CategoryIds.KAFE))
        birPurchase(100_000L)
        ingest(leobank, "Ödəniş", "Məbləğ: 11.51 AZN\nATMOSFER", 120_000L)
        val e = all().single()
        assertEquals("ATMOSFER", e.merchant)
        assertEquals(CategoryIds.KAFE, e.categoryId)
    }

    @Test
    fun twin_merchantAdded_appliesMerchantRule_walletSide() = runTest {
        labels()
        db.merchantRuleDao().upsert(MerchantRule("arazsupermarket", CategoryIds.ERZAQ))
        birPurchase(100_000L)
        ingest(CapturedPackages.WALLET, "Google Wallet", "Araz Supermarket 11,51 ₼", 160_000L)
        assertEquals(CategoryIds.ERZAQ, all().single().categoryId)
    }

    @Test
    fun splitRow_isStillDeduped() = runTest {
        labels()
        birPurchase(100_000L)
        expenses.split(all().single().id, 500, null)
        ingest(CapturedPackages.WALLET, "Google Wallet", "Araz Supermarket 11,51 ₼", 160_000L)
        val e = all().single()
        assertEquals(500L, e.myShareMinor)
        assertEquals("Araz Supermarket", e.merchant)
    }

    @Test
    fun bankRefund_notCounted_storedAsRefundReview() = runTest {
        labels()
        val out = ingest(birbank, "Geri qaytarma", "Kart: ****5501\nMəbləğ: 11.51 AZN\nARAZ MARKET", 100_000L)
        assertTrue(out is WalletOutcome.NeedsReview)
        assertEquals(0L, total())
        assertTrue(all().none { it.kind == ExpenseKind.EXPENSE })
        assertEquals(ReviewReason.REFUND, openReviews().single().reason)
    }

    @Test
    fun subscription_scheduledRow_thenBankPurchase_oneExpense() = runTest {
        labels()
        val zone = ZoneOffset.UTC
        var today = LocalDate.of(2026, 12, 1)
        val subs = SubscriptionRepository(db, today = { today }, zone = zone, now = { 1_000L })
        subs.upsert(Subscription(name = "Spotify", amountMinor = 999, dayOfMonth = 5))
        today = LocalDate.of(2026, 12, 6)
        subs.chargeDue()
        val charged = all().single()
        assertEquals(ExpenseSource.SUBSCRIPTION, charged.source)

        val t = LocalDate.of(2026, 12, 6).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val out = birPurchase(t, "9.99", "Spotify") as WalletOutcome.Recorded

        val e = all().single()
        assertEquals(charged.id, e.id)
        assertEquals(out.expenseId, e.id)
        assertEquals(ExpenseSource.BANK, e.source)
        assertEquals(999L, total())
        assertTrue(out.knownMerchant)
    }

    @Test
    fun incoming_doesNotLearnCard() = runTest {
        labels()
        ingest(birbank, "Mədaxil", "Kart: ****7777\nMəbləğ: 5.0 AZN", 100_000L)
        assertTrue(db.ownCardDao().all().none { it.last4 == "7777" })
    }

    @Test
    fun transfer_toSameCard_doesNotLearn() = runTest {
        labels()
        ingest(birbank, "Köçürmə", "Kart: ****7777\nMəbləğ: 1.0 AZN\nKöçürməni alan Leobank・7777", 100_000L)
        assertTrue(db.ownCardDao().all().none { it.last4 == "7777" })
    }

    @Test
    fun removedCard_isNotRelearned() = runTest {
        labels()
        ingest(birbank, "Alış", "Kart: ****1111\nMəbləğ: 3.0 AZN\nCafe", 100_000L)
        assertTrue(db.ownCardDao().all().any { it.last4 == "1111" })
        SourceRepository(db).removeOwnCard("1111")
        assertTrue(db.ownCardDao().all().none { it.last4 == "1111" })
        ingest(birbank, "Alış", "Kart: ****1111\nMəbləğ: 4.0 AZN\nCafe", 900_000L)
        assertTrue(db.ownCardDao().all().none { it.last4 == "1111" })
        // A manual add brings it back.
        SourceRepository(db).addOwnCard("1111", null, auto = false)
        assertTrue(db.ownCardDao().all().any { it.last4 == "1111" })
    }

    @Test
    fun debtTransfer_cannotBeMarkedExpenseAgain_butPlainNotExpenseCan() = runTest {
        labels()
        val range = DateRange(LocalDate.of(1970, 1, 1), LocalDate.of(2100, 1, 1))
        val out = birTransfer(100_000L) as WalletOutcome.NeedsReview
        review.transferAsDebt(out.reviewId, "Əli")
        assertEquals(false, expenses.observeExcluded(range).first().single().canMarkExpense)

        birPurchase(900_000L, "4.0")
        review.markNotExpense(openReviews().single().id)
        val rows = expenses.observeExcluded(range).first()
        assertEquals(listOf(false, true), rows.sortedBy { it.amountMinor }.map { it.canMarkExpense })
    }
    @Test
    fun birbankPromo_afterOwnTransfer_isIgnored() = runTest {
        // Real sequence 2026-12-09 22:07: Leobank incoming, Birbank advert, Birbank transfer.
        labels()
        leoIncoming(100_000L)
        val promo = ingest(
            birbank, "Ödənişi karta qaytaraq? 🙃",
            "Debet kartınızla etdiyiniz 1.00 ₼ ödənişi Birbank Taksit kartınızla 22 ayadək hissələrə bölün. " +
                "Təklif 24 saat keçərlidir. Tələsin ⏳",
            101_000L,
        )
        assertEquals(WalletOutcome.NotPayment, promo)
        birTransfer(104_000L)
        assertEquals(0L, total())
        assertEquals(1, all().count { it.kind == ExpenseKind.OWN_TRANSFER })
    }
    @Test
    fun leobankToBirbank_unknownCard_pairsIntoOwnTransfer() = runTest {
        // Real sequence 2026-12-09 23:05:55 / 23:06:06 (made-up card numbers), no own cards known.
        labels()
        ingest(leobank, "\u200E💸 30 ₼", "\u200E411111****5503 \nŞərh: Karta köçürmə \nBalans 90.00 ₼", 100_000L)
        val incoming = ingest(
            birbank, "Köçürmə",
            "Kart: 411111******5503\nMəbləğ: 30.0 AZN\nKöçürməni göndərən Leobank\nBalans: 80.0 AZN", 111_000L,
        )
        assertTrue(incoming is WalletOutcome.Excluded)
        assertEquals(0L, total())
        assertTrue(openReviews().isEmpty())
        assertEquals(ExpenseKind.OWN_TRANSFER, all().single { it.amountMinor == 3000L && it.kind != ExpenseKind.INCOMING }.kind)
    }

    @Test
    fun leobankToOwnBirbankCard_isOwnTransferDirectly() = runTest {
        labels()
        ownCards("5503")
        val out = ingest(leobank, "\u200E💸 30 ₼", "\u200E411111****5503 \nŞərh: Karta köçürmə \nBalans 90.00 ₼", 100_000L)
        assertTrue(out is WalletOutcome.Excluded)
        assertEquals(0L, total())
    }

    @Test
    fun leobankToOwnCard_namesTheCardsBank() = runTest {
        labels()
        db.ownCardDao().insertIgnore(OwnCard("5503", "Birbank", true, 0))
        ingest(leobank, "\u200E💸 10 ₼", "\u200E411111****5503 \nŞərh: Karta köçürmə \nBalans 90.00 ₼", 100_000L)
        val row = all().single { it.kind == ExpenseKind.OWN_TRANSFER }
        assertEquals("Leobank", row.fromAccount)
        assertEquals("Birbank ••5503", row.toAccount)
    }

    @Test
    fun transferToUnknownBankCard_namesTheCardOnly() = runTest {
        labels()
        ingest(leobank, "\u200E💸 10 ₼", "\u200E411111****7777 \nŞərh: Karta köçürmə \nBalans 90.00 ₼", 100_000L)
        assertEquals("••7777", all().single { it.kind == ExpenseKind.OTHER_TRANSFER }.toAccount)
    }
}
