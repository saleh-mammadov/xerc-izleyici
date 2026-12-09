package app.xercizleyici.ui.home

import android.util.Log
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.xercizleyici.capture.ListenerStatus
import app.xercizleyici.ui.entry.QuickEntryActivity
import app.xercizleyici.ui.nav.Routes
import java.time.LocalDate

fun NavGraphBuilder.homeGraph(nav: NavController) {
    composable(Routes.HOME) {
        val context = LocalContext.current
        val vm: HomeViewModel = viewModel(factory = HomeViewModel.factory(context))
        val state by vm.state.collectAsStateWithLifecycle()
        // Spec 7.8: re-check notification access whenever the screen comes back.
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            vm.refreshListener()
            // Spec 7.8: a listener that was killed stays dead until rebound.
            if (ListenerStatus.isListenerEnabled(context)) ListenerStatus.requestRebind(context)
        }
        LaunchedEffect(Unit) {
            HomePeriodRequest.periodStartEpochDay.collect { day ->
                if (day != null) {
                    vm.showPeriodContaining(LocalDate.ofEpochDay(day))
                    HomePeriodRequest.periodStartEpochDay.value = null
                }
            }
        }
        HomeScreen(
            state = state,
            actions = HomeActions(
                onSettings = { nav.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                onDebts = { nav.navigate(Routes.DEBTS) },
                onFixListener = {
                    // Tapping also nudges the system to rebind; the setup page still offers the access settings.
                    ListenerStatus.requestRebind(context)
                    nav.navigate(Routes.setup(1))
                },
                onSetup = { step -> nav.navigate(Routes.setup(step)) },
                onReview = { nav.navigate(Routes.REVIEW) },
                onBackup = { nav.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                onCategory = { id -> nav.navigate(Routes.category(id, state.categoryRange)) },
                onAddExpense = {
                    try {
                        context.startActivity(QuickEntryActivity.newIntent(context))
                    } catch (e: Exception) {
                        Log.w("HomeNav", "QuickEntryActivity failed to start", e)
                    }
                },
                onPeriod = vm::selectPeriod,
                onSliceTap = vm::onSliceTap,
                onMarkExpense = vm::markAsExpense,
                onPrevMonth = { vm.previousMonth() },
                onNextMonth = { vm.nextMonth() },
            ),
        )
    }
}
