package app.xercizleyici.ui.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.xercizleyici.R
import app.xercizleyici.data.Category
import app.xercizleyici.data.CategoryIds
import app.xercizleyici.data.Expense
import app.xercizleyici.data.ReviewReason
import app.xercizleyici.data.repo.ReviewEntry
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.ui.kit.CategoryChip
import app.xercizleyici.ui.kit.PrimaryButton
import app.xercizleyici.ui.subscriptions.CircleIconButton
import app.xercizleyici.ui.subscriptions.FormField
import app.xercizleyici.ui.subscriptions.ScreenHeader
import app.xercizleyici.ui.subscriptions.T10
import app.xercizleyici.ui.theme.XercColors
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.launch
import java.time.ZoneId

private val Warning = Color(0xFFD28E05)
private val DeleteFill = Color(0xFF3D1212)
private val DeleteText = Color(0xFFFFB4AB)

@Composable
fun ReviewRoute(onBack: () -> Unit) {
    val vm: ReviewViewModel = viewModel(factory = ReviewViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    ReviewScreen(
        state = state,
        onBack = onBack,
        onAddExpense = vm::addAsExpense,
        onSetAzn = vm::setAzn,
        onKeep = vm::keep,
        onDismiss = vm::dismiss,
        onConfirm = vm::confirm,
        onNotExpense = vm::markNotExpense,
        onTransferExpense = vm::transferAsExpense,
        onTransferDebt = vm::transferAsDebt,
    )
}

/** Stitch `11-review-queue`. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    state: ReviewUiState,
    onBack: () -> Unit,
    onAddExpense: suspend (reviewId: Long, amountText: String, categoryId: Long) -> Boolean,
    onSetAzn: suspend (reviewId: Long, amountText: String) -> Boolean,
    onKeep: (Long) -> Unit,
    onDismiss: (Long) -> Unit,
    onConfirm: suspend (Long) -> Boolean = { true },
    onNotExpense: suspend (Long) -> Boolean = { true },
    onTransferExpense: suspend (Long) -> Boolean = { true },
    onTransferDebt: suspend (Long, String) -> Boolean = { _, _ -> true },
) {
    var sheetFor by remember { mutableStateOf<ReviewEntry?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(XercColors.Background).statusBarsPadding()) {
        ScreenHeader(
            title = stringResource(R.string.review_title),
            leading = { CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.t10_back), onBack) },
            trailing = {
                Text(
                    stringResource(R.string.review_count, state.entries.size),
                    style = T10.Body,
                    color = XercColors.TextSecondary,
                )
            },
        )
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (state.loaded && state.entries.isEmpty()) {
                item {
                    Text(stringResource(R.string.review_empty), style = T10.Body, color = XercColors.TextSecondary)
                }
            }
            items(state.entries, key = { it.item.id }) { entry ->
                ReviewCard(
                    entry, onAddSheet = { sheetFor = entry }, onSetAzn = onSetAzn, onKeep = onKeep, onDismiss = onDismiss,
                    onConfirm = onConfirm, onNotExpense = onNotExpense, onTransferExpense = onTransferExpense, onTransferDebt = onTransferDebt,
                )
            }
        }
    }
    sheetFor?.let { entry ->
        ModalBottomSheet(
            onDismissRequest = { sheetFor = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = XercColors.Surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            AddExpenseSheet(entry, state.categories) { amount, categoryId ->
                // The sheet closes only once the write has completed.
                scope.launch { if (onAddExpense(entry.item.id, amount, categoryId)) sheetFor = null }
            }
        }
    }
}

@Composable
private fun ReviewCard(
    entry: ReviewEntry,
    onAddSheet: () -> Unit,
    onSetAzn: suspend (Long, String) -> Boolean,
    onKeep: (Long) -> Unit,
    onDismiss: (Long) -> Unit,
    onConfirm: suspend (Long) -> Boolean,
    onNotExpense: suspend (Long) -> Boolean,
    onTransferExpense: suspend (Long) -> Boolean,
    onTransferDebt: suspend (Long, String) -> Boolean,
) {
    val reason = entry.item.reason
    val (label, labelColor) = when (reason) {
        ReviewReason.POSSIBLE_DUPLICATE -> stringResource(R.string.review_duplicate) to XercColors.Spent
        ReviewReason.NEEDS_AZN -> stringResource(R.string.review_needs_azn) to XercColors.Remaining
        ReviewReason.REFUND -> stringResource(R.string.review_refund) to Warning
        ReviewReason.UNCONFIRMED_BANK -> stringResource(R.string.review_unconfirmed_bank) to Warning
        ReviewReason.OTHER_TRANSFER -> stringResource(R.string.review_other_transfer) to Warning
        else -> stringResource(R.string.review_unparsed) to Warning
    }
    val months = stringArrayResource(R.array.months_genitive)
    val time = entry.expense?.occurredAt ?: entry.raw?.postTime ?: entry.item.createdAt
    Column(
        Modifier.fillMaxWidth()
            .background(XercColors.Surface, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = T10.Label, color = labelColor)
            Text(timeLabel(time, months, stringResource(R.string.review_today, "%1\$s"), stringResource(R.string.review_yesterday, "%1\$s")), style = T10.Meta, color = XercColors.TextSecondary)
        }
        when (reason) {
            ReviewReason.POSSIBLE_DUPLICATE -> {
                entry.original?.let { ExpenseLine(it) }
                entry.expense?.let { ExpenseLine(it) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PillButton(stringResource(R.string.review_keep), T10.Container, XercColors.TextPrimary, Modifier.weight(1f)) { onKeep(entry.item.id) }
                    PillButton(stringResource(R.string.review_delete), DeleteFill, DeleteText, Modifier.weight(1f)) { onDismiss(entry.item.id) }
                }
            }
            ReviewReason.UNCONFIRMED_BANK -> {
                val scope = rememberCoroutineScope()
                entry.expense?.let { BankExpenseLine(it) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PillButton(stringResource(R.string.review_correct), XercColors.PrimaryButton, XercColors.OnPrimaryButton, Modifier.weight(1f)) {
                        scope.launch { onConfirm(entry.item.id) }
                    }
                    PillButton(stringResource(R.string.review_not_expense), T10.Container, XercColors.TextPrimary, Modifier.weight(1f)) {
                        scope.launch { onNotExpense(entry.item.id) }
                    }
                }
            }
            ReviewReason.OTHER_TRANSFER -> {
                val scope = rememberCoroutineScope()
                var askPerson by remember { mutableStateOf(false) }
                entry.expense?.let { BankExpenseLine(it) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(stringResource(R.string.review_transfer_expense), XercColors.PrimaryButton, XercColors.OnPrimaryButton, Modifier.weight(1f)) {
                        scope.launch { onTransferExpense(entry.item.id) }
                    }
                    PillButton(stringResource(R.string.review_transfer_debt), T10.Container, XercColors.TextPrimary, Modifier.weight(1f)) {
                        askPerson = true
                    }
                    PillButton(stringResource(R.string.review_not_expense), T10.Container, XercColors.TextPrimary, Modifier.weight(1f)) {
                        scope.launch { onNotExpense(entry.item.id) }
                    }
                }
                if (askPerson) {
                    DebtPersonDialog(
                        onConfirm = { name -> scope.launch { if (onTransferDebt(entry.item.id, name)) askPerson = false } },
                        onDismiss = { askPerson = false },
                    )
                }
            }
            ReviewReason.NEEDS_AZN -> {
                val e = entry.expense
                var amount by remember { mutableStateOf("") }
                val scope = rememberCoroutineScope()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(e?.merchant ?: stringResource(R.string.review_unknown_merchant), style = T10.Item, color = XercColors.TextPrimary)
                    if (e != null) {
                        Text(
                            stringResource(R.string.review_amount_foreign, MoneyFormat.formatPlain(e.amountMinor), e.currency),
                            style = T10.Body, color = XercColors.TextSecondary,
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    FormField(
                        value = amount,
                        onValueChange = { amount = it },
                        placeholder = stringResource(R.string.review_amount_hint),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    PillButton(stringResource(R.string.review_confirm), XercColors.PrimaryButton, XercColors.OnPrimaryButton) {
                        scope.launch { onSetAzn(entry.item.id, amount) }
                    }
                }
                PillButton(stringResource(R.string.review_delete), DeleteFill, DeleteText, Modifier.fillMaxWidth()) { onDismiss(entry.item.id) }
            }
            else -> {
                val raw = entry.raw
                val text = listOfNotNull(raw?.title, raw?.text ?: raw?.bigText).joinToString(" · ")
                if (text.isNotBlank()) {
                    Text(
                        text,
                        style = T10.Body.copy(fontFamily = FontFamily.Monospace),
                        color = XercColors.TextPrimary,
                        modifier = Modifier.fillMaxWidth().background(T10.Container, RoundedCornerShape(12.dp)).padding(16.dp),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PillButton(
                        stringResource(if (reason == ReviewReason.REFUND) R.string.review_keep_expense else R.string.review_add_expense),
                        XercColors.PrimaryButton, XercColors.OnPrimaryButton, Modifier.weight(1f), onClick = onAddSheet,
                    )
                    PillButton(stringResource(R.string.review_delete), T10.Container, XercColors.TextSecondary) { onDismiss(entry.item.id) }
                }
            }
        }
    }
}

/** Bank row: the merchant (or the `from → to` accounts of a transfer) and the amount. */
@Composable
private fun BankExpenseLine(e: Expense) {
    val title = e.merchant?.takeIf { it.isNotBlank() }
        ?: listOfNotNull(e.fromAccount, e.toAccount).joinToString(" → ").takeIf { it.isNotBlank() }
        ?: stringResource(R.string.review_unknown_merchant)
    Row(
        Modifier.fillMaxWidth().background(T10.Container, RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = T10.Body, color = XercColors.TextPrimary, modifier = Modifier.weight(1f))
        Text(MoneyFormat.format(e.amountMinor), style = T10.Item, color = XercColors.TextPrimary)
    }
}

@Composable
private fun DebtPersonDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = XercColors.Surface,
        title = { Text(stringResource(R.string.review_debt_person_title), style = T10.Item, color = XercColors.TextPrimary) },
        text = { FormField(value = name, onValueChange = { name = it }, placeholder = stringResource(R.string.review_debt_person_hint)) },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.t10_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.t10_cancel)) } },
    )
}

