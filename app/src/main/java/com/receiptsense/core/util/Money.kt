package com.receiptsense.core.util

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.pow

/**
 * Amounts are stored as whole minor units (cents, pence, yen) so no rounding error can
 * creep into a purchase total. Rendering and parsing go through the currency's own
 * fraction digits.
 */
object Money {

    fun fractionDigits(currencyCode: String): Int {
        val currency = runCatching { Currency.getInstance(currencyCode) }.getOrNull() ?: return 2
        val digits = currency.defaultFractionDigits
        return if (digits < 0) 2 else digits
    }

    fun format(amountMinor: Long, currencyCode: String, locale: Locale = Locale.getDefault()): String {
        val currency = runCatching { Currency.getInstance(currencyCode) }.getOrNull()
            ?: Currency.getInstance("USD")
        val digits = fractionDigits(currencyCode)
        val value = BigDecimal(amountMinor).divide(BigDecimal.TEN.pow(digits))
        val format = NumberFormat.getCurrencyInstance(locale)
        format.currency = currency
        return format.format(value)
    }

    /** Compact form used where space is tight: no decimals when the amount is whole. */
    fun formatCompact(amountMinor: Long, currencyCode: String, locale: Locale = Locale.getDefault()): String =
        format(amountMinor, currencyCode, locale)

    /**
     * Parses what a person might type — "1,299.00", "1299", "12,50" — into minor units.
     * Returns null when the text cannot be read as a non-negative amount.
     */
    fun parseToMinor(input: String, currencyCode: String): Long? {
        val trimmed = input.trim()
        if (trimmed.contains('-')) return null
        val digits = fractionDigits(currencyCode)
        val cleaned = trimmed.filter { it.isDigit() || it == '.' || it == ',' }
        if (cleaned.isEmpty()) return null

        val lastSeparator = cleaned.indexOfLast { it == '.' || it == ',' }
        val wholePart: String
        val fractionPart: String
        if (lastSeparator >= 0) {
            val after = cleaned.substring(lastSeparator + 1)
            val isDecimal = after.isNotEmpty() && after.length <= maxOf(digits, 2)
            if (isDecimal) {
                wholePart = cleaned.substring(0, lastSeparator)
                fractionPart = after
            } else {
                wholePart = cleaned.replace(".", "").replace(",", "")
                fractionPart = ""
            }
        } else {
            wholePart = cleaned
            fractionPart = ""
        }

        val whole = wholePart.replace(".", "").replace(",", "").toLongOrNull() ?: return null
        val scaled = 10.0.pow(digits).toLong()
        val fraction = if (digits == 0) {
            0L
        } else {
            fractionPart.padEnd(digits, '0').take(digits).toLongOrNull() ?: 0L
        }
        return whole * scaled + fraction
    }

    /** Plain numeric string (without currency symbol) for pre-filling text inputs. */
    fun formatInput(amountMinor: Long, currencyCode: String): String {
        val digits = fractionDigits(currencyCode)
        if (digits == 0) return amountMinor.toString()
        val scale = BigDecimal.TEN.pow(digits).toLong()
        val whole = amountMinor / scale
        val fraction = (amountMinor % scale).let { kotlin.math.abs(it) }.toString().padStart(digits, '0')
        return "$whole.$fraction"
    }
}
