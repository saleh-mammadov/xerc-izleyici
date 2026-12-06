package app.xercizleyici.ui.capture

import app.xercizleyici.data.RawNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class ClipboardFormatTest {

    private val zone = ZoneId.of("Asia/Baku")

    // 2026-03-01T10:15:30Z = 2026-03-01 14:15:30 in Asia/Baku (UTC+4)
    private val postTime = 1772360130000L

    private fun full(
        text: String? = "23,40 ₼ ödənildi",
        bigText: String? = "Big text",
        postTime: Long = this.postTime,
    ) = RawNotification(
        id = 1,
        packageName = "com.google.android.apps.walletnfcrel",
        notificationKey = "key",
        postTime = postTime,
        channelId = "channel-1",
        category = "status",
        title = "Bravo",
        text = text,
        bigText = bigText,
        subText = "Visa •• 1234",
        tickerText = "Ticker",
        titleBig = "Title big",
        summaryText = "Summary",
        infoText = "Info",
        textLines = "Line 1\nLine 2",
        capturedAt = postTime + 5,
    )

    @Test
    fun formatForClipboard_includesFieldsInOrder() {
        val result = formatForClipboard(listOf(full()), zone)

        val expected = listOf(
            "package: com.google.android.apps.walletnfcrel",
            "time: 2026-03-01 14:15:30",
            "channel: channel-1",
            "category: status",
            "title: Bravo",
            "text: 23,40 ₼ ödənildi",
            "bigText: Big text",
            "subText: Visa •• 1234",
            "ticker: Ticker",
            "titleBig: Title big",
            "summaryText: Summary",
            "infoText: Info",
            "textLines: Line 1",
            "  Line 2",
        ).joinToString("\n")
        assertEquals(expected, result)
    }

    @Test
    fun formatForClipboard_skipsNulls() {
        val result = formatForClipboard(listOf(full(bigText = null)), zone)

        assertFalse(result.lines().any { it.startsWith("bigText:") })
        assertTrue(result.lines().any { it.startsWith("text:") })
    }

    @Test
    fun formatForClipboard_separatesWithDashes() {
        val result = formatForClipboard(listOf(full(), full(postTime = postTime - 60_000)), zone)

        assertEquals(1, result.lines().count { it == "---" })
    }

    @Test
    fun formatForClipboard_keepsUnicode() {
        val result = formatForClipboard(listOf(full(text = "23,40 ₼ ödənildi")), zone)

        assertTrue(result.lines().contains("text: 23,40 ₼ ödənildi"))
    }

    @Test
    fun formatForClipboard_indentsMultilineValues() {
        val item = full(bigText = "first\n---\nlast").copy(textLines = null)
        val result = formatForClipboard(listOf(item, item.copy(postTime = postTime - 60_000)), zone)
        val lines = result.lines()

        assertEquals(1, lines.count { it == "---" })
        assertTrue(lines.contains("bigText: first"))
        assertTrue(lines.contains("  ---"))
        assertTrue(lines.contains("  last"))
    }
}
