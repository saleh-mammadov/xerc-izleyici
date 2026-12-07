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
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Schedules the daily and evening jobs as unique periodic work. */
object Scheduler {
    private const val TAG = "Scheduler"
    const val DAILY_NAME = "daily_worker"
    const val EVENING_NAME = "evening_worker"
    const val DAILY_MINUTES = 9 * 60

    /** Minutes from [now] to the next [minuteOfDay]; a full day when it is exactly now. */
    fun delayMinutes(now: LocalDateTime, minuteOfDay: Int): Long {
        val from = now.withSecond(0).withNano(0)
        var target = from.toLocalDate().atStartOfDay().plusMinutes(minuteOfDay.toLong())
        if (!target.isAfter(from)) target = target.plusDays(1)
        return Duration.between(from, target).toMinutes()
    }

    /** Called from [XercApp.onCreate] and after boot. Never throws. */
    fun scheduleAll(context: Context) {
        val app = context.applicationContext
        try {
            enqueue(app, DAILY_NAME, DAILY_MINUTES, ExistingPeriodicWorkPolicy.KEEP, DailyWorker::class.java)
            val scope = (app as? XercApp)?.appScope
            scope?.launch {
                try {
                    scheduleEvening(app, app.graph.settings.current().eveningReminderMinutes)
                } catch (e: Exception) {
                    Log.w(TAG, "Evening scheduling failed", e)
                }
            } ?: scheduleEvening(app, 21 * 60)
        } catch (e: Exception) {
            Log.w(TAG, "Scheduling failed", e)
        }
    }

    /** Also call when the reminder time changes in settings. */
    fun scheduleEvening(context: Context, minuteOfDay: Int) {
        try {
            enqueue(
                context.applicationContext, EVENING_NAME, minuteOfDay,
                ExistingPeriodicWorkPolicy.UPDATE, EveningWorker::class.java,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Evening scheduling failed", e)
        }
    }

    private fun enqueue(
        context: Context,
        name: String,
        minuteOfDay: Int,
        policy: ExistingPeriodicWorkPolicy,
        worker: Class<out androidx.work.ListenableWorker>,
    ) {
        val delay = delayMinutes(LocalDateTime.now(), minuteOfDay)
        val request = PeriodicWorkRequest.Builder(worker, 1, TimeUnit.DAYS)
            .setInitialDelay(delay, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(name, policy, request)
    }
}
