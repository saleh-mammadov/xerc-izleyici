package app.xercizleyici.ui.categories

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.ui.nav.Routes

fun NavGraphBuilder.categoriesGraph(nav: NavController) {
    composable(Routes.CATEGORIES) {
        CategoriesRoute(onBack = { nav.popBackStack() })
    }
}
