package app.xercizleyici.ui.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.xercizleyici.data.Category
import app.xercizleyici.data.repo.CategoryRepository
import app.xercizleyici.graph
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoriesUiState(val categories: List<Category> = emptyList(), val loaded: Boolean = false)

/** The 9 fixed categories; only names change (spec 7.3). */
class CategoriesViewModel(private val repo: CategoryRepository) : ViewModel() {
    val state: StateFlow<CategoriesUiState> = repo.observeAll()
        .map { CategoriesUiState(it, loaded = true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesUiState())

    /** Blank names are ignored by the repository. */
    fun rename(id: Long, name: String) {
        viewModelScope.launch { repo.rename(id, name) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val graph = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]).graph
                CategoriesViewModel(graph.categories)
            }
        }
    }
}
