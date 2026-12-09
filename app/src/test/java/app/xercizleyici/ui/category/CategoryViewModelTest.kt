package app.xercizleyici.ui.category

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.MerchantRule
import app.xercizleyici.data.repo.CategoryRepository
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.domain.DateRange
import app.xercizleyici.domain.MerchantKey
import app.xercizleyici.ui.nav.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CategoryViewModelTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private val zone = ZoneOffset.UTC
    private val month = DateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1))
    private val now = LocalDate.of(2026, 12, 6).atTime(18, 40).atZone(zone).toInstant().toEpochMilli()
    private val vms = mutableListOf<CategoryViewModel>()

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback)
            .allowMainThreadQueries()
            .build()
        CategoryRepository(db).ensureSeeded()
        expenses = ExpenseRepository(db, now = { now }, zone = zone)
    }

    @After
    fun tearDown() {
        vms.forEach { it.viewModelScope.cancel() }
        db.close()
        Dispatchers.resetMain()
    }

    private fun newVm(categoryId: Long, range: DateRange = month) =
        CategoryViewModel(categoryId, expenses, CategoryRepository(db), RoomMerchantRuleAccess(db), range = { range })
            .also { vms += it }

    private suspend fun insertWallet(merchant: String, category: Long, at: Long = now - 1000): Long =
        db.expenseDao().insert(
            Expense(
                amountMinor = 2_480, categoryId = category, merchant = merchant, note = null,
                occurredAt = at, source = ExpenseSource.WALLET, createdAt = now,
            ),
        )

    @Test
    fun swipeCategory_thenUndo_restoresCategoryAndRule() = runTest {
        // No rule before the change: undo removes the learnt rule.
        val id = insertWallet("Bravo Market", CategoryIds.ERZAQ)
        val vm = newVm(CategoryIds.ERZAQ)
        vm.state.first { it.items.size == 1 }
        vm.setCategory(id, CategoryIds.KAFE).join()
        val event = vm.events.first() as CategoryEvent.Recategorized
        assertEquals(CategoryIds.ERZAQ, event.change.previousCategoryId)
        val key = MerchantKey.normalize("Bravo Market")
        assertEquals(CategoryIds.KAFE, db.merchantRuleDao().get(key)?.categoryId)

        vm.undoCategory(event.change).join()
        assertEquals(CategoryIds.ERZAQ, db.expenseDao().getById(id)?.categoryId)
        assertNull(db.merchantRuleDao().get(key))
        vm.state.first { it.items.size == 1 }

        // An earlier rule comes back with its old category.
        db.merchantRuleDao().upsert(MerchantRule(key, CategoryIds.GEYIM))
        vm.setCategory(id, CategoryIds.KAFE).join()
        val second = vm.events.first() as CategoryEvent.Recategorized
        vm.undoCategory(second.change).join()
        assertEquals(CategoryIds.ERZAQ, db.expenseDao().getById(id)?.categoryId)
        assertEquals(CategoryIds.GEYIM, db.merchantRuleDao().get(key)?.categoryId)
    }

    @Test
    fun categoryRange_argumentUsed() = runTest {
        val week = DateRange(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 7))
        assertEquals("category/1?start=${week.start.toEpochDay()}&end=${week.endExclusive.toEpochDay()}", Routes.category(1, week))
        assertEquals("category/1", Routes.category(1))
        assertEquals(week, CategoryRanges.fromArgs(week.start.toEpochDay(), week.endExclusive.toEpochDay()))
        assertNull(CategoryRanges.fromArgs(-1, -1))
        assertNull(CategoryRanges.fromArgs(10, 5))

        expenses.addManual(100, CategoryIds.ERZAQ, "in", now - 1000, emptyList())
        val before = LocalDate.of(2026, 11, 20).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        expenses.addManual(900, CategoryIds.ERZAQ, "out", before, emptyList())
        val vm = newVm(CategoryIds.ERZAQ, week)
        val s = vm.state.first { !it.loading }
        assertEquals(week, s.range)
        assertEquals(listOf("in"), s.items.map { it.expense.note })
        assertEquals(100L, s.totalMinor)
    }

    @Test
    fun swipeDelete_thenUndo_restores() = runTest {
        val id = expenses.addManual(860, CategoryIds.ERZAQ, "Oba Market", now - 1000, listOf("ev", "bazar"))
        expenses.addManual(1_240, CategoryIds.ERZAQ, "Bazarstore", now - 2000, emptyList())
        val vm = newVm(CategoryIds.ERZAQ)
        val loaded = vm.state.first { it.items.size == 2 }
        assertEquals(2_100L, loaded.totalMinor)
        assertEquals("Ərzaq", loaded.category?.name)

        vm.delete(id).join()
        assertNull(db.expenseDao().getById(id))
        val afterDelete = vm.state.first { it.items.size == 1 }
        assertEquals(1_240L, afterDelete.totalMinor)

        vm.undo().join()
        val restored = vm.state.first { it.items.size == 2 }
        val item = restored.items.first { it.expense.id == id }
        assertEquals(860L, item.expense.amountMinor)
        assertEquals(listOf("bazar", "ev"), item.tags.sorted())
        assertEquals(2_100L, restored.totalMinor)
    }

    @Test
    fun swipeRight_setCategory_learnsAndMovesOut() = runTest {
        val id = insertWallet("Bravo Market", CategoryIds.ERZAQ)
        val vm = newVm(CategoryIds.ERZAQ)
        vm.state.first { it.items.size == 1 }
        vm.setCategory(id, CategoryIds.KAFE).join()
        vm.state.first { it.items.isEmpty() }
        assertEquals(CategoryIds.KAFE, db.expenseDao().getById(id)?.categoryId)
        assertEquals(CategoryIds.KAFE, db.merchantRuleDao().get(MerchantKey.normalize("Bravo Market"))?.categoryId)
    }

    @Test
    fun uncategorised_listsOnlyExpenseRows_andTotalUsesShare() = runTest {
        fun row(kind: String, amount: Long, share: Long? = null) = Expense(
            amountMinor = amount, categoryId = CategoryIds.KATEQORIYASIZ, merchant = null, note = null,
            occurredAt = now - 1000, source = ExpenseSource.BANK, createdAt = now, kind = kind, myShareMinor = share,
        )
        db.expenseDao().insert(row(app.xercizleyici.data.ExpenseKind.INCOMING, 50_000))
        db.expenseDao().insert(row(app.xercizleyici.data.ExpenseKind.OWN_TRANSFER, 20_000))
        val split = db.expenseDao().insert(row(app.xercizleyici.data.ExpenseKind.EXPENSE, 6_000, share = 2_000))
        val vm = newVm(CategoryIds.KATEQORIYASIZ)
        val state = vm.state.first { !it.loading && it.items.isNotEmpty() }
        assertEquals(listOf(split), state.items.map { it.expense.id })
        assertEquals(2_000L, state.totalMinor)
    }
}
