package app.xercizleyici.ui.banks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.xercizleyici.R
import app.xercizleyici.ui.kit.KitText
import app.xercizleyici.ui.kit.SectionCard
import app.xercizleyici.ui.settings.Divider
import app.xercizleyici.ui.settings.SectionLabel
import app.xercizleyici.ui.settings.ToggleRow
import app.xercizleyici.ui.subscriptions.CircleIconButton
import app.xercizleyici.ui.subscriptions.FormField
import app.xercizleyici.ui.subscriptions.ScreenHeader
import app.xercizleyici.ui.subscriptions.T10
import app.xercizleyici.ui.theme.XercColors

@Composable
fun BanksRoute(onBack: () -> Unit) {
    val vm: BanksViewModel = viewModel(factory = BanksViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    BanksScreen(
        state = state,
        onBack = onBack,
        onAutoDetect = vm::setAutoDetect,
        onManualPick = vm::setManualPick,
        onToggleApp = vm::toggleApp,
        onAddCard = vm::addCard,
        onRemoveCard = vm::removeCard,
    )
}

@Composable
fun BanksScreen(
    state: BanksUiState,
    onBack: () -> Unit,
    onAutoDetect: (Boolean) -> Unit,
    onManualPick: (Boolean) -> Unit,
    onToggleApp: (pkg: String, label: String, allowed: Boolean) -> Unit,
    onAddCard: (String) -> Boolean,
    onRemoveCard: (String) -> Unit,
) {
    var showAdd by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(XercColors.Background).statusBarsPadding()) {
        ScreenHeader(
            title = stringResource(R.string.settings_banks),
            leading = { CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.t10_back), onBack) },
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionCard(contentPadding = 0.dp) {
                ToggleRow(stringResource(R.string.banks_auto_detect), state.autoDetect, onChange = onAutoDetect)
                Divider()
                ToggleRow(stringResource(R.string.banks_manual_pick), state.manualPick, onChange = onManualPick)
            }

            if (state.reading.isNotEmpty()) {
                SectionLabel(R.string.banks_reading)
                SectionCard(contentPadding = 0.dp) {
                    state.reading.forEachIndexed { i, row ->
                        if (i > 0) Divider()
                        ToggleRow(row.label, row.allowed) { onToggleApp(row.pkg, row.label, it) }
                    }
                }
            }

            if (state.manualPick && state.others.isNotEmpty()) {
                SectionLabel(R.string.banks_other_apps)
                SectionCard(contentPadding = 0.dp) {
                    state.others.forEachIndexed { i, row ->
                        if (i > 0) Divider()
                        ToggleRow(row.label, row.allowed) { onToggleApp(row.pkg, row.label, it) }
                    }
                }
            }

            SectionLabel(R.string.banks_my_cards)
            SectionCard(contentPadding = 0.dp) {
                state.cards.forEach { card ->
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            buildString {
                                card.bankLabel?.let { append(it).append(" ") }
                                append("••").append(card.last4)
                            },
                            style = T10.Body, color = XercColors.TextPrimary, modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onRemoveCard(card.last4) }) {
                            Icon(Icons.Filled.Close, stringResource(R.string.banks_remove_card), tint = XercColors.TextSecondary)
                        }
                    }
                    Divider()
                }
                TextButton(onClick = { showAdd = true }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text("+ " + stringResource(R.string.banks_add_card), style = KitText.LabelLg, color = XercColors.Remaining)
                }
            }
            Box(Modifier.size(16.dp))
        }
    }

    if (showAdd) {
        AddCardDialog(onDismiss = { showAdd = false }, onSave = { last4 ->
            val ok = onAddCard(last4)
            if (ok) showAdd = false
            ok
        })
    }
}

@Composable
private fun AddCardDialog(onDismiss: () -> Unit, onSave: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.banks_add_card_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FormField(
                    value = text,
                    onValueChange = { text = it.take(4); error = false },
                    label = stringResource(R.string.banks_card_last4),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = error,
                )
                if (error) Text(stringResource(R.string.banks_card_invalid), style = T10.Meta, color = XercColors.Spent)
            }
        },
        confirmButton = {
            TextButton(onClick = { if (!onSave(text)) error = true }) { Text(stringResource(R.string.set_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.set_cancel)) } },
    )
}
