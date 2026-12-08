package com.receiptsense.domain.intelligence

/**
 * Offline linguistic & formatting dictionaries used by receipt parsing, normalization,
 * and domain classification without any network dependency.
 */
object OfflineDictionaries {

    data class CategorySpec(
        val name: String,
        val iconKey: String,
        val colorHex: String,
        val sortOrder: Int,
    )

    val canonicalCategories: List<CategorySpec> = listOf(
        CategorySpec("Electronics", "devices", "#0D6EFD", 0),
        CategorySpec("Mobile Phones & Accessories", "smartphone", "#2563EB", 1),
        CategorySpec("Computer Hardware", "computer", "#4F46E5", 2),
        CategorySpec("Home Appliances", "kitchen", "#0891B2", 3),
        CategorySpec("Kitchen Appliances", "kitchen", "#0E7490", 4),
        CategorySpec("Furniture", "weekend", "#7C3AED", 5),
        CategorySpec("Clothing & Accessories", "checkroom", "#D97706", 6),
        CategorySpec("Groceries", "shopping_basket", "#059669", 7),
        CategorySpec("Automotive", "directions_car", "#3B82F6", 8),
        CategorySpec("Tools & Equipment", "handyman", "#10B981", 9),
        CategorySpec("Health & Beauty", "spa", "#DB2777", 10),
        CategorySpec("Sports & Outdoors", "fitness_center", "#EA580C", 11),
        CategorySpec("Office & Stationery", "edit", "#6366F1", 12),
        CategorySpec("Other", "category", "#64748B", 13),
    )

    /** Maps legacy category names stored in older vaults to canonical names. */
    val legacyCategoryAliases: Map<String, String> = mapOf(
        "home & kitchen" to "Home Appliances",
        "apparel" to "Clothing & Accessories",
        "tools & garden" to "Tools & Equipment",
        "vehicles" to "Automotive",
    )

    /** Written number words used in warranty / return / exchange policy clauses. */
    val numberWords: Map<String, Int> = mapOf(
        "zero" to 0,
        "one" to 1, "a" to 1, "an" to 1, "single" to 1,
        "two" to 2, "couple" to 2,
        "three" to 3,
        "four" to 4,
        "five" to 5,
        "six" to 6,
        "seven" to 7,
        "eight" to 8,
        "nine" to 9,
        "ten" to 10,
        "eleven" to 11,
        "twelve" to 12,
        "thirteen" to 13,
        "fourteen" to 14,
        "fifteen" to 15,
        "sixteen" to 16,
        "seventeen" to 17,
        "eighteen" to 18,
        "nineteen" to 19,
        "twenty" to 20,
        "twenty-one" to 21, "twenty one" to 21,
        "twenty-eight" to 28, "twenty eight" to 28,
        "thirty" to 30,
        "forty" to 40,
        "forty-five" to 45, "forty five" to 45,
        "fifty" to 50,
        "sixty" to 60,
        "ninety" to 90,
        "hundred" to 100,
    )

    /** Currency glyphs & text prefixes ordered longest-first to avoid partial matches. */
    val currencyMarkers: List<Pair<String, String>> = listOf(
        "US$" to "USD",
        "CA$" to "CAD",
        "AU$" to "AUD",
        "NT$" to "TWD",
        "HK$" to "HKD",
        "SG$" to "SGD",
        "S$" to "SGD",
        "A$" to "AUD",
        "C$" to "CAD",
        "NZ$" to "NZD",
        "R$" to "BRL",
        "Rs." to "PKR",
        "Rs" to "PKR",
        "CHF" to "CHF",
        "AED" to "AED",
        "SAR" to "SAR",
        "QAR" to "QAR",
        "KWD" to "KWD",
        "PKR" to "PKR",
        "INR" to "INR",
        "LKR" to "LKR",
        "BDT" to "BDT",
        "$" to "USD",
        "₨" to "PKR",
        "€" to "EUR",
        "£" to "GBP",
        "₹" to "INR",
        "¥" to "JPY",
        "₩" to "KRW",
        "₽" to "RUB",
        "₺" to "TRY",
        "₪" to "ILS",
        "฿" to "THB",
        "₱" to "PHP",
        "₦" to "NGN",
        "₴" to "UAH",
        "₸" to "KZT",
        "₫" to "VND",
    )

