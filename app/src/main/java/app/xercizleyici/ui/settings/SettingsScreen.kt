package app.xercizleyici.ui.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.xercizleyici.R
import app.xercizleyici.capture.ListenerStatus
import app.xercizleyici.domain.AmountExpression
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.system.AppLockPrompt
import app.xercizleyici.ui.kit.AmountKeypad
import app.xercizleyici.ui.kit.KitColors
import app.xercizleyici.ui.kit.KitText
import app.xercizleyici.ui.kit.PrimaryButton
import app.xercizleyici.ui.kit.SectionCard
import app.xercizleyici.ui.subscriptions.T10
import app.xercizleyici.ui.theme.XercColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun SettingsRoute(onCategories: () -> Unit, onDebts: () -> Unit, onRaw: () -> Unit, onBanks: () -> Unit) {
    val context = LocalContext.current
    val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    var listenerEnabled by remember { mutableStateOf(ListenerStatus.isListenerEnabled(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { listenerEnabled = ListenerStatus.isListenerEnabled(context) }
    LaunchedEffect(vm) {
        vm.messages.collect { Toast.makeText(context, context.getString(it), Toast.LENGTH_SHORT).show() }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            } catch (e: SecurityException) {
                // Without a persisted permission the weekly backup could never write: do not save the folder.
                android.util.Log.w("Settings", "Persist permission failed", e)
                Toast.makeText(context, context.getString(R.string.set_folder_failed), Toast.LENGTH_SHORT).show()
                return@rememberLauncherForActivityResult
            }
            vm.onBackupFolderChosen(uri)
        }
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) vm.export(uri)
    }
    var pendingImport by rememberSaveable { mutableStateOf<String?>(null) }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) pendingImport = uri.toString()
    }

    SettingsScreen(
        state = state,
        listenerEnabled = listenerEnabled,
        onSetBudget = vm::setBudget,
        onSetStartDay = vm::setStartDay,
        onUpdate = vm::update,
        onCategories = onCategories,
        onDebts = onDebts,
        onRaw = onRaw,
        onBanks = onBanks,
        onPickFolder = { folderPicker.launch(null) },
        onExport = { exportPicker.launch("xerc-izleyici-${LocalDate.now()}.json") },
        onImport = { importPicker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
        onLockToggle = { on ->
            if (on && !AppLockPrompt.canAuthenticate(context)) {
                Toast.makeText(context, R.string.set_lock_needs_screen_lock, Toast.LENGTH_LONG).show()
            } else {
                vm.update { it.copy(biometricLockEnabled = on) }
            }
        },
        importConfirmation = pendingImport != null,
        onImportConfirm = {
            pendingImport?.let { vm.import(Uri.parse(it)) }
            pendingImport = null
        },
        onImportCancel = { pendingImport = null },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    listenerEnabled: Boolean,
    onSetBudget: (Long) -> Unit,
    onSetStartDay: (Int) -> Unit,
    onUpdate: ((app.xercizleyici.settings.AppSettings) -> app.xercizleyici.settings.AppSettings) -> Unit,
    onCategories: () -> Unit,
    onDebts: () -> Unit,
    onRaw: () -> Unit,
    onBanks: () -> Unit,
    onPickFolder: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onLockToggle: (Boolean) -> Unit,
    importConfirmation: Boolean,
    onImportConfirm: () -> Unit,
    onImportCancel: () -> Unit,
) {
    val s = state.settings
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    val now = System.currentTimeMillis()

    Column(
        Modifier.fillMaxSize().background(XercColors.Background).statusBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.set_title), style = T10.Screen, color = XercColors.TextPrimary,
            modifier = Modifier.padding(vertical = 16.dp),
        )

        SectionLabel(R.string.set_section_budget)
        SectionCard(contentPadding = 0.dp) {
            NavRow(Icons.Outlined.Savings, stringResource(R.string.set_budget), value = state.budgetMinor?.let { MoneyFormat.format(it) }) { dialog = "budget" }
            Divider()
            NavRow(
                Icons.Outlined.CalendarMonth, stringResource(R.string.set_start_day),
                subtitle = stringResource(R.string.set_start_day_note),
                value = s.pendingPeriodStartDay?.let { stringResource(R.string.set_start_day_pending, s.periodStartDay, it) } ?: s.periodStartDay.toString(),
            ) { dialog = "startDay" }
            Divider()
            NavRow(Icons.Outlined.Category, stringResource(R.string.set_categories), onClick = onCategories)
            Divider()
            NavRow(Icons.Outlined.Handshake, stringResource(R.string.set_debts), onClick = onDebts)
        }

        SectionLabel(R.string.set_section_notifications)
        SectionCard(contentPadding = 0.dp) {
            ToggleRow(stringResource(R.string.set_budget_alerts), s.budgetAlertsEnabled, subtitle = stringResource(R.string.set_budget_alerts_sub)) { v -> onUpdate { it.copy(budgetAlertsEnabled = v) } }
            Divider()
            ToggleRow(stringResource(R.string.set_sub_reminder), s.subscriptionReminderEnabled) { v -> onUpdate { it.copy(subscriptionReminderEnabled = v) } }
            Divider()
            ToggleRow(stringResource(R.string.set_month_summary), s.monthSummaryEnabled) { v -> onUpdate { it.copy(monthSummaryEnabled = v) } }
            Divider()
            ToggleRow(
                stringResource(R.string.set_evening), s.eveningReminderEnabled,
                subtitle = stringResource(R.string.set_evening_sub, minutesLabel(s.eveningReminderMinutes)),
                onRowClick = { dialog = "time" },
            ) { v -> onUpdate { it.copy(eveningReminderEnabled = v) } }
            Divider()
            ToggleRow(stringResource(R.string.set_wallet_notif), s.walletExpenseNotificationsEnabled) { v -> onUpdate { it.copy(walletExpenseNotificationsEnabled = v) } }
        }

        SectionLabel(R.string.set_section_capture)
        SectionCard(contentPadding = 0.dp) {
            val statusColor = if (listenerEnabled) XercColors.Remaining else XercColors.Spent
            val title: AnnotatedString = buildAnnotatedString {
                append(stringResource(R.string.set_listener))
                withStyle(SpanStyle(color = statusColor)) {
                    append(stringResource(if (listenerEnabled) R.string.set_listener_on else R.string.set_listener_off))
                }
            }
            val last = state.lastRawPostTime?.let { formatWhen(it, now) }
            val settingsContext = LocalContext.current
            IconTitleRow(Icons.Outlined.NotificationsActive, if (listenerEnabled) XercColors.Remaining else XercColors.Spent, title,
                subtitle = last?.let { stringResource(R.string.set_last_auto, it) } ?: stringResource(R.string.set_last_auto_none),
                onClick = if (listenerEnabled) null else {
                    {
                        try {
                            settingsContext.startActivity(ListenerStatus.settingsIntent())
                        } catch (e: Exception) {
                            android.util.Log.w("Settings", "Notification access settings unavailable", e)
                        }
                    }
                })
            Divider()
            NavRow(Icons.Outlined.AccountBalance, stringResource(R.string.settings_banks), onClick = onBanks)
            Divider()
            NavRow(Icons.AutoMirrored.Outlined.ReceiptLong, stringResource(R.string.set_raw), onClick = onRaw)
            Divider()
            ToggleRow(
                stringResource(R.string.set_lock), s.biometricLockEnabled,
                subtitle = stringResource(R.string.set_lock_sub), icon = Icons.Outlined.Fingerprint, onChange = onLockToggle,
            )
        }

        SectionLabel(R.string.set_section_backup)
        SectionCard(contentPadding = 0.dp) {
            val sub = when {
                s.backupFolderUri == null -> stringResource(R.string.set_backup_folder_none)
                s.lastBackupFailed -> stringResource(R.string.set_last_backup_failed)
                s.lastBackupAt != null -> stringResource(R.string.set_last_backup, formatWhen(s.lastBackupAt, now))
                else -> stringResource(R.string.set_last_backup_none)
            }
            NavRow(Icons.Outlined.Folder, stringResource(R.string.set_backup_folder), subtitle = sub, subtitleColor = if (s.lastBackupFailed) XercColors.Spent else null, onClick = onPickFolder)
            Divider()
            NavRow(Icons.Outlined.Upload, stringResource(R.string.set_export), onClick = onExport)
            Divider()
            NavRow(Icons.Outlined.Download, stringResource(R.string.set_import), onClick = onImport)
        }
        Box(Modifier.size(16.dp))
    }

    when (dialog) {
        "budget" -> BudgetDialog(initialMinor = state.budgetMinor, onDismiss = { dialog = null }, onSave = { onSetBudget(it); dialog = null })
        "startDay" -> StartDayDialog(current = s.pendingPeriodStartDay ?: s.periodStartDay, onDismiss = { dialog = null }, onPick = { onSetStartDay(it); dialog = null })
        "time" -> {
            val picker = rememberTimePickerState(s.eveningReminderMinutes / 60, s.eveningReminderMinutes % 60, is24Hour = true)
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text(stringResource(R.string.set_evening_dialog_title)) },
                text = { TimePicker(state = picker) },
                confirmButton = {
                    TextButton(onClick = {
                        val minutes = picker.hour * 60 + picker.minute
                        onUpdate { it.copy(eveningReminderMinutes = minutes) }
                        dialog = null
                    }) { Text(stringResource(R.string.set_ok)) }
                },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.set_cancel)) } },
            )
        }
    }
    if (importConfirmation) {
        AlertDialog(
            onDismissRequest = onImportCancel,
            title = { Text(stringResource(R.string.set_import_confirm_title)) },
            text = { Text(stringResource(R.string.set_import_confirm)) },
            confirmButton = { TextButton(onClick = onImportConfirm) { Text(stringResource(R.string.set_import_confirm_yes), color = XercColors.Spent) } },
            dismissButton = { TextButton(onClick = onImportCancel) { Text(stringResource(R.string.set_cancel)) } },
        )
    }
}

