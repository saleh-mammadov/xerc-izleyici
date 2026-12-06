package app.xercizleyici

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.rememberNavController
import app.xercizleyici.system.AppLock
import app.xercizleyici.system.AppLockPrompt
import app.xercizleyici.system.LockScreen
import app.xercizleyici.ui.nav.AppNavHost
import app.xercizleyici.ui.nav.Routes
import app.xercizleyici.ui.theme.XercColors
import app.xercizleyici.ui.theme.XercTheme
import kotlinx.coroutines.launch

/** FragmentActivity so BiometricPrompt can attach (spec 7.11). */
class MainActivity : FragmentActivity() {
    private val lock = AppLock.shared
    private lateinit var prompt: AppLockPrompt

    /** Last known `biometricLockEnabled`; null until settings are first read. */
    private var lockEnabled: Boolean? = null

    /** null = not decided yet (black screen), true = lock screen, false = app. */
    private var locked by mutableStateOf<Boolean?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val graph = graph
        prompt = AppLockPrompt(this) {
            lock.onUnlocked()
            locked = false
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                graph.settings.settings.collect { s ->
                    lockEnabled = s.biometricLockEnabled
                    evaluateLock()
                }
            }
        }
        setContent {
            XercTheme {
                // Decided once from stored settings; stays fixed for this activity.
                var startDestination by rememberSaveable { mutableStateOf<String?>(null) }
                LaunchedEffect(Unit) {
                    if (startDestination != null) return@LaunchedEffect
                    startDestination = runCatching {
                        when {
                            graph.settings.current().onboardingDone -> Routes.HOME
                            // Budget already saved (process died during the guide): resume the guide.
                            graph.budget.currentPeriod() != null -> Routes.setup(1)
                            else -> Routes.ONBOARDING
                        }
                    }.getOrDefault(Routes.ONBOARDING)
                }
                val start = startDestination
                val isLocked = locked
                when {
                    isLocked == true -> LockScreen(onUnlock = ::promptUnlock)
                    start == null || isLocked == null ->
                        Box(Modifier.fillMaxSize().background(XercColors.Background))
                    else -> AppNavHost(nav = rememberNavController(), startDestination = start)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        lock.onForeground()
        evaluateLock()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) lock.onBackground()
    }

    private fun evaluateLock() {
        val enabled = lockEnabled ?: return
        val needs = lock.needsUnlock(enabled) && AppLockPrompt.canAuthenticate(this)
        if (!needs) {
            // A phone without a screen lock has nothing to unlock with: do not trap the user.
            if (enabled) lock.onUnlocked()
            locked = false
            return
        }
        if (locked != true) {
            locked = true
            promptUnlock()
        }
    }

    private fun promptUnlock() {
        prompt.show(title = getString(R.string.lock_title), subtitle = getString(R.string.lock_body))
    }
}
