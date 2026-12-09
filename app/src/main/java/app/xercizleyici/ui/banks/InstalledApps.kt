package app.xercizleyici.ui.banks

import android.content.Intent
import android.content.pm.PackageManager

data class AppEntry(val packageName: String, val label: String)

object InstalledApps {
    private const val OWN_PACKAGE = "app.xercizleyici"

    /** Apps with a launcher entry, sorted by label, excluding this app. Needs the manifest `<queries>` entry. */
    fun launchable(pm: PackageManager, ownPackage: String = OWN_PACKAGE): List<AppEntry> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { (pkg, _) -> pkg != ownPackage }
            .distinctBy { it.first }
            .map { (pkg, label) -> AppEntry(pkg, label) }
            .sortedBy { it.label.lowercase() }
    }
}
