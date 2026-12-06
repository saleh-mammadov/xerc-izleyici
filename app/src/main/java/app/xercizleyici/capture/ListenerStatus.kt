package app.xercizleyici.capture

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat

object ListenerStatus {
    const val LISTENER_CLASS_NAME = "app.xercizleyici.capture.WalletListenerService"

    fun isListenerEnabled(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun settingsIntent(): Intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    fun requestRebind(context: Context) {
        NotificationListenerService.requestRebind(
            ComponentName(context.packageName, LISTENER_CLASS_NAME),
        )
    }
}
