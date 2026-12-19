package com.damdarangha.moghayerat.domain.calculation

import org.junit.Assert.*
import org.junit.Test

class ClosingVarianceMathTest {
    @Test fun movementsAndSigns() {
        val expected = ClosingVarianceMath.expected(100, 30, 5, 10, 4, 6, 2, 1, 3)
        assertEquals(109, expected)
        assertEquals(ClosingVarianceMath.Result(109, 4, -4, -2), ClosingVarianceMath.variances(expected, 105, -2))
        assertEquals(ClosingVarianceMath.Result(109, -1, 1, 3), ClosingVarianceMath.variances(expected, 110, -2))
    }
    @Test fun missingIsNotZero() {
        assertEquals(ClosingVarianceMath.Result(10, 0, null, null), ClosingVarianceMath.variances(10, null, 0))
        assertEquals(ClosingVarianceMath.Result(10, 10, -10, null), ClosingVarianceMath.variances(10, 0, null))
    }
    @Test(expected = IllegalArgumentException::class) fun overflowRejected() {
        ClosingVarianceMath.expected(Int.MAX_VALUE, 1, 0, 0, 0, 0, 0, 0, 0)
    }
    @Test(expected = IllegalArgumentException::class) fun legacyNegationOverflowRejected() {
        ClosingVarianceMath.variances(0, Int.MIN_VALUE, null)
    }
}
