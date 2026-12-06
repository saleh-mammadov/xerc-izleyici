package app.xercizleyici.ui.onboarding

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.xercizleyici.R
import app.xercizleyici.domain.MoneyFormat
import app.xercizleyici.ui.kit.AmountKeypad
import app.xercizleyici.ui.kit.KitColors
import app.xercizleyici.ui.kit.KitText
import app.xercizleyici.ui.kit.PrimaryButton
import app.xercizleyici.ui.theme.XercColors
import app.xercizleyici.ui.theme.XercTheme

/** "Aylıq büdcəni daxil et" (spec 7.1, Stitch `01-onboarding-budget`). */
@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onKey: (Char) -> Unit,
    onBackspace: () -> Unit,
    onPreset: (Long) -> Unit,
    onStart: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(XercColors.Background)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Header()
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.onboarding_title),
                style = OnboardingTokens.HeadlineLg,
                color = XercColors.TextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.onboarding_body),
                style = OnboardingTokens.BodyMd,
                color = XercColors.TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp),
            )
            Spacer(Modifier.height(24.dp))
            AmountCard(state, onPreset)
            if (state.saveFailed) {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.onboarding_save_failed), style = OnboardingTokens.BodyMd, color = XercColors.Spent)
            }
            Spacer(Modifier.height(16.dp))
            AmountKeypad(onKey = onKey, onBackspace = onBackspace, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
        }
        PrimaryButton(
            text = stringResource(R.string.onboarding_start),
            onClick = onStart,
            enabled = state.canStart,
        )
    }
}

@Composable
private fun Header() {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(32.dp).background(OnboardingTokens.PrimaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.AccountBalanceWallet,
                contentDescription = null,
                tint = OnboardingTokens.OnPrimaryContainer,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.size(10.dp))
        Text(stringResource(R.string.app_name), style = KitText.TitleMd, color = XercColors.TextPrimary)
        Spacer(Modifier.weight(1f))
        Text(stringResource(R.string.onboarding_currency), style = KitText.LabelMd, color = XercColors.TextSecondary)
    }
}

@Composable
private fun AmountCard(state: OnboardingUiState, onPreset: (Long) -> Unit) {
    val label = stringResource(R.string.onboarding_amount_label)
    Column(
        Modifier
            .fillMaxWidth()
            .background(XercColors.Surface, RoundedCornerShape(24.dp))
            .border(1.dp, KitColors.Outline, RoundedCornerShape(24.dp))
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val shown = state.input.replace('-', '−')
            Text(
                text = shown.ifEmpty { "0" },
                style = OnboardingTokens.DisplayLg,
                color = if (shown.isEmpty()) XercColors.TextSecondary else XercColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .widthIn(min = 192.dp)
                    .semantics { contentDescription = "$label: ${shown.ifEmpty { "0" }}" }
                    .drawBehind {
                        val y = size.height
                        drawLine(KitColors.Outline, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                    }
                    .padding(4.dp),
            )
            Text("₼", style = OnboardingTokens.DisplayMd, color = XercColors.TextSecondary)
        }
        val amount = state.amountMinor
        if (state.hasOperator && amount != null && amount > 0) {
            Text("= " + MoneyFormat.format(amount), style = KitText.TitleMd, color = XercColors.Remaining)
        }
        Row(
            Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OnboardingViewModel.PRESETS.forEach { preset ->
                PresetChip(preset, selected = state.selectedPreset == preset) { onPreset(preset) }
            }
        }
    }
}

@Composable
private fun PresetChip(minor: Long, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) KitColors.SurfaceHighest else KitColors.SurfaceContainer,
        border = BorderStroke(1.dp, KitColors.Outline),
    ) {
        Text(
            MoneyFormat.formatPlain(minor).removeSuffix(",00") + " ₼",
            style = KitText.LabelMd.copy(fontFeatureSettings = "tnum"),
            color = if (selected) XercColors.TextPrimary else XercColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412, heightDp = 915)
@Composable
private fun OnboardingScreenPreview() {
    XercTheme {
        OnboardingScreen(
            state = OnboardingUiState(input = "800", amountMinor = 80_000, selectedPreset = 80_000),
            onKey = {}, onBackspace = {}, onPreset = {}, onStart = {},
        )
    }
}
