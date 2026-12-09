package app.xercizleyici.ui.banks

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.xercizleyici.data.OwnCard
import app.xercizleyici.data.SourceState
import app.xercizleyici.data.repo.SourceRepository
import app.xercizleyici.graph
import app.xercizleyici.settings.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppRow(val pkg: String, val label: String, val allowed: Boolean)

data class BanksUiState(
    val autoDetect: Boolean = true,
    val manualPick: Boolean = true,
    /** Packages that already have a state (allowed or denied). */
    val reading: List<AppRow> = emptyList(),
    /** Installed apps without a state; empty unless [manualPick] is on. */
    val others: List<AppRow> = emptyList(),
    val cards: List<OwnCard> = emptyList(),
    val loaded: Boolean = false,
)

class BanksViewModel(
    private val sources: SourceRepository,
    private val settings: SettingsStore,
    private val installedApps: () -> List<AppEntry>,
) : ViewModel() {
    private val installed = MutableStateFlow<List<AppEntry>?>(null)

    init {
        viewModelScope.launch(Dispatchers.IO) { installed.value = installedApps() }
    }

    val state: StateFlow<BanksUiState> = combine(
        settings.settings, sources.observeApps(), sources.observeCards(), installed,
    ) { s, apps, cards, installedList ->
        val decided = apps.map { it.packageName }.toSet()
        BanksUiState(
            autoDetect = s.autoDetectBanks,
            manualPick = s.manualBankPick,
            reading = apps
                .map { AppRow(it.packageName, it.label ?: it.packageName, it.state == SourceState.ALLOWED) }
                .sortedBy { it.label.lowercase() },
            others = if (s.manualBankPick) {
                installedList.orEmpty().filter { it.packageName !in decided }
                    .map { AppRow(it.packageName, it.label, allowed = false) }
            } else emptyList(),
            cards = cards,
            loaded = installedList != null,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BanksUiState())

    fun toggleApp(pkg: String, label: String, allowed: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            sources.setState(pkg, if (allowed) SourceState.ALLOWED else SourceState.DENIED, label)
        }
    }

    fun setAutoDetect(on: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settings.update { it.copy(autoDetectBanks = on) } }
    }

    fun setManualPick(on: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settings.update { it.copy(manualBankPick = on) } }
    }

    /** Saves a manually added card; false (nothing saved) unless [last4] is exactly four ASCII digits. */
    fun addCard(last4: String): Boolean {
        if (!isValidLast4(last4)) return false
        viewModelScope.launch(Dispatchers.IO) { sources.addOwnCard(last4, bankLabel = null, auto = false) }
        return true
    }

    fun removeCard(last4: String) {
        viewModelScope.launch(Dispatchers.IO) { sources.removeOwnCard(last4) }
    }

    companion object {
        fun isValidLast4(s: String): Boolean = s.length == 4 && s.all { it in '0'..'9' }

        val Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: androidx.lifecycle.viewmodel.CreationExtras): T {
                val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                val context: Context = app.applicationContext
                return BanksViewModel(context.graph.sources, context.graph.settings) {
                    InstalledApps.launchable(context.packageManager)
                } as T
            }
        }
    }
}
