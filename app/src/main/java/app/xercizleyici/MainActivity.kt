package app.xercizleyici

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.rememberNavController
import app.xercizleyici.system.AppLock
import app.xercizleyici.system.AppLockPrompt
import app.xercizleyici.system.LockScreen
import app.xercizleyici.notify.ListenerWarning
import app.xercizleyici.notify.MonthSummary
import app.xercizleyici.notify.WalletNotifier
import app.xercizleyici.ui.split.SplitExpenseSheet
import app.xercizleyici.ui.home.HomePeriodRequest
import app.xercizleyici.ui.nav.AppNavHost
import app.xercizleyici.ui.nav.Routes
import app.xercizleyici.ui.theme.XercColors
import app.xercizleyici.ui.theme.XercTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** FragmentActivity so BiometricPrompt can attach (spec 7.11). */
class MainActivity : FragmentActivity() {
    private companion object {
        const val TAG = "MainActivity"
    }

    private val lock = AppLock.shared
    private lateinit var prompt: AppLockPrompt

    /** Last known `biometricLockEnabled`; null until settings are first read. */
    private var lockEnabled: Boolean? = null

    /** null = not decided yet (black screen), true = lock screen, false = app. */
    private var locked by mutableStateOf<Boolean?>(null)

    /** Epoch day of the budget period to show on Home (month summary tap); null = none pending. */
    private var periodRequest by mutableStateOf<Long?>(null)

    /** Expense id whose "Ödənişi böl" sheet was requested by a notification; null = none. */
    private var splitRequest by mutableStateOf<Long?>(null)

    /** Setup step requested by the listener warning notification; null = none. */
    private var setupRequest by mutableStateOf<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val graph = graph
        handleIntent(intent)
        prompt = AppLockPrompt(this) {
            lock.onUnlocked()
            locked = false
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.CREATED) {
                try {
                    graph.settings.settings.collect { s ->
                        lockEnabled = s.biometricLockEnabled
                        applySecureFlag(s.biometricLockEnabled)
                        evaluateLock()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Unreadable settings must never leave a permanent black screen: keep the last known
                    // lock state (locked stays locked) and otherwise open the app.
                    Log.w(TAG, "Lock settings unreadable", e)
                    if (lockEnabled == null) lockEnabled = false
                    evaluateLock()
                }
            }
        }
        setContent {
            XercTheme {
                // Decided once from stored settings; the NavHost is composed once and never recreated.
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
                    }.getOrDefault(Routes.HOME)
                }
                val nav = rememberNavController()
                val start = startDestination
                val isLocked = locked
                Box(Modifier.fillMaxSize().background(XercColors.Background)) {
                    if (start != null) {
                        AppNavHost(nav = nav, startDestination = start)
                        val request = periodRequest
                        LaunchedEffect(request) {
                            if (request == null) return@LaunchedEffect
                            if (start == Routes.HOME) {
                                HomePeriodRequest.periodStartEpochDay.value = request
                                nav.navigate(Routes.HOME) {
                                    popUpTo(Routes.HOME)
                                    launchSingleTop = true
                                }
                            }
                            periodRequest = null
                        }
                        val step = setupRequest
                        LaunchedEffect(step, isLocked) {
                            if (step == null || isLocked != false) return@LaunchedEffect
                            if (start != Routes.ONBOARDING) nav.navigate(Routes.setup(step)) {
                                popUpTo(Routes.SETUP) { inclusive = true }
                                launchSingleTop = true
                            }
                            setupRequest = null
                        }
                        val splitId = splitRequest
                        if (splitId != null && isLocked == false) {
                            SplitExpenseSheet(expenseId = splitId, onDismiss = { splitRequest = null })
                        }
                    }
                    when {
                        isLocked == true -> Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
                            LockScreen(onUnlock = ::promptUnlock)
                        }
                        // Not decided yet: cover the content so nothing shows before the lock is known.
                        isLocked == null || start == null ->
                            Box(Modifier.fillMaxSize().background(XercColors.Background).pointerInput(Unit) {})
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent != null && intent.hasExtra(MonthSummary.EXTRA_PERIOD_START)) {
            periodRequest = intent.getLongExtra(MonthSummary.EXTRA_PERIOD_START, 0L)
            intent.removeExtra(MonthSummary.EXTRA_PERIOD_START)
        }
        if (intent != null && intent.hasExtra(WalletNotifier.EXTRA_SPLIT_EXPENSE_ID)) {
            val id = intent.getLongExtra(WalletNotifier.EXTRA_SPLIT_EXPENSE_ID, 0L)
            if (id > 0) splitRequest = id
            intent.removeExtra(WalletNotifier.EXTRA_SPLIT_EXPENSE_ID)
        }
        if (intent != null && intent.hasExtra(ListenerWarning.EXTRA_SETUP_STEP)) {
            val step = intent.getIntExtra(ListenerWarning.EXTRA_SETUP_STEP, 0)
            if (step in 1..4) setupRequest = step
            intent.removeExtra(ListenerWarning.EXTRA_SETUP_STEP)
        }
    }

    /** The recents thumbnail must not show the app while the lock is on. */
    private fun applySecureFlag(enabled: Boolean) {
        if (enabled) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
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
