package app.xercizleyici.ui.subscriptions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.xercizleyici.graph
import app.xercizleyici.data.Category
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.Subscription
import app.xercizleyici.data.repo.CategoryRepository
import app.xercizleyici.data.repo.SubscriptionRepository
import app.xercizleyici.domain.AmountExpression
import app.xercizleyici.domain.MoneyFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Last payment differs from the saved amount (spec 7.12e.3): "Spotify 9,99 → 11,99 ₼. Yenilənsin?" */
data class PriceChange(val oldMinor: Long, val newMinor: Long)

data class SubscriptionFormState(
    val loaded: Boolean = false,
    val isNew: Boolean = true,
    val name: String = "",
    val amountText: String = "",
    val dayText: String = "",
    val categoryId: Long = CategoryIds.ABUNELIK,
    /** Chips offered in the form (Stitch 14: Abunəliklər + Digər, plus the saved one if different). */
    val categories: List<Category> = emptyList(),
    val priceChange: PriceChange? = null,
    /** Set after save or delete: the screen closes. */
    val done: Boolean = false,
) {
    val amountMinor: Long? get() = AmountExpression.evaluate(amountText)?.takeIf { it > 0 }
    val day: Int? get() = dayText.toIntOrNull()?.takeIf { it in 1..31 }
    val canSave: Boolean get() = loaded && name.isNotBlank() && amountMinor != null && day != null
}

class SubscriptionEditViewModel(
    private val id: Long,
    private val repo: SubscriptionRepository,
    private val categories: CategoryRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SubscriptionFormState())
    val state: StateFlow<SubscriptionFormState> = _state.asStateFlow()

    private var original: Subscription? = null

    init {
        viewModelScope.launch {
            val existing = if (id != 0L) repo.get(id) else null
            original = existing
            val all = categories.observeAll().first()
            val selected = existing?.categoryId ?: CategoryIds.ABUNELIK
            val offered = setOf(CategoryIds.ABUNELIK, CategoryIds.DIGER, selected)
            val lastPaid = existing?.let { repo.latestPaymentAmount(it.id) }
            _state.value = SubscriptionFormState(
                loaded = true,
                isNew = existing == null,
                name = existing?.name.orEmpty(),
                amountText = existing?.let { MoneyFormat.formatPlain(it.amountMinor) }.orEmpty(),
                dayText = existing?.dayOfMonth?.toString().orEmpty(),
                categoryId = selected,
                categories = all.filter { it.id in offered }.sortedBy { if (it.id == CategoryIds.ABUNELIK) 0 else it.sortOrder },
                priceChange = if (existing != null && lastPaid != null && lastPaid != existing.amountMinor) {
                    PriceChange(existing.amountMinor, lastPaid)
                } else {
                    null
                },
            )
        }
    }

    fun setName(value: String) = _state.update { it.copy(name = value) }
    fun setAmount(value: String) = _state.update { it.copy(amountText = value) }
    fun setDay(value: String) = _state.update { it.copy(dayText = value.filter(Char::isDigit).take(2)) }
    fun setCategory(categoryId: Long) = _state.update { it.copy(categoryId = categoryId) }
    fun dismissPriceChange() = _state.update { it.copy(priceChange = null) }

    /** "Yenilə": saves the new price right away and shows it in the form. */
    fun applyPriceChange() {
        val change = _state.value.priceChange ?: return
        val existing = original ?: return
        viewModelScope.launch {
            repo.applyPriceChange(existing.id, change.newMinor)
            original = existing.copy(amountMinor = change.newMinor)
            _state.update { it.copy(amountText = MoneyFormat.formatPlain(change.newMinor), priceChange = null) }
        }
    }

    fun save() {
        val s = _state.value
        val amount = s.amountMinor ?: return
        val day = s.day ?: return
        if (!s.canSave) return
        viewModelScope.launch {
            val base = original ?: Subscription(name = "", amountMinor = 0, dayOfMonth = 1)
            repo.upsert(base.copy(name = s.name.trim(), amountMinor = amount, dayOfMonth = day, categoryId = s.categoryId))
            _state.update { it.copy(done = true) }
        }
    }

    fun delete() {
        val existing = original ?: return
        viewModelScope.launch {
            repo.delete(existing.id)
            _state.update { it.copy(done = true) }
        }
    }

    companion object {
        fun factory(id: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val graph = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]).graph
                SubscriptionEditViewModel(id, graph.subscriptions, graph.categories)
            }
        }
    }
}
