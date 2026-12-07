package app.xercizleyici.ui.nav

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import app.xercizleyici.R
import app.xercizleyici.ui.theme.XercColors

private data class BottomItem(val route: String, @StringRes val label: Int, val icon: ImageVector)

private val bottomItems = listOf(
    BottomItem(Routes.HOME, R.string.nav_home, Icons.Filled.Home),
    BottomItem(Routes.SUBSCRIPTIONS, R.string.nav_subscriptions, Icons.Filled.Autorenew),
    BottomItem(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings),
)

@Composable
fun BottomBar(nav: NavController, currentRoute: String?) {
    NavigationBar(containerColor = XercColors.Background) {
        bottomItems.forEach { item ->
            val label = stringResource(item.label)
            NavigationBarItem(
                selected = currentRoute == item.route,
                onClick = {
                    if (currentRoute != item.route) {
                        nav.navigate(item.route) {
                            popUpTo(Routes.HOME) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = { Icon(item.icon, contentDescription = null) },
                label = { Text(label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = XercColors.Remaining,
                    selectedTextColor = XercColors.Remaining,
                    unselectedIconColor = XercColors.TextSecondary,
                    unselectedTextColor = XercColors.TextSecondary,
                    indicatorColor = Color.Transparent,
                ),
            )
        }
    }
}
