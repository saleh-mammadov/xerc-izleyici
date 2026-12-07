package app.xercizleyici.ui.raw

import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.ui.capture.CaptureScreen
import app.xercizleyici.ui.capture.CaptureViewModel
import app.xercizleyici.ui.nav.Routes

/** Raw Wallet notifications list (the Plan 1 capture screen, restyled with the kit). */
fun NavGraphBuilder.rawGraph(nav: NavController) {
    composable(Routes.RAW) {
        val context = LocalContext.current
        val viewModel: CaptureViewModel = viewModel(
            factory = CaptureViewModel.Factory(context.applicationContext),
        )
        CaptureScreen(viewModel, onBack = { nav.popBackStack() })
    }
}
