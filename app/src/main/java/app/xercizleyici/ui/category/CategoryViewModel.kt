package app.xercizleyici.ui.category

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.xercizleyici.data.Category
import app.xercizleyici.data.ExpenseStatus
import app.xercizleyici.data.repo.CategoryRepository
import app.xercizleyici.data.repo.DeletedExpense
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.data.repo.ExpenseWithTags
import app.xercizleyici.domain.DateRange
import app.xercizleyici.domain.PeriodMath
import app.xercizleyici.graph
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class CategoryUiState(
    val loading: Boolean = true,
    val category: Category? = null,
    /** All categories in fixed order (category picker sheet). */
    val allCategories: List<Category> = emptyList(),
    val range: DateRange? = null,
    /** Newest first. */
    val items: List<ExpenseWithTags> = emptyList(),
    /** AZN total; `NEEDS_AZN` and foreign-currency rows are not counted. */
    val totalMinor: Long = 0,
)

sealed interface CategoryEvent {
    /** Show "Xərc silindi" with "Geri al"; [deleted] is what undo restores. */
    data class Deleted(val deleted: DeletedExpense) : CategoryEvent
}

/** Expenses of one category in the current budget period (spec 7.7, 7.12d.7–8). */
@OptIn(ExperimentalCoroutinesApi::class)
class CategoryViewModel(
    private val categoryId: Long,
    private val expenses: ExpenseRepository,
    categories: CategoryRepository,
    range: suspend () -> DateRange,
) : ViewModel() {
    private val _state = MutableStateFlow(CategoryUiState())
    val state: StateFlow<CategoryUiState> = _state.asStateFlow()

    private val _events = Channel<CategoryEvent>(Channel.BUFFERED)
    val events: Flow<CategoryEvent> = _events.receiveAsFlow()

    private var lastDeleted: DeletedExpense? = null

    init {
        viewModelScope.launch {
            val rangeFlow = flow { emit(range()) }
            rangeFlow.flatMapLatest { r ->
                combine(categories.observeAll(), expenses.observeExpenses(r, categoryId)) { cats, items ->
                    CategoryUiState(
                        loading = false,
                        category = cats.firstOrNull { it.id == categoryId },
                        allCategories = cats.sortedBy { it.sortOrder },
                        range = r,
                        items = items,
                        totalMinor = items.asSequence().map { it.expense }
                            .filter { it.currency == "AZN" && it.status != ExpenseStatus.NEEDS_AZN }
                            .sumOf { it.amountMinor },
                    )
                }
            }.catch { e ->
                Log.w(TAG, "Category load failed", e)
                _state.update { it.copy(loading = false) }
            }.collect { s -> _state.value = s }
        }
    }

    /** Swipe left / "Sil": deletes at once; [undo] within the snackbar restores it. */
    fun delete(expenseId: Long): Job = viewModelScope.launch {
        try {
            val deleted = expenses.delete(expenseId) ?: return@launch
            lastDeleted = deleted
            _events.trySend(CategoryEvent.Deleted(deleted))
        } catch (e: Exception) {
            Log.w(TAG, "Delete failed", e)
        }
    }

    /** "Geri al": restores [d] (default: the last deleted expense) with its tags. */
    fun undo(d: DeletedExpense? = lastDeleted): Job {
        if (d == null) return Job().apply { complete() }
        if (d == lastDeleted) lastDeleted = null
        return viewModelScope.launch {
            try {
                expenses.restore(d)
            } catch (e: Exception) {
                Log.w(TAG, "Restore failed", e)
            }
        }
    }

    /** Swipe right → picker: changes the category and learns the merchant rule. */
    fun setCategory(expenseId: Long, newCategoryId: Long): Job = viewModelScope.launch {
        try {
            expenses.setCategory(expenseId, newCategoryId)
        } catch (e: Exception) {
            Log.w(TAG, "Category change failed", e)
        }
    }

    companion object {
        private const val TAG = "CategoryViewModel"

        fun factory(categoryId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val graph = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!.graph
                CategoryViewModel(
                    categoryId = categoryId,
                    expenses = graph.expenses,
                    categories = graph.categories,
                    range = {
                        val today = LocalDate.now(ZoneId.systemDefault())
                        graph.budget.currentPeriod()?.let {
                            DateRange(LocalDate.ofEpochDay(it.startEpochDay), LocalDate.ofEpochDay(it.endEpochDayExclusive))
                        } ?: PeriodMath.periodContaining(today, graph.settings.current().periodStartDay)
                    },
                )
            }
        }
    }
}
