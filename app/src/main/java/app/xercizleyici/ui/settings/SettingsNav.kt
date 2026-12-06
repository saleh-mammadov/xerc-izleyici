package app.xercizleyici.ui.settings

import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.R
import app.xercizleyici.ui.nav.PlaceholderScreen
import app.xercizleyici.ui.nav.Routes

/** Stub: replaced by the settings screen task. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.settingsGraph(nav: NavController) {
    composable(Routes.SETTINGS) {
        PlaceholderScreen(stringResource(R.string.stub_settings))
    }
}