@Composable
private fun formatWhen(epochMillis: Long, now: Long): String {
    val p = whenParts(epochMillis, now)
    return when (p.kind) {
        DayKind.TODAY -> stringResource(R.string.set_today, p.text)
        DayKind.YESTERDAY -> stringResource(R.string.set_yesterday, p.text)
        DayKind.OTHER -> p.text
    }
}

@Composable
internal fun SectionLabel(res: Int) {
    Text(stringResource(res), style = KitText.LabelLg, color = XercColors.TextSecondary, modifier = Modifier.padding(start = 8.dp, top = 8.dp))
}

@Composable
internal fun Divider() {
    Box(Modifier.fillMaxWidth().size(width = 0.dp, height = 1.dp).background(KitColors.Outline))
}

@Composable
private fun RowIcon(icon: ImageVector, tint: Color = XercColors.TextSecondary) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
}

@Composable
private fun IconTitleRow(icon: ImageVector, tint: Color, title: AnnotatedString, subtitle: String, onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        RowIcon(icon, tint)
        Column(Modifier.weight(1f)) {
            Text(title, style = T10.Body, color = XercColors.TextPrimary)
            Text(subtitle, style = T10.Meta, color = XercColors.TextSecondary)
        }
    }
}

@Composable
private fun NavRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    subtitleColor: Color? = null,
    value: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RowIcon(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = T10.Body, color = XercColors.TextPrimary)
            if (subtitle != null) Text(subtitle, style = T10.Meta, color = subtitleColor ?: XercColors.TextSecondary)
        }
        if (value != null) Text(value, style = T10.Body, color = XercColors.TextSecondary)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = XercColors.TextSecondary)
    }
}

