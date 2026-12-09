package app.xercizleyici.ui.setup

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.core.net.toUri

enum class BrandGroup { XIAOMI, SAMSUNG, HUAWEI, OPPO, VIVO, OTHER }

/** A vendor system screen that lets the user keep the app alive in the background. */
data class ScreenCandidate(
    val pkg: String,
    val cls: String,
    val action: String? = null,
    /** Extra name to value; [BackgroundGuide.PACKAGE] and [BackgroundGuide.LABEL] are filled in at build time. */
    val extras: Map<String, String> = emptyMap(),
)

/** Brand-specific "run in background" guidance for setup step 4. */
object BackgroundGuide {
    const val PACKAGE = "{package}"
    const val LABEL = "{label}"
    private const val TAG = "BackgroundGuide"

    private val xiaomi = listOf(
        ScreenCandidate("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        ScreenCandidate(
            "com.miui.powerkeeper",
            "com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
            action = "miui.intent.action.HIDDEN_APPS_CONFIG_ACTIVITY",
            extras = mapOf("package_name" to PACKAGE, "package_label" to LABEL),
        ),
    )
    private val samsung = listOf(
        ScreenCandidate("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
    )
    private val huawei = listOf(
        ScreenCandidate("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        ScreenCandidate("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
        ScreenCandidate("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
    )
    private val oppo = listOf(
        ScreenCandidate("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        ScreenCandidate("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
        ScreenCandidate("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
        ScreenCandidate("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
    )
    private val vivo = listOf(
        ScreenCandidate("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
        ScreenCandidate("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
    )

    /** Either [manufacturer] or [brand] may identify the group (POCO reports manufacturer Xiaomi, brand POCO). */
    fun detect(manufacturer: String?, brand: String?): BrandGroup {
        val names = listOfNotNull(manufacturer, brand).map { it.trim().lowercase() }
        fun has(vararg keys: String) = names.any { it in keys }
        return when {
            has("xiaomi", "redmi", "poco") -> BrandGroup.XIAOMI
            has("samsung") -> BrandGroup.SAMSUNG
            has("huawei", "honor") -> BrandGroup.HUAWEI
            has("oppo", "realme", "oneplus") -> BrandGroup.OPPO
            has("vivo", "iqoo") -> BrandGroup.VIVO
            else -> BrandGroup.OTHER
        }
    }

    fun candidates(group: BrandGroup): List<ScreenCandidate> = when (group) {
        BrandGroup.XIAOMI -> xiaomi
        BrandGroup.SAMSUNG -> samsung
        BrandGroup.HUAWEI -> huawei
        BrandGroup.OPPO -> oppo
        BrandGroup.VIVO -> vivo
        BrandGroup.OTHER -> emptyList()
    }

    /** Candidate screens as explicit intents; Samsung opens app details first; app details always comes last. */
    fun intents(context: Context, group: BrandGroup): List<Intent> {
        val label = try {
            context.applicationInfo.loadLabel(context.packageManager).toString()
        } catch (_: Exception) {
            context.packageName
        }
        val details = { appDetails(context) }
        val screens = candidates(group).map { c ->
            Intent().apply {
                setClassName(c.pkg, c.cls)
                c.action?.let { action = it }
                for ((k, v) in c.extras) {
                    putExtra(k, v.replace(PACKAGE, context.packageName).replace(LABEL, label))
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        val head = if (group == BrandGroup.SAMSUNG) listOf(details()) else emptyList()
        return head + screens + details()
    }

    private fun appDetails(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * Starts the first intent that works. Vendor components that do not resolve are skipped; one that exists but
     * refuses to start (SecurityException, MIUI) falls through to the next. Returns false only if none started.
     */
    fun startFirst(
        context: Context,
        intents: List<Intent>,
        start: (Intent) -> Unit = context::startActivity,
    ): Boolean {
        for (intent in intents) {
            try {
                if (intent.component != null && context.packageManager.resolveActivity(intent, 0) == null) continue
                start(intent)
                return true
            } catch (e: RuntimeException) {
                // SecurityException (MIUI), ActivityNotFoundException and any other OEM quirk: try the next screen.
                Log.w(TAG, "Could not start ${intent.component ?: intent.action}", e)
            }
        }
        return false
    }
}
