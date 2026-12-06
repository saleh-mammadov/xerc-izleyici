package app.xercizleyici.ui.entry

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.xercizleyici.R
import app.xercizleyici.ui.theme.XercColors

/**
 * Placeholder host for the cash entry form. Task 9 replaces this body with `EntryScreen`;
 * the signature is the contract [QuickEntryActivity] relies on.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun EntryHost(expenseId: Long?, onDone: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(XercColors.Background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        IconButton(onClick = onDone, modifier = Modifier.align(Alignment.TopStart)) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.entry_close),
                tint = XercColors.TextPrimary,
            )
        }
        Text(
            text = stringResource(R.string.cash_entry_label),
            style = MaterialTheme.typography.titleLarge,
            color = XercColors.TextPrimary,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}
