package app.xercizleyici.ui.onboarding

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.graph
import app.xercizleyici.ui.nav.Routes

fun NavGraphBuilder.onboardingGraph(nav: NavController) {
    composable(Routes.ONBOARDING) {
        val context = LocalContext.current
        val vm: OnboardingViewModel = viewModel(factory = OnboardingViewModel.factory { context.graph.budget })
        val state by vm.state.collectAsStateWithLifecycle()
        LaunchedEffect(state.started) {
            if (state.started) {
                nav.navigate(Routes.setup(1)) {
                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
        OnboardingScreen(
            state = state,
            onKey = vm::onKey,
            onBackspace = vm::onBackspace,
            onPreset = vm::onPreset,
            onStart = vm::start,
        )
    }
}
