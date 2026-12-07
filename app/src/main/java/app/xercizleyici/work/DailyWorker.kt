package app.xercizleyici.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.xercizleyici.AppGraph
import app.xercizleyici.graph
import app.xercizleyici.notify.BudgetAlerts
import app.xercizleyici.notify.MonthSummary
import app.xercizleyici.notify.Reminders
import app.xercizleyici.system.widget.WidgetUpdater
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.ZoneId

/**
 * Daily ~09:00: charges due subscriptions, reminds about tomorrow's, starts new budget periods and
 * sends the month summary, then refreshes the widget. Each step is isolated so one failure does not
 * block the others.
 */
class DailyWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = applicationContext.graph
        var failed = false
        failed = step("charge") { graph.subscriptions.chargeDue() } || failed
        failed = step("reminders") { remind(graph) } || failed
        failed = step("period") { graph.budget.ensurePeriodsUpTo(LocalDate.now(ZoneId.systemDefault())) } || failed
        failed = step("summary") { summarize(graph) } || failed
        failed = step("alerts") { BudgetAlerts.check(graph) } || failed
        step("widget") { WidgetUpdater.update(applicationContext) }
        return if (failed) Result.retry() else Result.success()
    }

    private suspend fun step(name: String, block: suspend () -> Unit): Boolean = try {
        block()
        false
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Daily step '$name' failed", e)
        true
    }

    private suspend fun remind(graph: AppGraph) {
        if (!graph.settings.current().subscriptionReminderEnabled) return
        graph.subscriptions.dueTomorrow().forEach { Reminders.postSubscription(applicationContext, it) }
    }

    /** Sends the summary once per newly started period (marker in [PREFS]), only if it started recently. */
    private suspend fun summarize(graph: AppGraph) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val current = graph.budget.currentPeriod() ?: return
        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong(KEY_SUMMARY_PERIOD, -1L) == current.startEpochDay) return
        prefs.edit().putLong(KEY_SUMMARY_PERIOD, current.startEpochDay).apply()
        val recent = today.toEpochDay() - current.startEpochDay <= RECENT_DAYS
        if (!recent || !graph.settings.current().monthSummaryEnabled) return
        val data = MonthSummary.forPeriodBefore(current, graph.budget, graph.expenses, graph.db, zone) ?: return
        MonthSummary.post(applicationContext, data)
    }

    private companion object {
        const val TAG = "DailyWorker"
        const val PREFS = "work_state"
        const val KEY_SUMMARY_PERIOD = "summary_period_start"
        const val RECENT_DAYS = 3L
    }
}
