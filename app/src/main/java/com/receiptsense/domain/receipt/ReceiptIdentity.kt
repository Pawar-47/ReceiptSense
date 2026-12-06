package com.receiptsense.domain.receipt

import java.time.LocalDate
import java.util.Locale

/**
 * Recognises the same receipt saved twice. Photographing it again, or reading it again with
 * slightly different OCR, changes the file and can change a character, but the shop, the day,
 * the amount and the reference the retailer printed stay the same.
 *
 * Everything here is pure and compared only to decide whether two records are the same receipt;
 * nothing it normalises is ever shown or stored.
 */
object ReceiptIdentity {

    data class Fingerprint(
        val merchant: String,
        val reference: String = "",
        val date: LocalDate? = null,
        val totalMinor: Long? = null,
    )

    /**
     * The same receipt when the shop and the amount agree and either both print the same
     * reference or neither prints one and both fall on the same day.
     */
    fun sameReceipt(a: Fingerprint, b: Fingerprint): Boolean {
        if (!sameMerchant(a.merchant, b.merchant)) return false
        if (!sameAmount(a.totalMinor, b.totalMinor)) return false

        val reference = normaliseReference(a.reference)
        val otherReference = normaliseReference(b.reference)
        if (reference.isNotEmpty() && otherReference.isNotEmpty()) return reference == otherReference

        return a.date != null && a.date == b.date
    }

    /** "Home and Appliance Outlet" and "HOME & APPLIANCE OUTLET" agree. */
    fun sameMerchant(a: String, b: String): Boolean {
        val first = normaliseMerchant(a)
        val second = normaliseMerchant(b)
        if (first.isEmpty() || second.isEmpty()) return false
        return first == second || first.startsWith(second) || second.startsWith(first)
    }

    /** "90412", "9O412" and "9O41Z" are one reference: OCR reads 0 as O and 2 as Z. */
    fun normaliseReference(text: String): String =
        text.uppercase(Locale.ROOT)
            .map { character ->
                when (character) {
                    'O', 'Q', 'D' -> '0'
                    'I', 'L', '|' -> '1'
                    'Z' -> '2'
                    'S' -> '5'
                    'G' -> '6'
                    'T' -> '7'
                    'B', '&' -> '8'
                    else -> character
                }
            }
            .filter { it.isLetterOrDigit() }
            .joinToString("") { if (it == '8') "0" else it.toString() }

    fun normaliseMerchant(text: String): String =
        text.lowercase(Locale.ROOT)
            .replace("&", " and ")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .removeSuffix(" inc")
            .removeSuffix(" ltd")
            .removeSuffix(" llc")
            .trim()

    /** "320.67" and "328.67" are one amount: one of its digits was read as 0 or as 8. */
    fun sameAmount(a: Long?, b: Long?): Boolean {
        if (a == null || b == null) return false
        return a == b || a.toString().replace("8", "0") == b.toString().replace("8", "0")
    }
}
