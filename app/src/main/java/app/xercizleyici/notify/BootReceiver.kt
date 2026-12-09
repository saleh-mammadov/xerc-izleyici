package app.xercizleyici.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.xercizleyici.capture.ListenerStatus
import app.xercizleyici.work.Scheduler

/** Re-schedules the background jobs after a reboot. Never throws. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        try {
            ListenerStatus.requestRebind(context)
            Scheduler.scheduleAll(context)
        } catch (e: Exception) {
            Log.w("BootReceiver", "Scheduling failed", e)
        }
    }
}
