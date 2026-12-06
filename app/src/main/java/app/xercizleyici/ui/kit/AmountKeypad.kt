package app.xercizleyici.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.xercizleyici.ui.theme.XercColors

private val KeyShape = RoundedCornerShape(16.dp)
private val KeyHeight = 48.dp
private val KeyGap = 8.dp

/**
 * 4-column calculator keypad (Stitch `04-cash-entry`):
 * ```
 * 1 2 3 +
 * 4 5 6 −
 * 7 8 9 ⌫
 * , 0 0 C
 * ```
 * `−` sends `-`. The `C` key is shown only when [onClear] is given; otherwise `0` spans three columns.
 */
@Composable
fun AmountKeypad(
    onKey: (Char) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null,
    backspaceDescription: String = "Sil",
    clearDescription: String = "Təmizlə",
    plusDescription: String = "Üstəgəl",
    minusDescription: String = "Çıx",
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KeyGap)) {
        KeyRow {
            DigitKey('1', onKey); DigitKey('2', onKey); DigitKey('3', onKey)
            OperatorKey("+", plusDescription) { onKey('+') }
        }
        KeyRow {
            DigitKey('4', onKey); DigitKey('5', onKey); DigitKey('6', onKey)
            OperatorKey("−", minusDescription) { onKey('-') }
        }
        KeyRow {
            DigitKey('7', onKey); DigitKey('8', onKey); DigitKey('9', onKey)
            Key(onClick = onBackspace, container = KitColors.SurfaceContainer, description = backspaceDescription) {
                Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = null, tint = XercColors.TextPrimary)
            }
        }
        KeyRow {
            DigitKey(',', onKey)
            DigitKey('0', onKey, weight = if (onClear != null) 2f else 3f)
            if (onClear != null) {
                Key(onClick = onClear, container = KitColors.SurfaceContainer, description = clearDescription) {
                    Text("C", style = KitText.TitleLg, color = XercColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun KeyRow(content: @Composable RowScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(KeyGap), content = content)
}

@Composable
private fun RowScope.DigitKey(char: Char, onKey: (Char) -> Unit, weight: Float = 1f) {
    Key(onClick = { onKey(char) }, container = XercColors.Surface, weight = weight) {
        Text(char.toString(), style = KitText.TitleLg.copy(fontFeatureSettings = "tnum"), color = XercColors.TextPrimary)
    }
}

@Composable
private fun RowScope.OperatorKey(label: String, description: String, onClick: () -> Unit) {
    Key(onClick = onClick, container = KitColors.SurfaceContainer, description = description) {
        Text(label, style = KitText.HeadlineMd, color = XercColors.Remaining)
    }
}

@Composable
private fun RowScope.Key(
    onClick: () -> Unit,
    container: Color,
    weight: Float = 1f,
    description: String? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = KeyShape,
        color = container,
        modifier = Modifier
            .weight(weight)
            .height(KeyHeight)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412)
@Composable
private fun AmountKeypadPreview() {
    AmountKeypad(onKey = {}, onBackspace = {}, onClear = {}, modifier = Modifier.background(XercColors.Background).padding(16.dp))
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412)
@Composable
private fun AmountKeypadNoClearPreview() {
    AmountKeypad(onKey = {}, onBackspace = {}, modifier = Modifier.background(XercColors.Background).padding(16.dp))
}
