package com.receiptsense.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A stored setting is read back into range: a currency a lookup accepts, offsets that point
 * at a real day, a time of day that exists. A restored backup and a damaged file both carry
 * anything, and none of it may crash the app or point a reminder at a time that is not real.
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
