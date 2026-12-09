package app.xercizleyici.notify

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.work.ListenerHealth
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ListenerWarningTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var clock = 1_000_000L
    private val posted = mutableListOf<Pair<ListenerHealth, Intent>>()

    @Before
    fun setUp() {
        context.getSharedPreferences(ListenerWarning.PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        ListenerWarning.poster = { _, health, intent -> posted += health to intent; true }
        ListenerWarning.onboardingDone = { true }
        ListenerWarning.now = { clock }
    }

    @After
    fun tearDown() {
        ListenerWarning.poster = null
        ListenerWarning.onboardingDone = null
        ListenerWarning.now = System::currentTimeMillis
    }

    @Test
    fun warning_notPostedBeforeOnboarding() {
        ListenerWarning.onboardingDone = { false }
        ListenerWarning.update(context, ListenerHealth.ACCESS_OFF)
        ListenerWarning.update(context, ListenerHealth.STUCK)
        assertEquals(0, posted.size)
        // Once onboarding is done the same problem is reported.
        ListenerWarning.onboardingDone = { true }
        ListenerWarning.update(context, ListenerHealth.ACCESS_OFF)
        assertEquals(1, posted.size)
    }

    @Test
    fun warning_accessOff_posts() {
        ListenerWarning.update(context, ListenerHealth.ACCESS_OFF)
        assertEquals(listOf(ListenerHealth.ACCESS_OFF), posted.map { it.first })
    }

    @Test
    fun warning_postedOncePerState() {
        ListenerWarning.update(context, ListenerHealth.ACCESS_OFF)
        ListenerWarning.update(context, ListenerHealth.ACCESS_OFF)
        assertEquals(1, posted.size)
        ListenerWarning.update(context, ListenerHealth.STUCK)
        assertEquals(2, posted.size)
    }

    @Test
    fun warning_failedPost_isRetriedNextRun() {
        ListenerWarning.poster = { _, _, _ -> false }
        ListenerWarning.update(context, ListenerHealth.ACCESS_OFF)
        var calls = 0
        ListenerWarning.poster = { _, _, _ -> calls++; true }
        ListenerWarning.update(context, ListenerHealth.ACCESS_OFF)
        assertEquals(1, calls)
    }

    @Test
    fun warning_ok_cancelsAndResets() {
        ListenerWarning.poster = null
        shadowOf(context as Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val nm = context.getSystemService(NotificationManager::class.java)
        ListenerWarning.update(context, ListenerHealth.ACCESS_OFF)
        assertEquals(1, shadowOf(nm).allNotifications.size)
        ListenerWarning.update(context, ListenerHealth.OK)
        assertEquals(0, shadowOf(nm).allNotifications.size)

        // The state cleared; the same problem right back is not announced again within 24 h.
        ListenerWarning.poster = { _, h, i -> posted += h to i; true }
        ListenerWarning.update(context, ListenerHealth.ACCESS_OFF)
        assertEquals(0, posted.size)
    }

    @Test
    fun warning_sameStateWithin24h_notReposted() {
        ListenerWarning.update(context, ListenerHealth.STUCK)
        ListenerWarning.update(context, ListenerHealth.OK)
        clock += 23L * 3_600_000
        ListenerWarning.update(context, ListenerHealth.STUCK)
        assertEquals(1, posted.size)
    }

    @Test
    fun warning_sameStateAfter24h_reposted() {
        ListenerWarning.update(context, ListenerHealth.STUCK)
        ListenerWarning.update(context, ListenerHealth.OK)
        clock += 25L * 3_600_000
        ListenerWarning.update(context, ListenerHealth.STUCK)
        assertEquals(2, posted.size)
    }

    @Test
    fun warning_tapOpensRightStep() {
        assertEquals(1, ListenerWarning.tapIntent(context, ListenerHealth.ACCESS_OFF).getIntExtra(ListenerWarning.EXTRA_SETUP_STEP, -1))
        assertEquals(4, ListenerWarning.tapIntent(context, ListenerHealth.STUCK).getIntExtra(ListenerWarning.EXTRA_SETUP_STEP, -1))
        ListenerWarning.update(context, ListenerHealth.STUCK)
        assertTrue(posted.single().second.hasExtra(ListenerWarning.EXTRA_SETUP_STEP))
        assertEquals(4, posted.single().second.getIntExtra(ListenerWarning.EXTRA_SETUP_STEP, -1))
    }
}
