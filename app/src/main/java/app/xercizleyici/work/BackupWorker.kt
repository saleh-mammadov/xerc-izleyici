package app.xercizleyici.work

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.xercizleyici.data.backup.BackupRepository
import app.xercizleyici.graph
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** Weekly automatic backup into the chosen folder (spec 7.12c). Never crashes; failures set `lastBackupFailed`. */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val graph = try {
            applicationContext.graph
        } catch (e: Exception) {
            Log.w(TAG, "Graph unavailable", e)
            return Result.success()
        }
        try {
            val uri = graph.settings.current().backupFolderUri ?: return Result.success()
            val target = DocumentTreeBackupTarget(applicationContext, Uri.parse(uri))
            runBackup(target, graph.backup)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Backup run failed", e)
            try {
                graph.backup.recordBackupResult(false)
            } catch (e2: CancellationException) {
                throw e2
            } catch (e2: Exception) {
                Log.w(TAG, "Could not record the failure", e2)
            }
        }
        return Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "weekly_backup"
        const val KEEP = 4
        private const val TAG = "BackupWorker"
        private val NAME = Regex("""xerc-izleyici-\d{4}-\d{2}-\d{2}\.json""")

        fun fileName(date: LocalDate) = "xerc-izleyici-$date.json"

        /** Writes today's file, then deletes all but the newest [KEEP]. Returns whether the backup succeeded. */
        suspend fun runBackup(
            target: BackupTarget,
            backup: BackupRepository,
            today: () -> LocalDate = { LocalDate.now(ZoneId.systemDefault()) },
        ): Boolean {
            val ok = try {
                val bytes = java.io.ByteArrayOutputStream().also { backup.export(it) }.toByteArray()
                target.write(fileName(today())) { out -> out.write(bytes) }
                // ISO dates sort chronologically by name.
                target.list().filter { NAME.matches(it) }.sortedDescending().drop(KEEP).forEach(target::delete)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Backup failed", e)
                false
            }
            backup.recordBackupResult(ok)
            return ok
        }

        /** Schedules the weekly job (called when a folder is chosen); keeps an existing schedule. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<BackupWorker>(7, TimeUnit.DAYS).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
        }
    }
}
