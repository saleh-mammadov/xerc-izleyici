package app.xercizleyici.ui.tag

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.ExpenseStatus
import app.xercizleyici.data.repo.CategoryRepository
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.data.repo.TagRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TagViewModelTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun total_excludesNeedsAzn_andListsNewestFirst() = runTest {
        val categories = CategoryRepository(db).also { it.ensureSeeded() }
        val expenses = ExpenseRepository(db, now = { 1L }, zone = ZoneOffset.UTC)
        expenses.addManual(14_500, CategoryIds.NEQLIYYAT, "AZAL Bilet", 1_000, listOf("#Səyahət"))
        val later = expenses.addManual(3_280, CategoryIds.DIGER, null, 2_000, listOf("səyahət"))
        val pending = expenses.addManual(999, CategoryIds.DIGER, "Hotel", 3_000, listOf("səyahət"))
        db.expenseDao().getById(pending)!!.let { db.expenseDao().update(it.copy(status = ExpenseStatus.NEEDS_AZN)) }
        expenses.addManual(500, CategoryIds.KAFE, null, 4_000, listOf("iş"))

        val vm = TagViewModel("#səyahət", TagRepository(db), categories, ZoneOffset.UTC)
        val state = vm.state.first { it.loaded && it.count == 3 }

        assertEquals("səyahət", state.name)
        assertEquals(17_780L, state.totalMinor)
        assertEquals(listOf(pending, later), state.rows.take(2).map { it.expenseId })
        assertEquals("Digər", state.rows[1].categoryName)
        assertEquals("AZAL Bilet", state.rows[2].label)
    }

    @Test
    fun nonExpenseRowsAreHidden_andSplitCountsShare() = runTest {
        val categories = CategoryRepository(db).also { it.ensureSeeded() }
        val expenses = ExpenseRepository(db, now = { 1L }, zone = ZoneOffset.UTC)
        val split = expenses.addManual(6_000, CategoryIds.DIGER, "Restoran", 1_000, listOf("iş"))
        expenses.split(split, 2_000, null)
        val transfer = expenses.addManual(20_000, CategoryIds.DIGER, null, 2_000, listOf("iş"))
        expenses.setKind(transfer, app.xercizleyici.data.ExpenseKind.OWN_TRANSFER)

        val vm = TagViewModel("iş", TagRepository(db), categories, ZoneOffset.UTC)
        val state = vm.state.first { it.loaded && it.count >= 1 }

        assertEquals(listOf(split), state.rows.map { it.expenseId })
        assertEquals(2_000L, state.totalMinor)
    }
}
