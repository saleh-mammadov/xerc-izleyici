package app.xercizleyici.ui.onboarding

import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.R
import app.xercizleyici.ui.nav.PlaceholderScreen
import app.xercizleyici.ui.nav.Routes

/** Stub: replaced by the onboarding screen task. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.onboardingGraph(nav: NavController) {
    composable(Routes.ONBOARDING) {
        PlaceholderScreen(stringResource(R.string.stub_onboarding))
    }
}
