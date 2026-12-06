package app.xercizleyici.ui.onboarding

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Stitch tokens used by the onboarding, setup and lock screens (`docs/stitch/code/01,07-09,16`). */
internal object OnboardingTokens {
    /** primary-container: icon circles. */
    val PrimaryContainer = Color(0xFF00522B)
    /** on-primary-container: icons inside [PrimaryContainer]. */
    val OnPrimaryContainer = Color(0xFF66FEA2)

    val HeadlineLg = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp)
    val DisplayLg = TextStyle(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp, fontFeatureSettings = "tnum")
    val DisplayMd = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp)
    val BodyLg = TextStyle(fontSize = 16.sp, lineHeight = 24.sp)
    val BodyMd = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
}
