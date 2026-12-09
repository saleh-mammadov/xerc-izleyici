package app.xercizleyici.ui.tag

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.xercizleyici.data.Category
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ExpenseStatus
import app.xercizleyici.data.repo.CategoryRepository
import app.xercizleyici.data.repo.TagRepository
import app.xercizleyici.graph
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class TagRow(
    val expenseId: Long,
    /** note, else merchant, else null (screen shows the category name). */
    val label: String?,
    val date: LocalDate,
    val categoryId: Long,
    val categoryName: String,
    val amountMinor: Long,
    val currency: String,
)

data class TagUiState(
    val name: String = "",
    /** AZN total; `NEEDS_AZN` and foreign-currency rows are excluded (Global Constraints). */
    val totalMinor: Long = 0,
    val count: Int = 0,
    val rows: List<TagRow> = emptyList(),
    val loaded: Boolean = false,
)

class TagViewModel(
    rawName: String,
    tags: TagRepository,
    categories: CategoryRepository,
    private val zone: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {
    private val name = TagRepository.normalize(rawName)

    val state: StateFlow<TagUiState> =
        combine(tags.observeExpensesForTag(name), categories.observeAll()) { expenses, cats ->
            build(expenses, cats)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TagUiState(name = name))

    private fun build(expenses: List<Expense>, cats: List<Category>): TagUiState {
        val byId = cats.associateBy { it.id }
        val sorted = expenses.sortedByDescending { it.occurredAt }
        return TagUiState(
            name = name,
            totalMinor = sorted
                .filter { it.currency == "AZN" && it.status != ExpenseStatus.NEEDS_AZN }
                .sumOf { it.myShareMinor ?: it.amountMinor },
            count = sorted.size,
            rows = sorted.map { e ->
                TagRow(
                    expenseId = e.id,
                    label = e.note?.takeIf { it.isNotBlank() } ?: e.merchant?.takeIf { it.isNotBlank() },
                    date = Instant.ofEpochMilli(e.occurredAt).atZone(zone).toLocalDate(),
                    categoryId = e.categoryId,
                    categoryName = byId[e.categoryId]?.name.orEmpty(),
                    amountMinor = e.amountMinor,
                    currency = e.currency,
                )
            },
            loaded = true,
        )
    }

    companion object {
        fun factory(name: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val graph = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]).graph
                TagViewModel(name, graph.tags, graph.categories)
            }
        }
    }
}
