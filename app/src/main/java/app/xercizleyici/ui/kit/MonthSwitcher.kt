package app.xercizleyici.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.xercizleyici.ui.theme.XercColors

/** `‹ Dekabr 2026 ›` period switcher; the next arrow is dimmed and inert when [nextEnabled] is false. */
@Composable
fun MonthSwitcher(
    label: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    nextEnabled: Boolean,
    modifier: Modifier = Modifier,
    prevDescription: String = "Əvvəlki ay",
    nextDescription: String = "Növbəti ay",
) {
    val arrowColors = IconButtonDefaults.iconButtonColors(
        contentColor = XercColors.TextSecondary,
        disabledContentColor = XercColors.TextSecondary.copy(alpha = 0.3f),
    )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        IconButton(onClick = onPrev, colors = arrowColors) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = prevDescription, modifier = Modifier.size(24.dp))
        }
        Text(label, style = KitText.TitleLg, color = XercColors.TextPrimary)
        IconButton(onClick = onNext, enabled = nextEnabled, colors = arrowColors) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = nextDescription, modifier = Modifier.size(24.dp))
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun MonthSwitcherPreview() {
    MonthSwitcher("Dekabr 2026", onPrev = {}, onNext = {}, nextEnabled = false, modifier = Modifier.background(XercColors.Background).padding(16.dp))
}
