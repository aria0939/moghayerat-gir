package com.damdarangha.moghayerat.domain.calculation

import com.damdarangha.moghayerat.ui.screen.analytics.PeriodRange
import com.damdarangha.moghayerat.ui.screen.analytics.PeriodSummary
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class PeriodRangeTest {
    @Test fun rollingWeekIncludesEndDate() {
        assertEquals(LocalDate.of(2026,12,13), PeriodRange.rolling(LocalDate.of(2026,12,19),7).start)
    }
    @Test fun emptyReportHasNoFalseMatches() {
        val s = PeriodSummary.from(emptyList())
        assertEquals(0,s.complete); assertEquals(0,s.matched); assertEquals(0f,s.accuracy,0f)
    }
    @Test(expected = IllegalArgumentException::class) fun invalidRange() {
        PeriodRange.rolling(LocalDate.of(2026,12,19),0)
    }
}
