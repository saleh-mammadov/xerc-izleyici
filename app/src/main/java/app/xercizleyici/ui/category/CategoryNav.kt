package app.xercizleyici.ui.category

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.ui.nav.Routes

/** CATEGORY/{id}: expenses of one category in the current budget period. */
fun NavGraphBuilder.categoryGraph(nav: NavController) {
    composable(
        route = Routes.CATEGORY,
        arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.LongType }),
    ) { entry ->
        val id = entry.arguments?.getLong(Routes.ARG_ID) ?: CategoryIds.KATEQORIYASIZ
        val vm: CategoryViewModel = viewModel(factory = CategoryViewModel.factory(id))
        CategoryScreen(vm, onBack = { nav.popBackStack() })
    }
}
