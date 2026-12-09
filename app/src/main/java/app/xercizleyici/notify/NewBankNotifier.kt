package app.xercizleyici.notify

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import app.xercizleyici.R

/** "New bank found" question with Yes / No buttons. */
object NewBankNotifier {
    private const val ID_BASE = 3000

    fun notificationId(pkg: String): Int = ID_BASE + (pkg.hashCode() and 0xFFFF)

    fun ask(context: Context, pkg: String, label: String) {
        val title = context.getString(R.string.bank_new_found, label)
        Notifier.post(
            context = context,
            channel = Channels.NEW_BANK,
            id = notificationId(pkg),
            title = context.getString(R.string.app_name),
            text = title,
            actions = listOf(
                action(context, R.string.bank_yes, pkg, label, allow = true),
                action(context, R.string.bank_no, pkg, label, allow = false),
            ),
            deleteIntent = dismissIntent(context, pkg),
        )
    }

    private fun action(context: Context, textRes: Int, pkg: String, label: String, allow: Boolean) =
        NotificationCompat.Action.Builder(0, context.getString(textRes), intent(context, pkg, label, allow)).build()

    /** Swiping the question away only forgets the held notifications: nothing is stored, so it is asked again. */
    private fun dismissIntent(context: Context, pkg: String): PendingIntent {
        val intent = Intent(context, NewBankReceiver::class.java)
            .setData(Uri.parse("xerc://newbank/$pkg/dismissed"))
            .putExtra(NewBankReceiver.EXTRA_PKG, pkg)
            .putExtra(NewBankReceiver.EXTRA_DISMISSED, true)
        return PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun intent(context: Context, pkg: String, label: String, allow: Boolean): PendingIntent {
        val intent = Intent(context, NewBankReceiver::class.java)
            .setData(Uri.parse("xerc://newbank/$pkg/$allow"))
            .putExtra(NewBankReceiver.EXTRA_PKG, pkg)
            .putExtra(NewBankReceiver.EXTRA_LABEL, label)
            .putExtra(NewBankReceiver.EXTRA_ALLOW, allow)
        return PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
