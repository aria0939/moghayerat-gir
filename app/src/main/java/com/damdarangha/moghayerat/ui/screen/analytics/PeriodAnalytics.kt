package com.damdarangha.moghayerat.ui.screen.analytics

import com.damdarangha.moghayerat.data.db.entity.DailyStatEntity
import com.damdarangha.moghayerat.util.JalaliDateConverter
import java.time.LocalDate

data class PeriodRange(val start: LocalDate, val end: LocalDate) {
    init { require(!start.isAfter(end)) }
    companion object {
        fun rolling(end: LocalDate, days: Int): PeriodRange {
            require(days in 1..366)
            return PeriodRange(end.minusDays((days - 1).toLong()), end)
        }
    }
}
data class PeriodSummary(val rows: Int, val complete: Int, val missing: Int, val matched: Int,
                         val deficit: Int, val surplus: Int) {
    val accuracy: Float get() = if (complete == 0) 0f else matched.toFloat() / complete
    companion object {
        fun from(stats: List<DailyStatEntity>): PeriodSummary {
            val counted = stats.filter { it.currentStockTotal != null }
            return PeriodSummary(stats.size, counted.size, stats.size - counted.size,
                counted.count { it.closingVariance == 0 }, counted.count { it.closingVariance > 0 },
                counted.count { it.closingVariance < 0 })
        }
    }
}
data class PeriodRow(val stat: DailyStatEntity, val productName: String, val scopeName: String, val unit: String)
data class PeriodReport(val scopeName: String, val range: PeriodRange, val rows: List<PeriodRow>) {
    val summary: PeriodSummary get() = PeriodSummary.from(rows.map { it.stat })
}
