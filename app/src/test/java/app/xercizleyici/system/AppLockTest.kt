package app.xercizleyici.system

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {
    private var now = 0L
    private val lock = AppLock(clock = { now })

    @Test
    fun needsUnlock_onStartWhenEnabled() {
        assertTrue(lock.needsUnlock(enabled = true))
        lock.onUnlocked()
        assertFalse(lock.needsUnlock(enabled = true))
    }

    @Test
    fun needsUnlock_neverWhenDisabled() {
        assertFalse(lock.needsUnlock(enabled = false))
        lock.onBackground()
        now += 10 * 60_000L
        lock.onForeground()
        assertFalse(lock.needsUnlock(enabled = false))
    }

    @Test
    fun needsUnlock_afterSixtySeconds() {
        assertTrue(lock.needsUnlock(enabled = true))
        lock.onUnlocked()

        // Exactly 60 s in the background: still unlocked (spec: "1 dəqiqədən çox").
        lock.onBackground()
        now += 60_000L
        lock.onForeground()
        assertFalse(lock.needsUnlock(enabled = true))

        // More than 60 s: locked again.
        lock.onBackground()
        now += 60_001L
        lock.onForeground()
        assertTrue(lock.needsUnlock(enabled = true))
    }

    @Test
    fun enablingMidSession_locksOnlyAfterLongBackground() {
        assertFalse(lock.needsUnlock(enabled = false))
        // Turned on in settings while the app is open: no immediate lock.
        assertFalse(lock.needsUnlock(enabled = true))
        lock.onBackground()
        now += 5_000L
        lock.onForeground()
        assertFalse(lock.needsUnlock(enabled = true))
        lock.onBackground()
        now += 61_000L
        lock.onForeground()
        assertTrue(lock.needsUnlock(enabled = true))
    }

    @Test
    fun foregroundWithoutBackground_keepsState() {
        lock.onUnlocked()
        now += 120_000L
        lock.onForeground()
        assertFalse(lock.needsUnlock(enabled = true))
    }
}
