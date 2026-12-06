package app.xercizleyici.ui.capture

import app.xercizleyici.data.RawNotification
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

internal fun formatTime(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    TIME_FORMAT.format(Instant.ofEpochMilli(epochMillis).atZone(zone))

/**
 * One block per notification, fields in a fixed order with their labels; null fields are
 * left out. Blocks are separated by a `---` line. Continuation lines of a multi-line value are
 * indented by two spaces, so a line that is exactly `---` is always a separator.
 */
fun formatForClipboard(
    items: List<RawNotification>,
    zone: ZoneId = ZoneId.systemDefault(),
): String = items.joinToString(separator = "\n---\n") { n ->
    listOf(
        "package" to n.packageName,
        "time" to formatTime(n.postTime, zone),
        "channel" to n.channelId,
        "category" to n.category,
        "title" to n.title,
        "text" to n.text,
        "bigText" to n.bigText,
        "subText" to n.subText,
        "ticker" to n.tickerText,
        "titleBig" to n.titleBig,
        "summaryText" to n.summaryText,
        "infoText" to n.infoText,
        "textLines" to n.textLines,
    )
        .mapNotNull { (label, value) -> value?.let { "$label: ${indentContinuation(it)}" } }
        .joinToString("\n")
}

private fun indentContinuation(value: String): String = value.lines().joinToString("\n  ")
