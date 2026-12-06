package app.xercizleyici.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.xercizleyici.ui.theme.XercColors

internal val CardShape: Shape = RoundedCornerShape(16.dp)

/** `#121212` card with 16 dp radius; [contentPadding] defaults to 16 dp. */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(XercColors.Surface, CardShape)
            .padding(contentPadding),
        content = content,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412)
@Composable
private fun SectionCardPreview() {
    Column(Modifier.background(XercColors.Background).padding(16.dp)) {
        SectionCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Aylıq büdcə", style = KitText.LabelMd, color = XercColors.TextSecondary)
                    MoneyText(80000, XercColors.TextPrimary, KitText.HeadlineMd)
                }
                Column {
                    Text("Xərclənən", style = KitText.LabelMd, color = XercColors.TextSecondary)
                    MoneyText(18760, XercColors.Spent, KitText.HeadlineMd)
                }
            }
        }
    }
}
