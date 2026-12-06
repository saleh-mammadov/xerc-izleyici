package app.xercizleyici.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BudgetMathTest {
    @Test fun remaining() {
        assertEquals(300L, BudgetMath.remaining(1000, 700))
        assertEquals(-200L, BudgetMath.remaining(1000, 1200))
    }
    @Test fun percentUsed() {
        assertEquals(0, BudgetMath.percentUsed(0, 500))
        assertEquals(0, BudgetMath.percentUsed(-10, 500))
        assertEquals(50, BudgetMath.percentUsed(1000, 500))
        assertEquals(1, BudgetMath.percentUsed(200, 1))   // 0.5 -> 1
        assertEquals(0, BudgetMath.percentUsed(300, 1))   // 0.33 -> 0
        assertEquals(120, BudgetMath.percentUsed(1000, 1200))
    }
    @Test fun changePercent() {
        assertEquals(15, BudgetMath.changePercent(115, 100))
        assertEquals(-8, BudgetMath.changePercent(92, 100))
        assertNull(BudgetMath.changePercent(50, 0))
        assertEquals(50, BudgetMath.changePercent(3, 2))
        assertEquals(1, BudgetMath.changePercent(201, 200)) // 0.5 -> 1
    }
}
