package app.xercizleyici.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsStoreTest {
    @Test
    fun settingsStore_defaultsAndUpdate() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsStore(context)

        assertEquals(AppSettings(), store.current())
        assertEquals(AppSettings(), store.settings.first())

        val changed = AppSettings(
            onboardingDone = true,
            periodStartDay = 10,
            pendingPeriodStartDay = 15,
            budgetAlertsEnabled = false,
            subscriptionReminderEnabled = false,
            monthSummaryEnabled = false,
            eveningReminderEnabled = false,
            eveningReminderMinutes = 1200,
            walletExpenseNotificationsEnabled = false,
            biometricLockEnabled = true,
            backupFolderUri = "content://tree/backup",
            lastBackupAt = 1_700_000_000_000L,
            lastBackupFailed = true,
            budgetAlert80PeriodStart = 1_699_000_000_000L,
            budgetAlert100PeriodStart = 1_699_500_000_000L,
            setupStepsSkipped = setOf(1, 3),
            autoDetectBanks = false,
            manualBankPick = false,
            backgroundStepSeen = true,
        )
        store.update { changed }
        assertEquals(changed, store.current())
        assertEquals(changed, store.settings.first())

        // Clearing nullable values removes them again.
        store.update {
            it.copy(
                pendingPeriodStartDay = null,
                backupFolderUri = null,
                lastBackupAt = null,
                budgetAlert80PeriodStart = null,
                budgetAlert100PeriodStart = null,
                setupStepsSkipped = emptySet(),
            )
        }
        val cleared = store.current()
        assertEquals(null, cleared.pendingPeriodStartDay)
        assertEquals(null, cleared.backupFolderUri)
        assertEquals(null, cleared.lastBackupAt)
        assertEquals(null, cleared.budgetAlert80PeriodStart)
        assertEquals(null, cleared.budgetAlert100PeriodStart)
        assertEquals(emptySet<Int>(), cleared.setupStepsSkipped)
        assertEquals(10, cleared.periodStartDay)
        assertEquals(true, cleared.onboardingDone)
    }

    @Test
    fun settings_bankTogglesDefaultTrueAndPersist() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsStore(context)

        assertEquals(true, store.current().autoDetectBanks)
        assertEquals(true, store.current().manualBankPick)

        store.update { it.copy(autoDetectBanks = false) }
        assertEquals(false, store.current().autoDetectBanks)
        assertEquals(true, store.current().manualBankPick)

        store.update { it.copy(manualBankPick = false) }
        assertEquals(false, store.current().autoDetectBanks)
        assertEquals(false, store.current().manualBankPick)
    }
}
