package app.xercizleyici.ui.setup

import android.Manifest
import android.content.ActivityNotFoundException
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import app.xercizleyici.R
import app.xercizleyici.capture.ListenerStatus
import app.xercizleyici.graph
import app.xercizleyici.ui.nav.Routes

private const val TAG = "SetupNav"

fun NavGraphBuilder.setupGraph(nav: NavController) {
    composable(
        route = Routes.SETUP,
        arguments = listOf(navArgument(Routes.ARG_STEP) { type = NavType.IntType }),
    ) { entry ->
        val step = (entry.arguments?.getInt(Routes.ARG_STEP) ?: 1).coerceIn(1, SetupProgress.LAST_STEP)
        val context = LocalContext.current
        val vm: SetupViewModel = viewModel(factory = SetupViewModel.factory(step) { context.graph.settings })
        val state by vm.state.collectAsStateWithLifecycle()

        LaunchedEffect(state.next) {
            when (val next = state.next) {
                is SetupNext.Step -> nav.navigate(Routes.setup(next.step)) { popUpTo(Routes.SETUP) { inclusive = true } }
                SetupNext.Finished -> nav.navigate(Routes.HOME) {
                    popUpTo(nav.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
                null -> return@LaunchedEffect
            }
            vm.onNavigated()
        }

        // Back from a system settings screen or dialog: record whether the permission is now given.
        val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            vm.complete(SetupPermissions.isGranted(context, step))
        }
        val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            vm.complete(granted)
        }

        fun launchFirst(vararg intents: android.content.Intent) {
            for (intent in intents) {
                try {
                    settingsLauncher.launch(intent)
                    return
                } catch (e: ActivityNotFoundException) {
                    Log.w(TAG, "No activity for ${intent.action}", e)
                }
            }
            Toast.makeText(context, R.string.setup_settings_failed, Toast.LENGTH_SHORT).show()
        }

        // Step 4 cannot be checked from here: once the vendor screen was opened, the user confirms with "Hazırdır".
        var backgroundOpened by rememberSaveable { mutableStateOf(false) }

        fun openBackgroundSettings() {
            val group = BackgroundGuide.detect(Build.MANUFACTURER, Build.BRAND)
            if (BackgroundGuide.startFirst(context, BackgroundGuide.intents(context, group))) {
                backgroundOpened = true
            } else {
                Toast.makeText(context, R.string.setup_settings_failed, Toast.LENGTH_SHORT).show()
            }
        }

        // Arriving at step 4 (from step 3, the home banner or the STUCK warning) opens the brand's screen once.
        LaunchedEffect(state.autoOpen) {
            if (state.autoOpen) {
                vm.onAutoOpenHandled()
                openBackgroundSettings()
            }
        }

        SetupScreen(
            state = state,
            onReopen = ::openBackgroundSettings,
            backgroundOpened = backgroundOpened,
            onPrimary = {
                when (step) {
                    1 -> launchFirst(ListenerStatus.settingsIntent())
                    2 -> launchFirst(
                        SetupPermissions.batteryRequestIntent(context),
                        SetupPermissions.batteryFallbackIntent(),
                    )
                    4 -> if (backgroundOpened) vm.complete(true) else openBackgroundSettings()
                    else -> when {
                        SetupPermissions.notificationsGranted(context) -> vm.complete(true)
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else -> launchFirst(SetupPermissions.appNotificationSettingsIntent(context))
                    }
                }
            },
            onSecondary = { vm.complete(SetupPermissions.isGranted(context, step)) },
        )
    }
}
