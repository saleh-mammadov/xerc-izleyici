package app.xercizleyici.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.xercizleyici.graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Category button on a new-merchant Wallet notification: sets the category and learns the rule. */
class CategoryActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val expenseId = intent.getLongExtra(EXTRA_EXPENSE_ID, 0L)
        val categoryId = intent.getLongExtra(EXTRA_CATEGORY_ID, 0L)
        if (expenseId == 0L || categoryId == 0L) return
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.graph.expenses.setCategory(expenseId, categoryId)
                WalletNotifier.showCategorised(app, expenseId)
            } catch (e: Exception) {
                Log.w(TAG, "category action failed", e)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "CategoryAction"
        const val EXTRA_EXPENSE_ID = "expense_id"
        const val EXTRA_CATEGORY_ID = "category_id"
    }
}
