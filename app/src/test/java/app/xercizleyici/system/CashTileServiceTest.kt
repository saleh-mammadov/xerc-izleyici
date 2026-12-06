package app.xercizleyici.system

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import app.xercizleyici.ui.entry.QuickEntryActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class CashTileServiceTest {

    @Test
    @Config(sdk = [34])
    fun tile_startsQuickEntry() {
        val service = Robolectric.setupService(CashTileService::class.java)
        var launched: PendingIntent? = null
        service.collapseAndStart = { launched = it }

        service.onClick()

        val pending = assertNotNull_(launched)
        assertTrue(pending.isActivity)
        val intent = shadowOf(pending).savedIntent
        assertQuickEntry(intent)
    }

    @Test
    @Config(sdk = [33])
    fun tile_startsQuickEntry_beforeApi34() {
        val service = Robolectric.setupService(CashTileService::class.java)

        service.onClick()

        val intent = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertQuickEntry(intent)
    }

    private fun assertQuickEntry(intent: Intent?) {
        assertNotNull(intent)
        assertEquals(QuickEntryActivity::class.java.name, intent!!.component?.className)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertFalse(intent.hasExtra(QuickEntryActivity.EXTRA_EXPENSE_ID))
    }

    private fun <T> assertNotNull_(value: T?): T {
        assertNotNull(value)
        return value!!
    }
}
