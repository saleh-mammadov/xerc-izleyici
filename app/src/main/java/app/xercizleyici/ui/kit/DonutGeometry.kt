package app.xercizleyici.ui.kit

/**
 * Pure arc math for [DonutChart]. Angles use the Compose `drawArc` convention: degrees,
 * clockwise, 0° = 3 o'clock. The ring starts at 12 o'clock (−90°).
 */
object DonutGeometry {
    const val START_ANGLE = -90f

    /**
     * One `(startAngle, sweep)` pair per value, index-aligned with [values].
     * Positive values share `360 − gapDegrees × positiveCount` proportionally; each slice is
     * inset by half a gap on both sides so gaps sit between slices. Values ≤ 0 get sweep 0.
     * A single positive slice is a full ring (no gap).
     */
    fun sweeps(values: List<Long>, gapDegrees: Float): List<Pair<Float, Float>> {
        val positive = values.filter { it > 0 }
        val total = positive.fold(0.0) { acc, v -> acc + v.toDouble() }
        if (positive.isEmpty() || total <= 0.0) return values.map { START_ANGLE to 0f }
        val gap = if (positive.size == 1) 0f else gapDegrees.coerceAtLeast(0f)
        val available = (360f - gap * positive.size).coerceAtLeast(0f)
        var cursor = START_ANGLE
        return values.map { v ->
            if (v <= 0) {
                cursor to 0f
            } else {
                val sweep = (v.toDouble() / total * available).toFloat()
                val start = cursor + gap / 2f
                cursor += sweep + gap
                start to sweep
            }
        }
    }

    /** Index of the slice covering [angleDegrees] (any range, wraps), or null for a gap / no slice. */
    fun sliceAt(angleDegrees: Float, sweeps: List<Pair<Float, Float>>): Int? {
        sweeps.forEachIndexed { index, (start, sweep) ->
            if (sweep <= 0f) return@forEachIndexed
            if (sweep >= 360f) return index
            val delta = ((angleDegrees - start) % 360f + 360f) % 360f
            if (delta <= sweep) return index
        }
        return null
    }
}
