package app.xercizleyici

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import app.xercizleyici.ui.nav.AppNavHost
import app.xercizleyici.ui.nav.Routes
import app.xercizleyici.ui.theme.XercColors
import app.xercizleyici.ui.theme.XercTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = graph.settings
        setContent {
            XercTheme {
                // Decided once from stored settings; stays fixed for this activity.
                var startDestination by rememberSaveable { mutableStateOf<String?>(null) }
                LaunchedEffect(Unit) {
                    if (startDestination != null) return@LaunchedEffect
                    val onboardingDone = runCatching { settings.current().onboardingDone }
                        .getOrDefault(false)
                    startDestination = if (onboardingDone) Routes.HOME else Routes.ONBOARDING
                }
                val start = startDestination
                if (start == null) {
                    Box(Modifier.fillMaxSize().background(XercColors.Background))
                } else {
                    AppNavHost(nav = rememberNavController(), startDestination = start)
                }
            }
        }
    }
}
