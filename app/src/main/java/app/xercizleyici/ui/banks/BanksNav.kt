package app.xercizleyici.ui.banks

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.ui.nav.Routes

fun NavGraphBuilder.banksGraph(nav: NavController) {
    composable(Routes.BANKS) {
        BanksRoute(onBack = { nav.popBackStack() })
    }
}
