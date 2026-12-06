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
        assertTrue(CapturedPackages.shouldCapture(CapturedPackages.WALLET))
        assertTrue(CapturedPackages.shouldCapture(CapturedPackages.GMS))
        assertFalse(CapturedPackages.shouldCapture("com.whatsapp"))
        assertFalse(CapturedPackages.shouldCapture("az.kapitalbank.birbank"))
    }

    @Test
    fun extract_readsAllTextFields() {
        val extras = Bundle().apply {
            putCharSequence(Notification.EXTRA_TITLE, "Google Wallet")
            putCharSequence(Notification.EXTRA_TEXT, "Bravo")
            putCharSequence(Notification.EXTRA_BIG_TEXT, "23,40 ₼ · Bravo")
            putCharSequence(Notification.EXTRA_SUB_TEXT, "Visa ••1234")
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
    }

    @Test
    fun extract_blankBecomesNull() {
        val extras = Bundle().apply { putCharSequence(Notification.EXTRA_TEXT, "  ") }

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
    }
}
