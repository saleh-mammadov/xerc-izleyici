package app.xercizleyici.capture

import android.app.Notification
import android.content.ComponentName
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import app.xercizleyici.graph
import app.xercizleyici.domain.BankClassifier
import app.xercizleyici.notify.NewBankNotifier
import app.xercizleyici.notify.WalletNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class WalletListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        capture(sbn)
    }

    /**
     * Samsung often unbinds listeners; notifications posted while unbound are only visible here,
     * so every active notification goes through the same capture path (the unique index dedups).
     */
    override fun onListenerConnected() {
        super.onListenerConnected()
        ListenerStatus.listenerBound = true
        recordState(ListenerStatus.KEY_LAST_CONNECTED)
        try {
            activeNotifications?.forEach { capture(it) }
        } catch (e: Exception) {
            Log.w(TAG, "reading active notifications failed", e)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        ListenerStatus.listenerBound = false
        recordState(ListenerStatus.KEY_LAST_DISCONNECTED)
        try {
            requestRebind(ComponentName(this, WalletListenerService::class.java))
        } catch (e: Exception) {
            Log.w(TAG, "requestRebind failed", e)
        }
    }

    private fun capture(sbn: StatusBarNotification?) {
        try {
            if (sbn == null) return
            val notification = sbn.notification ?: return
            val isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0
            val raw = NotificationExtractor.extract(
                packageName = sbn.packageName,
                key = sbn.key,
                postTime = sbn.postTime,
                channelId = notification.channelId,
                category = notification.category,
                extras = notification.extras ?: Bundle(),
                tickerText = notification.tickerText,
                now = System.currentTimeMillis(),
            )
            val app = applicationContext
            scope.launch {
                try {
                    val graph = app.graph
                    val gate = CaptureGate.decide(
                        pkg = raw.packageName,
                        selfPkg = app.packageName,
                        isOngoing = isOngoing,
                        state = graph.sources.state(raw.packageName),
                        autoDetect = graph.settings.current().autoDetectBanks,
                        looksLikeBank = {
                            BankClassifier.looksLikeBankMessage(
                                listOfNotNull(raw.title, raw.text, raw.bigText).joinToString("\n"),
                            )
                        },
                    )
                    when (gate) {
                        Gate.CAPTURE -> {
                            val rowId = graph.db.rawNotificationDao().insert(raw)
                            // -1 = already stored (unique index): record each notification once.
                            if (rowId > 0) {
                                val outcome = graph.expenses.addFromWallet(rowId, raw.copy(id = rowId))
                                if (graph.settings.current().walletExpenseNotificationsEnabled) {
                                    WalletNotifier.show(app, outcome)
                                }
                            }
                        }
                        // Nothing is written until the user answers the question.
                        Gate.ASK -> if (PendingBankQuestions.hold(raw.packageName, raw)) {
                            NewBankNotifier.ask(app, raw.packageName, appLabel(raw.packageName))
                        }
                        Gate.DROP -> Unit
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "recording failed", e)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "capture failed", e)
        }
    }

    private fun appLabel(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg
    }

    /** Readable over adb: shared_prefs/listener_state.xml. */
    private fun recordState(key: String) {
        try {
            getSharedPreferences(ListenerStatus.PREFS_LISTENER_STATE, MODE_PRIVATE)
                .edit()
                .putLong(key, System.currentTimeMillis())
                .apply()
        } catch (e: Exception) {
            Log.w(TAG, "recording $key failed", e)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "WalletListener"
    }
}
