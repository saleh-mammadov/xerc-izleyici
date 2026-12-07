package app.xercizleyici.notify

import android.content.Context
import android.content.Intent
import app.xercizleyici.MainActivity
import app.xercizleyici.R
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.data.BudgetPeriod
import app.xercizleyici.data.repo.BudgetRepository
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.domain.DateRange
import app.xercizleyici.domain.MoneyFormat
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

/** "Ay sonu xülasəsi" (spec 7.12b) for a finished budget period. */
object MonthSummary {
    /** Start (epoch day) of the period to show when the notification is tapped. */
    const val EXTRA_PERIOD_START = "app.xercizleyici.extra.PERIOD_START"

    data class Data(
        val periodStartEpochDay: Long,
        val spentMinor: Long,
        val remainingMinor: Long,
        val topCategory: String?,
    )

    /** Summary of the period right before [current]; null when there is none. */
    suspend fun forPeriodBefore(
        current: BudgetPeriod,
        budget: BudgetRepository,
        expenses: ExpenseRepository,
        db: AppDatabase,
        @Suppress("UNUSED_PARAMETER") zone: ZoneId,
    ): Data? {
        val previous = budget.previousOf(current) ?: return null
        val range = DateRange(
            LocalDate.ofEpochDay(previous.startEpochDay),
            LocalDate.ofEpochDay(previous.endEpochDayExclusive),
        )
        val spent = expenses.observeSpent(range).first()
        val topId = expenses.observeCategoryTotals(range).first()
            .filterValues { it > 0 }.maxByOrNull { it.value }?.key
        val top = topId?.let { id -> db.categoryDao().getAll().firstOrNull { it.id == id }?.name }
        return Data(previous.startEpochDay, spent, previous.budgetMinor - spent, top)
    }

    fun text(context: Context, d: Data): String {
        val month = context.resources.getStringArray(R.array.months_nominative)[
            LocalDate.ofEpochDay(d.periodStartEpochDay).monthValue - 1,
        ]
        val spent = MoneyFormat.format(d.spentMinor)
        val base = if (d.remainingMinor >= 0) {
            context.getString(R.string.summary_text_left, month, spent, MoneyFormat.format(d.remainingMinor))
        } else {
            context.getString(R.string.summary_text_over, month, spent, MoneyFormat.format(-d.remainingMinor))
        }
        return base + (d.topCategory?.let { context.getString(R.string.summary_top_category, it) } ?: "")
    }

    fun post(context: Context, d: Data): Boolean {
        val intent = Intent(context, MainActivity::class.java).putExtra(EXTRA_PERIOD_START, d.periodStartEpochDay)
        return Notifier.post(
            context, Channels.SUMMARY, Notifier.ID_SUMMARY,
            context.getString(R.string.summary_title), text(context, d),
            Notifier.activityIntent(context, intent, 1),
        )
    }
}
