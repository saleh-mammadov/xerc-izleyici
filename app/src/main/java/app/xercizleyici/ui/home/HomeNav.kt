package app.xercizleyici.ui.home

import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.R
import app.xercizleyici.ui.nav.PlaceholderScreen
import app.xercizleyici.ui.nav.Routes

/** Stub: replaced by the home screen task. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.homeGraph(nav: NavController) {
    composable(Routes.HOME) {
        PlaceholderScreen(stringResource(R.string.stub_home))
    }
}
