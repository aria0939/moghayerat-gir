package com.damdarangha.moghayerat.domain.calculation

object ClosingVarianceMath {
    data class Result(val expected: Int, val legacy: Int, val cumulative: Int?, val shift: Int?)
    fun checked(value: Long): Int {
        require(value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) { "سرریز عددی" }
        return value.toInt()
    }
    fun expected(opening: Int, receipt: Int, returns: Int, morning: Int, midDay: Int,
                 night: Int, gifts: Int, waste: Int, laboratory: Int): Int = checked(
        opening.toLong() + receipt + returns - morning - midDay - night - gifts - waste - laboratory
    )
    fun variances(expected: Int, actual: Int?, startVariance: Int?): Result {
        if (actual == null) return Result(expected, 0, null, null)
        val cumulative = checked(actual.toLong() - expected)
        val legacy = checked(-cumulative.toLong())
        val shift = startVariance?.let { checked(cumulative.toLong() - it) }
        return Result(expected, legacy, cumulative, shift)
    }
}
