package app.xercizleyici.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.xercizleyici.capture.ListenerStatus
import app.xercizleyici.work.Scheduler

/** After an app update the system may leave the notification listener unbound; ask it to rebind. Never throws. */
class PackageReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        try {
            ListenerStatus.requestRebind(context)
            Scheduler.scheduleAll(context)
        } catch (e: Exception) {
            Log.w("PackageReplaced", "Rebind/scheduling failed", e)
        }
    }
}
