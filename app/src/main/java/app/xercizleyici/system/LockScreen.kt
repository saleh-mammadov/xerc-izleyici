package app.xercizleyici.system

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.xercizleyici.R
import app.xercizleyici.ui.kit.KitColors
import app.xercizleyici.ui.kit.KitText
import app.xercizleyici.ui.onboarding.OnboardingTokens
import app.xercizleyici.ui.theme.XercColors
import app.xercizleyici.ui.theme.XercTheme

/** Lock screen (spec 7.11, Stitch `16-lock`). */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(XercColors.Background)
            .safeDrawingPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.app_name),
            style = KitText.TitleMd,
            color = XercColors.TextSecondary,
            modifier = Modifier.padding(top = 16.dp),
        )
        Column(
            Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier
                    .size(96.dp)
                    .background(XercColors.Surface, CircleShape)
                    .border(1.dp, KitColors.Outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = XercColors.Remaining, modifier = Modifier.size(40.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.lock_title),
                style = OnboardingTokens.HeadlineLg,
                color = XercColors.TextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.lock_body),
                style = OnboardingTokens.BodyMd,
                color = XercColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
        Button(
            onClick = onUnlock,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = XercColors.PrimaryButton,
                contentColor = XercColors.OnPrimaryButton,
            ),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.lock_unlock), style = KitText.TitleMd)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412, heightDp = 915)
@Composable
private fun LockScreenPreview() {
    XercTheme { LockScreen(onUnlock = {}) }
}
