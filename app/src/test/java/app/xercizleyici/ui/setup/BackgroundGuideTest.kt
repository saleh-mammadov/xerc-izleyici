package app.xercizleyici.ui.setup

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.settings.AppSettings
import app.xercizleyici.settings.SettingsStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class BackgroundGuideTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun detect_poco() = assertEquals(BrandGroup.XIAOMI, BackgroundGuide.detect("Xiaomi", "POCO"))
    @Test fun detect_redmi() = assertEquals(BrandGroup.XIAOMI, BackgroundGuide.detect("Xiaomi", "Redmi"))
    @Test fun detect_samsung() = assertEquals(BrandGroup.SAMSUNG, BackgroundGuide.detect("samsung", "samsung"))
    @Test fun detect_honor() = assertEquals(BrandGroup.HUAWEI, BackgroundGuide.detect("HONOR", "HONOR"))
    @Test fun detect_oneplus() = assertEquals(BrandGroup.OPPO, BackgroundGuide.detect("OnePlus", "OnePlus"))
    @Test fun detect_realme() = assertEquals(BrandGroup.OPPO, BackgroundGuide.detect("realme", "realme"))
    @Test fun detect_iqoo() = assertEquals(BrandGroup.VIVO, BackgroundGuide.detect("vivo", "iQOO"))
    @Test fun detect_pixel() = assertEquals(BrandGroup.OTHER, BackgroundGuide.detect("Google", "google"))
    @Test fun detect_nulls() = assertEquals(BrandGroup.OTHER, BackgroundGuide.detect(null, null))

    @Test
    fun candidates_xiaomi_autostartFirst() {
        val c = BackgroundGuide.candidates(BrandGroup.XIAOMI)
        assertEquals("com.miui.securitycenter", c.first().pkg)
        assertEquals("com.miui.permcenter.autostart.AutoStartManagementActivity", c.first().cls)
    }

    @Test
    fun intents_alwaysEndWithAppDetails() {
        for (group in BrandGroup.values()) {
            val last = BackgroundGuide.intents(context, group).last()
            assertEquals(group.name, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, last.action)
            assertEquals("package:${context.packageName}", last.dataString)
            assertTrue(last.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        }
    }

    @Test
    fun intents_xiaomiHiddenAppsCarriesPackageAndLabel() {
        val i = BackgroundGuide.intents(context, BrandGroup.XIAOMI)[1]
        assertEquals(context.packageName, i.getStringExtra("package_name"))
        assertFalse(i.getStringExtra("package_label").isNullOrEmpty())
    }

    @Test
    fun startFirst_skipsUnresolvable() {
        val intents = BackgroundGuide.intents(context, BrandGroup.XIAOMI)
        val started = mutableListOf<Intent>()
        assertTrue(BackgroundGuide.startFirst(context, intents) { started += it })
        assertEquals(1, started.size)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started.single().action)
    }

    @Test
    fun startFirst_usesResolvableCandidate() {
        val intents = BackgroundGuide.intents(context, BrandGroup.XIAOMI)
        val c = intents.first().component!!
        val info = ResolveInfo().apply { activityInfo = ActivityInfo().apply { packageName = c.packageName; name = c.className } }
        shadowOf(context.packageManager).addResolveInfoForIntent(Intent().setComponent(ComponentName(c.packageName, c.className)), info)
        val started = mutableListOf<Intent>()
        assertTrue(BackgroundGuide.startFirst(context, intents) { started += it })
        assertEquals(c, started.single().component)
    }

    @Test
    fun startFirst_fallsBackOnSecurityException() {
        val a = Intent("a")
        val b = Intent("b")
        val started = mutableListOf<Intent>()
        val ok = BackgroundGuide.startFirst(context, listOf(a, b)) {
            if (it === a) throw SecurityException("MIUI") else started += it
        }
        assertTrue(ok)
        assertEquals(listOf(b), started)
    }

    @Test
    fun startFirst_fallsBackOnRuntimeException() {
        val a = Intent("a")
        val b = Intent("b")
        val started = mutableListOf<Intent>()
        assertTrue(BackgroundGuide.startFirst(context, listOf(a, b)) {
            if (it === a) throw IllegalStateException("odd OEM screen") else started += it
        })
        assertEquals(listOf(b), started)
    }

    @Test
    fun intents_samsung_appDetailsFirst() {
        val intents = BackgroundGuide.intents(context, BrandGroup.SAMSUNG)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intents.first().action)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intents.last().action)
        assertEquals("com.samsung.android.lool", intents[1].component?.packageName)
    }

    @Test
    fun step4_autoOpensOncePerArrival() = runTest {
        val settings = SettingsStore(context)
        val arrival = SetupViewModel(step = 4, settings = settings)
        assertTrue(arrival.state.value.autoOpen)          // first arrival requests the open
        arrival.onAutoOpenHandled()
        assertFalse(arrival.state.value.autoOpen)         // recomposition / rotation / coming back: no reopen
        assertTrue(SetupViewModel(step = 4, settings = settings).state.value.autoOpen) // a new arrival does
        assertFalse(SetupViewModel(step = 3, settings = settings).state.value.autoOpen)
    }

    @Test
    fun startFirst_returnsFalseWhenNothingStarts() {
        assertFalse(BackgroundGuide.startFirst(context, listOf(Intent("a"))) { throw SecurityException() })
    }

    @Test
    fun existingUser_step4MarkedSkippedOnce() = runTest {
        val settings = SettingsStore(context)
        settings.update { AppSettings(onboardingDone = true) }
        val progress = SetupProgress(settings)
        progress.migrateBackgroundStep()
        assertEquals(setOf(4), settings.current().setupStepsSkipped)
        assertTrue(settings.current().backgroundStepSeen)
        settings.update { it.copy(setupStepsSkipped = emptySet()) } // user fixed it
        progress.migrateBackgroundStep()
        assertEquals(emptySet<Int>(), settings.current().setupStepsSkipped)
    }

    @Test
    fun newUser_migrationDoesNothing() = runTest {
        val settings = SettingsStore(context)
        settings.update { AppSettings(onboardingDone = false) }
        SetupProgress(settings).migrateBackgroundStep()
        assertEquals(emptySet<Int>(), settings.current().setupStepsSkipped)
        assertFalse(settings.current().backgroundStepSeen)
    }

    @Test
    fun step4_done_completesOnboarding() = runTest {
        val settings = SettingsStore(context)
        settings.update { AppSettings(setupStepsSkipped = setOf(4)) }
        assertEquals(SetupNext.Finished, SetupProgress(settings).complete(step = 4, granted = true))
        val s = settings.current()
        assertTrue(s.onboardingDone)
        assertTrue(s.backgroundStepSeen)
        assertFalse(4 in s.setupStepsSkipped)
    }

    @Test
    fun step4_sonraAfterOpening_staysSkipped() = runTest {
        val settings = SettingsStore(context)
        settings.update { AppSettings(setupStepsSkipped = setOf(4)) }
        // "Sonra" never confirms: SetupNav passes isGranted(4), which must be false even after the page was opened.
        assertFalse(SetupPermissions.isGranted(context, 4))
        SetupProgress(settings).complete(step = 4, granted = SetupPermissions.isGranted(context, 4))
        assertEquals(setOf(4), settings.current().setupStepsSkipped)
    }
}
