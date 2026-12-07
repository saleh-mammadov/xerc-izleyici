package app.xercizleyici.ui.debts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.xercizleyici.R
import app.xercizleyici.data.Debt
import app.xercizleyici.data.DebtDirection
import app.xercizleyici.domain.AmountExpression
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.ui.subscriptions.CircleIconButton
import app.xercizleyici.ui.subscriptions.FormField
import app.xercizleyici.ui.subscriptions.ScreenHeader
import app.xercizleyici.ui.subscriptions.T10
import app.xercizleyici.ui.subscriptions.dayMonthLabel
import app.xercizleyici.ui.kit.PrimaryButton
import app.xercizleyici.ui.theme.XercColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val SettleFill = Color(0xFF00522A)

@Composable
fun DebtsRoute(onBack: () -> Unit) {
    val vm: DebtsViewModel = viewModel(factory = DebtsViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    DebtsScreen(
        state = state,
        dateOf = vm::dateOf,
        today = vm.today,
        onBack = onBack,
        onTab = vm::selectTab,
        onSettle = vm::settle,
        onAdd = vm::add,
    )
}

/** Stitch `12-debts`. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtsScreen(
    state: DebtsUiState,
    dateOf: (Debt) -> LocalDate,
    today: () -> LocalDate,
    onBack: () -> Unit,
    onTab: (String) -> Unit,
    onSettle: (Long) -> Unit,
    onAdd: (person: String, amountMinor: Long, direction: String, date: LocalDate, note: String?) -> Boolean,
) {
    val months = stringArrayResource(R.array.months_genitive)
    var showSheet by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(XercColors.Background).statusBarsPadding()) {
        ScreenHeader(
            title = stringResource(R.string.debt_title),
            leading = { CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.t10_back), onBack) },
            trailing = {
                Button(
                    onClick = { showSheet = true },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = XercColors.PrimaryButton,
                        contentColor = XercColors.OnPrimaryButton,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(stringResource(R.string.debt_add), style = T10.Item, modifier = Modifier.padding(start = 6.dp))
                }
            },
        )
        Segmented(
            options = listOf(
                DebtDirection.LENT to stringResource(R.string.debt_tab_lent),
                DebtDirection.BORROWED to stringResource(R.string.debt_tab_borrowed),
            ),
            selected = state.tab,
            onSelect = onTab,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (state.loaded && state.open.isEmpty()) {
                item {
                    Text(stringResource(R.string.debt_empty), style = T10.Body, color = XercColors.TextSecondary, modifier = Modifier.padding(vertical = 8.dp))
                }
            }
            items(state.open, key = { it.id }) { debt ->
                DebtCard(debt, dayMonthLabel(dateOf(debt), months), onSettle = { onSettle(debt.id) })
            }
            if (state.settled.isNotEmpty()) {
                item {
                    Text(
                        stringResource(R.string.debt_settled_header),
                        style = T10.Label,
                        color = XercColors.TextSecondary,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                    )
                }
                items(state.settled, key = { it.id }) { debt ->
                    DebtCard(debt, dayMonthLabel(dateOf(debt), months), onSettle = null)
                }
            }
        }
    }
    if (showSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState,
            containerColor = XercColors.Surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            NewDebtSheet(
                initialDirection = state.tab,
                today = today(),
                months = months,
                onSave = { person, amount, direction, date, note ->
                    if (onAdd(person, amount, direction, date, note)) {
                        showSheet = false
                        onTab(direction)
                    }
                },
            )
        }
    }
}

@Composable
private fun Segmented(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().background(XercColors.Surface, CircleShape).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (key, label) ->
            val isSelected = key == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .background(if (isSelected) T10.Highest else Color.Transparent, CircleShape)
                    .clickable { onSelect(key) }
                    .semantics {
                        this.selected = isSelected
                        role = Role.Tab
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = T10.Label, color = if (isSelected) XercColors.TextPrimary else XercColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun DebtCard(debt: Debt, date: String, onSettle: (() -> Unit)?) {
    val settled = onSettle == null
    Row(
        Modifier.fillMaxWidth().background(XercColors.Surface, T10.CardShape).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                debt.person,
                style = T10.Item,
                color = if (settled) XercColors.TextSecondary else XercColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.debt_meta, date, MoneyFormat.format(debt.amountMinor)),
                style = T10.Meta,
                color = XercColors.TextSecondary,
            )
            debt.note?.let {
                Text(it, style = T10.Meta, color = XercColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (onSettle != null) {
            Button(
                onClick = onSettle,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = SettleFill, contentColor = XercColors.Remaining),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.debt_settle), style = T10.Label) }
        } else {
            Text(stringResource(R.string.debt_settle), style = T10.Label, color = XercColors.TextSecondary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewDebtSheet(
    initialDirection: String,
    today: LocalDate,
    months: Array<String>,
    onSave: (String, Long, String, LocalDate, String?) -> Unit,
) {
    var direction by rememberSaveable { mutableStateOf(initialDirection) }
    var person by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var dateEpochDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    var pickDate by remember { mutableStateOf(false) }
    val amount = AmountExpression.evaluate(amountText)?.takeIf { it > 0 }
    val date = LocalDate.ofEpochDay(dateEpochDay)

    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.debt_new), style = T10.Title, color = XercColors.TextPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DirectionOption(stringResource(R.string.debt_lent), direction == DebtDirection.LENT, Modifier.weight(1f)) {
                direction = DebtDirection.LENT
            }
            DirectionOption(stringResource(R.string.debt_borrowed), direction == DebtDirection.BORROWED, Modifier.weight(1f)) {
                direction = DebtDirection.BORROWED
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FormField(
                value = person,
                onValueChange = { person = it },
                placeholder = stringResource(R.string.debt_person),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.weight(1f),
            )
            FormField(
                value = amountText,
                onValueChange = { amountText = it },
                placeholder = stringResource(R.string.debt_amount),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                isError = amountText.isNotBlank() && amount == null,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
            val dateLabel = stringResource(R.string.debt_date)
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .background(T10.Container, T10.FieldShape)
                    .border(1.dp, T10.Outline, T10.FieldShape)
                    .clickable(onClickLabel = dateLabel) { pickDate = true }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(dayMonthLabel(date, months), style = T10.Body, color = XercColors.TextPrimary)
            }
            FormField(
                value = note,
                onValueChange = { note = it },
                placeholder = stringResource(R.string.debt_note),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.weight(1f),
            )
        }
        PrimaryButton(
            text = stringResource(R.string.t10_save),
            onClick = { amount?.let { onSave(person, it, direction, date, note) } },
            enabled = person.isNotBlank() && amount != null,
            modifier = Modifier.padding(top = 4.dp),
        )
    }

    if (pickDate) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        dateEpochDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    pickDate = false
                }) { Text(stringResource(R.string.debt_date_ok), color = XercColors.Remaining) }
            },
            dismissButton = {
                TextButton(onClick = { pickDate = false }) {
                    Text(stringResource(R.string.t10_cancel), color = XercColors.TextPrimary)
                }
            },
        ) { DatePicker(state = pickerState) }
    }
}

@Composable
private fun DirectionOption(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) T10.Highest else T10.Container,
        border = BorderStroke(1.dp, if (selected) XercColors.Remaining else T10.Outline),
        modifier = modifier.heightIn(min = 56.dp).semantics {
            this.selected = selected
            role = Role.RadioButton
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = T10.Label, color = if (selected) XercColors.TextPrimary else XercColors.TextSecondary)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412, heightDp = 600)
@Composable
private fun DebtsPreview() {
    DebtsScreen(
        state = DebtsUiState(
            open = listOf(Debt(1, "Rəşad", 2_000, DebtDirection.LENT, 0, null)),
            settled = listOf(Debt(2, "Anar", 500, DebtDirection.LENT, 0, null, settledAt = 1)),
            loaded = true,
        ),
        dateOf = { LocalDate.of(2026, 12, 3) },
        today = { LocalDate.of(2026, 12, 6) },
        onBack = {}, onTab = {}, onSettle = {}, onAdd = { _, _, _, _, _ -> true },
    )
}
