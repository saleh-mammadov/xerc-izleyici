package app.xercizleyici.ui.banks

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.SourceState
import app.xercizleyici.data.repo.SourceRepository
import app.xercizleyici.settings.AppSettings
import app.xercizleyici.settings.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BanksViewModelTest {
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsStore
    private lateinit var sources: SourceRepository
    private val installed = listOf(
        AppEntry("com.bank.unibank", "Unibank"),
        AppEntry("com.m10", "m10"),
    )

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsStore(context)
        settings.update { AppSettings() }
        sources = SourceRepository(db)
        sources.setState("com.m10", SourceState.ALLOWED, "m10")
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun vm() = BanksViewModel(sources, settings) { installed }

    private suspend fun BanksViewModel.await(pred: (BanksUiState) -> Boolean): BanksUiState =
        withContext(Dispatchers.Default.limitedParallelism(1)) {
            withTimeout(5_000) { state.filter { it.loaded && pred(it) }.first() }
        }

    @Test
    fun manualPickOff_hidesOthers() = runTest {
        val vm = vm()
        val on = vm.await { it.manualPick }
        assertEquals(listOf("com.bank.unibank"), on.others.map { it.pkg })
        assertEquals(listOf("com.m10"), on.reading.map { it.pkg })

        vm.setManualPick(false)
        val off = vm.await { !it.manualPick }
        assertTrue(off.others.isEmpty())
        // Already-read apps stay visible.
        assertEquals(listOf("com.m10"), off.reading.map { it.pkg })
    }

    @Test
    fun toggleOff_movesToDenied_staysInReading() = runTest {
        val vm = vm()
        vm.toggleApp("com.m10", "m10", false)
        val s = vm.await { st -> st.reading.any { it.pkg == "com.m10" && !it.allowed } }
        assertEquals(SourceState.DENIED, sources.state("com.m10"))
        assertFalse(s.others.any { it.pkg == "com.m10" })

        // An app from "others" turned on moves into reading as ALLOWED.
        vm.toggleApp("com.bank.unibank", "Unibank", true)
        val s2 = vm.await { st -> st.reading.any { it.pkg == "com.bank.unibank" && it.allowed } }
        assertEquals(SourceState.ALLOWED, sources.state("com.bank.unibank"))
        assertTrue(s2.others.isEmpty())
    }

    @Test
    fun addCard_rejectsNonFourDigits() = runTest {
        val vm = vm()
        val before = sources.ownCards()
        for (bad in listOf("", "123", "12345", "12a4", "١٢٣٤", " 123")) {
            assertFalse("'$bad'", vm.addCard(bad))
        }
        assertEquals(before, sources.ownCards())
    }

    @Test
    fun addCard_valid() = runTest {
        val vm = vm()
        assertTrue(vm.addCard("9876"))
        val s = vm.await { st -> st.cards.any { it.last4 == "9876" } }
        val card = s.cards.first { it.last4 == "9876" }
        assertEquals(null, card.bankLabel)
        assertFalse(card.auto)

        vm.removeCard("9876")
        vm.await { st -> st.cards.none { it.last4 == "9876" } }
        assertFalse(sources.ownCards().contains("9876"))
    }

    @Test
    fun autoDetect_persists() = runTest {
        val vm = vm()
        vm.setAutoDetect(false)
        vm.await { !it.autoDetect }
        assertFalse(settings.current().autoDetectBanks)
    }
}
