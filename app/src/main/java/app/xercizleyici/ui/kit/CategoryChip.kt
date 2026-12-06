package app.xercizleyici.ui.kit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.xercizleyici.ui.theme.XercColors

/** Pill chip with the category's colour dot; selected = lighter fill + green outline (Stitch `04`). */
@Composable
fun CategoryChip(
    name: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) KitColors.SurfaceHighest else XercColors.Surface,
        border = BorderStroke(1.dp, if (selected) XercColors.Remaining else KitColors.Outline),
        modifier = modifier.semantics {
            this.selected = selected
            role = Role.RadioButton
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(10.dp).background(color, CircleShape))
            Text(name, style = KitText.LabelLg, color = if (selected) XercColors.TextPrimary else XercColors.TextSecondary, maxLines = 1)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412)
@Composable
private fun CategoryChipPreview() {
    FlowRow(
        Modifier.background(XercColors.Background).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CategoryChip("Ərzaq", XercColors.categoryColor(1), selected = true, onClick = {})
        CategoryChip("Kafe və restoran", XercColors.categoryColor(2), selected = false, onClick = {})
        CategoryChip("Nəqliyyat", XercColors.categoryColor(3), selected = false, onClick = {})
        CategoryChip("Digər", XercColors.categoryColor(8), selected = false, onClick = {})
    }
}
