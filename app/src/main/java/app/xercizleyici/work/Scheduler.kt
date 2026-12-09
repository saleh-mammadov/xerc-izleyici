package app.xercizleyici.work

import android.content.Context
import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import app.xercizleyici.XercApp
import app.xercizleyici.graph
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** Schedules the daily and evening jobs as unique periodic work. */
object Scheduler {
    private const val TAG = "Scheduler"
    const val DAILY_NAME = "daily_worker"
    const val EVENING_NAME = "evening_worker"
    const val LISTENER_WATCHDOG_NAME = "listener_watchdog"
    const val DAILY_MINUTES = 9 * 60

    /**
     * Minutes from [now] to the next [minuteOfDay] (local wall-clock time of [now]'s zone); a full day when
     * it is exactly now. DST-aware: the target is resolved as a zoned date-time.
     */
    fun delayMinutes(now: ZonedDateTime, minuteOfDay: Int): Long {
        val from = now.withSecond(0).withNano(0)
        val time = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
        var target = from.toLocalDate().atTime(time).atZone(from.zone)
        if (!target.isAfter(from)) target = from.toLocalDate().plusDays(1).atTime(time).atZone(from.zone)
        return Duration.between(from, target).toMinutes()
    }

    /** Called from [XercApp.onCreate] and after boot. Never throws. */
    fun scheduleAll(context: Context) {
        val app = context.applicationContext
        try {
            enqueueListenerWatchdog(app)
            enqueue(app, DAILY_NAME, DAILY_MINUTES, ExistingPeriodicWorkPolicy.KEEP, DailyWorker::class.java)
            val scope = (app as? XercApp)?.appScope
            scope?.launch {
                try {
                    val s = app.graph.settings.current()
                    if (s.eveningReminderEnabled) {
                        enqueue(
                            app, EVENING_NAME, s.eveningReminderMinutes,
                            ExistingPeriodicWorkPolicy.KEEP, EveningWorker::class.java,
                        )
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Evening scheduling failed", e)
                }
            } ?: enqueue(app, EVENING_NAME, 21 * 60, ExistingPeriodicWorkPolicy.KEEP, EveningWorker::class.java)
        } catch (e: Exception) {
            Log.w(TAG, "Scheduling failed", e)
        }
    }

    /**
     * Call when the evening toggle or time changes in settings: replaces the scheduled run
     * (cancelled when [enabled] is false). Never throws.
     */
    fun rescheduleEvening(context: Context, enabled: Boolean, minutes: Int) {
        try {
            val app = context.applicationContext
            if (!enabled) {
                WorkManager.getInstance(app).cancelUniqueWork(EVENING_NAME)
                return
            }
            enqueue(app, EVENING_NAME, minutes, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, EveningWorker::class.java)
        } catch (e: Exception) {
            Log.w(TAG, "Evening rescheduling failed", e)
        }
    }

    private fun enqueueListenerWatchdog(context: Context) {
        val request = PeriodicWorkRequest.Builder(ListenerWatchdogWorker::class.java, 15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(LISTENER_WATCHDOG_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    private fun enqueue(
        context: Context,
        name: String,
        minuteOfDay: Int,
        policy: ExistingPeriodicWorkPolicy,
        worker: Class<out androidx.work.ListenableWorker>,
    ) {
        val delay = delayMinutes(ZonedDateTime.now(), minuteOfDay)
        val request = PeriodicWorkRequest.Builder(worker, 1, TimeUnit.DAYS)
            .setInitialDelay(delay, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(name, policy, request)
    }
}
