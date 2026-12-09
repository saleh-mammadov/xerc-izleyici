package app.xercizleyici.ui.setup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.settings.AppSettings
import app.xercizleyici.settings.SettingsStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SetupProgressTest {
    private lateinit var settings: SettingsStore

    @Before
    fun setUp() = runTest {
        settings = SettingsStore(ApplicationProvider.getApplicationContext<Context>())
        settings.update { AppSettings() }
    }

    @Test
    fun complete_recordsSkippedStepsAndFinishesOnLast() = runTest {
        val guide = SetupProgress(settings)
        assertEquals(SetupNext.Step(2), guide.complete(step = 1, granted = false))
        assertEquals(setOf(1), settings.current().setupStepsSkipped)
        assertFalse(settings.current().onboardingDone)

        assertEquals(SetupNext.Step(3), guide.complete(step = 2, granted = true))
        assertEquals(setOf(1), settings.current().setupStepsSkipped)

        assertEquals(SetupNext.Step(4), guide.complete(step = 3, granted = false))
        assertEquals(setOf(1, 3), settings.current().setupStepsSkipped)
        assertFalse(settings.current().onboardingDone)

        assertEquals(SetupNext.Finished, guide.complete(step = 4, granted = true))
        assertEquals(setOf(1, 3), settings.current().setupStepsSkipped)
        assertTrue(settings.current().onboardingDone)
    }

    @Test
    fun complete_grantedLater_clearsSkip() = runTest {
        settings.update { it.copy(setupStepsSkipped = setOf(2)) }
        SetupProgress(settings).complete(step = 2, granted = true)
        assertEquals(emptySet<Int>(), settings.current().setupStepsSkipped)
    }
}
