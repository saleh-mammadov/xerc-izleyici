package app.xercizleyici.capture

import android.content.Context
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WalletListenerServiceTest {

    @Test
    fun connectAndDisconnect_recordTimestamps() {
        val service = Robolectric.setupService(WalletListenerService::class.java)

        service.onListenerConnected()
        service.onListenerDisconnected()

        val prefs = service.getSharedPreferences("listener_state", Context.MODE_PRIVATE)
        assertTrue(prefs.getLong("last_connected", 0L) > 0L)
        assertTrue(prefs.getLong("last_disconnected", 0L) > 0L)
    }
}
