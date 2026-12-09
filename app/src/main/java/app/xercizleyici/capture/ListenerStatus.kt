package app.xercizleyici.capture

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat

object ListenerStatus {
    private const val TAG = "ListenerStatus"
    const val LISTENER_CLASS_NAME = "app.xercizleyici.capture.WalletListenerService"

    fun isListenerEnabled(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun settingsIntent(): Intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    /** Written by [WalletListenerService]; readable over adb: shared_prefs/listener_state.xml. */
    const val PREFS_LISTENER_STATE = "listener_state"
    const val KEY_LAST_CONNECTED = "last_connected"
    const val KEY_LAST_DISCONNECTED = "last_disconnected"

    /** Test seam: replaces the platform rebind call. */
    @Volatile
    internal var rebindAction: ((Context) -> Unit)? = null

    /**
     * In-process flag: true between onListenerConnected and onListenerDisconnected. A fresh process
     * (after an update or kill, when no disconnect callback runs) starts false, so the watchdog rebinds.
     * The prefs timestamps are diagnostics only.
     */
    @Volatile
    internal var listenerBound: Boolean = false

    fun isConnected(@Suppress("UNUSED_PARAMETER") context: Context): Boolean = listenerBound

    /** Asks the system to rebind when access is granted but the service is not connected. Never throws. */
    fun healIfNeeded(context: Context): Boolean {
        if (!isListenerEnabled(context) || isConnected(context)) return false
        requestRebind(context)
        return true
    }

    fun requestRebind(context: Context) {
        try {
            rebindAction?.let { it(context); return }
            NotificationListenerService.requestRebind(
                ComponentName(context.packageName, LISTENER_CLASS_NAME),
            )
        } catch (e: Exception) {
            Log.w(TAG, "requestRebind failed", e)
        }
    }
}
