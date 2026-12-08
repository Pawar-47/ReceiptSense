package com.receiptsense.domain.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineClassifierTest {

    @Test
    fun `bundled offline catalog meets large coverage requirements`() {
        val products = OfflineCatalog.products
        val brands = OfflineCatalog.brands
        val synonyms = OfflineCatalog.synonyms

        assertTrue("Expected at least 2500 catalog products, got ${products.size}", products.size >= 2500)
        assertTrue("Expected at least 150 brands, got ${brands.size}", brands.size >= 150)
        assertTrue("Expected at least 80 abbreviations/synonyms, got ${synonyms.size}", synonyms.size >= 80)

        val singleOrTwoWord = products.count { it.name.trim().split(Regex("\\s+")).size <= 2 }
        assertTrue("Expected predominantly 1-2 word entries, got $singleOrTwoWord / ${products.size}", singleOrTwoWord >= 2500)

        val representedCategories = products.map { it.category }.toSet()
        assertTrue("Expected at least 12 categories, got ${representedCategories.size}", representedCategories.size >= 12)
    }

    @Test
    fun `abbreviation expansion and prefix autocomplete work offline`() {
        assertEquals("earbuds", OfflineCatalog.expandAbbreviations("tws"))
        assertEquals("solid state drive", OfflineCatalog.expandAbbreviations("ssd"))

        val laptopSuggestions = OfflineCatalog.suggestProducts("lap", limit = 6)
        assertTrue(laptopSuggestions.any { it.name.contains("Laptop", ignoreCase = true) })

        val twsSuggestions = OfflineCatalog.suggestProducts("tws", limit = 6)
        assertTrue(twsSuggestions.isNotEmpty())
    }

    @Test
    fun `classifier resolves products, brands, and receipts deterministically`() {
        val fridge = OfflineClassifier.classifyProduct("Samsung Refrigerator", "Best Buy")
        assertEquals("Kitchen Appliances", fridge.category)
        assertEquals("Samsung", fridge.matchedBrand)

        val phone = OfflineClassifier.classifyProduct("iPhone Charger", "Apple Store")
        assertEquals("Mobile Phones & Accessories", phone.category)
        assertNotNull(phone.suggestedReturnDays)

        val receipt = OfflineClassifier.classifyReceipt(
            productTitle = "Mechanical Keyboard",
            itemNames = listOf("Mechanical Keyboard", "Gaming Mouse"),
            merchantName = "Micro Center",
        )
        assertEquals("Computer Hardware", receipt.category)
    }

    @Test
    fun `kitchen products are their own category`() {
        assertEquals("Kitchen Appliances", OfflineClassifier.classifyProduct("Microwave").category)
        assertEquals("Kitchen Appliances", OfflineClassifier.classifyProduct("Espresso Machine").category)
        assertEquals("Home Appliances", OfflineClassifier.classifyProduct("Washing Machine").category)
    }

    @Test
    fun `a shop does not decide the category of an unknown product`() {
        assertEquals("Other", OfflineClassifier.classifyProduct("Zzzqqq", "Apple Store").category)
        // The shop is only a hint when nothing on the receipt is a known product.
        assertEquals(
            "Mobile Phones & Accessories",
            OfflineClassifier.classifyReceipt(
                productTitle = "Zzzqqq",
                itemNames = listOf("Zzzqqq"),
                merchantName = "Apple Store",
            ).category,
        )
    }

    @Test
    fun `legacy category aliases canonicalize cleanly`() {
        assertEquals("Home Appliances", OfflineClassifier.canonicalizeCategory("Home & Kitchen"))
        assertEquals("Clothing & Accessories", OfflineClassifier.canonicalizeCategory("Apparel"))
        assertEquals("Tools & Equipment", OfflineClassifier.canonicalizeCategory("Tools & Garden"))
        assertEquals("Automotive", OfflineClassifier.canonicalizeCategory("Vehicles"))
    }
}
