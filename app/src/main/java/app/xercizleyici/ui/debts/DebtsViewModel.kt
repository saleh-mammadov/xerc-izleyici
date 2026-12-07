package app.xercizleyici.ui.debts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.xercizleyici.data.Debt
import app.xercizleyici.data.DebtDirection
import app.xercizleyici.data.repo.DebtRepository
import app.xercizleyici.graph
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class DebtsUiState(
    /** [DebtDirection.LENT] = "Sənə borclu", [DebtDirection.BORROWED] = "Sənin borcun". */
    val tab: String = DebtDirection.LENT,
    val open: List<Debt> = emptyList(),
    /** Returned ("Qaytarıldı") debts of the tab, newest first. */
    val settled: List<Debt> = emptyList(),
    val loaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class DebtsViewModel(
    private val repo: DebtRepository,
    val today: () -> LocalDate = LocalDate::now,
    private val zone: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {
    private val tab = MutableStateFlow(DebtDirection.LENT)

    val state: StateFlow<DebtsUiState> = tab
        .flatMapLatest { direction ->
            repo.observe(direction).map { all ->
                DebtsUiState(
                    tab = direction,
                    open = all.filter { it.settledAt == null },
                    settled = all.filter { it.settledAt != null },
                    loaded = true,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DebtsUiState())

    fun selectTab(direction: String) {
        tab.value = direction
    }

    /** Saves a debt dated [date] at noon; returns false (nothing saved) for a blank person or amount ≤ 0. */
    fun add(person: String, amountMinor: Long, direction: String, date: LocalDate, note: String?): Boolean {
        if (person.isBlank() || amountMinor <= 0) return false
        val occurredAt = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        viewModelScope.launch { repo.add(person, amountMinor, direction, occurredAt, note) }
        return true
    }

    fun settle(id: Long) {
        viewModelScope.launch { repo.settle(id) }
    }

    fun dateOf(debt: Debt): LocalDate =
        java.time.Instant.ofEpochMilli(debt.occurredAt).atZone(zone).toLocalDate()

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val graph = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]).graph
                DebtsViewModel(graph.debts)
            }
        }
    }
}
