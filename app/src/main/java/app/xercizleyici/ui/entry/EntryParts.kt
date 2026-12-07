package app.xercizleyici.ui.entry

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.xercizleyici.R
import app.xercizleyici.ui.kit.KitColors
import app.xercizleyici.ui.kit.KitText
import app.xercizleyici.ui.theme.XercColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

internal val FieldShape = RoundedCornerShape(16.dp)
internal val FieldText = TextStyle(fontSize = 16.sp, lineHeight = 22.sp)

/** "Bu gün, 18:40" / "Dünən, 14:15" / "4 dekabr, 19:20" (year added when not the current one). */
@Composable
internal fun expenseTimeLabel(millis: Long, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String {
    val at = Instant.ofEpochMilli(millis).atZone(zone)
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val time = "%02d:%02d".format(at.hour, at.minute)
    val months = stringArrayResource(R.array.months_genitive)
    val date = at.toLocalDate()
    return when (date) {
        today -> stringResource(R.string.entry_date_today_at, time)
        today.minusDays(1) -> stringResource(R.string.entry_date_yesterday_at, time)
        else -> {
            val month = months[date.monthValue - 1]
            val day = if (date.year == today.year) stringResource(R.string.entry_date_day_month, date.dayOfMonth, month)
            else stringResource(R.string.entry_date_day_month_year, date.dayOfMonth, month, date.year)
            stringResource(R.string.entry_date_at, day, time)
        }
    }
}

/** "30 noyabr" (year added when not the current one). */
@Composable
internal fun localDateLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String {
    val month = stringArrayResource(R.array.months_genitive)[date.monthValue - 1]
    return if (date.year == today.year) stringResource(R.string.entry_date_day_month, date.dayOfMonth, month)
    else stringResource(R.string.entry_date_day_month_year, date.dayOfMonth, month, date.year)
}

/** "4 dekabr" for a date chip. */
@Composable
internal fun dayMonthLabel(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val d = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val months = stringArrayResource(R.array.months_genitive)
    return stringResource(R.string.entry_date_day_month, d.dayOfMonth, months[d.monthValue - 1])
}

/** Pill chip: selected = lighter fill and white text, otherwise outline only. */
@Composable
internal fun PillChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) KitColors.SurfaceHighest else XercColors.Background,
        border = BorderStroke(1.dp, KitColors.Outline),
        modifier = modifier.heightIn(min = 40.dp).semantics { this.selected = selected },
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            leading?.invoke()
            if (text.isNotEmpty()) {
                Text(
                    text,
                    style = KitText.LabelLg,
                    color = if (selected) XercColors.TextPrimary else XercColors.TextSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Rounded single-line text field in the Stitch style (no Material underline). */
@Composable
internal fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = FieldText,
    keyboardOptions: KeyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
    leading: (@Composable () -> Unit)? = null,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = textStyle.copy(color = XercColors.TextPrimary),
        cursorBrush = SolidColor(XercColors.Remaining),
        keyboardOptions = keyboardOptions,
        modifier = modifier,
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .background(XercColors.Surface, FieldShape)
                    .border(1.dp, KitColors.Outline, FieldShape)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                leading?.invoke()
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, style = textStyle, color = XercColors.TextSecondary, maxLines = 1)
                    inner()
                }
            }
        },
    )
}

/**
 * Tag input: added tags as `#name` chips (tap removes) followed by the text field. Space, comma or
 * Done turns the typed text into a chip; [suggestions] are earlier tags matching the typed text.
 */
@Composable
internal fun TagField(
    tags: List<String>,
    input: String,
    suggestions: List<String>,
    onInput: (String) -> Unit,
    onCommit: () -> Unit,
    onRemove: (String) -> Unit,
    onSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier,
    pill: Boolean = true,
    /** When set, tapping a tag chip opens that tag and a small close icon removes it. */
    onOpen: ((String) -> Unit)? = null,
) {
    val shape = if (pill) CircleShape else FieldShape
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = if (pill) 40.dp else 52.dp)
                .background(if (pill) XercColors.Background else XercColors.Surface, shape)
                .border(1.dp, KitColors.Outline, shape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (pill && tags.isEmpty()) {
                Icon(Icons.Filled.Tag, contentDescription = null, tint = XercColors.TextSecondary, modifier = Modifier.size(18.dp))
            }
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                tags.forEach { tag ->
                    val description = stringResource(R.string.entry_tag_remove, "#$tag")
                    if (onOpen == null) {
                        Surface(
                            onClick = { onRemove(tag) },
                            shape = CircleShape,
                            color = KitColors.SurfaceHighest,
                            modifier = Modifier.semantics { contentDescription = description },
                        ) {
                            Text("#$tag", style = KitText.LabelLg, color = XercColors.TextPrimary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    } else {
                        val openDescription = stringResource(R.string.entry_tag_open, "#$tag")
                        Row(
                            Modifier.background(KitColors.SurfaceHighest, CircleShape).padding(start = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "#$tag", style = KitText.LabelLg, color = XercColors.TextPrimary,
                                modifier = Modifier
                                    .clickable { onOpen(tag) }
                                    .semantics { contentDescription = openDescription }
                                    .padding(vertical = 4.dp),
                            )
                            Icon(
                                Icons.Filled.Close, contentDescription = description, tint = XercColors.TextSecondary,
                                modifier = Modifier.size(24.dp).clickable { onRemove(tag) }.padding(5.dp),
                            )
                        }
                    }
                }
                BasicTextField(
                    value = input,
                    onValueChange = onInput,
                    singleLine = true,
                    textStyle = KitText.LabelLg.copy(color = XercColors.TextPrimary),
                    cursorBrush = SolidColor(XercColors.Remaining),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onCommit() }),
                    modifier = Modifier.widthIn(min = 120.dp),
                    decorationBox = { inner ->
                        Box {
                            if (input.isEmpty() && tags.isEmpty()) {
                                Text(stringResource(R.string.entry_tag_hint), style = KitText.LabelLg, color = XercColors.TextSecondary, maxLines = 1)
                            }
                            inner()
                        }
                    },
                )
            }
        }
        if (suggestions.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                suggestions.forEach { s -> PillChip("#$s", selected = false, onClick = { onSuggestion(s) }) }
            }
        }
    }
}

/** Material date picker; future days are not selectable. Returns the picked local date. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExpenseDatePicker(initialMillis: Long, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit, zone: ZoneId = ZoneId.systemDefault()) {
    val initialUtc = remember(initialMillis) {
        Instant.ofEpochMilli(initialMillis).atZone(zone).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val todayUtc = remember { LocalDate.now(zone).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialUtc,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayUtc
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onDismiss()
            }) { Text(stringResource(R.string.entry_date_ok), color = XercColors.Remaining) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.entry_date_cancel), color = XercColors.TextSecondary) }
        },
    ) {
        DatePicker(state = state)
    }
}
