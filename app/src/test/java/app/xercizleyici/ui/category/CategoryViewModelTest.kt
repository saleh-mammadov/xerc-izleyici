package app.xercizleyici.ui.category

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.repo.CategoryRepository
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.domain.DateRange
import app.xercizleyici.domain.MerchantKey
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

    private fun newVm(categoryId: Long) =
        CategoryViewModel(categoryId, expenses, CategoryRepository(db), range = { month }).also { vms += it }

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
        val id = db.expenseDao().insert(
            Expense(
                amountMinor = 2_480, categoryId = CategoryIds.ERZAQ, merchant = "Bravo Market", note = null,
                occurredAt = now - 1000, source = ExpenseSource.WALLET, createdAt = now,
            ),
        )
        val vm = newVm(CategoryIds.ERZAQ)
        vm.state.first { it.items.size == 1 }
        vm.setCategory(id, CategoryIds.KAFE).join()
        vm.state.first { it.items.isEmpty() }
        assertEquals(CategoryIds.KAFE, db.expenseDao().getById(id)?.categoryId)
        assertEquals(CategoryIds.KAFE, db.merchantRuleDao().get(MerchantKey.normalize("Bravo Market"))?.categoryId)
    }
}
