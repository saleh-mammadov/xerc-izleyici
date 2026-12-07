package app.xercizleyici.ui.capture

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.xercizleyici.R
import app.xercizleyici.capture.ListenerStatus
import app.xercizleyici.data.RawNotification
import app.xercizleyici.ui.kit.PrimaryButton
import app.xercizleyici.ui.kit.SectionCard
import app.xercizleyici.ui.subscriptions.CircleIconButton
import app.xercizleyici.ui.subscriptions.ScreenHeader
import app.xercizleyici.ui.theme.XercColors

private val StatusOk = XercColors.Remaining
private val StatusError = XercColors.Spent

private val PACKAGE_SHORT_NAMES = mapOf(
    "com.google.android.apps.walletnfcrel" to "Wallet",
    "com.google.android.gms" to "Play services",
)

internal fun packageShortName(packageName: String): String =
    PACKAGE_SHORT_NAMES[packageName] ?: packageName

@Composable
fun CaptureScreen(viewModel: CaptureViewModel, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val items by viewModel.items.collectAsStateWithLifecycle()
    val lastPostTime by viewModel.lastPostTime.collectAsStateWithLifecycle()
    var listenerEnabled by remember { mutableStateOf(ListenerStatus.isListenerEnabled(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        listenerEnabled = ListenerStatus.isListenerEnabled(context)
        if (listenerEnabled) ListenerStatus.requestRebind(context)
    }

    val copiedMessage = stringResource(R.string.capture_copied)
    val copyFailedMessage = stringResource(R.string.capture_copy_failed)
    val nothingToCopyMessage = stringResource(R.string.capture_copy_nothing)
    val settingsFailedMessage = stringResource(R.string.capture_settings_failed)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(XercColors.Background)
            .safeDrawingPadding(),
    ) {
        ScreenHeader(
            title = stringResource(R.string.raw_title),
            leading = onBack?.let { back ->
                { CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.t10_back), back) }
            },
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        StatusCard(
            enabled = listenerEnabled,
            onOpenSettings = {
                try {
                    context.startActivity(ListenerStatus.settingsIntent())
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(context, settingsFailedMessage, Toast.LENGTH_SHORT).show()
                }
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.capture_count, items.size),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(
                    R.string.capture_last,
                    lastPostTime?.let { formatTime(it) } ?: "—",
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        PrimaryButton(
            text = stringResource(R.string.capture_copy_all),
            onClick = {
                val message = when {
                    items.isEmpty() -> nothingToCopyMessage
                    copyToClipboard(context, formatForClipboard(items)) -> copiedMessage
                    else -> copyFailedMessage
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            },
        )

        if (items.isEmpty()) {
            Text(
                text = stringResource(R.string.capture_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it.id }) { item ->
                    SectionCard { NotificationRow(item) }
                }
            }
        }
        }
    }
}

@Composable
private fun StatusCard(enabled: Boolean, onOpenSettings: () -> Unit) {
    SectionCard {
        if (enabled) {
            Text(text = stringResource(R.string.capture_status_on), color = StatusOk)
        } else {
            Text(text = stringResource(R.string.capture_status_off), color = StatusError)
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.capture_open_settings), color = StatusOk)
            }
        }
    }
}

@Composable
private fun NotificationRow(item: RawNotification) {
    Column {
        Text(
            text = "${packageShortName(item.packageName)} · ${formatTime(item.postTime)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
        )
        item.title?.let {
            Text(text = it, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleSmall)
        }
        item.text?.let {
            Text(text = it, color = MaterialTheme.colorScheme.onBackground)
        }
        listOf(item.bigText, item.titleBig, item.summaryText, item.infoText, item.textLines)
            .forEach { value ->
                value?.let { Text(text = it, color = MaterialTheme.colorScheme.onBackground) }
            }
    }
}

/** Returns false when the clip could not be set (e.g. TransactionTooLargeException). */
private fun copyToClipboard(context: Context, text: String): Boolean = try {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("notifications", text)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    clipboard.setPrimaryClip(clip)
    true
} catch (e: Exception) {
    Log.w("CaptureScreen", "copy failed", e)
    false
}
