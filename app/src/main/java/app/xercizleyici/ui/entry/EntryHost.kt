package app.xercizleyici.ui.entry

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Host used by [QuickEntryActivity]: a new cash expense, or the edit form when [expenseId] is given.
 * Calls [onDone] after saving or when the form is closed.
 */
@Composable
fun EntryHost(expenseId: Long?, onDone: () -> Unit) {
    val vm: EntryViewModel = viewModel(factory = EntryViewModel.factory(expenseId))
    EntryScreen(vm, onDone)
}
