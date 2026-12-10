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

    @Test
    fun `spaced thousands, bare amounts, and slash-dash totals are not inflated or dropped`() {
        val spaced = ReceiptParser.parse("METRO TECH\nDate 26/12/2026\nRouter   8, 500\nTOTAL Rs. 8,500/-", "USD")
        assertEquals("PKR", spaced.currencyCode)
        assertEquals(850000L, spaced.totalMinor)
        assertEquals(850000L, spaced.items.single().totalMinor)

        val roundUsd = ReceiptParser.parse("SHOP\nMonitor 3,200\nTOTAL $3,200", "USD")
        assertEquals(320000L, roundUsd.totalMinor)

        val roundJpy = ReceiptParser.parse("TOKYO STORE\nCamera ¥3,200\nTOTAL ¥3,200", "USD")
        assertEquals("JPY", roundJpy.currencyCode)
        assertEquals(3200L, roundJpy.totalMinor)

        val fourEightHundred = ReceiptParser.parse("SHOP\nSubtotal $4,800.00\nTotal $4,800", "USD")
        assertEquals(480000L, fourEightHundred.totalMinor)

        val indianGrouping = ReceiptParser.parse("CROMA\nTOTAL ₹ 1,00,000", "INR")
        assertEquals("INR", indianGrouping.currencyCode)
        assertEquals(10000000L, indianGrouping.totalMinor)
    }

    @Test
    fun `written word durations and return exchange no-return policies are extracted`() {
        val sevenDays = ReceiptParser.parse(
            "TECH MART\n26/12/2026\nKeyboard 45.00\nTOTAL 45.00\nReturn within seven days.\nWarranty: one year.",
            "USD",
        )
        assertEquals(LocalDate.of(2027, 1, 2), sevenDays.returnBy)
        assertEquals(LocalDate.of(2027, 12, 26), sevenDays.warrantyEnd)

        val returnOrExchange = ReceiptParser.parse(
            "MEGA STORE\n26/12/2026\nTOTAL 50.00\nReturn or exchange within 30 days.",
            "USD",
        )
        assertEquals(LocalDate.of(2027, 1, 25), returnOrExchange.returnBy)
        assertEquals(LocalDate.of(2027, 1, 25), returnOrExchange.exchangeBy)

        val exchangeOnly = ReceiptParser.parse(
            "FASHION HUB\n26/12/2026\nJacket 90.00\nTOTAL 90.00\nExchange within two weeks. Exchange only.",
            "USD",
        )
        assertEquals(LocalDate.of(2027, 1, 9), exchangeOnly.exchangeBy)
        assertTrue(exchangeOnly.exchangeOnly)

        val noReturn = ReceiptParser.parse(
            "OUTLET\n26/12/2026\nClearance Coat 60.00\nTOTAL 60.00\nFinal sale. No returns.",
            "USD",
        )
        assertTrue(noReturn.noReturns)
        assertNull(noReturn.returnBy)
    }

    @Test
    fun `all requested receipt date formats parse accurately`() {
        val expected = LocalDate.of(2026, 12, 26)
        val formats = listOf(
            "26 December 2026",
            "26 Dec 2026",
            "26th December 2026",
            "26/12/2026",
            "12/26/2026",
            "2026/12/26",
            "26-12-2026",
            "2026-12-26",
        )
        formats.forEach { formatted ->
            val parsed = ReceiptParser.parse("STORE\nDate: $formatted\nTOTAL 10.00", "USD")
            assertEquals("Failed for date format '$formatted'", expected, parsed.date)
        }
    }

    @Test
    fun `multi-item receipt assigns per-item warranties and auto-category`() {
        val text = """
            BEST BUY
            11/18/2026
            Samsung Laptop 1299.00
            2 yr warranty
            Sony Headphones 249.00
            1 year warranty · Return 14 days
            TOTAL 1548.00
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(2, parsed.items.size)
        val laptop = parsed.items[0]
        val headphones = parsed.items[1]
        assertEquals(24, laptop.warrantyMonths)
        assertEquals(LocalDate.of(2028, 11, 18), laptop.warrantyEnd)
        assertEquals(12, headphones.warrantyMonths)
        assertEquals(LocalDate.of(2027, 11, 18), headphones.warrantyEnd)
        assertEquals(14, headphones.returnDays)
        assertEquals(LocalDate.of(2026, 12, 2), headphones.returnBy)
        assertTrue(parsed.categoryName in listOf("Electronics", "Computer Hardware"))
    }

    // A shop sells many kinds of thing: each product is classified on its own name.
    @Test
    fun `each product is categorised on its own name, not the shop`() {
        val text = """
            HOME & APPLIANCE OUTLET
            11/18/2026
            Refrigerator 800.00
            Laptop 1299.00
            TOTAL 2099.00
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(2, parsed.items.size)
        assertEquals("Kitchen Appliances", parsed.items[0].categoryName)
        assertEquals("Computer Hardware", parsed.items[1].categoryName)
    }

    @Test
    fun `a shop name never decides what a product is`() {
        val suggestion = ReceiptParser.parse(
            "APPLE STORE\n12/04/2026\nZzzqqq 12.00\nTOTAL 12.00",
            "USD",
        )
        assertNull(suggestion.items.single().categoryName)
    }

    // The exact case reported: three products, three different warranty periods.
    @Test
    fun `each product keeps its own warranty period`() {
        val text = """
            HOME STORE
            11/18/2026
            Refrigerator 1200.00
            6 months warranty
            Microwave 200.00
            2 years warranty
            Sofa 900.00
            1.5 years warranty
            TOTAL 2300.00
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(listOf(6, 24, 18), parsed.items.map { it.warrantyMonths })
        assertEquals(LocalDate.of(2027, 5, 18), parsed.items[0].warrantyEnd)
        assertEquals(LocalDate.of(2028, 11, 18), parsed.items[1].warrantyEnd)
        assertEquals(LocalDate.of(2028, 5, 18), parsed.items[2].warrantyEnd)
    }

    @Test
    fun `a block of policy lines is matched to the products one by one`() {
        val text = """
            APPLE STORE
            12/04/2026
            MacBook Air 1199.00
            AirPods Pro 249.00
            iPad 599.00
            TOTAL 2047.00
            Warranty: 2 years
            Warranty: 1 year
            Warranty: 6 months
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(listOf(24, 12, 6), parsed.items.map { it.warrantyMonths })
        assertNull(parsed.warrantyEnd)
    }

    @Test
    fun `one policy for the whole receipt still covers every product`() {
        val text = """
            NORTHWIND
            1/2/2026
            Laptop 1299.00
            Mouse 49.00
            TOTAL 1348.00
            Warranty: 1 year
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(listOf(12, 12), parsed.items.map { it.warrantyMonths })
        assertEquals(LocalDate.of(2027, 1, 2), parsed.warrantyEnd)
    }

    @Test
    fun `each product keeps its own exchange window`() {
        val text = """
            FASHION HUB
            12/01/2026
            Jacket 90.00
            Exchange within 14 days
            Boots 120.00
            Exchange within 30 days
            TOTAL 210.00
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(2, parsed.items.size)
        assertEquals("Jacket", parsed.items[0].name)
        assertEquals("Boots", parsed.items[1].name)
        assertEquals(14, parsed.items[0].exchangeDays ?: -1)
        assertEquals(30, parsed.items[1].exchangeDays ?: -1)
        assertEquals(LocalDate.of(2026, 12, 15), parsed.items[0].exchangeBy)
        assertEquals(LocalDate.of(2026, 12, 31), parsed.items[1].exchangeBy)
    }

    @Test
    fun `a total contradicted by its items is read back to them`() {
        val text = """
            SHOP
            Keyboard 100.00
            Mouse 50.00
            TOTAL 1,500.00
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(15000L, parsed.totalMinor)
        assertTrue(parsed.repaired.any { it.contains("150.00") })
    }

    @Test
    fun `a column gap between digits is not a thousands separator`() {
        assertEquals(50000L, ReceiptParser.parse("SHOP\nTOTAL 5 500", "USD").totalMinor)
        assertEquals(5500000L, ReceiptParser.parse("SHOP\nTOTAL 55 000", "USD").totalMinor)
    }

    @Test
    fun `letters inside a price are read as digits`() {
        assertEquals(50000L, ReceiptParser.parse("SHOP\nTOTAL 5OO", "USD").totalMinor)
        assertEquals(1500L, ReceiptParser.parse("SHOP\nTOTAL 1S.OO", "USD").totalMinor)
    }

    @Test
    fun `a dollar sign never overrules the receipt currency`() {
        assertEquals("CAD", ReceiptParser.parse("MAPLE STORE\nTOTAL $12.00", "CAD").currencyCode)
        assertEquals("USD", ReceiptParser.parse("MAPLE STORE\nTOTAL $12.00", "USD").currencyCode)
        assertEquals("PKR", ReceiptParser.parse("METRO\nTOTAL Rs. 500", "USD").currencyCode)
        assertEquals("INR", ReceiptParser.parse("CROMA\nTOTAL ₹500", "USD").currencyCode)
    }

    @Test
    fun `two identical products are two products`() {
        val text = "SHOP\nCoffee 2.50\nCoffee 2.50\nTOTAL 5.00"
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(listOf("Coffee", "Coffee"), parsed.items.map { it.name })
        assertEquals(500L, parsed.totalMinor)
    }

    @Test
    fun `a compact date is read only beside a date label`() {
        val labelled = ReceiptParser.parse("SHOP\nDate: 20261226\nTOTAL 10.00", "USD")
        assertEquals(LocalDate.of(2026, 12, 26), labelled.date)
        // An eight-digit reference is a reference, not a date.
        assertNull(ReceiptParser.parse("SHOP\nRef: 20261226\nTOTAL 10.00", "USD").date)
    }

    // --- per-product records, quantities, labels and policies -------------------------

    @Test
    fun `a total line is never an item`() {
        val text = "SHOP\nMonitor 200.00\nSUBTOTAL 200.00\nTax 16.00\nTOTAL 216.00"
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(listOf("Monitor"), parsed.items.map { it.name })
        assertEquals(21600L, parsed.totalMinor)
    }

    @Test
    fun `three products keep three independent records with their own warranties`() {
        val text = """
            HOME STORE
            11/18/2026
            Refrigerator 1200.00 6 months warranty
            Microwave 200.00 2 years warranty
            Sofa 900.00 1.5 years warranty
            TOTAL 2300.00
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(listOf("Refrigerator", "Microwave", "Sofa"), parsed.items.map { it.name })
        assertEquals(listOf(6, 24, 18), parsed.items.map { it.warrantyMonths })
        assertEquals(listOf(120000L, 20000L, 90000L), parsed.items.map { it.totalMinor })
    }

    @Test
    fun `a product's own return window is not given to the next product`() {
        val text = """
            FASHION HUB
            12/01/2026
            Jacket 90.00
            Return within 14 days
            Boots 120.00
            Return within 30 days
            TOTAL 210.00
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(14, parsed.items[0].returnDays)
        assertEquals(30, parsed.items[1].returnDays)
    }

    @Test
    fun `an item without its own warranty does not take the next product's`() {
        val text = """
            APPLE STORE
            12/04/2026
            Charger 19.00
            Laptop 1299.00 2 years warranty
            TOTAL 1318.00
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(listOf("Charger", "Laptop"), parsed.items.map { it.name })
        assertNull(parsed.items[0].warrantyMonths)
        assertEquals(24, parsed.items[1].warrantyMonths)
    }

    @Test
    fun `a column quantity is read and not merged into the price`() {
        val text = "SHOP\nHeadphones   1   199.00\nMilk   2   3.50\nTOTAL 202.00"
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(listOf("Headphones", "Milk"), parsed.items.map { it.name })
        assertEquals(listOf(1, 2), parsed.items.map { it.quantity })
        assertEquals(19900L, parsed.items[0].totalMinor)
        assertEquals(350L, parsed.items[1].totalMinor)
    }

    @Test
    fun `a model number is not a quantity`() {
        val text = "SHOP\nApple iPad 2   499.00\nTOTAL 499.00"
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(listOf("Apple iPad 2"), parsed.items.map { it.name })
        assertNull(parsed.items.single().quantity)
    }

    @Test
    fun `a quantity written before the name is read`() {
        val text = "SHOP\n3   Coffee Mug   12.00\nTOTAL 36.00"
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals("Coffee Mug", parsed.items.single().name)
        assertEquals(3, parsed.items.single().quantity)
    }

    @Test
    fun `a warranty word inside a product name is kept`() {
        val text = "SHOP\nExtended Warranty Plan 49.00\nTOTAL 49.00"
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(listOf("Extended Warranty Plan"), parsed.items.map { it.name })
    }

    @Test
    fun `a single line item and its duration leave the price intact`() {
        val text = "SHOP\nSofa 900.00 1.5 years warranty\nTOTAL 900.00"
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(90000L, parsed.items.single().totalMinor)
        assertEquals(18, parsed.items.single().warrantyMonths)
    }

    @Test
    fun `named warranty clauses in the footer reach only their own product`() {
        val text = """
            SHOP
            1/2/2026
            Laptop 1000.00
            Charger 50.00
            TOTAL 1050.00
            Warranty: Charger 6 months, Laptop 2 years
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(listOf("Laptop", "Charger"), parsed.items.map { it.name })
        assertEquals(24, parsed.items[0].warrantyMonths)
        assertEquals(6, parsed.items[1].warrantyMonths)
    }

    @Test
    fun `a quantity on its own line belongs to the product above it`() {
        val text = """
            SHOP
            Keyboard 250.00
            Qty: 2
            Mouse 49.00
            TOTAL 299.00
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(2, parsed.items[0].quantity)
        assertNull(parsed.items[1].quantity)
    }

    @Test
    fun `a quantity between the name line and its price line is kept`() {
        val text = "SHOP\nKeyboard\nQty: 2\n250.00\nTOTAL 250.00"
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals("Keyboard", parsed.items.single().name)
        assertEquals(2, parsed.items.single().quantity)
    }

    @Test
    fun `unit price and line total are read apart`() {
        val text = "SHOP\nMug 2 @ 6.00 12.00\nTOTAL 12.00"
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(2, parsed.items.single().quantity)
        assertEquals(600L, parsed.items.single().unitPriceMinor)
        assertEquals(1200L, parsed.items.single().totalMinor)
    }

    @Test
    fun `a single price marked per unit becomes quantity times unit`() {
        val text = "SHOP\nMug 2 @ 6.00\nTOTAL 12.00"
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(2, parsed.items.single().quantity)
        assertEquals(600L, parsed.items.single().unitPriceMinor)
        assertEquals(1200L, parsed.items.single().totalMinor)
    }

    @Test
    fun `a quantity written after the name is read`() {
        val text = "SHOP\nCoffee Mug x 2 12.00\nTOTAL 12.00"
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals("Coffee Mug", parsed.items.single().name)
        assertEquals(2, parsed.items.single().quantity)
    }

    @Test
    fun `financial labels on their own lines are never products`() {
        val text = """
            SHOP
            Monitor 200.00
            TOTAL
            216.00
            Cash 216.00
            Change 0.00
        """.trimIndent()
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(listOf("Monitor"), parsed.items.map { it.name })
    }

    @Test
    fun `a policy between the name line and its price line belongs to that product`() {
        val text = "SHOP\n12/26/2026\nLaptop\n2 years warranty\n1299.00\nTOTAL 1299.00"
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals("Laptop", parsed.items.single().name)
        assertEquals(24, parsed.items.single().warrantyMonths)
    }

    @Test
    fun `a quantity times unit mismatch is flagged not forced`() {
        val text = "SHOP\nMug 2 @ 6.00 13.00\nTOTAL 13.00"
        val parsed = ReceiptParser.parse(text, "USD")
        assertTrue(parsed.warnings.any { it.contains("does not add up") })
    }

    @Test
    fun `a model and a serial number stay with their own product`() {
        val text = "SHOP\nSamsung TV Model: UA55 S/N 12345 899.00\nRemote 19.00\nTOTAL 918.00"
        val parsed = ReceiptParser.parse(text, "USD")
        assertEquals(listOf("Samsung TV", "Remote"), parsed.items.map { it.name })
        assertEquals("UA55", parsed.items[0].modelNumber)
        assertEquals("12345", parsed.items[0].serialNumber)
        assertNull(parsed.items[1].modelNumber)
        assertNull(parsed.items[1].serialNumber)
    }

    @Test
    fun `a single named footer warranty is not spread to every product`() {
        val parsed = ReceiptParser.parse(
            """
                SHOP
                Date 01/02/2026
                Laptop 1000.00
                Charger 50.00
                TOTAL 1050.00
                Warranty: Laptop 2 years
            """.trimIndent(),
            "USD",
        )
        assertEquals(24, parsed.items[0].warrantyMonths)
        assertNull(parsed.items[1].warrantyMonths)
        assertNull(parsed.warrantyEnd)
    }

    @Test
    fun `a named footer return clause is not treated as the receipt policy`() {
        val parsed = ReceiptParser.parse(
            """
                SHOP
                Date 01/02/2026
                Jacket 90.00
                Boots 120.00
                TOTAL 210.00
                Jacket return within 14 days
            """.trimIndent(),
            "USD",
        )
        assertEquals(14, parsed.items[0].returnDays)
        assertNull(parsed.items[1].returnDays)
        assertNull(parsed.returnBy)
    }

    @Test
    fun `subtotal tax disagreement is shown for manual verification`() {
        val parsed = ReceiptParser.parse(
            """
                SHOP
                Subtotal 100.00
                Tax 20.00
                Total 120.09
            """.trimIndent(),
            "USD",
        )
        assertEquals(12009L, parsed.totalMinor)
        assertTrue(parsed.warnings.any { it.contains("Subtotal plus tax") })
    }

    @Test
    fun `an item split across name and price lines retains both lines as evidence`() {
        val parsed = ReceiptParser.parse(
            """
                SHOP
                Wireless Keyboard
                Qty: 2
                25.00
                TOTAL 50.00
            """.trimIndent(),
            "USD",
        )
        assertTrue(parsed.items.single().sourceLine.orEmpty().contains("Wireless Keyboard"))
        assertTrue(parsed.items.single().sourceLine.orEmpty().contains("25.00"))
    }

    @Test
    fun `unlabelled original and discounted amounts do not invent a unit price`() {
        val parsed = ReceiptParser.parse(
            """
                SHOP
                Widget 100.00 80.00
                TOTAL 80.00
            """.trimIndent(),
            "USD",
        )
        assertEquals(8000L, parsed.items.single().totalMinor)
        assertNull(parsed.items.single().unitPriceMinor)
        assertTrue(parsed.warnings.any { it.contains("multiple amounts") })
    }

    @Test
    fun `a quotation is flagged as not a completed purchase`() {
        val parsed = ReceiptParser.parse(
            """
                SHOP
                PROFORMA INVOICE
                Widget 10.00
                TOTAL 10.00
            """.trimIndent(),
            "USD",
        )
        assertTrue(parsed.warnings.any { it.contains("not a completed purchase") })
        assertEquals(1000L, parsed.items.single().totalMinor)
    }

    @Test
    fun `a delivery note is flagged but a plain receipt is not`() {
        val flagged = ReceiptParser.parse(
            "SHOP\nDelivery Note #482\nWidget 10.00\nTOTAL 10.00",
            "USD",
        )
        assertTrue(flagged.warnings.any { it.contains("delivery note") })
        val plain = ReceiptParser.parse("SHOP\nWidget 10.00\nTOTAL 10.00", "USD")
        assertTrue(plain.warnings.isEmpty())
    }

    @Test
    fun `a written count is a duration, never a policy subject`() {
        val parsed = ReceiptParser.parse(
            "TECH MART\n26/12/2026\nKeyboard 45.00\nTOTAL 45.00\nReturn within seven days.\nWarranty: one year.",
            "USD",
        )
        assertEquals(LocalDate.of(2027, 1, 2), parsed.returnBy)
        assertEquals(LocalDate.of(2027, 12, 26), parsed.warrantyEnd)
    }

    @Test
    fun `three distinct receipt products retain their own prices and protection windows`() {
        val parsed = ReceiptParser.parse(
            """
                ELECTRONICS AND HOME
                Date: 10/12/2026
                Smart Watch 250.00
                Warranty 2 years
                Return within 14 days
                Leather Wallet 80.00
                Warranty 6 months
                Running Shoes 120.00
                Exchange within 30 days
                Subtotal 450.00
                Tax 0.00
                TOTAL 450.00
                Cash 500.00
                Change 50.00
            """.trimIndent(),
            "USD",
        )

        assertEquals(
            listOf("Smart Watch", "Leather Wallet", "Running Shoes"),
            parsed.items.map { it.name },
        )
        assertEquals(listOf(25000L, 8000L, 12000L), parsed.items.map { it.totalMinor })
        assertEquals(listOf(24, 6, null), parsed.items.map { it.warrantyMonths })
        assertEquals(14, parsed.items[0].returnDays)
        assertNull(parsed.items[1].returnDays)
        assertEquals(30, parsed.items[2].exchangeDays)
        assertEquals(45000L, parsed.totalMinor)
    }

    @Test
    fun `a product name containing total is not mistaken for the receipt total`() {
        val parsed = ReceiptParser.parse(
            "SHOP\\nTotal Wireless Headphones 20.00\\nTOTAL 20.00",
            "USD",
        )
        assertEquals(listOf("Total Wireless Headphones"), parsed.items.map { it.name })
        assertEquals(2000L, parsed.totalMinor)
    }

    @Test
    fun `item extraction does not silently stop after thirty products`() {
        val rows = (1..35).joinToString("\n") { index ->
            "Device Model $index ${index}.00"
        }
        val parsed = ReceiptParser.parse("SHOP\n$rows\nTOTAL 630.00", "USD")
        assertEquals(35, parsed.items.size)
        assertEquals("Device Model 35", parsed.items.last().name)
    }

}


