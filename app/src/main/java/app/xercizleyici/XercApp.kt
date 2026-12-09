package app.xercizleyici

import android.app.Application
import android.content.Context
import android.util.Log
import app.xercizleyici.notify.Channels
import app.xercizleyici.ui.setup.SetupProgress
import app.xercizleyici.work.Scheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class XercApp : Application() {
    lateinit var graph: AppGraph

    /** Process-wide scope for fire-and-forget background work. */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        try {
            Channels.createAll(this)
        } catch (e: Exception) {
            Log.w(TAG, "Notification channels not created", e)
        }
        Scheduler.scheduleAll(this)
        appScope.launch {
            try {
                SetupProgress(graph.settings).migrateBackgroundStep()
            } catch (e: Exception) {
                Log.w(TAG, "Background step migration failed", e)
            }
        }
        appScope.launch {
            try {
                graph.categories.ensureSeeded()
            } catch (e: Exception) {
                Log.w(TAG, "Category seeding failed", e)
            }
        }
    }

    private companion object {
        const val TAG = "XercApp"
    }
}

val Context.graph: AppGraph get() = (applicationContext as XercApp).graph
