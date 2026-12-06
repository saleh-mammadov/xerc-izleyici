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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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

private val StatusOk = Color(0xFF3DDC84)
private val StatusError = Color(0xFFFF5C5C)

private val PACKAGE_SHORT_NAMES = mapOf(
    "com.google.android.apps.walletnfcrel" to "Wallet",
    "com.google.android.gms" to "Play services",
)

internal fun packageShortName(packageName: String): String =
    PACKAGE_SHORT_NAMES[packageName] ?: packageName

@Composable
fun CaptureScreen(viewModel: CaptureViewModel) {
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
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(16.dp),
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

        Button(
            onClick = {
                val message = when {
                    items.isEmpty() -> nothingToCopyMessage
                    copyToClipboard(context, formatForClipboard(items)) -> copiedMessage
                    else -> copyFailedMessage
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            },
        ) {
            Text(stringResource(R.string.capture_copy_all))
        }

        if (items.isEmpty()) {
            Text(
                text = stringResource(R.string.capture_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(items, key = { it.id }) { item ->
                    NotificationRow(item)
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun StatusCard(enabled: Boolean, onOpenSettings: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (enabled) {
                Text(text = stringResource(R.string.capture_status_on), color = StatusOk)
            } else {
                Text(text = stringResource(R.string.capture_status_off), color = StatusError)
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = onOpenSettings) {
                    Text(stringResource(R.string.capture_open_settings))
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(item: RawNotification) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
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
