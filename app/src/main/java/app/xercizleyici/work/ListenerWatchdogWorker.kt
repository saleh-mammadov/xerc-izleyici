package app.xercizleyici.work

import android.content.Context
import android.util.Log
import androidx.work.Worker
import androidx.work.WorkerParameters
import app.xercizleyici.capture.ListenerStatus
import app.xercizleyici.notify.ListenerWarning

enum class ListenerHealth { OK, ACCESS_OFF, STUCK }

/**
 * Every 15 minutes: if notification access is granted but the listener is unbound, ask for a rebind;
 * warn when access is off, or when the listener is still unbound on the run after a rebind attempt.
 */
class ListenerWatchdogWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        run(applicationContext)
        return Result.success()
    }

    companion object {
        const val PREFS = "listener_watchdog"
        private const val KEY_PENDING = "rebind_pending"

        /** After a rebind request the system may need a moment (the process can be restarted by JobScheduler first). */
        const val REBIND_WAIT_MS = 3_000L

        /** Test seam: replaces the blocking wait on the worker thread. */
        @Volatile
        internal var wait: (Long) -> Unit = { Thread.sleep(it) }

        /** Never throws. */
        fun run(context: Context): ListenerHealth = try {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val health = when {
                !ListenerStatus.isListenerEnabled(context) -> {
                    prefs.edit().putBoolean(KEY_PENDING, false).apply()
                    ListenerHealth.ACCESS_OFF
                }
                ListenerStatus.isConnected(context) -> {
                    prefs.edit().putBoolean(KEY_PENDING, false).apply()
                    ListenerHealth.OK
                }
                else -> {
                    ListenerStatus.healIfNeeded(context)
                    wait(REBIND_WAIT_MS)
                    if (ListenerStatus.isConnected(context)) {
                        prefs.edit().putBoolean(KEY_PENDING, false).apply()
                        ListenerHealth.OK
                    } else {
                        val wasPending = prefs.getBoolean(KEY_PENDING, false)
                        prefs.edit().putBoolean(KEY_PENDING, true).apply()
                        if (wasPending) ListenerHealth.STUCK else ListenerHealth.OK
                    }
                }
            }
            ListenerWarning.update(context, health)
            health
        } catch (e: Exception) {
            Log.w("ListenerWatchdog", "Watchdog failed", e)
            ListenerHealth.OK
        }
    }
}
