package app.xercizleyici.ui.review

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.ui.nav.Routes

fun NavGraphBuilder.reviewGraph(nav: NavController) {
    composable(Routes.REVIEW) {
        ReviewRoute(onBack = { nav.popBackStack() })
    }
}
