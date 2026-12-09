package app.xercizleyici.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import app.xercizleyici.R

object Channels {
    /** Expenses recorded from Wallet for a recognised merchant: silent. */
    const val WALLET = "wallet_expenses"

    /** Expenses recorded from Wallet for a new (uncategorised) merchant. */
    const val WALLET_NEW = "wallet_new_merchant"
    const val REMINDERS = "reminders"
    const val ALERTS = "budget_alerts"
    const val SUMMARY = "month_summary"
    const val NEW_BANK = "new_bank"
    const val LISTENER = "listener_status"

    fun createAll(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            channel(context, WALLET, R.string.channel_wallet, NotificationManager.IMPORTANCE_LOW),
            channel(context, WALLET_NEW, R.string.channel_wallet_new, NotificationManager.IMPORTANCE_DEFAULT),
            channel(context, REMINDERS, R.string.channel_reminders, NotificationManager.IMPORTANCE_DEFAULT),
            channel(context, ALERTS, R.string.channel_alerts, NotificationManager.IMPORTANCE_DEFAULT),
            channel(context, SUMMARY, R.string.channel_summary, NotificationManager.IMPORTANCE_DEFAULT),
            channel(context, NEW_BANK, R.string.channel_new_bank, NotificationManager.IMPORTANCE_DEFAULT),
            channel(context, LISTENER, R.string.channel_listener, NotificationManager.IMPORTANCE_DEFAULT),
        )
        manager.createNotificationChannels(channels)
    }

    private fun channel(context: Context, id: String, nameRes: Int, importance: Int) =
        NotificationChannel(id, context.getString(nameRes), importance)
}
