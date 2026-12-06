package app.xercizleyici.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val XercColorScheme = darkColorScheme(
    primary = XercColors.PrimaryButton,
    onPrimary = XercColors.OnPrimaryButton,
    secondary = XercColors.Remaining,
    onSecondary = XercColors.OnPrimaryButton,
    error = XercColors.Spent,
    onError = XercColors.OnPrimaryButton,
    background = XercColors.Background,
    onBackground = XercColors.TextPrimary,
    surface = XercColors.Background,
    onSurface = XercColors.TextPrimary,
    surfaceVariant = XercColors.Surface,
    onSurfaceVariant = XercColors.TextSecondary,
    surfaceContainerLowest = XercColors.Background,
    surfaceContainerLow = XercColors.Surface,
    surfaceContainer = XercColors.Surface,
    surfaceContainerHigh = XercColors.Surface,
    surfaceContainerHighest = XercColors.Surface,
)

@Composable
fun XercTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = XercColorScheme, typography = XercTypography, content = content)
}
