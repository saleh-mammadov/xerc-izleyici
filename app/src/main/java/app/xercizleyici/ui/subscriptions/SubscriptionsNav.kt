package app.xercizleyici.ui.subscriptions

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import app.xercizleyici.ui.nav.Routes

fun NavGraphBuilder.subscriptionsGraph(nav: NavController) {
    composable(Routes.SUBSCRIPTIONS) {
        SubscriptionsRoute(
            onAdd = { nav.navigate(Routes.subscriptionEdit(0)) },
            onOpen = { id -> nav.navigate(Routes.subscriptionEdit(id)) },
        )
    }
    composable(
        route = Routes.SUBSCRIPTION_EDIT,
        arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.LongType }),
    ) { entry ->
        val id = entry.arguments?.getLong(Routes.ARG_ID) ?: 0L
        SubscriptionEditRoute(id = id, onClose = { nav.popBackStack() })
    }
}
