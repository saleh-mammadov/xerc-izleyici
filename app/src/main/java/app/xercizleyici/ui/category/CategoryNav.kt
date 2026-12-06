package app.xercizleyici.ui.category

import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import app.xercizleyici.R
import app.xercizleyici.ui.nav.PlaceholderScreen
import app.xercizleyici.ui.nav.Routes

/** Stub: replaced by the category screen task. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.categoryGraph(nav: NavController) {
    composable(
        route = Routes.CATEGORY,
        arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.LongType }),
    ) {
        PlaceholderScreen(stringResource(R.string.stub_category))
    }
}
