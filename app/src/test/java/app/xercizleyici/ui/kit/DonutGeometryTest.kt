package app.xercizleyici.ui.kit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DonutGeometryTest {

    private val eps = 0.001f

    @Test
    fun sweeps_sumTo360MinusGaps() {
        val sweeps = DonutGeometry.sweeps(listOf(100L, 300L, 600L), gapDegrees = 2.5f)
        assertEquals(3, sweeps.size)
        assertEquals(360f - 3 * 2.5f, sweeps.sumOf { it.second.toDouble() }.toFloat(), eps)
        // Proportional to values.
        assertEquals(sweeps[0].second * 3f, sweeps[1].second, eps)
        assertEquals(sweeps[0].second * 6f, sweeps[2].second, eps)
        // Starts at 12 o'clock (−90°) offset by half a gap; consecutive slices separated by one gap.
        assertEquals(-90f + 1.25f, sweeps[0].first, eps)
        assertEquals(sweeps[0].first + sweeps[0].second + 2.5f, sweeps[1].first, eps)
        assertEquals(sweeps[1].first + sweeps[1].second + 2.5f, sweeps[2].first, eps)
    }

    @Test
    fun sweeps_singleSliceIsFullRing_zeroValuesKeepIndexWithZeroSweep() {
        val single = DonutGeometry.sweeps(listOf(0L, 500L, 0L), gapDegrees = 2.5f)
        assertEquals(3, single.size)
        assertEquals(0f, single[0].second, eps)
        assertEquals(360f, single[1].second, eps)
        assertEquals(0f, single[2].second, eps)
        assertEquals(-90f, single[1].first, eps)

        val empty = DonutGeometry.sweeps(listOf(0L, 0L), gapDegrees = 2.5f)
        assertEquals(listOf(0f, 0f), empty.map { it.second })
        assertEquals(emptyList<Pair<Float, Float>>(), DonutGeometry.sweeps(emptyList(), 2.5f))
    }

    @Test
    fun sliceAt_findsSlice() {
        // Two equal slices with a 2° gap: [−89, 89] and [91, 269] (clockwise from 3 o'clock).
        val sweeps = DonutGeometry.sweeps(listOf(1L, 1L), gapDegrees = 2f)
        assertEquals(0, DonutGeometry.sliceAt(0f, sweeps))     // 3 o'clock
        assertEquals(0, DonutGeometry.sliceAt(-80f, sweeps))   // near 12 o'clock, right side
        assertEquals(1, DonutGeometry.sliceAt(180f, sweeps))   // 9 o'clock
        assertEquals(1, DonutGeometry.sliceAt(-100f, sweeps))  // 260° expressed negatively
        assertEquals(1, DonutGeometry.sliceAt(260f, sweeps))
        assertEquals(0, DonutGeometry.sliceAt(360f, sweeps))   // wraps
    }

    @Test
    fun sliceAt_gapReturnsNull() {
        val sweeps = DonutGeometry.sweeps(listOf(1L, 1L), gapDegrees = 2f)
        assertNull(DonutGeometry.sliceAt(90f, sweeps))   // gap at 6 o'clock
        assertNull(DonutGeometry.sliceAt(-90f, sweeps))  // gap at 12 o'clock
        assertNull(DonutGeometry.sliceAt(270f, sweeps))  // same gap, positive angle
        assertNull(DonutGeometry.sliceAt(0f, DonutGeometry.sweeps(listOf(0L), 2f)))
    }
}
