package com.receiptsense.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun `plain decimal parses to minor units`() {
        assertEquals(34999L, Money.parseToMinor("349.99", "USD"))
    }

    @Test
    fun `thousands separator is ignored`() {
        assertEquals(129900L, Money.parseToMinor("1,299.00", "USD"))
    }

    @Test
    fun `comma decimal separator is understood`() {
        assertEquals(1250L, Money.parseToMinor("12,50", "EUR"))
    }

    @Test
    fun `zero decimal currency keeps whole units`() {
        assertEquals(1500L, Money.parseToMinor("1500", "JPY"))
    }

    @Test
    fun `unreadable text returns null`() {
        assertNull(Money.parseToMinor("not an amount", "USD"))
    }

    @Test
    fun `single decimal digit is padded`() {
        assertEquals(1290L, Money.parseToMinor("12.9", "USD"))
    }

    @Test
    fun `negative amounts are rejected`() {
        assertNull(Money.parseToMinor("-10.00", "USD"))
        assertNull(Money.parseToMinor("-5", "JPY"))
    }

    @Test
    fun `blank text returns null`() {
        assertNull(Money.parseToMinor("   ", "USD"))
    }

    @Test
    fun `formatInput preserves plain decimal string without currency symbol`() {
        assertEquals("349.99", Money.formatInput(34999L, "USD"))
        assertEquals("1500", Money.formatInput(1500L, "JPY"))
        assertEquals("1.250", Money.formatInput(1250L, "KWD"))
    }

    @Test
    fun `spaced thousands and trailing dash slash parse accurately`() {
        assertEquals(850000L, Money.parseToMinor("8, 500", "PKR"))
        assertEquals(850000L, Money.parseToMinor("8 500", "PKR"))
        assertEquals(850000L, Money.parseToMinor("8,500/-", "PKR"))
        assertEquals(850000L, Money.parseToMinor("Rs. 8,500", "USD"))
        assertEquals(320000L, Money.parseToMinor("3,200", "USD"))
        assertEquals(3200L, Money.parseToMinor("3,200", "JPY"))
        assertEquals(480000L, Money.parseToMinor("4,800", "USD"))
        assertEquals(10000000L, Money.parseToMinor("1,00,000", "INR"))
    }
}
