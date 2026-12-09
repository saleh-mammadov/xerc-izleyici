package app.xercizleyici.notify

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.xercizleyici.R

/** Posts notifications without ever crashing: the permission can be missing on API 33+. */
object Notifier {
    private const val TAG = "Notifier"

    const val ID_ALERT_80 = 1001
    const val ID_ALERT_100 = 1002
    const val ID_SUMMARY = 1003
    const val ID_EVENING = 1004
    const val ID_SUBSCRIPTION_BASE = 2000

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun activityIntent(context: Context, intent: Intent, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Returns false when nothing was posted (no permission or an error). */
    fun post(
        context: Context,
        channel: String,
        id: Int,
        title: String,
        text: String,
        contentIntent: PendingIntent? = null,
        actions: List<NotificationCompat.Action> = emptyList(),
        color: Int? = null,
        deleteIntent: PendingIntent? = null,
    ): Boolean {
        if (!canPost(context)) return false
        return try {
            val builder = NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_tile_cash)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            if (contentIntent != null) builder.setContentIntent(contentIntent)
            if (color != null) builder.setColor(color)
            if (deleteIntent != null) builder.setDeleteIntent(deleteIntent)
            actions.forEach { builder.addAction(it) }
            NotificationManagerCompat.from(context).notify(id, builder.build())
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification not posted", e)
            false
        } catch (e: Exception) {
            Log.w(TAG, "Notification failed", e)
            false
        }
    }
}
