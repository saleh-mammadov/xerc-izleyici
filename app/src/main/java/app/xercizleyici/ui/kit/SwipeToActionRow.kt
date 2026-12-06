package app.xercizleyici.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.xercizleyici.ui.theme.XercColors
import kotlin.math.abs

private const val SWIPE_THRESHOLD_FRACTION = 0.4f

/**
 * Row with two swipe actions (Stitch `10-edit-expense`): swipe left reveals red "Sil" and calls
 * [onSwipeLeft]; swipe right reveals blue "Kateqoriya" and calls [onSwipeRight]. The row snaps
 * back after either action — the caller removes it from the list on delete. Both actions are
 * also exposed as accessibility custom actions.
 *
 * An action fires only when the row is released past 40 % of its width (a fast flick that
 * travelled less does nothing). Delete has no
 * confirmation step, so callers MUST offer undo: show the "Xərc silindi" snackbar with
 * "Geri al" that restores the expense.
 */
@Composable
fun SwipeToActionRow(
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit,
    modifier: Modifier = Modifier,
    deleteLabel: String = "Sil",
    categoryLabel: String = "Kateqoriya",
    content: @Composable () -> Unit,
) {
    val currentLeft by rememberUpdatedState(onSwipeLeft)
    val currentRight by rememberUpdatedState(onSwipeRight)
    // Plain holders (not snapshot state): read only inside the settle callback.
    val rowWidth = remember { floatArrayOf(0f) }
    val stateRef = remember { arrayOfNulls<SwipeToDismissBoxState>(1) }
    // confirmValueChange is deprecated in M3 without a replacement for this use; it is still the
    // only hook that runs at release time with the release offset, which lets us ignore flings.
    @Suppress("DEPRECATION")
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            // Fire only when the finger was released past 40 % of the row width. A fast flick
            // (velocity threshold) that has not travelled that far does nothing.
            val offset = stateRef[0]?.let { runCatching { it.requireOffset() }.getOrNull() } ?: 0f
            val passed = rowWidth[0] > 0f && abs(offset) >= rowWidth[0] * SWIPE_THRESHOLD_FRACTION
            if (passed) {
                when (value) {
                    SwipeToDismissBoxValue.EndToStart -> currentLeft()
                    SwipeToDismissBoxValue.StartToEnd -> currentRight()
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            }
            false // never stay dismissed: the row snaps back
        },
        positionalThreshold = { totalDistance -> totalDistance * SWIPE_THRESHOLD_FRACTION },
    )
    stateRef[0] = state

    SwipeToDismissBox(
        state = state,
        modifier = modifier
            .onSizeChanged { rowWidth[0] = it.width.toFloat() }
            .clip(CardShape)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(deleteLabel) { currentLeft(); true },
                    CustomAccessibilityAction(categoryLabel) { currentRight(); true },
                )
            },
        backgroundContent = {
            when (state.dismissDirection) {
                SwipeToDismissBoxValue.EndToStart ->
                    SwipeBackground(XercColors.Spent, Alignment.CenterEnd, deleteLabel) {
                        Icon(Icons.Outlined.Delete, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                    }
                SwipeToDismissBoxValue.StartToEnd ->
                    SwipeBackground(XercColors.Groceries, Alignment.CenterStart, categoryLabel) {
                        Icon(Icons.Outlined.Category, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                    }
                SwipeToDismissBoxValue.Settled -> Unit
            }
        },
    ) {
        content()
    }
}

@Composable
private fun SwipeBackground(color: Color, alignment: Alignment, label: String, icon: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(color, CardShape).padding(horizontal = 20.dp),
        contentAlignment = alignment,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            icon()
            Text(label, style = KitText.LabelMd, color = Color.Black)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412)
@Composable
private fun SwipeToActionRowPreview() {
    Column(Modifier.background(XercColors.Background).padding(16.dp)) {
        SwipeToActionRow(onSwipeLeft = {}, onSwipeRight = {}) {
            Row(
                Modifier.fillMaxWidth().background(XercColors.Surface, CardShape).padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Oba Market", style = KitText.TitleMd, color = XercColors.TextPrimary)
                MoneyText(860, XercColors.TextPrimary, KitText.TitleMd)
            }
        }
    }
}
