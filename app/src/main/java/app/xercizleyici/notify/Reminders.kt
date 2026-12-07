package app.xercizleyici.notify

import android.content.Context
import androidx.core.app.NotificationCompat
import app.xercizleyici.R
import app.xercizleyici.data.Subscription
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.ui.entry.QuickEntryActivity

/** Subscription reminder (spec 7.5) and the evening cash reminder (spec 7.12e.2). */
object Reminders {
    fun postSubscription(context: Context, sub: Subscription): Boolean =
        Notifier.post(
            context, Channels.REMINDERS, Notifier.ID_SUBSCRIPTION_BASE + sub.id.toInt(),
            context.getString(R.string.sub_reminder_title),
            context.getString(R.string.sub_reminder_text, sub.name, MoneyFormat.format(sub.amountMinor)),
            Notifier.activityIntent(context, android.content.Intent(context, app.xercizleyici.MainActivity::class.java), 2),
        )

    fun postEvening(context: Context): Boolean {
        val open = Notifier.activityIntent(context, QuickEntryActivity.newIntent(context), 3)
        val action = NotificationCompat.Action.Builder(0, context.getString(R.string.evening_action), open).build()
        return Notifier.post(
            context, Channels.REMINDERS, Notifier.ID_EVENING,
            context.getString(R.string.evening_title), context.getString(R.string.evening_text),
            open, listOf(action),
        )
    }
}
