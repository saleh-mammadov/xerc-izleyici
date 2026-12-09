package app.xercizleyici.notify

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.xercizleyici.MainActivity
import app.xercizleyici.R
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.repo.PriceChange
import app.xercizleyici.data.repo.WalletOutcome
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.graph
import kotlinx.coroutines.flow.first

/**
 * Notifications for expenses recorded from Wallet (spec 7.12d.2, 7.12e.3). Never throws: a missing
 * permission or a failing system call is only logged.
 */
object WalletNotifier {
    private const val TAG = "WalletNotifier"
    /** Tag of expense notifications: ids are expense ids, so the tag keeps them apart from [Notifier] ids. */
    const val TAG_EXPENSE = "expense"
    private const val TAG_PRICE = "price"
    /** Intent extra that makes [MainActivity] open the "Ödənişi böl" sheet for this expense id. */
    const val EXTRA_SPLIT_EXPENSE_ID = "split_expense_id"
    private const val SPLIT_REQUEST_BASE = 0x2000_0000
    private const val PRICE_ID_BASE = 0x1000_0000
    private const val OPEN_APP_REQUEST = 3001
    private const val DAY_MS = 24L * 60 * 60 * 1000
    private val FALLBACK = listOf(CategoryIds.ERZAQ, CategoryIds.KAFE, CategoryIds.DIGER, CategoryIds.NEQLIYYAT)

    fun expenseNotificationId(expenseId: Long): Int = (expenseId and 0x0FFF_FFFF).toInt()
    fun priceNotificationId(subscriptionId: Long): Int = PRICE_ID_BASE or (subscriptionId and 0x0FFF_FFFF).toInt()

    /** Shows what [outcome] needs: a recorded expense and/or a price change. Other outcomes show nothing. */
    suspend fun show(context: Context, outcome: WalletOutcome) {
        try {
            if (outcome !is WalletOutcome.Recorded) return
            val categories = context.graph.categories.observeAll().first()
            val names = categories.associate { it.id to it.name }
            val money = MoneyFormat.formatPlain(outcome.amountMinor)
            val unit = if (outcome.currency == "AZN") "₼" else outcome.currency
            val merchant = outcome.merchant ?: context.getString(R.string.wallet_notif_unknown_merchant)
            if (outcome.knownMerchant) {
                post(
                    context, expenseNotificationId(outcome.expenseId), Channels.WALLET, TAG_EXPENSE,
                    context.getString(
                        R.string.wallet_notif_known, merchant, "$money $unit",
                        names[outcome.categoryId].orEmpty(),
                    ),
                    context.getString(R.string.wallet_notif_known_text),
                    silent = true,
                ) { b -> b.addAction(0, context.getString(R.string.split_action), splitIntent(context, outcome.expenseId)) }
            } else {
                val top = topCategories(context, names.keys)
                post(
                    context, expenseNotificationId(outcome.expenseId), Channels.WALLET_NEW, TAG_EXPENSE,
                    context.getString(R.string.wallet_notif_new, merchant, "$money $unit"),
                    context.getString(R.string.wallet_notif_new_text),
                    silent = false,
                ) { b ->
                    // "Böl" takes the place of the last category button.
                    top.take(2).forEach { id ->
                        b.addAction(0, names[id].orEmpty(), categoryIntent(context, outcome.expenseId, id))
                    }
                    b.addAction(0, context.getString(R.string.split_action), splitIntent(context, outcome.expenseId))
                }
            }
            outcome.priceChange?.let { showPriceChange(context, it) }
        } catch (e: Exception) {
            Log.w(TAG, "show failed", e)
        }
    }

    /** Replaces the new-merchant notification after a category button was used. */
    suspend fun showCategorised(context: Context, expenseId: Long) {
        try {
            val graph = context.graph
            val expense = graph.db.expenseDao().getById(expenseId) ?: return
            val name = graph.categories.observeAll().first().firstOrNull { it.id == expense.categoryId }?.name.orEmpty()
            val merchant = expense.merchant ?: context.getString(R.string.wallet_notif_unknown_merchant)
            post(
                context, expenseNotificationId(expenseId), Channels.WALLET, TAG_EXPENSE,
                context.getString(
                    R.string.wallet_notif_known, merchant, MoneyFormat.format(expense.amountMinor), name,
                ),
                context.getString(R.string.wallet_notif_known_text),
                silent = true,
            ) { }
        } catch (e: Exception) {
            Log.w(TAG, "showCategorised failed", e)
        }
    }

