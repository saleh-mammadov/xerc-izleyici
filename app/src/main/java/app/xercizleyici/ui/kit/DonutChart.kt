package app.xercizleyici.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.xercizleyici.ui.theme.XercColors
import app.xercizleyici.ui.theme.XercTheme
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

data class DonutSlice(val key: Long, val color: Color, val value: Long)

/** Stroke as a fraction of the ring diameter ("nazik halqa"). */
private const val STROKE_FRACTION = 0.045f
private const val SELECTED_STROKE_FACTOR = 1.6f
private const val GAP_DEGREES = 2.5f

/**
 * Thin donut ring. Slices are drawn clockwise from 12 o'clock in list order with a 2.5° gap;
 * the selected slice is drawn 1.6× thicker. Tapping a slice reports its key, tapping anywhere
 * else (centre, gap, outside the ring) reports `null`.
 */
@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    centerTop: String,
    centerMain: String,
    centerMainColor: Color,
    centerBottom: String,
    selectedKey: Long?,
    onSliceTap: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    centerBottomColor: Color = XercColors.TextSecondary,
) {
    val sweeps = remember(slices) { DonutGeometry.sweeps(slices.map { it.value }, GAP_DEGREES) }
    val currentSlices by rememberUpdatedState(slices)
    val currentSweeps by rememberUpdatedState(sweeps)
    val currentOnTap by rememberUpdatedState(onSliceTap)
    val touchSlop = with(LocalDensity.current) { 12.dp.toPx() }
    val description = listOf(centerTop, centerMain, centerBottom).filter { it.isNotBlank() }.joinToString(", ")

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                detectTapGestures { tap ->
                    val diameter = min(size.width, size.height).toFloat()
                    val stroke = diameter * STROKE_FRACTION
                    val radius = diameter / 2f - stroke * SELECTED_STROKE_FACTOR / 2f
                    val dx = tap.x - size.width / 2f
                    val dy = tap.y - size.height / 2f
                    val distance = hypot(dx, dy)
                    val band = stroke * SELECTED_STROKE_FACTOR / 2f + touchSlop
                    val key = if (distance in (radius - band)..(radius + band)) {
                        val angle = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
                        DonutGeometry.sliceAt(angle, currentSweeps)?.let { currentSlices[it].key }
                    } else {
                        null
                    }
                    currentOnTap(key)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val diameter = min(size.width, size.height)
            val stroke = diameter * STROKE_FRACTION
            val radius = diameter / 2f - stroke * SELECTED_STROKE_FACTOR / 2f
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)
            slices.forEachIndexed { i, slice ->
                val (start, sweep) = sweeps[i]
                if (sweep <= 0f) return@forEachIndexed
                val selected = slice.key == selectedKey
                drawArc(
                    color = slice.color,
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = if (selected) stroke * SELECTED_STROKE_FACTOR else stroke),
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (centerTop.isNotEmpty()) {
                Text(centerTop, style = KitText.LabelMd, color = XercColors.TextSecondary, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(centerMain, style = KitText.DisplayMd, color = centerMainColor, textAlign = TextAlign.Center, maxLines = 1)
            if (centerBottom.isNotEmpty()) {
                Text(centerBottom, style = KitText.LabelMd.copy(fontFeatureSettings = "tnum"), color = centerBottomColor, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private val previewSlices = listOf(
    DonutSlice(0L, XercColors.DonutRemaining, 61240),
    DonutSlice(1L, XercColors.categoryColor(1), 6230),
    DonutSlice(4L, XercColors.categoryColor(4), 3190),
    DonutSlice(2L, XercColors.categoryColor(2), 3000),
    DonutSlice(3L, XercColors.categoryColor(3), 2500),
    DonutSlice(9L, XercColors.categoryColor(9), 1840),
    DonutSlice(6L, XercColors.categoryColor(6), 1200),
    DonutSlice(8L, XercColors.categoryColor(8), 800),
)

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun DonutChartPreview() {
    XercTheme {
        Box(Modifier.background(XercColors.Background).padding(16.dp)) {
            DonutChart(
                slices = previewSlices,
                centerTop = "Qalan",
                centerMain = "612,40 ₼",
                centerMainColor = XercColors.TextPrimary,
                centerBottom = "büdcənin 77%-i",
                centerBottomColor = XercColors.Remaining,
                selectedKey = null,
                onSliceTap = {},
                modifier = Modifier.size(224.dp),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun DonutChartSelectedPreview() {
    XercTheme {
        Box(Modifier.background(XercColors.Background).padding(16.dp)) {
            DonutChart(
                slices = previewSlices.drop(1),
                centerTop = "Ərzaq",
                centerMain = "62,30 ₼",
                centerMainColor = XercColors.TextPrimary,
                centerBottom = "xərclənənin 33%-i",
                selectedKey = 1L,
                onSliceTap = {},
                modifier = Modifier.size(224.dp),
            )
        }
    }
}