    val monthFirstCurrencies: Set<String> = setOf("USD")

    /** Currencies that print a bare "$" on their receipts; a "$" reads as the device's own one. */
    val dollarCurrencies: Set<String> = setOf("USD", "CAD", "AUD", "NZD", "SGD", "HKD", "TWD", "MXN")

    /** Currencies that print "Rs" or "₨"; a bare "Rs" reads as the device's own rupee unless it is PKR. */
    val rupeeCurrencies: Set<String> = setOf("PKR", "INR", "LKR", "NPR", "MUR")

    val noReturnPhrases: List<String> = listOf(
        "no returns", "no return", "non-returnable", "non returnable",
        "non-refundable", "non refundable", "final sale", "no refund",
    )

    val exchangeOnlyPhrases: List<String> = listOf(
        "exchange only", "only exchange", "replacement only",
    )

    val warrantyTerms: List<String> = listOf(
        "warranty", "guarantee", "garantie", "garantia", "wty", "manufacturer warranty",
        "limited warranty", "extended warranty", "protection plan", "coverage", "covered for",
    )

    val returnTerms: List<String> = listOf(
        "return", "returns", "returnable", "return policy", "return period", "return window",
        "return within", "return by", "return deadline", "refund", "money back", "store credit",
    )

    val exchangeTerms: List<String> = listOf(
        "exchange", "exchanges", "exchangeable", "exchange within", "exchange period",
        "return or exchange", "exchange or return", "swap within", "replacement within",
    )

    val merchantCategoryHints: Map<String, String> = mapOf(
        "apple store" to "Mobile Phones & Accessories",
        "apple" to "Mobile Phones & Accessories",
        "samsung" to "Electronics",
        "best buy" to "Electronics",
        "currys" to "Electronics",
        "croma" to "Electronics",
        "micro center" to "Computer Hardware",
        "newegg" to "Computer Hardware",
        "b&h" to "Electronics",
        "bh photo" to "Electronics",
        "ikea" to "Furniture",
        "ashley" to "Furniture",
        "wayfair" to "Furniture",
        "home depot" to "Tools & Equipment",
        "lowes" to "Tools & Equipment",
        "lowe's" to "Tools & Equipment",
        "harbor freight" to "Tools & Equipment",
        "autozone" to "Automotive",
        "o'reilly" to "Automotive",
        "advance auto" to "Automotive",
        "halfords" to "Automotive",
        "sephora" to "Health & Beauty",
        "ulta" to "Health & Beauty",
        "walgreens" to "Health & Beauty",
        "cvs" to "Health & Beauty",
        "boots" to "Health & Beauty",
        "nike" to "Clothing & Accessories",
        "adidas" to "Clothing & Accessories",
        "zara" to "Clothing & Accessories",
        "uniqlo" to "Clothing & Accessories",
        "h&m" to "Clothing & Accessories",
        "gap" to "Clothing & Accessories",
        "nordstrom" to "Clothing & Accessories",
        "whole foods" to "Groceries",
        "trader joe" to "Groceries",
        "kroger" to "Groceries",
        "safeway" to "Groceries",
        "aldi" to "Groceries",
        "lidl" to "Groceries",
        "tesco" to "Groceries",
        "carrefour" to "Groceries",
        "decathlon" to "Sports & Outdoors",
        "rei" to "Sports & Outdoors",
        "dick's sporting" to "Sports & Outdoors",
        "staples" to "Office & Stationery",
        "office depot" to "Office & Stationery",
    )
}
