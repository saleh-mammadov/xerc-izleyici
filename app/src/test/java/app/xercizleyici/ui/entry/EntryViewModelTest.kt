package app.xercizleyici.ui.entry

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.repo.CategoryRepository
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.data.repo.ExpenseWithTags
import app.xercizleyici.data.repo.TagRepository
import app.xercizleyici.domain.DateRange
import app.xercizleyici.domain.QuickPick
import app.xercizleyici.ui.category.RoomMerchantRuleAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EntryViewModelTest {
    private lateinit var db: AppDatabase
    private lateinit var expenses: ExpenseRepository
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 6)
    private val now = today.atTime(18, 40).atZone(zone).toInstant().toEpochMilli()
    private val month = DateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1))
    private val vms = mutableListOf<EntryViewModel>()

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

    private fun newVm(expenseId: Long? = null) = EntryViewModel(
        expenses = expenses,
        categories = CategoryRepository(db),
        rules = RoomMerchantRuleAccess(db),
        tags = TagRepository(db),
        loadExpense = { id -> loadExpense(id) },
        expenseId = expenseId,
        now = { now },
        zone = zone,
    ).also { vms += it }

    private suspend fun loadExpense(id: Long): ExpenseWithTags? {
        val e = db.expenseDao().getById(id) ?: return null
        return ExpenseWithTags(e, db.tagDao().tagsForExpense(id).map { it.name })
    }

    private suspend fun allExpenses() = expenses.observeExpenses(month).first()

    @Test
    fun save_validExpression_addsExpense() = runTest {
        val vm = newVm()
        vm.state.first { it.categories.isNotEmpty() }
        "12+3,5".forEach(vm::onKey)
        assertEquals(1_550L, vm.state.value.resultMinor)
        vm.selectCategory(CategoryIds.KAFE)
        vm.setNote("  Kofe  ")
        vm.setTagInput("ev ")
        vm.save().join()

        val saved = allExpenses()
        assertEquals(1, saved.size)
        val e = saved.single().expense
        assertEquals(1_550L, e.amountMinor)
        assertEquals(CategoryIds.KAFE, e.categoryId)
        assertEquals("Kofe", e.note)
        assertEquals(ExpenseSource.CASH, e.source)
        assertEquals(now, e.occurredAt)
        assertEquals(listOf("ev"), saved.single().tags)
        assertTrue(vm.state.value.saved)
    }

    @Test
    fun save_yesterday_usesPreviousDay() = runTest {
        val vm = newVm()
        vm.state.first { it.categories.isNotEmpty() }
        "5".forEach(vm::onKey)
        vm.chooseYesterday()
        vm.save().join()
        val e = allExpenses().single().expense
        assertEquals(now - 24L * 60 * 60 * 1000, e.occurredAt)
    }

    @Test
    fun save_invalid_showsError() = runTest {
        val vm = newVm()
        vm.state.first { it.categories.isNotEmpty() }
        "5-7".forEach(vm::onKey)
        assertFalse(vm.state.value.canSave)
        assertTrue(vm.state.value.amountInvalid)
        vm.save().join()
        assertTrue(vm.state.value.showError)
        assertFalse(vm.state.value.saved)

        vm.onClear()
        vm.save().join()
        assertTrue(vm.state.value.showError)
        assertTrue(allExpenses().isEmpty())
    }

    @Test
    fun quickPick_savesImmediately() = runTest {
        val vm = newVm()
        vm.quickPick(QuickPick("Metro", 60, CategoryIds.NEQLIYYAT)).join()
        val e = allExpenses().single().expense
        assertEquals(60L, e.amountMinor)
        assertEquals(CategoryIds.NEQLIYYAT, e.categoryId)
        assertEquals("Metro", e.note)
        assertEquals(now, e.occurredAt)
        assertTrue(vm.state.value.saved)
    }

    @Test
    fun keypad_ignoresThirdDecimalAndDoubleOperator() = runTest {
        val vm = newVm()
        "1,234".forEach(vm::onKey)
        assertEquals("1,23", vm.state.value.expression)
        "+-".forEach(vm::onKey)
        assertEquals("1,23-", vm.state.value.expression)
        assertNull(vm.state.value.resultMinor)
        vm.onBackspace()
        assertEquals(123L, vm.state.value.resultMinor)
    }

    @Test
    fun categories_lastUsedFirst() = runTest {
        expenses.addManual(100, CategoryIds.GEYIM, null, now - 1000, emptyList())
        val vm = newVm()
        val s = vm.state.first { it.categories.isNotEmpty() }
        assertEquals(CategoryIds.GEYIM, s.categories.first().id)
        assertEquals(CategoryIds.GEYIM, s.selectedCategoryId)
    }

    @Test
    fun editMode_prefillsAndUpdates() = runTest {
        val id = expenses.addManual(2_480, CategoryIds.ERZAQ, "Bazar", now - 3_600_000, listOf("ev"))
        val vm = newVm(id)
        val s = vm.state.first { !it.loading }
        assertTrue(s.isEdit)
        assertEquals("24,80", s.expression)
        assertEquals(CategoryIds.ERZAQ, s.selectedCategoryId)
        assertEquals("Bazar", s.note)
        assertEquals(listOf("ev"), s.tags)

        vm.setExpression("30")
        vm.selectCategory(CategoryIds.KAFE)
        vm.save().join()
        val saved = allExpenses().single()
        assertEquals(id, saved.expense.id)
        assertEquals(3_000L, saved.expense.amountMinor)
        assertEquals(CategoryIds.KAFE, saved.expense.categoryId)
        assertEquals(now - 3_600_000, saved.expense.occurredAt)
        assertEquals(listOf("ev"), saved.tags)
    }

    @Test
    fun split_thenSaveEdit_keepsShare() = runTest {
        val id = expenses.addManual(2_000, CategoryIds.ERZAQ, "Bazar", now - 1000, emptyList())
        val vm = newVm(id)
        vm.state.first { !it.loading }
        vm.setNote("yeni qeyd")
        assertTrue(expenses.split(id, 800, null))
        vm.refreshOriginal().join()
        vm.save().join()
        val saved = allExpenses().single().expense
        assertEquals(800L, saved.myShareMinor)
        assertEquals("yeni qeyd", saved.note)
    }

    @Test
    fun editAmountBelowShare_clearsShare() = runTest {
        val id = expenses.addManual(2_000, CategoryIds.ERZAQ, null, now - 1000, emptyList())
        expenses.split(id, 800, null)
        val vm = newVm(id)
        vm.state.first { !it.loading }
        vm.setExpression("8")
        vm.save().join()
        assertEquals(null, allExpenses().single().expense.myShareMinor)
    }

    @Test
    fun editAmountAboveShare_keepsShare() = runTest {
        val id = expenses.addManual(2_000, CategoryIds.ERZAQ, null, now - 1000, emptyList())
        expenses.split(id, 800, null)
        val vm = newVm(id)
        vm.state.first { !it.loading }
        vm.setExpression("30")
        vm.save().join()
        val e = allExpenses().single().expense
        assertEquals(3_000L, e.amountMinor)
        assertEquals(800L, e.myShareMinor)
    }

    @Test
    fun editPrefill_thousands() = runTest {
        val id = expenses.addManual(123_450, CategoryIds.GEYIM, null, now - 1000, emptyList())
        val vm = newVm(id)
        val s = vm.state.first { !it.loading }
        assertEquals("1234,50", s.expression)
        assertEquals(123_450L, s.resultMinor)
        assertTrue(s.canSave)
    }

    @Test
    fun editCategoryChange_reportsPreviousForUndo() = runTest {
        val id = expenses.addManual(500, CategoryIds.ERZAQ, null, now - 1000, emptyList())
        val vm = newVm(id)
        vm.state.first { !it.loading }
        vm.selectCategory(CategoryIds.KAFE)
        vm.save().join()
        val change = vm.state.value.categoryChange
        assertEquals(id, change?.expenseId)
        assertEquals(CategoryIds.ERZAQ, change?.previousCategoryId)

        val untouched = expenses.addManual(700, CategoryIds.ERZAQ, null, now - 2000, emptyList())
        val vm2 = newVm(untouched)
        vm2.state.first { !it.loading }
        vm2.setExpression("8")
        vm2.save().join()
        assertNull(vm2.state.value.categoryChange)
    }

    @Test
    fun saveRightAfterSplit_waitsForPendingRefresh() = runTest {
        val id = expenses.addManual(2_000, CategoryIds.ERZAQ, "Bazar", now - 1000, emptyList())
        var gate: CompletableDeferred<Unit>? = null
        val vm = EntryViewModel(
            expenses = expenses,
            categories = CategoryRepository(db),
            rules = RoomMerchantRuleAccess(db),
            tags = TagRepository(db),
            loadExpense = { eid -> gate?.await(); loadExpense(eid) },
            expenseId = id,
            now = { now },
            zone = zone,
        ).also { vms += it }
        vm.state.first { !it.loading }
        vm.setNote("yeni qeyd")
        assertTrue(expenses.split(id, 800, null))

        gate = CompletableDeferred()
        vm.refreshOriginal()
        val save = vm.save() // tapped before the refresh finished
        gate.complete(Unit)
        save.join()

        val saved = allExpenses().single().expense
        assertEquals(800L, saved.myShareMinor)
        assertEquals("yeni qeyd", saved.note)
    }
}
