package app.xercizleyici.ui.entry

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xercizleyici.R
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.domain.QuickPick
import app.xercizleyici.ui.kit.AmountKeypad
import app.xercizleyici.ui.kit.CategoryChip
import app.xercizleyici.ui.kit.KitText
import app.xercizleyici.ui.kit.PrimaryButton
import app.xercizleyici.ui.theme.XercColors

/** "Nağd xərc" form (Stitch `04-cash-entry`, spec 7.4 / 7.12d). Saving vibrates briefly and closes. */
@Composable
fun EntryScreen(vm: EntryViewModel, onDone: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state.saved) {
        if (state.saved) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onDone()
        }
    }
    LaunchedEffect(state.missing) { if (state.missing) onDone() }
    var pickingDate by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(XercColors.Background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 16.dp),
    ) {
        TopBar(
            title = stringResource(if (state.isEdit) R.string.entry_title_edit else R.string.cash_entry_label),
            onClose = onDone,
        )
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.quickPicks.isNotEmpty()) {
                QuickPicks(state.quickPicks, enabled = !state.saving && !state.saved, onPick = { vm.quickPick(it) })
            }
            AmountDisplay(state)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.categories.forEach { c ->
                    CategoryChip(
                        name = c.name,
                        color = XercColors.categoryColor(c.id),
                        selected = c.id == state.selectedCategoryId,
                        onClick = { vm.selectCategory(c.id) },
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PillChip(stringResource(R.string.entry_now), selected = state.date == DateChoice.Now, onClick = vm::chooseNow)
                PillChip(stringResource(R.string.entry_yesterday), selected = state.date == DateChoice.Yesterday, onClick = vm::chooseYesterday)
                val picked = state.date as? DateChoice.At
                val pickDescription = stringResource(R.string.entry_pick_date)
                PillChip(
                    text = picked?.let { dayMonthLabel(it.millis) } ?: "",
                    selected = picked != null,
                    onClick = { pickingDate = true },
                    modifier = Modifier.semantics { contentDescription = pickDescription },
                    leading = {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = XercColors.TextSecondary, modifier = Modifier.size(16.dp))
                    },
                )
                TagField(
                    tags = state.tags,
                    input = state.tagInput,
                    suggestions = state.tagSuggestions,
                    onInput = vm::setTagInput,
                    onCommit = vm::commitTagInput,
                    onRemove = vm::removeTag,
                    onSuggestion = { vm.addTag(it); vm.setTagInput("") },
                    modifier = Modifier.weight(1f),
                )
            }
            FormField(
                value = state.note,
                onValueChange = vm::setNote,
                placeholder = stringResource(R.string.entry_note_hint),
                leading = { Icon(Icons.AutoMirrored.Outlined.Notes, contentDescription = null, tint = XercColors.TextSecondary) },
            )
            Spacer(Modifier.height(4.dp))
        }
        // One-hand use: keypad and the save button stay in the lower half (spec 7.12d.10).
        AmountKeypad(
            onKey = vm::onKey,
            onBackspace = vm::onBackspace,
            onClear = vm::onClear,
            backspaceDescription = stringResource(R.string.entry_keypad_backspace),
            clearDescription = stringResource(R.string.entry_keypad_clear),
            plusDescription = stringResource(R.string.entry_keypad_plus),
            minusDescription = stringResource(R.string.entry_keypad_minus),
            modifier = Modifier.padding(top = 8.dp),
        )
        PrimaryButton(
            text = stringResource(R.string.entry_save),
            onClick = { vm.save() },
            enabled = state.canSave,
            modifier = Modifier.padding(vertical = 12.dp),
        )
    }

    if (pickingDate) {
        ExpenseDatePicker(
            initialMillis = vm.occurredAt(),
            onPick = vm::chooseDate,
            onDismiss = { pickingDate = false },
        )
    }
}

@Composable
private fun TopBar(title: String, onClose: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Surface(
            onClick = onClose,
            shape = CircleShape,
            color = XercColors.Surface,
            modifier = Modifier.size(48.dp).align(Alignment.CenterStart),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.entry_close), tint = XercColors.TextPrimary)
            }
        }
        Text(
            title,
            style = KitText.HeadlineMd.copy(fontWeight = FontWeight.Bold),
            color = XercColors.TextPrimary,
            modifier = Modifier.align(Alignment.Center).semantics { heading() },
        )
    }
}

@Composable
private fun QuickPicks(picks: List<QuickPick>, enabled: Boolean, onPick: (QuickPick) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        picks.forEach { p ->
            PillChip(
                text = stringResource(R.string.entry_quick_pick, p.label, MoneyFormat.format(p.amountMinor)),
                selected = false,
                onClick = { if (enabled) onPick(p) },
            )
        }
    }
}

@Composable
private fun AmountDisplay(state: EntryUiState) {
    val result = state.resultMinor
    val invalid = state.amountInvalid
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = state.expression.ifEmpty { "0" },
            style = KitText.DisplayMd.copy(fontSize = 44.sp, lineHeight = 52.sp),
            color = if (state.expression.isEmpty()) XercColors.TextSecondary else XercColors.TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Text(
            text = when {
                invalid -> stringResource(R.string.entry_amount_invalid)
                result != null && result > 0 -> stringResource(R.string.entry_result, MoneyFormat.format(result))
                else -> ""
            },
            style = KitText.HeadlineMd.copy(fontFeatureSettings = "tnum"),
            color = if (invalid) XercColors.Spent else XercColors.Remaining,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}
