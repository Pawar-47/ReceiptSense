package com.receiptsense.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A stored setting is read back into range: a currency a lookup accepts, a return window and a
 * warranty length that are real, offsets that point at a real day, a time of day that exists.
 * A restored backup and a damaged file both carry anything, and none of it may crash the app or
 * point a reminder at a time that is not real.
 */
class SettingsRangeTest {

    @Test
    fun `a currency code is upper cased`() {
        assertEquals("EUR", SettingsRange.currency("eur"))
        assertEquals("JPY", SettingsRange.currency(" jpy "))
    }

    @Test
    fun `an unusable currency falls back to dollars`() {
        assertEquals("USD", SettingsRange.currency(null))
        assertEquals("USD", SettingsRange.currency(""))
        assertEquals("USD", SettingsRange.currency("US"))
        assertEquals("USD", SettingsRange.currency("€"))
        assertEquals("USD", SettingsRange.currency("US1"))
    }

    @Test
    fun `a return window and a warranty length are real`() {
        assertEquals(30, SettingsRange.returnDays(null))
        assertEquals(0, SettingsRange.returnDays(-5))
        assertEquals(365, SettingsRange.returnDays(900))
        assertEquals(14, SettingsRange.returnDays(14))
        assertEquals(12, SettingsRange.warrantyMonths(null))
        assertEquals(0, SettingsRange.warrantyMonths(-1))
        assertEquals(120, SettingsRange.warrantyMonths(999))
        assertEquals(24, SettingsRange.warrantyMonths(24))
    }

    @Test
    fun `offsets keep real days, once each, latest first`() {
        assertEquals(
            listOf(7, 0),
            SettingsRange.offsets("-5,7,7,400,0"),
        )
    }

    @Test
    fun `offsets fall back to the defaults`() {
        assertEquals(listOf(7, 3, 1, 0), SettingsRange.offsets(null))
        assertEquals(listOf(7, 3, 1, 0), SettingsRange.offsets(""))
        assertEquals(listOf(7, 3, 1, 0), SettingsRange.offsets("soon, later"))
        assertEquals(listOf(7, 3, 1, 0), SettingsRange.offsets("-1,400"))
    }

    @Test
    fun `the delivery time is a time of day`() {
        assertEquals(9, SettingsRange.hour(null))
        assertEquals(23, SettingsRange.hour(42))
        assertEquals(0, SettingsRange.hour(-3))
        assertEquals(0, SettingsRange.minute(null))
        assertEquals(59, SettingsRange.minute(75))
        assertEquals(30, SettingsRange.minute(30))
    }
}
