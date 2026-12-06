package app.xercizleyici.capture

import android.app.Notification
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import app.xercizleyici.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class WalletListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        try {
            if (sbn == null) return
            val notification = sbn.notification ?: return
            val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
            if (!CapturedPackages.shouldCapture(sbn.packageName, isOngoing)) return
            val raw = NotificationExtractor.extract(
                packageName = sbn.packageName,
                key = sbn.key,
                postTime = sbn.postTime,
                channelId = notification.channelId,
                category = notification.category,
                extras = notification.extras ?: Bundle(),
                tickerText = notification.tickerText,
                now = System.currentTimeMillis(),
            )
            val dao = AppDatabase.get(applicationContext).rawNotificationDao()
            scope.launch {
                try {
                    dao.insert(raw)
                } catch (e: Exception) {
                    Log.w(TAG, "insert failed", e)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "onNotificationPosted failed", e)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "WalletListener"
    }
}
