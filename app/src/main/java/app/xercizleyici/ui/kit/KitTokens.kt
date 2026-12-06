package app.xercizleyici.ui.kit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Stitch tonal steps used by the kit on top of [app.xercizleyici.ui.theme.XercColors]. */
internal object KitColors {
    /** surface-container: secondary keypad keys, pressed rows. */
    val SurfaceContainer = Color(0xFF1A1A1A)
    /** surface-container-highest: selected chips, snackbar. */
    val SurfaceHighest = Color(0xFF2E2E2E)
    /** outline-variant hairline. */
    val Outline = Color(0xFF262626)
}

/** Stitch type tokens (font families come from the app theme). */
internal object KitText {
    private const val TNUM = "tnum"
    val DisplayMd = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp, fontFeatureSettings = TNUM)
    val TitleLg = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
    val TitleMd = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    val HeadlineMd = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
    val LabelLg = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp)
    val LabelMd = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp)
}
