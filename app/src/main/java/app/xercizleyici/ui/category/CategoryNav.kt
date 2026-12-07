package app.xercizleyici.ui.category

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.ui.nav.Routes

/**
 * `category/{id}` with optional `?start=&end=` (see [Routes.category]): expenses of one category in the
 * given period, or in the current budget period when absent.
 */
fun NavGraphBuilder.categoryGraph(nav: NavController) {
    composable(
        route = Routes.CATEGORY_WITH_RANGE,
        arguments = listOf(
            navArgument(Routes.ARG_ID) { type = NavType.LongType },
            navArgument(Routes.ARG_START) { type = NavType.LongType; defaultValue = CategoryRanges.NONE },
            navArgument(Routes.ARG_END) { type = NavType.LongType; defaultValue = CategoryRanges.NONE },
        ),
    ) { entry ->
        val args = entry.arguments
        val id = args?.getLong(Routes.ARG_ID) ?: CategoryIds.KATEQORIYASIZ
        val range = CategoryRanges.fromArgs(
            args?.getLong(Routes.ARG_START, CategoryRanges.NONE) ?: CategoryRanges.NONE,
            args?.getLong(Routes.ARG_END, CategoryRanges.NONE) ?: CategoryRanges.NONE,
        )
        val vm: CategoryViewModel = viewModel(factory = CategoryViewModel.factory(id, range))
        CategoryScreen(
            vm,
            onBack = { nav.popBackStack() },
            onOpenTag = { name -> nav.navigate(Routes.tag(name)) },
        )
    }
}