@Composable
internal fun ToggleRow(
    title: String,
    checked: Boolean,
    subtitle: String? = null,
    icon: ImageVector? = null,
    onRowClick: (() -> Unit)? = null,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onRowClick != null) Modifier.clickable(onClick = onRowClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (icon != null) RowIcon(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = T10.Body, color = XercColors.TextPrimary)
            if (subtitle != null) Text(subtitle, style = T10.Meta, color = XercColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = XercColors.Remaining,
                checkedThumbColor = Color(0xFF00522B),
                uncheckedTrackColor = KitColors.SurfaceHighest,
                uncheckedThumbColor = XercColors.TextSecondary,
                uncheckedBorderColor = Color.Transparent,
                checkedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Composable
private fun BudgetDialog(initialMinor: Long?, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initialMinor?.let { MoneyFormat.formatPlain(it).replace(" ", "") } ?: "") }
    val minor = AmountExpression.evaluate(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = XercColors.Surface,
        title = { Text(stringResource(R.string.set_budget_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.set_budget_amount, text.ifEmpty { "0" }),
                    style = KitText.DisplayMd, color = XercColors.TextPrimary,
                )
                AmountKeypad(
                    onKey = { c -> text += c },
                    onBackspace = { text = text.dropLast(1) },
                    onClear = { text = "" },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { minor?.let(onSave) }, enabled = minor != null && minor > 0) {
                Text(stringResource(R.string.set_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.set_cancel)) } },
    )
}

@Composable
private fun StartDayDialog(current: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = XercColors.Surface,
        title = { Text(stringResource(R.string.set_start_day)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.set_start_day_note), style = T10.Meta, color = XercColors.TextSecondary)
                (1..28).chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        week.forEach { d ->
                            val selected = d == current
                            Box(
                                Modifier.size(34.dp)
                                    .background(if (selected) XercColors.PrimaryButton else KitColors.SurfaceContainer, CircleShape)
                                    .clickable { onPick(d) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(d.toString(), style = KitText.LabelMd, color = if (selected) XercColors.OnPrimaryButton else XercColors.TextPrimary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.set_cancel)) } },
    )
}
