package app.xercizleyici.ui.debts

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.DebtDirection
import app.xercizleyici.data.repo.DebtRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DebtsViewModelTest {
    private lateinit var db: AppDatabase
    private lateinit var vm: DebtsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        vm = DebtsViewModel(
            DebtRepository(db, now = { 5_000L }),
            today = { LocalDate.of(2026, 12, 6) },
            zone = ZoneOffset.UTC,
        )
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun awaitState(predicate: (DebtsUiState) -> Boolean): DebtsUiState =
        vm.state.first(predicate)

    @Test
    fun settle_movesOutOfOpen() = runTest {
        vm.add("Rəşad", 2_000, DebtDirection.LENT, LocalDate.of(2026, 12, 3), null)
        vm.add("Leyla", 700, DebtDirection.BORROWED, LocalDate.of(2026, 12, 4), "kofe")

        val lent = awaitState { it.open.size == 1 }
        assertEquals(DebtDirection.LENT, lent.tab)
        assertEquals("Rəşad", lent.open.single().person)
        assertTrue(lent.settled.isEmpty())
        assertEquals(LocalDate.of(2026, 12, 3).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli(), lent.open.single().occurredAt)

        vm.settle(lent.open.single().id)
        val after = awaitState { it.open.isEmpty() && it.settled.size == 1 }
        assertEquals("Rəşad", after.settled.single().person)
        assertEquals(5_000L, after.settled.single().settledAt)

        vm.selectTab(DebtDirection.BORROWED)
        val borrowed = awaitState { it.tab == DebtDirection.BORROWED && it.open.size == 1 }
        assertEquals("Leyla", borrowed.open.single().person)
        assertTrue(borrowed.settled.isEmpty())
    }

    @Test
    fun add_ignoresBlankPersonOrNonPositiveAmount() = runTest {
        assertEquals(false, vm.add(" ", 100, DebtDirection.LENT, LocalDate.of(2026, 12, 6), null))
        assertEquals(false, vm.add("Anar", 0, DebtDirection.LENT, LocalDate.of(2026, 12, 6), null))
        assertEquals(LocalDate.of(2026, 12, 6), vm.today())
    }
}
