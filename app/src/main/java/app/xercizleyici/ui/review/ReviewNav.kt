package app.xercizleyici.ui.review

import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.R
import app.xercizleyici.ui.nav.PlaceholderScreen
import app.xercizleyici.ui.nav.Routes

/** Stub: replaced by the review screen task. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.reviewGraph(nav: NavController) {
    composable(Routes.REVIEW) {
        PlaceholderScreen(stringResource(R.string.stub_review))
    }
}
