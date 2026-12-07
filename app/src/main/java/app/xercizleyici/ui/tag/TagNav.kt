package app.xercizleyici.ui.tag

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import app.xercizleyici.ui.nav.Routes

fun NavGraphBuilder.tagGraph(nav: NavController) {
    composable(
        route = Routes.TAG,
        arguments = listOf(navArgument(Routes.ARG_NAME) { type = NavType.StringType }),
    ) { entry ->
        val raw = entry.arguments?.getString(Routes.ARG_NAME).orEmpty()
        TagRoute(name = raw, onBack = { nav.popBackStack() })
    }
}
