package app.xercizleyici.ui.entry

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.xercizleyici.data.Category
import app.xercizleyici.data.ExpenseSource
import app.xercizleyici.data.repo.CategoryRepository
import app.xercizleyici.data.repo.ExpenseRepository
import app.xercizleyici.data.repo.ExpenseWithTags
import app.xercizleyici.data.repo.TagRepository
import app.xercizleyici.domain.AmountExpression
import app.xercizleyici.domain.DateRange
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.domain.QuickPick
import app.xercizleyici.graph
import app.xercizleyici.ui.category.CategoryChange
import app.xercizleyici.ui.category.MerchantRuleAccess
import app.xercizleyici.ui.category.RoomMerchantRuleAccess
import app.xercizleyici.ui.category.captureCategoryChange
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** When the expense happened: "İndi", "Dünən" or a picked date / the edited expense's time. */
sealed interface DateChoice {
    data object Now : DateChoice
    data object Yesterday : DateChoice
    data class At(val millis: Long) : DateChoice
}

data class EntryUiState(
    val isEdit: Boolean = false,
    /** Edit mode: true until the expense is loaded. */
    val loading: Boolean = false,
    val quickPicks: List<QuickPick> = emptyList(),
    val expression: String = "",
    val resultMinor: Long? = null,
    /** "Məbləğ düzgün deyil". */
    val showError: Boolean = false,
    /** Last used (manual entry) first, then the fixed order. */
    val categories: List<Category> = emptyList(),
    val selectedCategoryId: Long? = null,
    val date: DateChoice = DateChoice.Now,
    val note: String = "",
    val tags: List<String> = emptyList(),
    val tagInput: String = "",
    val tagSuggestions: List<String> = emptyList(),
    val saving: Boolean = false,
    /** Saved: the host vibrates briefly and closes the form. */
    val saved: Boolean = false,
    /** Edit mode: the expense no longer exists; the host closes the form without feedback. */
    val missing: Boolean = false,
    /** Edit mode: set after a save that changed the category, so the caller can offer "Geri al". */
    val categoryChange: CategoryChange? = null,
) {
    /**
     * Error shown under the amount: after a rejected save, or live for a finished calculation
     * (`5-7`) whose result is not positive. Plain typing such as `0,` does not flash the error.
     */
    val amountInvalid: Boolean
        get() = showError || (
            expression.lastOrNull()?.isDigit() == true &&
                expression.drop(1).any { it == '+' || it == '-' } &&
                (resultMinor ?: 0L) <= 0L
            )

    val canSave: Boolean
        get() = !loading && !saving && !saved && !missing && (resultMinor ?: 0L) > 0L && selectedCategoryId != null
}

/**
 * Cash entry form (spec 7.4, 7.12d) and its edit mode ([expenseId] != null). Every action that writes
 * returns its [Job] so tests can wait for it.
 */
