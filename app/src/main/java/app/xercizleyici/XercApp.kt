package app.xercizleyici

import android.app.Application
import android.content.Context
import android.util.Log
import app.xercizleyici.notify.Channels

class XercApp : Application() {
    lateinit var graph: AppGraph

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        try {
            Channels.createAll(this)
        } catch (e: Exception) {
            Log.w(TAG, "Notification channels not created", e)
        }
    }

    private companion object {
        const val TAG = "XercApp"
    }
}

val Context.graph: AppGraph get() = (applicationContext as XercApp).graph
