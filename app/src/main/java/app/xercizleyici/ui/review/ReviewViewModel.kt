package app.xercizleyici.ui.review

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.xercizleyici.data.Category
import app.xercizleyici.data.repo.CategoryRepository
import app.xercizleyici.data.repo.ReviewEntry
import app.xercizleyici.data.repo.ReviewRepository
import app.xercizleyici.domain.AmountExpression
import app.xercizleyici.graph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReviewUiState(
    val entries: List<ReviewEntry> = emptyList(),
    val categories: List<Category> = emptyList(),
    val loaded: Boolean = false,
)

class ReviewViewModel(private val repo: ReviewRepository, categories: CategoryRepository) : ViewModel() {
    val state: StateFlow<ReviewUiState> = combine(repo.observeOpen(), categories.observeAll()) { e, c ->
        ReviewUiState(e, c, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReviewUiState())

    /**
     * Returns true only after the write completed; false (nothing saved) when [amountText] is not a positive
     * amount or the write failed.
     */
    suspend fun addAsExpense(reviewId: Long, amountText: String, categoryId: Long): Boolean {
        val minor = AmountExpression.evaluate(amountText)?.takeIf { it > 0 } ?: return false
        return write { repo.addAsExpense(reviewId, minor, categoryId) != null }
    }

    /** True only after the ₼ amount was stored. */
    suspend fun setAzn(reviewId: Long, amountText: String): Boolean {
        val minor = AmountExpression.evaluate(amountText)?.takeIf { it > 0 } ?: return false
        return write { repo.setAznAmount(reviewId, minor) }
    }

    /** UNCONFIRMED_BANK "Düzdür". */
    suspend fun confirm(reviewId: Long): Boolean = write { repo.confirm(reviewId); true }

    /** "Xərc deyil" (UNCONFIRMED_BANK and OTHER_TRANSFER). */
    suspend fun markNotExpense(reviewId: Long): Boolean = write { repo.markNotExpense(reviewId); true }

    /** OTHER_TRANSFER "Xərc". */
    suspend fun transferAsExpense(reviewId: Long): Boolean = write { repo.transferAsExpense(reviewId); true }

    /** OTHER_TRANSFER "Borc": false (nothing saved) when [person] is blank. */
    suspend fun transferAsDebt(reviewId: Long, person: String): Boolean {
        val name = person.trim()
        if (name.isEmpty()) return false
        return write { repo.transferAsDebt(reviewId, name); true }
    }

    fun keep(reviewId: Long) {
        launchLogged { repo.keepDuplicate(reviewId) }
    }

    fun dismiss(reviewId: Long) {
        launchLogged { repo.dismiss(reviewId) }
    }

    /** Runs [block] in the view model scope (so leaving the screen does not cancel the write) and awaits it. */
    private suspend fun write(block: suspend () -> Boolean): Boolean =
        viewModelScope.async {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Review write failed", e)
                false
            }
        }.await()

    private fun launchLogged(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Review action failed", e)
            }
        }
    }

    companion object {
        private const val TAG = "ReviewViewModel"
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val graph = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]).graph
                ReviewViewModel(graph.review, graph.categories)
            }
        }
    }
}
