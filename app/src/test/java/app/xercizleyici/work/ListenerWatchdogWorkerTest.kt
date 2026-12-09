package app.xercizleyici.work

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.capture.ListenerStatus
import app.xercizleyici.notify.ListenerWarning
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ListenerWatchdogWorkerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var rebinds = 0

    @Before
    fun setUp() {
        ListenerStatus.rebindAction = { rebinds++ }
        context.getSharedPreferences(ListenerWatchdogWorker.PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        ListenerWarning.poster = { _, _, _ -> true }
        ListenerWarning.onboardingDone = { true }
        ListenerWatchdogWorker.wait = {}
    }

    @After
    fun tearDown() {
        ListenerStatus.rebindAction = null
        ListenerStatus.listenerBound = false
        ListenerWarning.poster = null
        ListenerWarning.onboardingDone = null
        ListenerWatchdogWorker.wait = { Thread.sleep(it) }
    }

    private fun enable(enabled: Boolean) {
        Settings.Secure.putString(
            context.contentResolver,
            "enabled_notification_listeners",
            if (enabled) "app.xercizleyici/app.xercizleyici.capture.WalletListenerService" else "",
        )
    }

    private fun state(connected: Long, disconnected: Long, bound: Boolean = connected > disconnected) {
        ListenerStatus.listenerBound = bound
        context.getSharedPreferences(ListenerStatus.PREFS_LISTENER_STATE, Context.MODE_PRIVATE).edit()
            .clear()
            .putLong(ListenerStatus.KEY_LAST_CONNECTED, connected)
            .putLong(ListenerStatus.KEY_LAST_DISCONNECTED, disconnected)
            .commit()
    }

    @Test
    fun watchdog_rebindsWhenEnabledAndDisconnected() {
        enable(true)
        state(connected = 1_000L, disconnected = 2_000L)
        ListenerWatchdogWorker.run(context)
        assertEquals(1, rebinds)
    }

    @Test
    fun watchdog_noopWhenConnected() {
        enable(true)
        state(connected = 2_000L, disconnected = 1_000L)
        ListenerWatchdogWorker.run(context)
        assertEquals(0, rebinds)
    }

    @Test
    fun watchdog_rebindsAfterProcessDeathEvenIfPrefsSayConnected() {
        enable(true)
        state(connected = 2_000L, disconnected = 1_000L, bound = false)
        ListenerWatchdogWorker.run(context)
        assertEquals(1, rebinds)
    }

    @Test
    fun watchdog_noopWhenPermissionMissing() {
        enable(false)
        state(connected = 1_000L, disconnected = 2_000L)
        ListenerWatchdogWorker.run(context)
        assertEquals(0, rebinds)
    }

    @Test
    fun watchdog_accessOff_reportsAccessOff() {
        enable(false)
        state(connected = 1_000L, disconnected = 2_000L)
        assertEquals(ListenerHealth.ACCESS_OFF, ListenerWatchdogWorker.run(context))
    }

    @Test
    fun watchdog_connected_reportsOk() {
        enable(true)
        state(connected = 2_000L, disconnected = 1_000L)
        assertEquals(ListenerHealth.OK, ListenerWatchdogWorker.run(context))
    }

    @Test
    fun watchdog_stuckOnlyAfterSecondRun() {
        enable(true)
        state(connected = 1_000L, disconnected = 2_000L)
        assertEquals(ListenerHealth.OK, ListenerWatchdogWorker.run(context))
        assertEquals(ListenerHealth.STUCK, ListenerWatchdogWorker.run(context))
        assertEquals(2, rebinds)
        // Recovery clears the pending flag: a later single miss is not STUCK.
        state(connected = 3_000L, disconnected = 2_000L)
        assertEquals(ListenerHealth.OK, ListenerWatchdogWorker.run(context))
        state(connected = 1_000L, disconnected = 2_000L)
        assertEquals(ListenerHealth.OK, ListenerWatchdogWorker.run(context))
    }

    @Test
    fun watchdog_rebindWithinWait_isOk() {
        enable(true)
        state(connected = 1_000L, disconnected = 2_000L)
        // Pending from a previous run; the system rebinds while the worker waits.
        assertEquals(ListenerHealth.OK, ListenerWatchdogWorker.run(context))
        ListenerWatchdogWorker.wait = { state(connected = 3_000L, disconnected = 2_000L) }
        assertEquals(ListenerHealth.OK, ListenerWatchdogWorker.run(context))
        // Pending was cleared: a later single miss is still not STUCK.
        ListenerWatchdogWorker.wait = {}
        state(connected = 1_000L, disconnected = 2_000L)
        assertEquals(ListenerHealth.OK, ListenerWatchdogWorker.run(context))
    }
}
