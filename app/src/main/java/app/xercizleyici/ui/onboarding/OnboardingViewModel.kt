package app.xercizleyici.ui.onboarding

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.xercizleyici.data.repo.BudgetRepository
import app.xercizleyici.domain.AmountExpression
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnboardingUiState(
    /** Raw keypad input, e.g. `1200` or `750+50`. */
    val input: String = "",
    /** Evaluated amount, null when the input is empty or malformed. */
    val amountMinor: Long? = null,
    val selectedPreset: Long? = null,
    val saving: Boolean = false,
    /** Budget saved: the screen moves on to setup step 1. */
    val started: Boolean = false,
    val saveFailed: Boolean = false,
) {
    val canStart: Boolean get() = (amountMinor ?: 0L) > 0L && !saving && !started
    val hasOperator: Boolean get() = input.drop(1).any { it == '+' || it == '-' }
}

class OnboardingViewModel(private val budget: BudgetRepository) : ViewModel() {
    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    fun onKey(key: Char) {
        val current = _state.value.input
        if (current.length >= MAX_INPUT) return
        setInput(current + key)
    }

    fun onBackspace() = setInput(_state.value.input.dropLast(1))

    fun onPreset(minor: Long) = setInput((minor / 100).toString())

    fun start() {
        val s = _state.value
        val amount = s.amountMinor ?: return
        if (!s.canStart) return
        _state.update { it.copy(saving = true, saveFailed = false) }
        viewModelScope.launch {
            try {
                budget.setInitialBudget(amount)
                _state.update { it.copy(saving = false, started = true) }
            } catch (e: Exception) {
                Log.w(TAG, "Initial budget not saved", e)
                _state.update { it.copy(saving = false, saveFailed = true) }
            }
        }
    }

    private fun setInput(input: String) {
        val amount = AmountExpression.evaluate(input)
        _state.update {
            it.copy(
                input = input,
                amountMinor = amount,
                selectedPreset = PRESETS.firstOrNull { p -> p == amount && input == (p / 100).toString() },
            )
        }
    }

    companion object {
        private const val TAG = "OnboardingViewModel"
        private const val MAX_INPUT = 16
        val PRESETS: List<Long> = listOf(50_000L, 80_000L, 120_000L)

        fun factory(budget: () -> BudgetRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { OnboardingViewModel(budget()) }
        }
    }
}
