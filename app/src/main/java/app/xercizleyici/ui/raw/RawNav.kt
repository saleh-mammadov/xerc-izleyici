package app.xercizleyici.ui.raw

import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.ui.capture.CaptureScreen
import app.xercizleyici.ui.capture.CaptureViewModel
import app.xercizleyici.ui.nav.Routes

/** Stub: shows the Plan 1 capture screen until the raw list task replaces it. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.rawGraph(nav: NavController) {
    composable(Routes.RAW) {
        val context = LocalContext.current
        val viewModel: CaptureViewModel = viewModel(
            factory = CaptureViewModel.Factory(context.applicationContext),
        )
        CaptureScreen(viewModel)
    }
}
