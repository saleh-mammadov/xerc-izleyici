package app.xercizleyici.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.Subscription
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
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class SubscriptionRepositoryTest {
    private lateinit var db: AppDatabase
    private var today: LocalDate = LocalDate.of(2026, 12, 6)
    private val zone: ZoneId = ZoneOffset.ofHours(4)
    private lateinit var repo: SubscriptionRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = SubscriptionRepository(db, today = { today }, zone = zone, now = { 1L })
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun millis(date: LocalDate, hour: Int = 12): Long =
        date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private suspend fun allExpenses(): List<Expense> =
        db.expenseDao().observeBetween(0, Long.MAX_VALUE).first()

    @Test
    fun chargeDue_insertsOnce() = runTest {
        today = LocalDate.of(2026, 12, 1)
        val id = repo.upsert(Subscription(name = " Spotify ", amountMinor = 999, dayOfMonth = 5))
        today = LocalDate.of(2026, 12, 6)

        val first = repo.chargeDue()
        val second = repo.chargeDue()

        assertEquals(1, first.size)
        assertTrue(second.isEmpty())
        val expenses = allExpenses()
        assertEquals(1, expenses.size)
        val e = expenses.single()
        assertEquals(999L, e.amountMinor)
        assertEquals(CategoryIds.ABUNELIK, e.categoryId)
        assertEquals("Spotify", e.merchant)
        assertEquals(ExpenseSource.SUBSCRIPTION, e.source)
        assertEquals(id, e.subscriptionId)
        assertEquals(millis(LocalDate.of(2026, 12, 5)), e.occurredAt)
        assertEquals(first.single(), e.id)
        assertEquals(LocalDate.of(2026, 12, 5).toEpochDay(), db.subscriptionDao().getById(id)!!.lastChargedEpochDay)

        // Moving the day later in the same month does not charge twice.
        repo.upsert(db.subscriptionDao().getById(id)!!.copy(dayOfMonth = 6))
        assertTrue(repo.chargeDue().isEmpty())

        // Next month the subscription is charged again.
        today = LocalDate.of(2027, 1, 6)
        assertEquals(1, repo.chargeDue().size)
        assertEquals(2, allExpenses().size)
    }

    @Test
    fun chargeDue_notYetDue_inactive_doNothing() = runTest {
        repo.upsert(Subscription(name = "Netflix", amountMinor = 1_000, dayOfMonth = 7))
        repo.upsert(Subscription(name = "Old", amountMinor = 500, dayOfMonth = 1, active = false))

        assertTrue(repo.chargeDue().isEmpty())
        assertTrue(allExpenses().isEmpty())
    }

    @Test
    fun chargeDue_skipsWhenWalletAlreadyPaid() = runTest {
        // Wallet payment 2 days before the due date, different amount (price changed): still one expense.
        db.expenseDao().insert(
            Expense(
                amountMinor = 1_199,
                categoryId = CategoryIds.KATEQORIYASIZ,
                merchant = "SPOTIFY P1234",
                note = null,
                occurredAt = millis(LocalDate.of(2026, 12, 3), 9),
                source = ExpenseSource.WALLET,
                createdAt = 1,
            ),
        )
        today = LocalDate.of(2026, 12, 1)
        val id = repo.upsert(Subscription(name = "Spotify", amountMinor = 999, dayOfMonth = 5))
        today = LocalDate.of(2026, 12, 6)

        assertTrue(repo.chargeDue().isEmpty())
        assertEquals(1, allExpenses().size)
        assertEquals(LocalDate.of(2026, 12, 5).toEpochDay(), db.subscriptionDao().getById(id)!!.lastChargedEpochDay)
    }

    @Test
    fun chargeDue_walletOutsideWindow_stillCharges() = runTest {
        db.expenseDao().insert(
            Expense(
                amountMinor = 999,
                categoryId = CategoryIds.KATEQORIYASIZ,
                merchant = "Spotify",
                note = null,
                occurredAt = millis(LocalDate.of(2026, 11, 30), 23),
                source = ExpenseSource.WALLET,
                createdAt = 1,
            ),
        )
        today = LocalDate.of(2026, 12, 1)
        repo.upsert(Subscription(name = "Spotify", amountMinor = 999, dayOfMonth = 5))
        today = LocalDate.of(2026, 12, 6)

        assertEquals(1, repo.chargeDue().size)
        assertEquals(2, allExpenses().size)
    }

    @Test
    fun newSubscription_afterDueDay_startsNextMonth() = runTest {
        // Added on 6 Dec with day 5: already paid this month, no surprise expense.
        val id = repo.upsert(Subscription(name = "Spotify", amountMinor = 999, dayOfMonth = 5))
        assertEquals(LocalDate.of(2026, 12, 5).toEpochDay(), repo.get(id)!!.lastChargedEpochDay)
        assertTrue(repo.chargeDue().isEmpty())
        assertTrue(allExpenses().isEmpty())

        today = LocalDate.of(2027, 1, 5)
        assertEquals(1, repo.chargeDue().size)
        assertEquals(millis(LocalDate.of(2027, 1, 5)), allExpenses().single().occurredAt)
    }

    @Test
    fun newSubscription_beforeDueDay_firstChargeOnDueDay() = runTest {
        val id = repo.upsert(Subscription(name = "Netflix", amountMinor = 1_000, dayOfMonth = 10))
        assertNull(repo.get(id)!!.lastChargedEpochDay)

        today = LocalDate.of(2026, 12, 9)
        assertTrue(repo.chargeDue().isEmpty())
        today = LocalDate.of(2026, 12, 10)
        assertEquals(1, repo.chargeDue().size)
        assertEquals(millis(LocalDate.of(2026, 12, 10)), allExpenses().single().occurredAt)
    }

    @Test
    fun edit_neverCharged_movedBeforeToday_startsNextMonth() = runTest {
        val id = repo.upsert(Subscription(name = "Netflix", amountMinor = 1_000, dayOfMonth = 10))
        repo.upsert(repo.get(id)!!.copy(dayOfMonth = 3))
        assertEquals(LocalDate.of(2026, 12, 3).toEpochDay(), repo.get(id)!!.lastChargedEpochDay)
        assertTrue(repo.chargeDue().isEmpty())
    }

    @Test
    fun dueDate_clampsToMonthEnd() = runTest {
        today = LocalDate.of(2027, 2, 27)
        repo.upsert(Subscription(name = "iCloud", amountMinor = 599, dayOfMonth = 31))
        assertEquals(listOf("iCloud"), repo.dueTomorrow().map { it.name })
        assertTrue(repo.chargeDue().isEmpty())

        today = LocalDate.of(2027, 2, 28)
        assertTrue(repo.dueTomorrow().isEmpty())
        assertEquals(1, repo.chargeDue().size)
        assertEquals(millis(LocalDate.of(2027, 2, 28)), allExpenses().single().occurredAt)
    }

    @Test
    fun dueTomorrow_acrossMonthBoundary() = runTest {
        today = LocalDate.of(2026, 12, 31)
        repo.upsert(Subscription(name = "Gym", amountMinor = 3_000, dayOfMonth = 1))
        repo.upsert(Subscription(name = "Other", amountMinor = 100, dayOfMonth = 2))
        assertEquals(listOf("Gym"), repo.dueTomorrow().map { it.name })
    }

    @Test
    fun upsert_update_applyPriceChange_delete() = runTest {
        val id = repo.upsert(Subscription(name = "Spotify", amountMinor = 999, dayOfMonth = 5))
        assertEquals(id, repo.upsert(Subscription(id = id, name = "Spotify Family", amountMinor = 999, dayOfMonth = 6)))
        repo.applyPriceChange(id, 1_199)
        val s = repo.get(id)!!
        assertEquals("Spotify Family", s.name)
        assertEquals(1_199L, s.amountMinor)
        assertEquals(6, s.dayOfMonth)
        assertEquals(1, repo.observeAll().first().size)

        repo.delete(id)
        assertNull(repo.get(id))
        assertTrue(repo.observeAll().first().isEmpty())
    }

    @Test
    fun latestPaymentAmount_usesWalletPaymentsOnly() = runTest {
        val id = repo.upsert(Subscription(name = "Spotify", amountMinor = 999, dayOfMonth = 5))
        repo.chargeDue() // own scheduled charge is not a "payment" for price-change purposes
        assertNull(repo.latestPaymentAmount(id))
        db.expenseDao().insert(
            Expense(
                amountMinor = 1_199,
                categoryId = CategoryIds.KATEQORIYASIZ,
                merchant = "SPOTIFY",
                note = null,
                occurredAt = millis(LocalDate.of(2026, 12, 4)),
                source = ExpenseSource.WALLET,
                createdAt = 1,
            ),
        )
        assertEquals(1_199L, repo.latestPaymentAmount(id))
    }
}