class EntryViewModel(
    private val expenses: ExpenseRepository,
    categories: CategoryRepository,
    private val rules: MerchantRuleAccess,
    private val tags: TagRepository,
    private val loadExpense: suspend (Long) -> ExpenseWithTags?,
    private val expenseId: Long?,
    private val now: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {
    private val _state = MutableStateFlow(EntryUiState(isEdit = expenseId != null, loading = expenseId != null))
    val state: StateFlow<EntryUiState> = _state.asStateFlow()

    private var original: ExpenseWithTags? = null
    private var knownTags: List<String> = emptyList()

    init {
        viewModelScope.launch {
            try {
                if (expenseId != null) loadForEdit(expenseId)
                else _state.update { it.copy(quickPicks = expenses.quickPicks()) }
            } catch (e: Exception) {
                Log.w(TAG, "Entry load failed", e)
                _state.update { it.copy(loading = false) }
            }
        }
        viewModelScope.launch {
            categories.observeAll().catch { e -> Log.w(TAG, "Categories unavailable", e) }.collect { all ->
                val ordered = orderByLastUsed(all)
                _state.update { s ->
                    val selected = s.selectedCategoryId?.takeIf { id -> ordered.any { it.id == id } }
                    s.copy(
                        categories = ordered,
                        selectedCategoryId = selected ?: if (s.isEdit) null else ordered.firstOrNull()?.id,
                    )
                }
            }
        }
        viewModelScope.launch {
            tags.observeAll().catch { e -> Log.w(TAG, "Tags unavailable", e) }.collect { list ->
                knownTags = list.map { it.name }
                refreshSuggestions()
            }
        }
    }

    private suspend fun loadForEdit(id: Long) {
        val loaded = loadExpense(id)
        original = loaded
        if (loaded == null) {
            _state.update { it.copy(loading = false, missing = true) }
            return
        }
        val e = loaded.expense
        val expression = MoneyFormat.formatPlain(e.amountMinor).filterNot { it.isWhitespace() || it == ' ' || it == ' ' }
        _state.update {
            it.copy(
                loading = false,
                expression = expression,
                resultMinor = AmountExpression.evaluate(expression),
                selectedCategoryId = e.categoryId,
                date = DateChoice.At(e.occurredAt),
                note = e.note.orEmpty(),
                tags = loaded.tags,
            )
        }
    }

    /**
     * Edit mode: re-reads the stored expense after something else changed it (a split), so a later
     * [save] does not overwrite it with the old snapshot. Fields being edited are left untouched.
     */
    fun refreshOriginal(): Job = viewModelScope.launch {
        val id = original?.expense?.id ?: return@launch
        loadExpense(id)?.let { original = it }
    }.also { refreshJob = it }

    /** The latest [refreshOriginal]; [save] waits for it so it never writes the old snapshot. */
    private var refreshJob: Job? = null

    private suspend fun orderByLastUsed(all: List<Category>): List<Category> {
        val today = Instant.ofEpochMilli(now()).atZone(zone).toLocalDate()
        val recent = try {
            expenses.observeExpenses(DateRange(today.minusDays(LAST_USED_DAYS), today.plusDays(1))).first()
        } catch (e: Exception) {
            Log.w(TAG, "Recent categories unavailable", e)
            emptyList()
        }
        val lastUsed = recent.asSequence()
            .map { it.expense }
            .filter { it.source == ExpenseSource.CASH }
            .sortedByDescending { it.createdAt }
            .map { it.categoryId }
            .distinct()
            .toList()
        val sorted = all.sortedBy { it.sortOrder }
        val first = lastUsed.mapNotNull { id -> sorted.firstOrNull { it.id == id } }
        return first + sorted.filterNot { c -> lastUsed.contains(c.id) }
    }

    // ---- amount ----

    /** Keypad input: digits, ',' and '+' / '-'. Ignores input that cannot form a valid expression. */
    fun onKey(c: Char) {
        val s = _state.value.expression
        val operand = s.takeLastWhile { it != '+' && it != '-' }
        val next = when {
            s.length >= MAX_LENGTH -> return
            c.isDigit() -> {
                val comma = operand.indexOf(',')
                if (comma >= 0 && operand.length - comma - 1 >= 2) return
                if (operand == "0") s.dropLast(1) + c else s + c
            }
            c == ',' || c == '.' -> when {
                operand.contains(',') -> return
                operand.isEmpty() -> "${s}0,"
                else -> "$s,"
            }
            c == '+' || c == '-' || c == '−' -> {
                val op = if (c == '+') '+' else '-'
                when {
                    s.isEmpty() -> return
                    s.last() == '+' || s.last() == '-' -> s.dropLast(1) + op
                    else -> s + op
                }
            }
            else -> return
        }
        setExpression(next)
    }

    fun onBackspace() = setExpression(_state.value.expression.dropLast(1))

    fun onClear() = setExpression("")

    /** Free text amount (edit sheet). */
    fun setExpression(text: String) {
        val result = AmountExpression.evaluate(text)
        _state.update {
            it.copy(
                expression = text,
                resultMinor = result,
                // Keep the error visible only while the amount is still wrong.
                showError = it.showError && (result == null || result <= 0),
            )
        }
    }

    // ---- other fields ----

    fun selectCategory(id: Long) = _state.update { it.copy(selectedCategoryId = id) }

    fun chooseNow() = _state.update { it.copy(date = DateChoice.Now) }

    fun chooseYesterday() = _state.update { it.copy(date = DateChoice.Yesterday) }

    /** Picked date; keeps the time of day of the current choice. */
    fun chooseDate(date: LocalDate) {
        val time = Instant.ofEpochMilli(occurredAt(_state.value.date)).atZone(zone).toLocalTime()
        val millis = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
        _state.update { it.copy(date = DateChoice.At(millis)) }
    }

    /** Epoch millis the current [DateChoice] resolves to (the picker's initial value). */
    fun occurredAt(choice: DateChoice = _state.value.date): Long = when (choice) {
        DateChoice.Now -> now()
        DateChoice.Yesterday -> Instant.ofEpochMilli(now()).atZone(zone).minusDays(1).toInstant().toEpochMilli()
        is DateChoice.At -> choice.millis
    }

    fun setNote(text: String) = _state.update { it.copy(note = text) }

    /** Typing a space, comma or Enter turns the text into a `#tag` chip. */
    fun setTagInput(text: String) {
        val separators = charArrayOf(' ', ',', '\n')
        if (text.any { it in separators }) {
            val parts = text.split(*separators)
            parts.dropLast(1).forEach(::addTag)
            _state.update { it.copy(tagInput = parts.last()) }
        } else {
            _state.update { it.copy(tagInput = text) }
        }
        refreshSuggestions()
    }

    fun commitTagInput() {
        addTag(_state.value.tagInput)
        _state.update { it.copy(tagInput = "") }
        refreshSuggestions()
    }

    fun addTag(raw: String) {
        val name = TagRepository.normalize(raw)
        if (name.isEmpty()) return
        _state.update { if (name in it.tags) it else it.copy(tags = it.tags + name) }
        refreshSuggestions()
    }

    fun removeTag(name: String) {
        _state.update { it.copy(tags = it.tags - name) }
        refreshSuggestions()
    }

    /** Previous tags that start with the typed text (spec 7.12e.5). */
    private fun refreshSuggestions() {
        _state.update { s ->
            val prefix = TagRepository.normalize(s.tagInput)
            val list = if (prefix.isEmpty()) emptyList()
            else knownTags.filter { it.startsWith(prefix) && it !in s.tags }.take(MAX_SUGGESTIONS)
            s.copy(tagSuggestions = list)
        }
    }

    // ---- save ----

    fun save(): Job {
        val s = _state.value
        val amount = AmountExpression.evaluate(s.expression)
        val categoryId = s.selectedCategoryId
        if (amount == null || amount <= 0 || categoryId == null) {
            _state.update { it.copy(showError = amount == null || amount <= 0) }
            return Job().apply { complete() }
        }
        if (s.saving || s.saved || s.loading || s.missing) return Job().apply { complete() }
        val tagNames = TagRepository.normalizeAll(s.tags + s.tagInput)
        val note = s.note.trim().takeIf { it.isNotEmpty() }
        val at = occurredAt(s.date)
        _state.update { it.copy(saving = true, showError = false) }
        return viewModelScope.launch {
            try {
                refreshJob?.join()
                val edited = original
                var change: CategoryChange? = null
                if (edited == null) {
                    expenses.addManual(amount, categoryId, note, at, tagNames)
                } else {
                    val e = edited.expense
                    expenses.update(e.copy(amountMinor = amount, categoryId = categoryId, note = note, occurredAt = at), tagNames)
                    // A category change teaches the merchant rule (spec 7.3); keep what undo needs.
                    if (categoryId != e.categoryId) {
                        change = captureCategoryChange(e, rules)
                        expenses.setCategory(e.id, categoryId)
                    }
                }
                _state.update { it.copy(saving = false, saved = true, categoryChange = change) }
            } catch (e: Exception) {
                Log.w(TAG, "Save failed", e)
                _state.update { it.copy(saving = false) }
            }
        }
    }

    /** One tap: saves the quick pick now (spec 7.12d.1). */
    fun quickPick(pick: QuickPick): Job {
        val s = _state.value
        if (s.saving || s.saved) return Job().apply { complete() }
        _state.update { it.copy(saving = true) }
        return viewModelScope.launch {
            try {
                expenses.addManual(pick.amountMinor, pick.categoryId, pick.label, now(), emptyList())
                _state.update { it.copy(saving = false, saved = true) }
            } catch (e: Exception) {
                Log.w(TAG, "Quick pick failed", e)
                _state.update { it.copy(saving = false) }
            }
        }
    }

    companion object {
        private const val TAG = "EntryViewModel"
        private const val MAX_LENGTH = 24
        private const val MAX_SUGGESTIONS = 5
        private const val LAST_USED_DAYS = 90L

        fun factory(expenseId: Long?): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                val graph = app.graph
                EntryViewModel(
                    expenses = graph.expenses,
                    categories = graph.categories,
                    rules = RoomMerchantRuleAccess(graph.db),
                    tags = graph.tags,
                    loadExpense = { id ->
                        graph.db.expenseDao().getById(id)?.let { e ->
                            ExpenseWithTags(e, graph.db.tagDao().tagsForExpense(id).map { it.name })
                        }
                    },
                    expenseId = expenseId,
                )
            }
        }
    }
}
