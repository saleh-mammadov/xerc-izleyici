package app.xercizleyici.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.ExpenseStatus
import app.xercizleyici.domain.DateRange
import app.xercizleyici.domain.QuickPick
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class ExpenseRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: ExpenseRepository
    private val zone = ZoneOffset.UTC
    private val jan = DateRange(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 1))
    private var now = millis(LocalDate.of(2026, 1, 20))

    private fun millis(d: LocalDate, hour: Int = 12): Long =
        d.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback)
            .allowMainThreadQueries()
            .build()
        CategoryRepository(db).ensureSeeded()
        repo = ExpenseRepository(db, now = { now }, zone = zone)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun addManual_thenTotalsByCategory() = runTest {
        repo.addManual(1_000, CategoryIds.ERZAQ, "Bazar", millis(LocalDate.of(2026, 1, 5)), emptyList())
        repo.addManual(2_550, CategoryIds.ERZAQ, null, millis(LocalDate.of(2026, 1, 31), 23), emptyList())
        repo.addManual(700, CategoryIds.KAFE, "Kofe", millis(LocalDate.of(2026, 1, 10)), emptyList())
        // Outside the range: not counted.
        repo.addManual(9_999, CategoryIds.ERZAQ, null, millis(LocalDate.of(2026, 2, 1), 0), emptyList())
        // NEEDS_AZN: never counted.
        db.expenseDao().insert(
            Expense(
                amountMinor = 5_000, currency = "USD", categoryId = CategoryIds.KAFE, merchant = "Shop",
                note = null, occurredAt = millis(LocalDate.of(2026, 1, 11)), source = ExpenseSource.WALLET,
                status = ExpenseStatus.NEEDS_AZN, createdAt = now,
            ),
        )

        assertEquals(
            mapOf(CategoryIds.ERZAQ to 3_550L, CategoryIds.KAFE to 700L),
            repo.observeCategoryTotals(jan).first(),
        )
        assertEquals(4_250L, repo.observeSpent(jan).first())
        assertEquals(4, repo.observeExpenses(jan).first().size)
        assertEquals(2, repo.observeExpenses(jan, CategoryIds.ERZAQ).first().size)
        val stored = repo.observeExpenses(jan, CategoryIds.KAFE).first().first { it.expense.note == "Kofe" }.expense
        assertEquals(ExpenseSource.CASH, stored.source)
        assertEquals(now, stored.createdAt)
    }

    @Test
    fun delete_thenRestore_keepsTags() = runTest {
        val id = repo.addManual(
            1_500, CategoryIds.EYLENCE, "Kino", millis(LocalDate.of(2026, 1, 7)), listOf("#Səyahət", " dostlar ", "#səyahət"),
        )
        val before = repo.observeExpenses(jan).first().single()
        assertEquals(listOf("dostlar", "səyahət"), before.tags)

        val deleted = repo.delete(id)!!
        assertEquals(listOf("dostlar", "səyahət"), deleted.tags)
        assertEquals(emptyList<ExpenseWithTags>(), repo.observeExpenses(jan).first())
        assertEquals(0L, repo.observeSpent(jan).first())
        assertNull(repo.delete(id))

        val restoredId = repo.restore(deleted)
        assertEquals(id, restoredId)
        val after = repo.observeExpenses(jan).first().single()
        assertEquals(before, after)
        assertEquals(1_500L, repo.observeSpent(jan).first())
        assertEquals(1, TagRepository(db).observeExpensesForTag("#SƏYAHƏT").first().size)
    }

    @Test
    fun update_replacesTags() = runTest {
        val id = repo.addManual(1_000, CategoryIds.DIGER, null, millis(LocalDate.of(2026, 1, 3)), listOf("a", "b"))
        val e = repo.observeExpenses(jan).first().single().expense
        repo.update(e.copy(amountMinor = 2_000), listOf("c"))
        val after = repo.observeExpenses(jan).first().single()
        assertEquals(id, after.expense.id)
        assertEquals(2_000L, after.expense.amountMinor)
        assertEquals(listOf("c"), after.tags)
    }

    @Test
    fun setCategory_learnsMerchantRule() = runTest {
        val id = db.expenseDao().insert(
            Expense(
                amountMinor = 2_340, categoryId = CategoryIds.KATEQORIYASIZ, merchant = "Bravo Market #12",
                note = null, occurredAt = millis(LocalDate.of(2026, 1, 9)), source = ExpenseSource.WALLET,
                createdAt = now,
            ),
        )
        repo.setCategory(id, CategoryIds.ERZAQ)

        assertEquals(CategoryIds.ERZAQ, db.expenseDao().getById(id)!!.categoryId)
        assertEquals(CategoryIds.ERZAQ, db.merchantRuleDao().get("bravomarket12")!!.categoryId)

        // No merchant: category changes, no rule.
        val cashId = repo.addManual(100, CategoryIds.KATEQORIYASIZ, "x", millis(LocalDate.of(2026, 1, 9)), emptyList())
        repo.setCategory(cashId, CategoryIds.KAFE)
        assertEquals(CategoryIds.KAFE, db.expenseDao().getById(cashId)!!.categoryId)
        assertNull(db.merchantRuleDao().get(""))
    }

    @Test
    fun quickPicks_topFour() = runTest {
        val day = LocalDate.of(2026, 1, 10)
        suspend fun cash(note: String, amount: Long, cat: Long, d: LocalDate) =
            repo.addManual(amount, cat, note, millis(d), emptyList())
        repeat(3) { cash("Çörək", 120, CategoryIds.ERZAQ, day.plusDays(it.toLong())) }
        repeat(2) { cash("Metro", 50, CategoryIds.NEQLIYYAT, day) }
        repeat(2) { cash("Kofe", 450, CategoryIds.KAFE, day.plusDays(2)) } // ties with Metro, more recent
        cash("Su", 80, CategoryIds.ERZAQ, day.plusDays(3))
        cash("Aptek", 900, CategoryIds.SAGLAMLIQ, day)
        // Older than 30 days: ignored even though frequent.
        repeat(5) { cash("Köhnə", 10, CategoryIds.DIGER, LocalDate.of(2025, 11, 1)) }

        assertEquals(
            listOf(
                QuickPick("Çörək", 120, CategoryIds.ERZAQ),
                QuickPick("Kofe", 450, CategoryIds.KAFE),
                QuickPick("Metro", 50, CategoryIds.NEQLIYYAT),
                QuickPick("Su", 80, CategoryIds.ERZAQ),
            ),
            repo.quickPicks(),
        )
    }

    @Test
    fun quickPicks_ignoreNonExpenseKinds() = runTest {
        val day = LocalDate.of(2026, 1, 12)
        suspend fun row(merchant: String, kind: String) = db.expenseDao().insert(
            Expense(
                amountMinor = 700, categoryId = CategoryIds.ERZAQ, merchant = merchant, note = null,
                occurredAt = millis(day), source = ExpenseSource.BANK, createdAt = now, kind = kind,
            ),
        )
        repeat(3) { row("Maaş", app.xercizleyici.data.ExpenseKind.INCOMING) }
        repeat(3) { row("Kart köçürməsi", app.xercizleyici.data.ExpenseKind.OWN_TRANSFER) }
        row("Bravo", app.xercizleyici.data.ExpenseKind.EXPENSE)

        assertEquals(listOf(QuickPick("Bravo", 700, CategoryIds.ERZAQ)), repo.quickPicks())
    }

    @Test
    fun quickPicks_includeWalletByMerchant_excludeNeedsAzn() = runTest {
        val day = LocalDate.of(2026, 1, 12)
        suspend fun wallet(merchant: String, amount: Long, status: String = ExpenseStatus.OK) =
            db.expenseDao().insert(
                Expense(
                    amountMinor = amount, categoryId = CategoryIds.ERZAQ, merchant = merchant, note = null,
                    occurredAt = millis(day), source = ExpenseSource.WALLET, status = status, createdAt = now,
                ),
            )
        repeat(2) { wallet("Bravo", 2_340) }
        repeat(3) { wallet("Foreign Shop", 1_000, ExpenseStatus.NEEDS_AZN) }
        repo.addManual(120, CategoryIds.ERZAQ, "Çörək", millis(day.minusDays(1)), emptyList())
        repo.addManual(999, CategoryIds.DIGER, "  ", millis(day), emptyList()) // blank label: skipped

        assertEquals(
            listOf(
                QuickPick("Bravo", 2_340, CategoryIds.ERZAQ),
                QuickPick("Çörək", 120, CategoryIds.ERZAQ),
            ),
            repo.quickPicks(),
        )
    }

    @Test
    fun addFromWallet_triggersChangeHook() = runTest {
        var calls = 0
        repo.onExpensesChanged = { calls++ }
        val raw = app.xercizleyici.data.RawNotification(
            packageName = app.xercizleyici.capture.CapturedPackages.WALLET, notificationKey = "k", postTime = now,
            channelId = null, category = null, title = "Bravo", text = "23,40 ₼", bigText = null,
            subText = null, tickerText = null, capturedAt = now,
        )
        val id = db.rawNotificationDao().insert(raw)

        repo.addFromWallet(id, raw.copy(id = id))

        assertEquals(1, calls)
    }
}
