package app.xercizleyici.ui.categories

import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.R
import app.xercizleyici.ui.nav.PlaceholderScreen
import app.xercizleyici.ui.nav.Routes

/** Stub: replaced by the categories screen task. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.categoriesGraph(nav: NavController) {
    composable(Routes.CATEGORIES) {
        PlaceholderScreen(stringResource(R.string.stub_categories))
    }
}
