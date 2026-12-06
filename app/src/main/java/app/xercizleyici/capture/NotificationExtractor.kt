package app.xercizleyici.capture

import android.app.Notification
import android.os.Bundle
import app.xercizleyici.data.RawNotification

object NotificationExtractor {
    fun extract(
        packageName: String,
        key: String,
        postTime: Long,
        channelId: String?,
        category: String?,
        extras: Bundle,
        tickerText: CharSequence?,
        now: Long,
    ): RawNotification = RawNotification(
        packageName = packageName,
        notificationKey = key,
        postTime = postTime,
        channelId = channelId,
        category = category,
        title = extras.getCharSequence(Notification.EXTRA_TITLE).clean(),
        text = extras.getCharSequence(Notification.EXTRA_TEXT).clean(),
        bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT).clean(),
        subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT).clean(),
        tickerText = tickerText.clean(),
        capturedAt = now,
    )

    private fun CharSequence?.clean(): String? = this?.toString()?.takeIf { it.isNotBlank() }
}
