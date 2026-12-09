package app.xercizleyici.ui.settings

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.ui.nav.Routes

fun NavGraphBuilder.settingsGraph(nav: NavController) {
    composable(Routes.SETTINGS) {
        SettingsRoute(
            onCategories = { nav.navigate(Routes.CATEGORIES) },
            onDebts = { nav.navigate(Routes.DEBTS) },
            onRaw = { nav.navigate(Routes.RAW) },
            onBanks = { nav.navigate(Routes.BANKS) },
        )
    }
}
