package app.xercizleyici.capture

import android.app.Notification
import android.os.Bundle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NotificationExtractorTest {

    @Test
    fun shouldCapture_onlyWalletAndGms() {
        assertTrue(CapturedPackages.shouldCapture(CapturedPackages.WALLET, isOngoing = false))
        assertTrue(CapturedPackages.shouldCapture(CapturedPackages.GMS, isOngoing = false))
        assertFalse(CapturedPackages.shouldCapture("com.whatsapp", isOngoing = false))
        assertFalse(CapturedPackages.shouldCapture("az.kapitalbank.birbank", isOngoing = false))
    }

    @Test
    fun shouldCapture_skipsOngoingGms() {
        assertFalse(CapturedPackages.shouldCapture(CapturedPackages.GMS, isOngoing = true))
    }

    @Test
    fun shouldCapture_keepsOngoingWallet() {
        assertTrue(CapturedPackages.shouldCapture(CapturedPackages.WALLET, isOngoing = true))
    }

    @Test
    fun extract_readsAllTextFields() {
        val extras = Bundle().apply {
            putCharSequence(Notification.EXTRA_TITLE, "Google Wallet")
            putCharSequence(Notification.EXTRA_TEXT, "Bravo")
            putCharSequence(Notification.EXTRA_BIG_TEXT, "23,40 ₼ · Bravo")
            putCharSequence(Notification.EXTRA_SUB_TEXT, "Visa ••1234")
            putCharSequence(Notification.EXTRA_TITLE_BIG, "Ödəniş")
            putCharSequence(Notification.EXTRA_SUMMARY_TEXT, "2 ödəniş")
            putCharSequence(Notification.EXTRA_INFO_TEXT, "info")
            putCharSequenceArray(
                Notification.EXTRA_TEXT_LINES,
                arrayOf<CharSequence>("Bravo 23,40 ₼", "Araz 5,00 ₼"),
            )
        }

        val n = NotificationExtractor.extract(
            packageName = CapturedPackages.WALLET,
            key = "0|com.google.android.apps.walletnfcrel|1|null|10123",
            postTime = 1_000L,
            channelId = "payments",
            category = Notification.CATEGORY_STATUS,
            extras = extras,
            tickerText = "t",
            now = 2_000L,
        )

        assertEquals(CapturedPackages.WALLET, n.packageName)
        assertEquals("0|com.google.android.apps.walletnfcrel|1|null|10123", n.notificationKey)
        assertEquals(1_000L, n.postTime)
        assertEquals("payments", n.channelId)
        assertEquals(Notification.CATEGORY_STATUS, n.category)
        assertEquals("Google Wallet", n.title)
        assertEquals("Bravo", n.text)
        assertEquals("23,40 ₼ · Bravo", n.bigText)
        assertEquals("Visa ••1234", n.subText)
        assertEquals("t", n.tickerText)
        assertEquals("Ödəniş", n.titleBig)
        assertEquals("2 ödəniş", n.summaryText)
        assertEquals("info", n.infoText)
        assertEquals("Bravo 23,40 ₼\nAraz 5,00 ₼", n.textLines)
        assertEquals(2_000L, n.capturedAt)
    }

    @Test
    fun extract_handlesMissingExtras() {
        val n = NotificationExtractor.extract(
            packageName = CapturedPackages.GMS,
            key = "k",
            postTime = 1L,
            channelId = null,
            category = null,
            extras = Bundle(),
            tickerText = null,
            now = 2L,
        )

        assertNull(n.title)
        assertNull(n.text)
        assertNull(n.bigText)
        assertNull(n.subText)
        assertNull(n.tickerText)
        assertNull(n.titleBig)
        assertNull(n.summaryText)
        assertNull(n.infoText)
        assertNull(n.textLines)
    }

    @Test
    fun extract_blankBecomesNull() {
        val extras = Bundle().apply {
            putCharSequence(Notification.EXTRA_TEXT, "  ")
            putCharSequence(Notification.EXTRA_SUMMARY_TEXT, " ")
            putCharSequenceArray(Notification.EXTRA_TEXT_LINES, arrayOf<CharSequence>(" ", ""))
        }

        val n = NotificationExtractor.extract(
            packageName = CapturedPackages.WALLET,
            key = "k",
            postTime = 1L,
            channelId = null,
            category = null,
            extras = extras,
            tickerText = null,
            now = 2L,
        )

        assertNull(n.text)
        assertNull(n.summaryText)
        assertNull(n.textLines)
    }

    @Test
    fun extract_failingExtraStillKeepsRow() {
        val n = NotificationExtractor.extract(
            packageName = CapturedPackages.WALLET,
            key = "k",
            postTime = 7L,
            channelId = "c",
            category = null,
            tickerText = null,
            now = 8L,
            readText = { name ->
                if (name == Notification.EXTRA_TITLE) throw RuntimeException("bad parcel")
                if (name == Notification.EXTRA_TEXT) "Bravo" else null
            },
            readLines = { throw RuntimeException("bad parcel") },
        )

        assertEquals(CapturedPackages.WALLET, n.packageName)
        assertEquals("k", n.notificationKey)
        assertEquals(7L, n.postTime)
        assertNull(n.title)
        assertNull(n.textLines)
        assertEquals("Bravo", n.text)
    }
}
