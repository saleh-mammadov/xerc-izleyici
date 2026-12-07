package app.xercizleyici.ui.subscriptions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.xercizleyici.R
import app.xercizleyici.data.CategorySeeds
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.ui.kit.CategoryChip
import app.xercizleyici.ui.kit.PrimaryButton
import app.xercizleyici.ui.theme.XercColors

@Composable
fun SubscriptionEditRoute(id: Long, onClose: () -> Unit) {
    val vm: SubscriptionEditViewModel = viewModel(key = "subscription-$id", factory = SubscriptionEditViewModel.factory(id))
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onClose() }
    SubscriptionEditScreen(
        state = state,
        onClose = onClose,
        onName = vm::setName,
        onAmount = vm::setAmount,
        onDay = vm::setDay,
        onCategory = vm::setCategory,
        onPriceNo = vm::dismissPriceChange,
        onPriceUpdate = vm::applyPriceChange,
        onSave = vm::save,
        onDelete = vm::delete,
    )
}

/** Stitch `14-add-subscription`. */
@Composable
fun SubscriptionEditScreen(
    state: SubscriptionFormState,
    onClose: () -> Unit,
    onName: (String) -> Unit,
    onAmount: (String) -> Unit,
    onDay: (String) -> Unit,
    onCategory: (Long) -> Unit,
    onPriceNo: () -> Unit,
    onPriceUpdate: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(XercColors.Background).statusBarsPadding().navigationBarsPadding().imePadding(),
    ) {
        ScreenHeader(
            title = stringResource(if (state.isNew) R.string.sub_new_title else R.string.sub_edit_title),
            centerTitle = true,
            leading = { CircleIconButton(Icons.Filled.Close, stringResource(R.string.t10_close), onClose) },
            trailing = {
                if (!state.isNew) {
                    CircleIconButton(Icons.Outlined.Delete, stringResource(R.string.sub_delete)) { confirmDelete = true }
                }
            },
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            FormField(
                value = state.name,
                onValueChange = onName,
                label = stringResource(R.string.sub_name),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FormField(
                    value = state.amountText,
                    onValueChange = onAmount,
                    label = stringResource(R.string.sub_amount),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    isError = state.amountText.isNotBlank() && state.amountMinor == null,
                    modifier = Modifier.weight(1f),
                )
                FormField(
                    value = state.dayText,
                    onValueChange = onDay,
                    label = stringResource(R.string.sub_day),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    isError = state.dayText.isNotBlank() && state.day == null,
                    modifier = Modifier.weight(1f),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.sub_category), style = T10.Label, color = XercColors.TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.categories.forEach { c ->
                        CategoryChip(
                            name = c.name,
                            color = XercColors.categoryColor(c.id),
                            selected = c.id == state.categoryId,
                            onClick = { onCategory(c.id) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }
            state.priceChange?.let { PriceChangeCard(state.name, it, onPriceNo, onPriceUpdate) }
            Spacer(Modifier.size(8.dp))
        }
        PrimaryButton(
            text = stringResource(R.string.t10_save),
            onClick = onSave,
            enabled = state.canSave,
            modifier = Modifier.padding(16.dp),
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = XercColors.Surface,
            title = { Text(stringResource(R.string.sub_delete_confirm_title, state.name), color = XercColors.TextPrimary) },
            text = { Text(stringResource(R.string.sub_delete_confirm_body), color = XercColors.TextSecondary) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text(stringResource(R.string.sub_delete_confirm), color = XercColors.Spent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.t10_cancel), color = XercColors.TextPrimary)
                }
            },
        )
    }
}

@Composable
private fun PriceChangeCard(name: String, change: PriceChange, onNo: () -> Unit, onUpdate: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(T10.Container, RoundedCornerShape(24.dp))
            .border(1.dp, T10.Outline, RoundedCornerShape(24.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(Icons.Outlined.CurrencyExchange, contentDescription = null, tint = XercColors.Subscriptions)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(
                        R.string.sub_price_change,
                        name,
                        MoneyFormat.formatPlain(change.oldMinor),
                        MoneyFormat.format(change.newMinor),
                    ),
                    style = T10.Item,
                    color = XercColors.TextPrimary,
                )
                Text(stringResource(R.string.sub_price_change_body), style = T10.Meta, color = XercColors.TextSecondary)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            Button(
                onClick = onNo,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = T10.Highest, contentColor = XercColors.TextPrimary),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            ) { Text(stringResource(R.string.sub_price_no), style = T10.Item) }
            Button(
                onClick = onUpdate,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = XercColors.PrimaryButton,
                    contentColor = XercColors.OnPrimaryButton,
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            ) { Text(stringResource(R.string.sub_price_update), style = T10.Item) }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412, heightDp = 915)
@Composable
private fun SubscriptionEditPreview() {
    Box {
        SubscriptionEditScreen(
            state = SubscriptionFormState(
                loaded = true,
                isNew = false,
                name = "Spotify",
                amountText = "11,99",
                dayText = "5",
                categories = CategorySeeds.filter { it.id == 4L || it.id == 8L },
                priceChange = PriceChange(999, 1199),
            ),
            onClose = {}, onName = {}, onAmount = {}, onDay = {}, onCategory = {},
            onPriceNo = {}, onPriceUpdate = {}, onSave = {}, onDelete = {},
        )
    }
}
