package app.xercizleyici.ui.debts

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.ui.nav.Routes

fun NavGraphBuilder.debtsGraph(nav: NavController) {
    composable(Routes.DEBTS) {
        DebtsRoute(onBack = { nav.popBackStack() })
    }
}
