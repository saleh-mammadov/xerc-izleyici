package app.xercizleyici.ui.review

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

    /** Returns false (nothing saved) when [amountText] is not a positive amount. */
    fun addAsExpense(reviewId: Long, amountText: String, categoryId: Long): Boolean {
        val minor = AmountExpression.evaluate(amountText)?.takeIf { it > 0 } ?: return false
        viewModelScope.launch { repo.addAsExpense(reviewId, minor, categoryId) }
        return true
    }

    fun setAzn(reviewId: Long, amountText: String): Boolean {
        val minor = AmountExpression.evaluate(amountText)?.takeIf { it > 0 } ?: return false
        viewModelScope.launch { repo.setAznAmount(reviewId, minor) }
        return true
    }

    fun keep(reviewId: Long) {
        viewModelScope.launch { repo.keepDuplicate(reviewId) }
    }

    fun dismiss(reviewId: Long) {
        viewModelScope.launch { repo.dismiss(reviewId) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val graph = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]).graph
                ReviewViewModel(graph.review, graph.categories)
            }
        }
    }
}
