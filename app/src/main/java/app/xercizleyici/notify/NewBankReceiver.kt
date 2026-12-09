package app.xercizleyici.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import app.xercizleyici.capture.PendingBankQuestions
import app.xercizleyici.data.SourceState
import app.xercizleyici.graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Yes / No answer of the "new bank found" question. */
class NewBankReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pkg = intent.getStringExtra(EXTRA_PKG) ?: return
        if (intent.getBooleanExtra(EXTRA_DISMISSED, false)) {
            // Question swiped away without an answer: no state is written, the next notification asks again.
            PendingBankQuestions.drop(pkg)
            return
        }
        val label = intent.getStringExtra(EXTRA_LABEL)
        val allow = intent.getBooleanExtra(EXTRA_ALLOW, false)
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val graph = app.graph
                if (allow) {
                    graph.sources.setState(pkg, SourceState.ALLOWED, label)
                    for (raw in PendingBankQuestions.take(pkg)) {
                        val rowId = graph.db.rawNotificationDao().insert(raw)
                        // -1 = already stored (unique index).
                        if (rowId > 0) graph.expenses.addFromWallet(rowId, raw.copy(id = rowId))
                    }
                } else {
                    graph.sources.setState(pkg, SourceState.DENIED, label)
                    PendingBankQuestions.drop(pkg)
                }
            } catch (e: Exception) {
                Log.w(TAG, "bank answer failed", e)
            } finally {
                NotificationManagerCompat.from(app).cancel(NewBankNotifier.notificationId(pkg))
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "NewBankReceiver"
        const val EXTRA_PKG = "pkg"
        const val EXTRA_LABEL = "label"
        const val EXTRA_ALLOW = "allow"
        const val EXTRA_DISMISSED = "dismissed"
    }
}
