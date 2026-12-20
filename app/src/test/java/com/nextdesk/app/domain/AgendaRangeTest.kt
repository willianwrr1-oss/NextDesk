package com.nextdesk.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class AgendaRangeTest {
    @Test fun weekStartIsSunday() = assertEquals(LocalDate.of(2026, 12, 13), weekStart(LocalDate.of(2026, 12, 18)))
    @Test fun sundayStaysSunday() = assertEquals(LocalDate.of(2026, 12, 13), weekStart(LocalDate.of(2026, 12, 13)))
    @Test fun monthGridStartsBeforeFirst() {
        val (start, end) = visibleRange(AgendaMode.MONTH, LocalDate.of(2026, 12, 18))
        assertEquals(LocalDate.of(2026, 11, 29), start)
        assertEquals(start.plusDays(42), end)
    }
    @Test fun dayRange() {
        val (s, e) = visibleRange(AgendaMode.DAY, LocalDate.of(2026, 12, 18))
        assertEquals(LocalDate.of(2026, 12, 19), e)
        assertEquals(LocalDate.of(2026, 12, 18), s)
    }

    @Test fun weekNumberMondayStart() {
        assertEquals(1, weekNumber(LocalDate.of(2024, 12, 30)))
        assertEquals(51, weekNumber(LocalDate.of(2026, 12, 14)))
        assertEquals(53, weekNumber(LocalDate.of(2026, 12, 28)))
    }

    @Test fun weekNumberSundayStart() {
        assertEquals(51, weekNumber(LocalDate.of(2026, 12, 13)))
        assertEquals(1, weekNumber(LocalDate.of(2027, 1, 3)))
    }
}
