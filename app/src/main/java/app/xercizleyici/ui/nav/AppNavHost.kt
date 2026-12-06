package app.xercizleyici.ui.nav

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import app.xercizleyici.ui.raw.rawGraph
import app.xercizleyici.ui.categories.categoriesGraph
import app.xercizleyici.ui.category.categoryGraph
import app.xercizleyici.ui.debts.debtsGraph
import app.xercizleyici.ui.home.homeGraph
import app.xercizleyici.ui.onboarding.onboardingGraph
import app.xercizleyici.ui.review.reviewGraph
import app.xercizleyici.ui.settings.settingsGraph
import app.xercizleyici.ui.setup.setupGraph
import app.xercizleyici.ui.subscriptions.subscriptionsGraph
import app.xercizleyici.ui.tag.tagGraph
import app.xercizleyici.ui.theme.XercColors

@Composable
fun AppNavHost(nav: NavHostController, startDestination: String, modifier: Modifier = Modifier) {
    val backStackEntry by nav.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    Scaffold(
        modifier = modifier,
        containerColor = XercColors.Background,
        bottomBar = {
            if (currentRoute in Routes.bottomBarRoutes) BottomBar(nav, currentRoute)
        },
    ) { innerPadding ->
        NavHost(
            navController = nav,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
        ) {
            onboardingGraph(nav)
            setupGraph(nav)
            homeGraph(nav)
            categoryGraph(nav)
            reviewGraph(nav)
            debtsGraph(nav)
            tagGraph(nav)
            subscriptionsGraph(nav)
            categoriesGraph(nav)
            settingsGraph(nav)
            rawGraph(nav)
        }
    }
}

/** Temporary screen body used by stub graphs until the real screen exists. */
@Composable
fun PlaceholderScreen(name: String) {
    Text(
        text = name,
        style = MaterialTheme.typography.titleLarge,
        color = XercColors.TextPrimary,
        modifier = Modifier.fillMaxSize().wrapContentSize(),
    )
}
