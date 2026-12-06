package app.xercizleyici.ui.tag

import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import app.xercizleyici.R
import app.xercizleyici.ui.nav.PlaceholderScreen
import app.xercizleyici.ui.nav.Routes

/** Stub: replaced by the tag screen task. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.tagGraph(nav: NavController) {
    composable(
        route = Routes.TAG,
        arguments = listOf(navArgument(Routes.ARG_NAME) { type = NavType.StringType }),
    ) {
        PlaceholderScreen(stringResource(R.string.stub_tag))
    }
}
