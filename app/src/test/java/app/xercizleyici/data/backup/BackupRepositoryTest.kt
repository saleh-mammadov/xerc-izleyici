package app.xercizleyici.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.BudgetPeriod
import app.xercizleyici.data.Debt
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.ExpenseTag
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

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = BackupRepository(db, SettingsStore(context), now = { 5_000L })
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
        val bad = """{"format":2,"exportedAt":1,"expenses":[]}"""
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { repo.import(ByteArrayInputStream(bad.toByteArray())) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { repo.import(ByteArrayInputStream("not json".toByteArray())) }
        }
        assertEquals("existing data untouched", 2, db.backupDao().expenses().size)
    }
}
