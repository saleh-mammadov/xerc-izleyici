package app.xercizleyici.ui.setup

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.xercizleyici.settings.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SetupUiState(
    val step: Int,
    val total: Int = SetupProgress.LAST_STEP,
    val busy: Boolean = false,
    /** Where to go once the step is recorded; consumed by the screen. */
    val next: SetupNext? = null,
    /** Step 4: the system settings screen should be opened once for this arrival; consumed by the screen. */
    val autoOpen: Boolean = false,
)

class SetupViewModel(private val step: Int, settings: SettingsStore) : ViewModel() {
    private val progress = SetupProgress(settings)
    private val _state = MutableStateFlow(SetupUiState(step = step, autoOpen = step == 4))
    val state: StateFlow<SetupUiState> = _state.asStateFlow()

    /** Leaves this step; [granted] false records it as skipped (spec 7.12e.1). */
    fun complete(granted: Boolean) {
        if (_state.value.busy || _state.value.next != null) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val next = try {
                progress.complete(step, granted)
            } catch (e: Exception) {
                Log.w(TAG, "Setup step $step not recorded", e)
                if (step >= SetupProgress.LAST_STEP) SetupNext.Finished else SetupNext.Step(step + 1)
            }
            _state.update { it.copy(busy = false, next = next) }
        }
    }

    /** The vendor screen was requested for this arrival; recomposition, rotation or returning never re-request it. */
    fun onAutoOpenHandled() = _state.update { it.copy(autoOpen = false) }

    fun onNavigated() = _state.update { it.copy(next = null) }

    companion object {
        private const val TAG = "SetupViewModel"

        fun factory(step: Int, settings: () -> SettingsStore): ViewModelProvider.Factory = viewModelFactory {
            initializer { SetupViewModel(step, settings()) }
        }
    }
}
