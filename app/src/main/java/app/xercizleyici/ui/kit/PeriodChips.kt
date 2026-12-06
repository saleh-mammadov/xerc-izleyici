package app.xercizleyici.ui.kit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.xercizleyici.ui.theme.XercColors

enum class Period { WEEK, MONTH, ALL }

/** Default Azerbaijani labels; screens may pass `stringResource` values instead. */
val DefaultPeriodLabels: Map<Period, String> = mapOf(
    Period.WEEK to "Bu həftə",
    Period.MONTH to "Bu ay",
    Period.ALL to "Hamısı",
)

/** Segmented pill chips "Bu həftə / Bu ay / Hamısı" (Stitch `02-home`). */
@Composable
fun PeriodChips(
    selected: Period,
    onSelect: (Period) -> Unit,
    modifier: Modifier = Modifier,
    labels: Map<Period, String> = DefaultPeriodLabels,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Period.entries.forEach { period ->
            val isSelected = period == selected
            Surface(
                onClick = { onSelect(period) },
                shape = CircleShape,
                color = if (isSelected) KitColors.SurfaceHighest else XercColors.Surface,
                border = BorderStroke(1.dp, KitColors.Outline),
                modifier = Modifier.semantics {
                    this.selected = isSelected
                    role = Role.Tab
                },
            ) {
                Text(
                    labels[period] ?: DefaultPeriodLabels.getValue(period),
                    style = KitText.LabelLg,
                    color = if (isSelected) XercColors.TextPrimary else XercColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PeriodChipsPreview() {
    PeriodChips(Period.MONTH, onSelect = {}, modifier = Modifier.background(XercColors.Background).padding(16.dp))
}
