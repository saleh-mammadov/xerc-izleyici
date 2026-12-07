package app.xercizleyici.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.xercizleyici.graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** "Yenilə" on a subscription price-change notification. */
class PriceChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val subId = intent.getLongExtra(EXTRA_SUB_ID, 0L)
        val newMinor = intent.getLongExtra(EXTRA_NEW_MINOR, 0L)
        val name = intent.getStringExtra(EXTRA_NAME).orEmpty()
        if (subId == 0L || newMinor <= 0L) return
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.graph.subscriptions.applyPriceChange(subId, newMinor)
                WalletNotifier.showPriceApplied(app, subId, name, newMinor)
            } catch (e: Exception) {
                Log.w(TAG, "price change failed", e)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "PriceChange"
        const val EXTRA_SUB_ID = "subscription_id"
        const val EXTRA_NAME = "name"
        const val EXTRA_NEW_MINOR = "new_minor"
    }
}
