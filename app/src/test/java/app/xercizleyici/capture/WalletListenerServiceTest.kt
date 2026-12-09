package app.xercizleyici.capture

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.graph
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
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

    @Test
    fun listener_askWritesNothing() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        shadowOf(app as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val service = Robolectric.setupService(WalletListenerService::class.java)

        service.onNotificationPosted(sbn(app, "com.whatsapp", "k1", "Ali", "Kart ****1234 Məbləğ: 50 ₼"))

        val nm = app.getSystemService(NotificationManager::class.java)
        waitUntil { shadowOf(nm).allNotifications.isNotEmpty() }
        val posted = shadowOf(nm).allNotifications
        assertEquals(1, posted.size)
        assertEquals("new_bank", posted[0].channelId)
        assertEquals(0, runBlocking { app.graph.db.rawNotificationDao().count() })
        PendingBankQuestions.drop("com.whatsapp")
    }

    @Test
    fun listener_allowedBankStored() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val service = Robolectric.setupService(WalletListenerService::class.java)

        service.onNotificationPosted(sbn(app, "com.ftfarm.leo", "k2", "Leobank", "Kart ****5504 Məbləğ: 12 ₼"))

        waitUntil { runBlocking { app.graph.db.rawNotificationDao().count() } == 1 }
        assertEquals(1, runBlocking { app.graph.db.rawNotificationDao().count() })
    }

    private fun waitUntil(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!condition() && System.currentTimeMillis() < end) Thread.sleep(50)
    }

    @Suppress("DEPRECATION")
    private fun sbn(ctx: Context, pkg: String, key: String, title: String, text: String): StatusBarNotification {
        val n = Notification.Builder(ctx, "c").setContentTitle(title).setContentText(text).build()
        val ctor = StatusBarNotification::class.java.declaredConstructors.first {
            it.parameterCount == 10 && it.parameterTypes[6] == Notification::class.java
        }
        ctor.isAccessible = true
        val sb = ctor.newInstance(
            pkg, pkg, 1, key, 1000, 1, n, Process.myUserHandle(), null, System.currentTimeMillis(),
        ) as StatusBarNotification
        return sb
    }
}
