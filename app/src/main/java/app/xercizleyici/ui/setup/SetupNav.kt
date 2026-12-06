package app.xercizleyici.ui.setup

import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import app.xercizleyici.R
import app.xercizleyici.ui.nav.PlaceholderScreen
import app.xercizleyici.ui.nav.Routes

/** Stub: replaced by the setup screen task. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.setupGraph(nav: NavController) {
    composable(
        route = Routes.SETUP,
        arguments = listOf(navArgument(Routes.ARG_STEP) { type = NavType.IntType }),
    ) {
        PlaceholderScreen(stringResource(R.string.stub_setup))
    }
}
