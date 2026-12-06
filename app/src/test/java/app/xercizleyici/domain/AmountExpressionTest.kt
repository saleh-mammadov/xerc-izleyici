package app.xercizleyici.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountExpressionTest {
    @Test fun addition() = assertEquals(1550L, AmountExpression.evaluate("12+3,5"))
    @Test fun subtractionDot() = assertEquals(775L, AmountExpression.evaluate("10-2.25"))
    @Test fun unicodeMinus() = assertEquals(500L, AmountExpression.evaluate("7−2"))
    @Test fun spacesIgnored() = assertEquals(123450L, AmountExpression.evaluate("1 234,5"))
    @Test fun fraction() = assertEquals(50L, AmountExpression.evaluate("0,5"))
    @Test fun dotDecimal() = assertEquals(1025L, AmountExpression.evaluate("10.25"))
    @Test fun resultMayBeNegative() = assertEquals(-500L, AmountExpression.evaluate("5-10"))
    @Test fun empty() = assertNull(AmountExpression.evaluate(""))
    @Test fun onlyOperator() = assertNull(AmountExpression.evaluate("+"))
    @Test fun trailingOperator() = assertNull(AmountExpression.evaluate("5+"))
    @Test fun threeDecimals() = assertNull(AmountExpression.evaluate("5,123"))
    @Test fun letters() = assertNull(AmountExpression.evaluate("abc"))
    @Test fun doubleOperator() = assertNull(AmountExpression.evaluate("5++3"))
    @Test fun trailingSeparator() = assertNull(AmountExpression.evaluate("5,"))
    @Test fun overflow() = assertNull(AmountExpression.evaluate("99999999999999999999"))
}
