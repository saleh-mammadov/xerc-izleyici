package app.xercizleyici.system

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.VisibleForTesting
import app.xercizleyici.ui.entry.QuickEntryActivity

/** Quick Settings tile "Nağd xərc": opens the cash entry form and collapses the shade. */
class CashTileService : TileService() {

    /** Test hook for the API 34+ path: the framework call is final and unshadowed by Robolectric. */
    @VisibleForTesting
    internal var collapseAndStart: ((PendingIntent) -> Unit)? = null

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.let {
            it.state = Tile.STATE_ACTIVE
            it.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun(::launchQuickEntry) else launchQuickEntry()
    }

    private fun launchQuickEntry() {
        val intent = QuickEntryActivity.newIntent(this).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                REQUEST_QUICK_ENTRY,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            collapseAndStart?.invoke(pending) ?: startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    private companion object {
        const val REQUEST_QUICK_ENTRY = 1
    }
}