    fun showPriceChange(context: Context, change: PriceChange) {
        post(
            context, priceNotificationId(change.subscriptionId), Channels.WALLET_NEW, TAG_PRICE,
            context.getString(
                R.string.wallet_notif_price, change.name,
                MoneyFormat.formatPlain(change.oldMinor), MoneyFormat.format(change.newMinor),
            ),
            null,
            silent = false,
        ) { b ->
            b.addAction(
                0, context.getString(R.string.wallet_notif_price_action),
                receiverIntent(
                    context, PriceChangeReceiver::class.java,
                    Uri.parse("xerc://wallet/price/${change.subscriptionId}/${change.newMinor}"),
                ) {
                    putExtra(PriceChangeReceiver.EXTRA_SUB_ID, change.subscriptionId)
                    putExtra(PriceChangeReceiver.EXTRA_NAME, change.name)
                    putExtra(PriceChangeReceiver.EXTRA_NEW_MINOR, change.newMinor)
                },
            )
        }
    }

    /** Confirmation shown in place of the price-change prompt. */
    fun showPriceApplied(context: Context, subscriptionId: Long, name: String, newMinor: Long) {
        post(
            context, priceNotificationId(subscriptionId), Channels.WALLET, TAG_PRICE,
            context.getString(R.string.wallet_notif_price_done, name, MoneyFormat.format(newMinor)),
            null, silent = true,
        ) { }
    }

    /** The three most used categories of the last 30 days (uncategorised excluded), padded with defaults. */
    private suspend fun topCategories(context: Context, valid: Set<Long>): List<Long> {
        val since = System.currentTimeMillis() - 30 * DAY_MS
        val used = context.graph.db.expenseDao().sinceForQuickPicks(since)
            .filter { it.categoryId != CategoryIds.KATEQORIYASIZ && it.categoryId in valid }
            .groupingBy { it.categoryId }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }
        return (used + FALLBACK).distinct().filter { it in valid }.take(3)
    }

    private fun splitIntent(context: Context, expenseId: Long): PendingIntent =
        Notifier.activityIntent(
            context,
            Intent(context, MainActivity::class.java)
                .setData(Uri.parse("xerc://wallet/split/$expenseId"))
                .putExtra(EXTRA_SPLIT_EXPENSE_ID, expenseId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            SPLIT_REQUEST_BASE or expenseNotificationId(expenseId),
        )

    private fun categoryIntent(context: Context, expenseId: Long, categoryId: Long): PendingIntent =
        receiverIntent(
            context, CategoryActionReceiver::class.java,
            Uri.parse("xerc://wallet/category/$expenseId/$categoryId"),
        ) {
            putExtra(CategoryActionReceiver.EXTRA_EXPENSE_ID, expenseId)
            putExtra(CategoryActionReceiver.EXTRA_CATEGORY_ID, categoryId)
        }

    private fun receiverIntent(
        context: Context,
        cls: Class<*>,
        data: Uri,
        extras: Intent.() -> Unit,
    ): PendingIntent {
        val intent = Intent(context, cls).setData(data).apply(extras)
        return PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppIntent(context: Context): PendingIntent =
        Notifier.activityIntent(
            context,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            OPEN_APP_REQUEST,
        )

    private fun post(
        context: Context,
        id: Int,
        channel: String,
        tag: String,
        title: String,
        text: String?,
        silent: Boolean,
        configure: (NotificationCompat.Builder) -> Unit,
    ) {
        try {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) return
            val builder = NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_tile_cash)
                .setContentTitle(title)
                .setAutoCancel(true)
                .setSilent(silent)
                .setOnlyAlertOnce(true)
                .setContentIntent(openAppIntent(context))
            if (text != null) builder.setContentText(text)
            configure(builder)
            NotificationManagerCompat.from(context).notify(tag, id, builder.build())
        } catch (e: SecurityException) {
            Log.w(TAG, "notification not allowed", e)
        } catch (e: Exception) {
            Log.w(TAG, "notify failed", e)
        }
    }
}
