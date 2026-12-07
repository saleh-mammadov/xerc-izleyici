package app.xercizleyici.ui.subscriptions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.xercizleyici.graph
import app.xercizleyici.data.Subscription
import app.xercizleyici.data.repo.SubscriptionRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class SubscriptionsUiState(
    val items: List<Subscription> = emptyList(),
    /** Sum of active subscriptions ("Aylıq cəm"). */
    val monthlyTotalMinor: Long = 0,
    val loaded: Boolean = false,
)

class SubscriptionsViewModel(repo: SubscriptionRepository) : ViewModel() {
    val state: StateFlow<SubscriptionsUiState> = repo.observeAll()
        .map { list ->
            SubscriptionsUiState(
                items = list,
                monthlyTotalMinor = list.filter { it.active }.sumOf { it.amountMinor },
                loaded = true,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SubscriptionsUiState())

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val graph = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]).graph
                SubscriptionsViewModel(graph.subscriptions)
            }
        }
    }
}
