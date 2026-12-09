package app.xercizleyici.ui.setup

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.annotation.SuppressLint
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import app.xercizleyici.capture.ListenerStatus

/** What each setup step asks for and how to check it. */
internal object SetupPermissions {
    fun isGranted(context: Context, step: Int): Boolean = try {
        when (step) {
            1 -> ListenerStatus.isListenerEnabled(context)
            2 -> context.getSystemService(PowerManager::class.java)
                ?.isIgnoringBatteryOptimizations(context.packageName) == true
            // Step 4 cannot be detected; the screen tracks whether the settings page was opened.
            4 -> false
            else -> notificationsGranted(context)
        }
    } catch (_: Exception) {
        false
    }

    fun notificationsGranted(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

    /** Battery exemption request for this app; [batteryFallbackIntent] when the device has no such screen. */
    // Required by spec 7.8 / 7.12e.1: the Wallet listener must survive Doze and Samsung "Sleeping apps".
    @SuppressLint("BatteryLife")
    fun batteryRequestIntent(context: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:${context.packageName}".toUri())

    fun batteryFallbackIntent(): Intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    /** App notification settings (API < 33 has no runtime permission). */
    fun appNotificationSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
}
