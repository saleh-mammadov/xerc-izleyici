package app.xercizleyici.notify

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.capture.PendingBankQuestions
import app.xercizleyici.data.RawNotification
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NewBankReceiverTest {
    private val pkg = "com.example.bank"

    private fun raw(key: String) = RawNotification(
        packageName = pkg, notificationKey = key, postTime = 1L, channelId = null, category = null,
        title = "t", text = "x", bigText = null, subText = null, tickerText = null, capturedAt = 1L,
    )

    @After
    fun tearDown() {
        PendingBankQuestions.drop(pkg)
    }

    @Test
    fun swipedQuestion_dropsHeldNotifications_soNextOneAsksAgain() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(PendingBankQuestions.hold(pkg, raw("k1")))

        NewBankReceiver().onReceive(
            context,
            Intent(context, NewBankReceiver::class.java)
                .putExtra(NewBankReceiver.EXTRA_PKG, pkg)
                .putExtra(NewBankReceiver.EXTRA_DISMISSED, true),
        )

        // A fresh hold is "the first one" again, so the question is shown again.
        assertTrue(PendingBankQuestions.hold(pkg, raw("k2")))
    }
}
