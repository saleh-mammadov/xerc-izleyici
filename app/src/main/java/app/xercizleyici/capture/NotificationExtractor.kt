package app.xercizleyici.capture

import android.app.Notification
import android.os.Bundle
import android.util.Log
import app.xercizleyici.data.RawNotification

object NotificationExtractor {
    private const val TAG = "NotificationExtractor"

    fun extract(
        packageName: String,
        key: String,
        postTime: Long,
        channelId: String?,
        category: String?,
        extras: Bundle,
        tickerText: CharSequence?,
        now: Long,
    ): RawNotification = extract(
        packageName = packageName,
        key = key,
        postTime = postTime,
        channelId = channelId,
        category = category,
        tickerText = tickerText,
        now = now,
        readText = { name -> extras.getCharSequence(name) },
        readLines = { name -> extras.getCharSequenceArray(name) },
    )

    /**
     * Each extra is read on its own and a failure (e.g. BadParcelableException) only nulls that
     * field, so a row with package, key and postTime is always produced.
     */
    internal fun extract(
        packageName: String,
        key: String,
        postTime: Long,
        channelId: String?,
        category: String?,
        tickerText: CharSequence?,
        now: Long,
        readText: (String) -> CharSequence?,
        readLines: (String) -> Array<out CharSequence?>?,
    ): RawNotification {
        fun text(name: String): String? = safely(name) { readText(name) }.clean()

        return RawNotification(
            packageName = packageName,
            notificationKey = key,
            postTime = postTime,
            channelId = channelId,
            category = category,
            title = text(Notification.EXTRA_TITLE),
            text = text(Notification.EXTRA_TEXT),
            bigText = text(Notification.EXTRA_BIG_TEXT),
            subText = text(Notification.EXTRA_SUB_TEXT),
            tickerText = tickerText.clean(),
            titleBig = text(Notification.EXTRA_TITLE_BIG),
            summaryText = text(Notification.EXTRA_SUMMARY_TEXT),
            infoText = text(Notification.EXTRA_INFO_TEXT),
            textLines = safely(Notification.EXTRA_TEXT_LINES) { readLines(Notification.EXTRA_TEXT_LINES) }
                ?.filterNotNull()
                ?.joinToString("\n")
                .clean(),
            capturedAt = now,
        )
    }

    private inline fun <T> safely(name: String, read: () -> T?): T? = try {
        read()
    } catch (e: Exception) {
        Log.w(TAG, "reading $name failed", e)
        null
    }

    private fun CharSequence?.clean(): String? = this?.toString()?.takeIf { it.isNotBlank() }
}
