package app.xercizleyici.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val XercBackground = Color(0xFF000000)
val XercTextPrimary = Color(0xFFFFFFFF)
val XercTextSecondary = Color(0xFF9C9C9C)

private val XercColorScheme = darkColorScheme(
    background = XercBackground,
    surface = XercBackground,
    onBackground = XercTextPrimary,
    onSurface = XercTextPrimary,
    onSurfaceVariant = XercTextSecondary,
)

@Composable
fun XercTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = XercColorScheme, content = content)
}
