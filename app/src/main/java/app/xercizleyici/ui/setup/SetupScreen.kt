package app.xercizleyici.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.xercizleyici.R
import app.xercizleyici.ui.kit.KitColors
import app.xercizleyici.ui.kit.KitText
import app.xercizleyici.ui.kit.PrimaryButton
import app.xercizleyici.ui.onboarding.OnboardingTokens
import app.xercizleyici.ui.theme.XercColors
import app.xercizleyici.ui.theme.XercTheme

/** One step of the 4-step setup guide (spec 7.12e.1, Stitch `07..09`). */
@Composable
fun SetupScreen(
    state: SetupUiState,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
    /** Step 4 only: the system settings page was already opened, so the primary button confirms. */
    backgroundOpened: Boolean = false,
    /** Step 4 only: opens the vendor settings screen again. */
    onReopen: () -> Unit = {},
) {
    val step = state.step
    Column(
        Modifier
            .fillMaxSize()
            .background(XercColors.Background)
            .padding(16.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.setup_step_counter, step, state.total),
                style = KitText.LabelMd.copy(fontFeatureSettings = "tnum"),
                color = XercColors.TextSecondary,
            )
            Spacer(Modifier.weight(1f))
            StepDots(current = step, total = state.total)
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.height(32.dp))
            Box(
                Modifier.size(80.dp).background(OnboardingTokens.PrimaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(stepIcon(step), contentDescription = null, tint = OnboardingTokens.OnPrimaryContainer, modifier = Modifier.size(32.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(stepTitle(step)),
                style = OnboardingTokens.HeadlineLg,
                color = XercColors.TextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(stepBody(step)),
                style = OnboardingTokens.BodyLg,
                color = XercColors.TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp),
            )
            when (step) {
                1 -> {
                    Spacer(Modifier.height(24.dp))
                    InfoCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = XercColors.Remaining, modifier = Modifier.size(24.dp))
                            Text(stringResource(R.string.setup1_privacy), style = OnboardingTokens.BodyMd, color = XercColors.TextSecondary)
                        }
                    }
                }
                2 -> {
                    Spacer(Modifier.height(24.dp))
                    InfoCard {
                        Text(stringResource(R.string.setup2_samsung_title), style = KitText.LabelMd, color = XercColors.TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.setup2_samsung_path), style = OnboardingTokens.BodyMd, color = XercColors.TextSecondary)
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
        PrimaryButton(
            text = stringResource(
                when (step) {
                    3 -> R.string.setup3_allow
                    4 -> if (backgroundOpened) R.string.setup4_done else R.string.setup4_open
                    else -> R.string.setup_open_settings
                },
            ),
            onClick = onPrimary,
            enabled = !state.busy,
        )
        Spacer(Modifier.height(12.dp))
        if (step == 4 && backgroundOpened) {
            TextButton(
                onClick = onReopen,
                enabled = !state.busy,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(stringResource(R.string.setup4_open), style = KitText.LabelLg, color = XercColors.TextSecondary)
            }
        }
        TextButton(
            onClick = onSecondary,
            enabled = !state.busy,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text(
                stringResource(R.string.setup_later),
                style = KitText.LabelLg,
                color = XercColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun StepDots(current: Int, total: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 1..total) {
            val active = i == current
            Box(
                Modifier
                    .width(if (active) 24.dp else 8.dp)
                    .height(6.dp)
                    .background(if (active) XercColors.Remaining else KitColors.SurfaceHighest, CircleShape),
            )
        }
    }
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(XercColors.Surface, RoundedCornerShape(16.dp))
            .border(1.dp, KitColors.Outline, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) { content() }
}

private fun stepIcon(step: Int): ImageVector = when (step) {
    1 -> Icons.Outlined.NotificationsActive
    2 -> Icons.Outlined.BatteryChargingFull
    4 -> Icons.Outlined.Settings
    else -> Icons.Outlined.Notifications
}

private fun stepTitle(step: Int): Int = when (step) {
    1 -> R.string.setup1_title
    2 -> R.string.setup2_title
    4 -> R.string.setup4_title
    else -> R.string.setup3_title
}

private fun stepBody(step: Int): Int = when (step) {
    1 -> R.string.setup1_body
    2 -> R.string.setup2_body
    4 -> R.string.setup4_body
    else -> R.string.setup3_body
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412, heightDp = 915)
@Composable
private fun SetupStep1Preview() {
    XercTheme { SetupScreen(SetupUiState(step = 1), onPrimary = {}, onSecondary = {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412, heightDp = 915)
@Composable
private fun SetupStep2Preview() {
    XercTheme { SetupScreen(SetupUiState(step = 2), onPrimary = {}, onSecondary = {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412, heightDp = 915)
@Composable
private fun SetupStep3Preview() {
    XercTheme { SetupScreen(SetupUiState(step = 3), onPrimary = {}, onSecondary = {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412, heightDp = 915)
@Composable
private fun SetupStep4Preview() {
    XercTheme { SetupScreen(SetupUiState(step = 4), onPrimary = {}, onSecondary = {}) }
}
