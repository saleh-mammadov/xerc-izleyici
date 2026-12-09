package app.xercizleyici.capture

import app.xercizleyici.data.RawNotification
import app.xercizleyici.data.SourceState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureGateTest {
    private val self = "app.xercizleyici"

    private fun decide(
        pkg: String,
        state: String? = null,
        ongoing: Boolean = false,
        autoDetect: Boolean = true,
        looksLikeBank: Boolean = false,
    ) = CaptureGate.decide(pkg, self, ongoing, state, autoDetect) { looksLikeBank }

    private fun raw(pkg: String, key: String) = RawNotification(
        packageName = pkg, notificationKey = key, postTime = 1L, channelId = null, category = null,
        title = null, text = "t", bigText = null, subText = null, tickerText = null, capturedAt = 1L,
    )

    @After
    fun cleanup() {
        PendingBankQuestions.drop("p")
    }

    @Test
    fun gate_allowedCaptures() {
        assertEquals(Gate.CAPTURE, decide("com.ftfarm.leo", SourceState.ALLOWED))
        assertEquals(Gate.CAPTURE, decide(CapturedPackages.WALLET, SourceState.ALLOWED, ongoing = true))
    }

    @Test
    fun gate_gmsOngoingDropped() {
        assertEquals(Gate.DROP, decide(CapturedPackages.GMS, SourceState.ALLOWED, ongoing = true))
        assertEquals(Gate.CAPTURE, decide(CapturedPackages.GMS, SourceState.ALLOWED, ongoing = false))
    }

    @Test
    fun gate_selfAndSystemDropped() {
        assertEquals(Gate.DROP, decide(self, SourceState.ALLOWED, looksLikeBank = true))
        assertEquals(Gate.DROP, decide("android", SourceState.ALLOWED, looksLikeBank = true))
        assertEquals(Gate.DROP, decide("com.android.systemui", SourceState.ALLOWED, looksLikeBank = true))
    }

    @Test
    fun gate_deniedNeverAsks() {
        assertEquals(Gate.DROP, decide("com.whatsapp", SourceState.DENIED, looksLikeBank = true))
    }

    @Test
    fun gate_unknownBankAsks() {
        assertEquals(Gate.ASK, decide("com.some.bank", looksLikeBank = true))
    }

    @Test
    fun gate_unknownChatDrops() {
        assertEquals(Gate.DROP, decide("com.whatsapp", looksLikeBank = false))
    }

    @Test
    fun gate_autoDetectOffDrops() {
        assertEquals(Gate.DROP, decide("com.some.bank", autoDetect = false, looksLikeBank = true))
    }

    @Test
    fun gate_looksLikeBankNotEvaluatedWhenStateKnown() {
        var calls = 0
        CaptureGate.decide("x", self, false, SourceState.ALLOWED, true) { calls++; true }
        CaptureGate.decide("x", self, false, SourceState.DENIED, true) { calls++; true }
        assertEquals(0, calls)
    }

    @Test
    fun pending_secondNotificationDoesNotAskAgain() {
        assertTrue(PendingBankQuestions.hold("p", raw("p", "k1")))
        assertFalse(PendingBankQuestions.hold("p", raw("p", "k2")))
        assertEquals(2, PendingBankQuestions.take("p").size)
        assertEquals(0, PendingBankQuestions.take("p").size)
    }

    @Test
    fun pending_keepsAtMostTenPerPackage() {
        repeat(15) { PendingBankQuestions.hold("p", raw("p", "k$it")) }
        assertEquals(10, PendingBankQuestions.take("p").size)
    }
}
