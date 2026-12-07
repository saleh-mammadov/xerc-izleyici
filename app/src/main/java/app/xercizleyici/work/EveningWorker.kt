package app.xercizleyici.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.graph
import app.xercizleyici.notify.Reminders
import app.xercizleyici.settings.AppSettings
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.ZoneId

/** "Bu gün nağd xərcin olub?" when no cash expense was recorded today (spec 7.12e.2). */
class EveningWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        try {
            val graph = applicationContext.graph
            val zone = ZoneId.systemDefault()
            if (shouldRemind(graph.settings.current(), graph.db, LocalDate.now(zone), zone)) {
                Reminders.postEvening(applicationContext)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("EveningWorker", "Evening reminder failed", e)
        }
        return Result.success()
    }

    companion object {
        suspend fun shouldRemind(settings: AppSettings, db: AppDatabase, today: LocalDate, zone: ZoneId): Boolean {
            if (!settings.eveningReminderEnabled) return false
            val from = today.atStartOfDay(zone).toInstant().toEpochMilli()
            val to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            return db.expenseDao().countCashBetween(from, to) == 0
        }
    }
}
