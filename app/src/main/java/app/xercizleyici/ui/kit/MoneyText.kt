package app.xercizleyici.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.ui.theme.XercColors

/** Amount in `1 234,56 ₼` format with tabular digits so columns of money line up. */
@Composable
fun MoneyText(minor: Long, color: Color, style: TextStyle, modifier: Modifier = Modifier) {
    Text(
        text = MoneyFormat.format(minor),
        color = color,
        style = style.merge(TextStyle(fontFeatureSettings = "tnum")),
        maxLines = 1,
        modifier = modifier,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun MoneyTextPreview() {
    Column(Modifier.background(XercColors.Background).padding(16.dp)) {
        MoneyText(80000, XercColors.TextPrimary, KitText.HeadlineMd)
        MoneyText(18760, XercColors.Spent, KitText.HeadlineMd)
        MoneyText(61240, XercColors.Remaining, KitText.HeadlineMd)
        MoneyText(123456, XercColors.TextPrimary, KitText.TitleMd)
    }
}
