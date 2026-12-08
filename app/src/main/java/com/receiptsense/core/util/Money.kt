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

    private val spacedGroupingRegex = Regex("""(?<=\d)[,\.]?\s+(?=\d{3}(?!\d))""")
    private val trailingSlashDash = Regex("""/-+\s*$""")

    fun fractionDigits(currencyCode: String): Int {
        val currency = runCatching { Currency.getInstance(currencyCode) }.getOrNull() ?: return 2
        val digits = currency.defaultFractionDigits
        return if (digits < 0) 2 else digits
    }

    fun scaleFor(currencyCode: String): Long {
        val digits = fractionDigits(currencyCode)
        return 10.0.pow(digits).toLong()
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
    fun formatCompact(amountMinor: Long, currencyCode: String, locale: Locale = Locale.getDefault()): String {
        val formatted = format(amountMinor, currencyCode, locale)
        val digits = fractionDigits(currencyCode)
        return if (digits > 0) {
            val scale = scaleFor(currencyCode)
            if (amountMinor % scale == 0L) {
                formatted.replace(Regex("""[.,]0{$digits}(?!\d)"""), "")
            } else {
                formatted
            }
        } else {
            formatted
        }
    }

    /**
     * Parses what a person might type — "8,500", "8, 500", "8,500/-", "1,299.00", "12,50" —
     * into minor units for [currencyCode]. Returns null when negative or unreadable.
     */
    fun parseToMinor(input: String, currencyCode: String): Long? {
        var trimmed = trailingSlashDash.replace(input.trim(), "").trim()
        if (trimmed.startsWith('-')) return null
        trimmed = spacedGroupingRegex.replace(trimmed, "")

        val digits = fractionDigits(currencyCode)
        val cleaned = trimmed.filter { it.isDigit() || it == '.' || it == ',' }
        if (cleaned.isEmpty()) return null

        val lastSeparator = cleaned.indexOfLast { it == '.' || it == ',' }
        val wholePart: String
        val fractionPart: String
        if (lastSeparator >= 0 && digits > 0) {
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
            wholePart = cleaned.replace(".", "").replace(",", "")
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
