package app.xercizleyici.work

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.capture.ListenerStatus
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
    }

    @After
    fun tearDown() {
        ListenerStatus.rebindAction = null
        ListenerStatus.listenerBound = false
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
}
