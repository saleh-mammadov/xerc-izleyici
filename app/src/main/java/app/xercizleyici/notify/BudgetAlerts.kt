package app.xercizleyici.notify

import android.content.Intent
import android.util.Log
import app.xercizleyici.AppGraph
import app.xercizleyici.MainActivity
import app.xercizleyici.R
import app.xercizleyici.data.BudgetPeriod
import app.xercizleyici.data.repo.BudgetRepository
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.domain.DateRange
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.settings.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/** Budget alerts (spec 7.9): 80% and 100% of the monthly budget, each once per period. */
object BudgetAlerts {
    private const val TAG = "BudgetAlerts"
    private const val AMBER = 0xFFD28E05.toInt()
    private const val RED = 0xFFFF5C5C.toInt()

    enum class Level { P80, P100 }

    /** Never throws; called after every expense change. */
    suspend fun check(graph: AppGraph) {
        try {
            val context = graph.appContext
            evaluate(graph.budget, graph.expenses, graph.settings) { level, period, spent ->
                post(context, level, period, spent)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Budget alert check failed", e)
        }
    }

    /**
     * Decides which alert (if any) is due for the current period, marks it as sent in settings, then calls [post].
     * Jumping straight past 100% sends only the 100% alert.
     */
    suspend fun evaluate(
        budget: BudgetRepository,
        expenses: ExpenseRepository,
        settings: SettingsStore,
        post: (Level, BudgetPeriod, Long) -> Unit,
    ) {
        if (!settings.current().budgetAlertsEnabled) return
        val period = budget.currentPeriod() ?: return
        if (period.budgetMinor <= 0) return
        val range = DateRange(
            LocalDate.ofEpochDay(period.startEpochDay),
            LocalDate.ofEpochDay(period.endEpochDayExclusive),
        )
        val spent = expenses.observeSpent(range).first()
        val start = period.startEpochDay
        val s = settings.current()
        when {
            spent >= period.budgetMinor -> {
                if (s.budgetAlert100PeriodStart == start) return
                settings.update { it.copy(budgetAlert100PeriodStart = start, budgetAlert80PeriodStart = start) }
                post(Level.P100, period, spent)
            }
            spent * 5 >= period.budgetMinor * 4 -> {
                if (s.budgetAlert80PeriodStart == start) return
                settings.update { it.copy(budgetAlert80PeriodStart = start) }
                post(Level.P80, period, spent)
            }
        }
    }

    private fun post(context: android.content.Context, level: Level, period: BudgetPeriod, spent: Long) {
        val open = Notifier.activityIntent(context, Intent(context, MainActivity::class.java), 0)
        when (level) {
            Level.P80 -> Notifier.post(
                context, Channels.ALERTS, Notifier.ID_ALERT_80,
                context.getString(R.string.alert80_title),
                context.getString(R.string.alert80_text, MoneyFormat.format(period.budgetMinor - spent)),
                open, color = AMBER,
            )
            Level.P100 -> Notifier.post(
                context, Channels.ALERTS, Notifier.ID_ALERT_100,
                context.getString(R.string.alert100_title),
                context.getString(
                    R.string.alert100_text, MoneyFormat.format(period.budgetMinor), MoneyFormat.format(spent),
                ),
                open, color = RED,
            )
        }
    }
}
