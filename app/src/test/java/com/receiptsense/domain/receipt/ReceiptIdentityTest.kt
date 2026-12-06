package com.receiptsense.domain.receipt

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptIdentityTest {

    private val outlet = ReceiptIdentity.Fingerprint(
        merchant = "Home & Appliance Outlet",
        reference = "90412",
        date = LocalDate.of(2026, 11, 18),
        totalMinor = 32367,
    )

    @Test
    fun `a receipt read again is the same receipt`() {
        assertTrue(ReceiptIdentity.sameReceipt(outlet, outlet.copy(reference = "9O412")))
        assertTrue(ReceiptIdentity.sameReceipt(outlet, outlet.copy(merchant = "home and appliance outlet")))
    }

    @Test
    fun `a different receipt number is a different receipt`() {
        assertFalse(ReceiptIdentity.sameReceipt(outlet, outlet.copy(reference = "90413")))
    }

    @Test
    fun `a different amount is a different receipt`() {
        assertFalse(ReceiptIdentity.sameReceipt(outlet, outlet.copy(totalMinor = 32368)))
    }

    @Test
    fun `an amount read as 0 or 8 is the same amount`() {
        assertTrue(ReceiptIdentity.sameAmount(32067, 32867))
        assertFalse(ReceiptIdentity.sameAmount(32367, 32867))
    }

    @Test
    fun `without a reference the day has to agree`() {
        val noReference = outlet.copy(reference = "")
        assertTrue(ReceiptIdentity.sameReceipt(noReference, noReference.copy(reference = " ")))
        assertFalse(ReceiptIdentity.sameReceipt(noReference, noReference.copy(date = LocalDate.of(2026, 11, 19))))
    }

    @Test
    fun `the same reference at another shop is a different receipt`() {
        assertFalse(ReceiptIdentity.sameReceipt(outlet, outlet.copy(merchant = "Corner Cafe")))
    }

    @Test
    fun `the shop name is compared as a name`() {
        assertEquals("home and appliance outlet", ReceiptIdentity.normaliseMerchant("Home & Appliance Outlet, Inc."))
    }
}
