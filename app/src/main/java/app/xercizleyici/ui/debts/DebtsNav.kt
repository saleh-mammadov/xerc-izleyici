package app.xercizleyici.ui.debts

import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.R
import app.xercizleyici.ui.nav.PlaceholderScreen
import app.xercizleyici.ui.nav.Routes

/** Stub: replaced by the debts screen task. */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.debtsGraph(nav: NavController) {
    composable(Routes.DEBTS) {
        PlaceholderScreen(stringResource(R.string.stub_debts))
    }
}
