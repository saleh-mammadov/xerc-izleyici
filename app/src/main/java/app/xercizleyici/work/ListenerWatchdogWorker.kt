package app.xercizleyici.work

import android.content.Context
import android.util.Log
import androidx.work.Worker
import androidx.work.WorkerParameters
import app.xercizleyici.capture.ListenerStatus

/** Every 15 minutes: if notification access is granted but the listener is unbound, ask for a rebind. */
class ListenerWatchdogWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        run(applicationContext)
        return Result.success()
    }

    companion object {
        /** Never throws. */
        fun run(context: Context): Boolean = try {
            ListenerStatus.healIfNeeded(context)
        } catch (e: Exception) {
            Log.w("ListenerWatchdog", "Heal failed", e)
            false
        }
    }
}
