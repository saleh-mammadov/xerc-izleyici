package app.xercizleyici.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.BudgetPeriod
import app.xercizleyici.data.Debt
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.ExpenseKind
import app.xercizleyici.data.ExpenseTag
import app.xercizleyici.data.OwnCard
import app.xercizleyici.data.SourceApp
import app.xercizleyici.data.SourceAppSeeds
import app.xercizleyici.data.SourceState
import app.xercizleyici.data.MerchantRule
import app.xercizleyici.data.RawNotification
import app.xercizleyici.data.ReviewItem
import app.xercizleyici.data.ReviewReason
import app.xercizleyici.data.Subscription
import app.xercizleyici.data.Tag
import app.xercizleyici.settings.SettingsStore
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
class BackupRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: BackupRepository
    private lateinit var settings: SettingsStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsStore(context)
        repo = BackupRepository(db, settings, now = { 5_000L })
    }

    @After
    fun tearDown() = db.close()

    private suspend fun seed() {
        db.backupDao().insertCategories(app.xercizleyici.data.CategorySeeds)
        db.backupDao().insertTags(listOf(Tag(1, "səyahət")))
        db.backupDao().insertExpenses(
            listOf(
                Expense(1, 1250, "AZN", 1, "Bravo", null, 1_000, ExpenseSource.WALLET, createdAt = 1_001),
                Expense(2, 500, "USD", 2, null, "qeyd", 2_000, ExpenseSource.CASH, "NEEDS_AZN", subscriptionId = 3, createdAt = 2_001),
            ),
        )
        db.backupDao().insertExpenseTags(listOf(ExpenseTag(1, 1)))
        db.backupDao().insertMerchantRules(listOf(MerchantRule("bravo", 1)))
        db.backupDao().insertSubscriptions(listOf(Subscription(3, "Netflix", 1299, 5, lastChargedEpochDay = 20_000)))
        db.backupDao().insertBudgetPeriods(listOf(BudgetPeriod(1, 20_000, 20_030, 80_000)))
        db.backupDao().insertDebts(listOf(Debt(1, "Anar", 2_000, "LENT", 3_000, "nahar", 4_000)))
        db.backupDao().insertReviewItems(listOf(ReviewItem(1, null, 2, ReviewReason.NEEDS_AZN, 2_002)))
        db.rawNotificationDao().insert(RawNotification(packageName = "com.secret.pkg", notificationKey = "k", postTime = 9, channelId = null, category = null, title = null, text = null, bigText = null, subText = null, tickerText = null, capturedAt = 9))
    }

    @Test
    fun exportImport_roundTrip() = runTest {
        seed()
        val out = ByteArrayOutputStream().also { repo.export(it) }
        val json = out.toString(Charsets.UTF_8)
        assertFalse("raw notifications excluded", json.contains("com.secret.pkg"))

        // Change data, then restore: everything returns to the exported state.
        db.backupDao().clearExpenseTags(); db.backupDao().clearExpenses(); db.backupDao().clearDebts()
        db.backupDao().insertDebts(listOf(Debt(9, "Başqa", 1, "LENT", 1, null)))
        repo.import(ByteArrayInputStream(out.toByteArray()))

        val again = ByteArrayOutputStream().also { repo.export(it) }
        assertEquals(json, again.toString(Charsets.UTF_8))
        assertEquals(2, db.backupDao().expenses().size)
        assertEquals(listOf(ExpenseTag(1, 1)), db.backupDao().expenseTags())
        assertEquals("Anar", db.backupDao().debts().single().person)
        assertEquals(1, db.rawNotificationDao().count())
    }

    @Test
    fun import_rejectsUnknownFormat() = runTest {
        seed()
        val bad = """{"format":3,"exportedAt":1,"expenses":[]}"""
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { repo.import(ByteArrayInputStream(bad.toByteArray())) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { repo.import(ByteArrayInputStream("not json".toByteArray())) }
        }
        assertEquals("existing data untouched", 2, db.backupDao().expenses().size)
    }

    private suspend fun seedBanks() {
        SourceAppSeeds.forEach { (pkg, label) -> db.sourceAppDao().upsert(SourceApp(pkg, SourceState.ALLOWED, label, 1L)) }
        // The user's existing cards (fake numbers); none are seeded by the app.
        listOf("5501" to "Birbank", "5502" to "Birbank", "5503" to "Birbank", "5504" to "Leobank")
            .forEach { (last4, bank) -> db.ownCardDao().insertIgnore(OwnCard(last4, bank, false, 1L)) }
    }

    @Test
    fun roundTrip_v2_keepsKindsShareSourcesCards() = runTest {
        seed()
        seedBanks()
        db.sourceAppDao().upsert(SourceApp("com.new.bank", SourceState.DENIED, "Yeni", 7L))
        db.ownCardDao().insertIgnore(OwnCard("1111", null, true, 8L))
        db.backupDao().insertExpenses(
            listOf(
                Expense(3, 10_000, "AZN", 1, null, null, 3_000, ExpenseSource.WALLET, createdAt = 3_001, kind = ExpenseKind.EXPENSE, myShareMinor = 4_000),
                Expense(4, 2_000, "AZN", 1, null, null, 4_000, ExpenseSource.WALLET, createdAt = 4_001, kind = ExpenseKind.OWN_TRANSFER, fromAccount = "5501", toAccount = "5504"),
            ),
        )
        settings.update { it.copy(autoDetectBanks = false, manualBankPick = false) }
        val out = ByteArrayOutputStream().also { repo.export(it) }
        val json = out.toString(Charsets.UTF_8)

        db.backupDao().clearExpenses()
        db.ownCardDao().delete("1111")
        settings.update { it.copy(autoDetectBanks = true, manualBankPick = true) }
        repo.import(ByteArrayInputStream(out.toByteArray()))

        val expenses = db.backupDao().expenses().associateBy { it.id }
        assertEquals(4_000L, expenses.getValue(3).myShareMinor)
        assertEquals(ExpenseKind.OWN_TRANSFER, expenses.getValue(4).kind)
        assertEquals("5501", expenses.getValue(4).fromAccount)
        assertEquals("5504", expenses.getValue(4).toAccount)
        assertEquals(SourceState.DENIED, db.sourceAppDao().get("com.new.bank")?.state)
        assertEquals(setOf("5501", "5502", "5503", "5504", "1111"), db.ownCardDao().all().map { it.last4 }.toSet())
        assertEquals(false, settings.current().autoDetectBanks)
        assertEquals(false, settings.current().manualBankPick)
        assertEquals(json, ByteArrayOutputStream().also { repo.export(it) }.toString(Charsets.UTF_8))
    }

    @Test
    fun restore_format1_defaults() = runTest {
        seed()
        seedBanks()
        val v1 = """
            {"format":1,"exportedAt":1,
             "categories":[{"id":1,"name":"Qida","colorArgb":4278190080,"sortOrder":0}],
             "expenses":[
              {"id":1,"amountMinor":1250,"currency":"AZN","categoryId":1,"merchant":"Bravo","note":null,"occurredAt":1000,"source":"WALLET","status":"OK","rawNotificationId":null,"subscriptionId":null,"createdAt":1001},
              {"id":2,"amountMinor":300,"currency":"AZN","categoryId":1,"merchant":null,"note":null,"occurredAt":2000,"source":"CASH","status":"OK","rawNotificationId":null,"subscriptionId":null,"createdAt":2001}
             ]}
        """.trimIndent()
        repo.import(ByteArrayInputStream(v1.toByteArray()))

        val expenses = db.backupDao().expenses()
        assertEquals(2, expenses.size)
        assertEquals(listOf(ExpenseKind.EXPENSE, ExpenseKind.EXPENSE), expenses.map { it.kind })
        assertNull(expenses[0].myShareMinor)
        assertNull(expenses[0].fromAccount)
        assertEquals(5, db.sourceAppDao().allowedPackages().size)
        assertEquals(4, db.ownCardDao().all().size)
        assertEquals(true, settings.current().autoDetectBanks)
    }
}
