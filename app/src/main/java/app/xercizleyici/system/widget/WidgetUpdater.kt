package app.xercizleyici.system.widget

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CancellationException

object WidgetUpdater {
    /** Refreshes every placed widget; never throws. */
    suspend fun update(context: Context) {
        try {
            ExpenseWidget().updateAll(context.applicationContext)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("WidgetUpdater", "Widget update failed", e)
        }
    }
}
