package com.receiptsense.core.util

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DatesTest {

    private val today = LocalDate.of(2026, 12, 1)

    @Test
    fun `countdown reads as plain words`() {
        assertEquals("3 days left", Dates.countdown(LocalDate.of(2026, 12, 4), today))
        assertEquals("1 day left", Dates.countdown(LocalDate.of(2026, 12, 2), today))
        assertEquals("Due today", Dates.countdown(today, today))
        assertEquals("Overdue by 1 day", Dates.countdown(LocalDate.of(2026, 11, 30), today))
        assertEquals("Overdue by 3 days", Dates.countdown(LocalDate.of(2026, 11, 28), today))
    }

    @Test
    fun `countdown crosses a month end`() {
        assertEquals(
            "2 days left",
            Dates.countdown(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 29)),
        )
    }

    @Test
    fun `countdown crosses a leap day`() {
        assertEquals(
            "2 days left",
            Dates.countdown(LocalDate.of(2028, 3, 1), LocalDate.of(2028, 2, 28)),
        )
    }

    @Test
    fun `within days is inclusive of today`() {
        assertTrue(Dates.isWithinDays(LocalDate.of(2026, 12, 8), 7, today))
        assertTrue(Dates.isWithinDays(today, 7, today))
        assertFalse(Dates.isWithinDays(LocalDate.of(2026, 12, 9), 7, today))
        assertFalse(Dates.isWithinDays(LocalDate.of(2026, 11, 30), 7, today))
    }

    @Test
    fun `overdue is strictly before today`() {
        assertTrue(Dates.isOverdue(LocalDate.of(2026, 11, 30), today))
        assertFalse(Dates.isOverdue(today, today))
        assertFalse(Dates.isOverdue(LocalDate.of(2026, 12, 2), today))
    }
}
