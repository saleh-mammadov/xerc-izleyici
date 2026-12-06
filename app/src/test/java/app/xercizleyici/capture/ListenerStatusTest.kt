package app.xercizleyici.capture

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ListenerStatusTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun isListenerEnabled_falseWhenNotListed() {
        assertFalse(ListenerStatus.isListenerEnabled(context))
    }

    @Test
    fun isListenerEnabled_trueWhenListed() {
        Settings.Secure.putString(
            context.contentResolver,
            "enabled_notification_listeners",
            "app.xercizleyici/app.xercizleyici.capture.WalletListenerService",
        )
        assertTrue(ListenerStatus.isListenerEnabled(context))
    }

    @Test
    fun settingsIntent_action() {
        assertEquals(
            Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
            ListenerStatus.settingsIntent().action,
        )
    }

    @Test
    fun requestRebind_doesNotThrow() {
        ListenerStatus.requestRebind(context)
    }
}
