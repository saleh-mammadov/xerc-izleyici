package app.xercizleyici

import android.content.Context
import app.xercizleyici.data.AppDatabase
import app.xercizleyici.settings.SettingsStore

/** Manual dependency graph, one per process (held by [XercApp]). */
class AppGraph(context: Context) {
    private val appContext = context.applicationContext

    val db: AppDatabase by lazy { AppDatabase.get(appContext) }
    val settings: SettingsStore by lazy { SettingsStore(appContext) }
}