@Composable
private fun ExpenseLine(e: Expense) {
    Row(
        Modifier.fillMaxWidth().background(T10.Container, RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(e.merchant ?: stringResource(R.string.review_unknown_merchant), style = T10.Body, color = XercColors.TextPrimary)
        Text(MoneyFormat.format(e.amountMinor), style = T10.Item, color = XercColors.TextPrimary)
    }
}

@Composable
private fun PillButton(
    text: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        border = if (container == T10.Container) BorderStroke(0.dp, Color.Transparent) else null,
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Text(text, style = T10.Label)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AddExpenseSheet(entry: ReviewEntry, categories: List<Category>, onSave: (String, Long) -> Unit) {
    var amount by remember(entry.item.id) {
        mutableStateOf(entry.suggested?.amountMinor?.let { MoneyFormat.formatPlain(it).replace(" ", "") } ?: "")
    }
    var categoryId by remember(entry.item.id) { mutableStateOf(CategoryIds.KATEQORIYASIZ) }
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FormField(
            value = amount,
            onValueChange = { amount = it },
            label = stringResource(R.string.review_amount_label),
            placeholder = stringResource(R.string.review_amount_hint),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEach { c ->
                CategoryChip(c.name, XercColors.categoryColor(c.id), selected = c.id == categoryId, onClick = { categoryId = c.id })
            }
        }
        PrimaryButton(stringResource(R.string.review_sheet_save), onClick = { onSave(amount, categoryId) })
    }
}

private fun timeLabel(millis: Long, months: Array<String>, todayFmt: String, yesterdayFmt: String): String {
    val zone = ZoneId.systemDefault()
    val dt = Instant.ofEpochMilli(millis).atZone(zone)
    val today = LocalDate.now(zone)
    val clock = "%02d:%02d".format(dt.hour, dt.minute)
    return when (dt.toLocalDate()) {
        today -> todayFmt.replace("%1\$s", clock)
        today.minusDays(1) -> yesterdayFmt.replace("%1\$s", clock)
        else -> "${dt.dayOfMonth} ${months[dt.monthValue - 1]}"
    }
}
