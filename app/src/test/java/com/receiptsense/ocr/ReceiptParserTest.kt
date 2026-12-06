package com.receiptsense.ocr

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptParserTest {

    private val receipt = """
        WILLIAMS SONOMA
        1200 Commerce Ave
        12/04/2026

        Barista Express         699.95
        Tax                      52.50

        TOTAL                  752.45
        VISA ************1234
    """.trimIndent()

    @Test
    fun `merchant is taken from the first text line`() {
        val suggestion = ReceiptParser.parse(receipt, "USD")
        assertEquals("WILLIAMS SONOMA", suggestion.merchant)
    }

    @Test
    fun `total is read from the total line`() {
        val suggestion = ReceiptParser.parse(receipt, "USD")
        assertEquals(75245L, suggestion.totalMinor)
    }

    @Test
    fun `date is recognised`() {
        val suggestion = ReceiptParser.parse(receipt, "USD")
        assertEquals(LocalDate.of(2026, 12, 4), suggestion.date)
    }

    @Test
    fun `currency symbol is detected`() {
        val suggestion = ReceiptParser.parse("TOTAL $12.00", "EUR")
        assertEquals("USD", suggestion.currencyCode)
    }

    @Test
    fun `currency code is detected`() {
        val suggestion = ReceiptParser.parse("TOTAL CHF 19.90", "USD")
        assertEquals("CHF", suggestion.currencyCode)
        assertEquals(1990L, suggestion.totalMinor)
    }

    @Test
    fun `empty text yields an empty suggestion rather than throwing`() {
        val suggestion = ReceiptParser.parse("   ", "USD")
        assertTrue(suggestion.merchant == null && suggestion.totalMinor == null)
    }

    @Test
    fun `a day first date is read day first whatever the currency`() {
        val suggestion = ReceiptParser.parse("SHOP 24/12/2026\nTOTAL 10.00", "USD")
        assertEquals(LocalDate.of(2026, 12, 24), suggestion.date)
    }

    @Test
    fun `a day first receipt settles an ambiguous date`() {
        val text = """
            NORTHWIND
            04/12/2026
            Return by 25/12/2026
            TOTAL 10.00
        """.trimIndent()
        val suggestion = ReceiptParser.parse(text, "USD")
        assertEquals(LocalDate.of(2026, 12, 4), suggestion.date)
    }

    @Test
    fun `a euro receipt reads an ambiguous date day first`() {
        val suggestion = ReceiptParser.parse("LA MAISON\n12/04/2026\nTOTAL € 24,90", "USD")
        assertEquals(LocalDate.of(2026, 4, 12), suggestion.date)
        assertEquals(2490L, suggestion.totalMinor)
    }

    @Test
    fun `textual month before the day is recognised`() {
        val suggestion = ReceiptParser.parse("SHOP\nDec 4, 2026\nTOTAL 10.00", "USD")
        assertEquals(LocalDate.of(2026, 12, 4), suggestion.date)
    }

    @Test
    fun `textual month after the day is recognised`() {
        val suggestion = ReceiptParser.parse("SHOP\n4 Dec 2026\nTOTAL 10.00", "USD")
        assertEquals(LocalDate.of(2026, 12, 4), suggestion.date)
    }

    @Test
    fun `a month and a year alone is not read as a date`() {
        val suggestion = ReceiptParser.parse("SHOP\nMAY 2026\nTOTAL 10.00", "USD")
        assertNull(suggestion.date)
    }

    @Test
    fun `a european total is read with its decimal comma`() {
        val suggestion = ReceiptParser.parse("SHOP\nTOTAL 1.234,56", "EUR")
        assertEquals(123456L, suggestion.totalMinor)
    }

    @Test
    fun `a grouped total is read with its decimal point`() {
        val suggestion = ReceiptParser.parse("SHOP\nTOTAL 1,234.56", "USD")
        assertEquals(123456L, suggestion.totalMinor)
    }

    @Test
    fun `a total behind leader dots is still read`() {
        val suggestion = ReceiptParser.parse("SHOP\nTOTAL .......... 752.45", "USD")
        assertEquals(75245L, suggestion.totalMinor)
    }

    @Test
    fun `a grand total wins over the subtotal`() {
        val text = "SHOP\nSUBTOTAL 100.00\nGRAND TOTAL 120.00"
        val suggestion = ReceiptParser.parse(text, "USD")
        assertEquals(12000L, suggestion.totalMinor)
    }

    @Test
    fun `merchant skips the invoice header and the address`() {
        val text = """
            TAX INVOICE
            NORTHWIND TRADERS LTD
            12 Harbour Road
            Tel: 555 0100
            Date 24/12/2026
            TOTAL 42.00
        """.trimIndent()
        val suggestion = ReceiptParser.parse(text, "EUR")
        assertEquals("NORTHWIND TRADERS LTD", suggestion.merchant)
        assertEquals(LocalDate.of(2026, 12, 24), suggestion.date)
    }

    @Test
    fun `items are recognised without an items heading`() {
        val text = """
            CORNER CAFE
            Flat White 4.50
            Almond Croissant 3.75
            TOTAL 8.25
        """.trimIndent()
        val suggestion = ReceiptParser.parse(text, "USD")
        assertEquals(listOf("Flat White", "Almond Croissant"), suggestion.items.map { it.name })
    }

    @Test
    fun `a product under an item heading is recognised`() {
        val text = "AUDIO STORE\nItem\nHeadphones\nTOTAL 199.00"
        val suggestion = ReceiptParser.parse(text, "USD")
        assertEquals("Headphones", suggestion.product)
        assertEquals(listOf("Headphones"), suggestion.items.map { it.name })
    }

    @Test
    fun `a product label is read whatever the wording`() {
        assertEquals(
            "Headphones",
            ReceiptParser.parse("SHOP\nProduct: Headphones\nTOTAL 199.00", "USD").product,
        )
        assertEquals(
            "Headphones",
            ReceiptParser.parse("SHOP\nDescription - Headphones\nTOTAL 199.00", "USD").product,
        )
        assertEquals(
            "Headphones",
            ReceiptParser.parse("SHOP\nGoods: Headphones\nTOTAL 199.00", "USD").product,
        )
    }

    @Test
    fun `a table header is not read as a product`() {
        val text = "SHOP\nItem Description Qty Price\nHeadphones 1 199.00\nTOTAL 199.00"
        val suggestion = ReceiptParser.parse(text, "USD")
        assertEquals("Headphones", suggestion.product)
    }

    @Test
    fun `a product and a price on one line are separated`() {
        val text = "SHOP\nItem Headphones 199.00\nTOTAL 199.00"
        val suggestion = ReceiptParser.parse(text, "USD")
        assertEquals("Headphones", suggestion.product)
        assertEquals(listOf("Headphones"), suggestion.items.map { it.name })
    }

    @Test
    fun `an order number is read from its label`() {
        val suggestion = ReceiptParser.parse(
            "SHOP\nInvoice No: INV-2024-0042\nTOTAL 10.00",
            "USD",
        )
        assertEquals("INV-2024-0042", suggestion.orderNumber)
    }

    @Test
    fun `a plain total is not read as an order number`() {
        val suggestion = ReceiptParser.parse("SHOP\nTOTAL 42.00", "USD")
        assertNull(suggestion.orderNumber)
    }

    // A receipt that labels nothing but its policies: the structure has to carry the
    // reading, not a field name.
    private val applianceReceipt = """
        Home & Appliance Outlet
        Store #108
        108 Market Avenue
        Austin TX 78701
        11/18/2026

        Item
        Espresso Coffee Machine
        Qty 1         $299.00

        Subtotal      $299.00
        Tax            $24.67
        Total         $323.67

        Receipt #90412
        Return policy: 30 days from purchase
        Warranty: 2 years
    """.trimIndent()

    @Test
    fun `the merchant is the shop, not its store number or its address`() {
        val suggestion = ReceiptParser.parse(applianceReceipt, "USD")
        assertEquals("Home & Appliance Outlet", suggestion.merchant)
    }

    @Test
    fun `the product is the item, not the address`() {
        val suggestion = ReceiptParser.parse(applianceReceipt, "USD")
        assertEquals("Espresso Coffee Machine", suggestion.product)
    }

    @Test
    fun `only the purchased item becomes an item, with its quantity and price`() {
        val suggestion = ReceiptParser.parse(applianceReceipt, "USD")
        assertEquals(listOf("Espresso Coffee Machine"), suggestion.items.map { it.name })
        assertEquals(1, suggestion.items.single().quantity)
        assertEquals(29900L, suggestion.items.single().totalMinor)
    }

    @Test
    fun `the total ignores the subtotal and the tax`() {
        assertEquals(32367L, ReceiptParser.parse(applianceReceipt, "USD").totalMinor)
    }

    @Test
    fun `a return window is read from its policy line`() {
        val suggestion = ReceiptParser.parse(applianceReceipt, "USD")
        assertEquals(LocalDate.of(2026, 12, 18), suggestion.returnBy)
    }

    @Test
    fun `a warranty is read from its duration`() {
        val suggestion = ReceiptParser.parse(applianceReceipt, "USD")
        assertEquals(LocalDate.of(2028, 11, 18), suggestion.warrantyEnd)
    }

    @Test
    fun `a receipt number is the reference and a store number is not`() {
        assertEquals("90412", ReceiptParser.parse(applianceReceipt, "USD").orderNumber)
    }

    @Test
    fun `no serial number is invented`() {
        assertNull(ReceiptParser.parse(applianceReceipt, "USD").serialNumber)
    }

    @Test
    fun `a quantity prefix is not part of the product name`() {
        val text = "SHOP\n1 x Espresso Coffee Machine $299.00\nTOTAL $299.00"
        val suggestion = ReceiptParser.parse(text, "USD")
        assertEquals("Espresso Coffee Machine", suggestion.product)
        assertEquals(listOf("Espresso Coffee Machine"), suggestion.items.map { it.name })
        assertEquals(1, suggestion.items.single().quantity)
        assertEquals(29900L, suggestion.items.single().totalMinor)
    }

    @Test
    fun `a quantity is read on its own`() {
        val suggestion = ReceiptParser.parse("SHOP\n2 x Coffee Mug $12.00\nTOTAL $24.00", "USD")
        assertEquals("Coffee Mug", suggestion.items.single().name)
        assertEquals(2, suggestion.items.single().quantity)
    }

    @Test
    fun `a total is checked against the subtotal and the tax`() {
        val text = """
            SHOP
            Item
            Widget
            Qty 1   $199.99
            Subtotal $199.99
            Tax $27.49
            Total $227.40
        """.trimIndent()
        val suggestion = ReceiptParser.parse(text, "USD")
        assertEquals(22748L, suggestion.totalMinor)
        assertEquals(19999L, suggestion.subtotalMinor)
        assertEquals(2749L, suggestion.taxMinor)
        assertTrue(suggestion.repaired.any { it.contains("227.48") })
    }

    @Test
    fun `a receipt that adds up is not repaired`() {
        val suggestion = ReceiptParser.parse(
            "SHOP\nSubtotal $199.99\nTax $27.49\nTotal $227.48",
            "USD",
        )
        assertEquals(22748L, suggestion.totalMinor)
        assertTrue(suggestion.repaired.isEmpty())
    }

    @Test
    fun `a total that cannot be settled is left as it is read`() {
        val suggestion = ReceiptParser.parse(
            "SHOP\nSubtotal $100.00\nTax $20.00\nTotal $120.08",
            "USD",
        )
        assertEquals(12008L, suggestion.totalMinor)
        assertTrue(suggestion.repaired.isEmpty())
    }

    @Test
    fun `a store number is not a reference`() {
        assertNull(ReceiptParser.parse("SHOP\nStore #108\nTOTAL 42.00", "USD").orderNumber)
    }
}
