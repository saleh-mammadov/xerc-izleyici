package app.xercizleyici.ui.category

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import app.xercizleyici.R
import app.xercizleyici.ui.entry.EntryViewModel
import app.xercizleyici.ui.entry.ExpenseDatePicker
import app.xercizleyici.ui.entry.FieldShape
import app.xercizleyici.ui.entry.FieldText
import app.xercizleyici.ui.entry.FormField
import app.xercizleyici.ui.entry.TagField
import app.xercizleyici.ui.entry.expenseTimeLabel
import app.xercizleyici.ui.kit.CategoryChip
import app.xercizleyici.ui.kit.KitColors
import app.xercizleyici.ui.kit.KitText
import app.xercizleyici.ui.kit.PrimaryButton
import app.xercizleyici.ui.split.SplitExpenseSheet
import app.xercizleyici.ui.theme.XercColors

private val SheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
private val DeleteContainer = Color(0xFF3A1414)

/**
 * "Xərci redaktə et" bottom sheet (Stitch `10-edit-expense`): amount, category, note, date, tags,
 * red "Sil" and "Yadda saxla". Backed by an [EntryViewModel] in edit mode that lives only while the
 * sheet is shown.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditExpenseSheet(
    expenseId: Long,
    onDismiss: () -> Unit,
    onDelete: (Long) -> Unit,
    onCategoryChanged: (CategoryChange) -> Unit = {},
    onOpenTag: (String) -> Unit = {},
) {
    val owner = remember(expenseId) {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    val app = LocalContext.current.applicationContext as Application
    val vm: EntryViewModel = viewModel(
        viewModelStoreOwner = owner,
        factory = EntryViewModel.factory(expenseId),
        extras = MutableCreationExtras().apply { set(ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY, app) },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state.saved) {
        if (state.saved) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            state.categoryChange?.let(onCategoryChanged)
            onDismiss()
        }
    }
    LaunchedEffect(state.missing) { if (state.missing) onDismiss() }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var splitting by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = SheetShape,
        containerColor = KitColors.SurfaceContainer,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.entry_title_edit),
                    style = KitText.HeadlineMd.copy(fontWeight = FontWeight.Bold, fontSize = 24.sp),
                    color = XercColors.TextPrimary,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                Surface(onClick = onDismiss, shape = CircleShape, color = KitColors.SurfaceHighest, modifier = Modifier.size(40.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.entry_close), tint = XercColors.TextSecondary)
                    }
                }
            }

            Label(stringResource(R.string.entry_amount_label))
            FormField(
                value = state.expression,
                onValueChange = vm::setExpression,
                placeholder = "0,00",
                textStyle = KitText.DisplayMd,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            )
            val invalid = state.amountInvalid ||
                (state.expression.isNotEmpty() && state.expression.last().isDigit() && (state.resultMinor ?: 0L) <= 0L)
            if (invalid) {
                Text(stringResource(R.string.entry_amount_invalid), style = KitText.LabelMd, color = XercColors.Spent)
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.categories.forEach { c ->
                    CategoryChip(
                        name = c.name,
                        color = XercColors.categoryColor(c.id),
                        selected = c.id == state.selectedCategoryId,
                        onClick = { vm.selectCategory(c.id) },
                    )
                }
            }

            Label(stringResource(R.string.entry_note_label))
            FormField(value = state.note, onValueChange = vm::setNote, placeholder = stringResource(R.string.entry_note_hint))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label(stringResource(R.string.entry_date_label))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .background(XercColors.Surface, FieldShape)
                            .border(1.dp, KitColors.Outline, FieldShape)
                            .clickable(enabled = !state.loading) { pickingDate = true }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            if (state.loading) "" else expenseTimeLabel(vm.occurredAt()),
                            style = FieldText,
                            color = XercColors.TextPrimary,
                            maxLines = 1,
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label(stringResource(R.string.entry_tags_label))
                    TagField(
                        tags = state.tags,
                        input = state.tagInput,
                        suggestions = state.tagSuggestions,
                        onInput = vm::setTagInput,
                        onCommit = vm::commitTagInput,
                        onRemove = vm::removeTag,
                        onSuggestion = { vm.addTag(it); vm.setTagInput("") },
                        pill = false,
                        onOpen = { tag -> onOpenTag(tag); onDismiss() },
                    )
                }
            }

            TextButton(
                onClick = { splitting = true },
                enabled = !state.loading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.split_title), style = KitText.TitleMd, color = XercColors.Remaining)
            }

            Row(
                Modifier.padding(top = 8.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { onDelete(expenseId); onDismiss() },
                    enabled = !state.loading,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = DeleteContainer, contentColor = XercColors.Spent),
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                ) {
                    Text(stringResource(R.string.entry_delete), style = KitText.TitleMd)
                }
                PrimaryButton(
                    text = stringResource(R.string.entry_save),
                    onClick = { vm.save() },
                    enabled = state.canSave,
                    modifier = Modifier.weight(2f),
                )
            }
        }
    }

    if (splitting) {
        SplitExpenseSheet(
            expenseId = expenseId,
            onDismiss = { splitting = false },
            // Keep the edit sheet and its unsaved fields; only refresh the stored snapshot.
            onDone = { splitting = false; vm.refreshOriginal() },
        )
    }

    if (pickingDate) {
        ExpenseDatePicker(initialMillis = vm.occurredAt(), onPick = vm::chooseDate, onDismiss = { pickingDate = false })
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = KitText.LabelLg.copy(fontWeight = FontWeight.Normal), color = XercColors.TextSecondary)
}
