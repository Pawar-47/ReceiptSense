package com.receiptsense.domain.intelligence

/**
 * Deterministic 100%-offline classifier mapping product names, multi-item receipt lines,
 * and merchant names into canonical ReceiptSense categories, subcategories, and default
 * warranty / return expectations.
 */
object OfflineClassifier {

    data class ClassificationResult(
        val category: String,
        val subcategory: String? = null,
        val matchedProduct: String? = null,
        val matchedBrand: String? = null,
        val suggestedWarrantyMonths: Int? = null,
        val suggestedReturnDays: Int? = null,
        val confidence: Float = 0f,
    )

    fun classifyProduct(
        productName: String,
        merchantName: String = "",
    ): ClassificationResult {
        val clean = OfflineCatalog.normalizeText(productName)
        val expanded = OfflineCatalog.expandAbbreviations(clean)
        val brand = OfflineCatalog.findBrandInText(productName)

        if (clean.isNotBlank()) {
            // 1. Direct normalized lookup (exact product name)
            OfflineCatalog.data.productByLower[expanded]?.let { exact ->
                return ClassificationResult(
                    category = categoryFor(exact.category, exact.subcategory),
                    subcategory = exact.subcategory,
                    matchedProduct = exact.name,
                    matchedBrand = brand?.name,
                    suggestedWarrantyMonths = exact.defaultWarrantyMonths.takeIf { it > 0 },
                    suggestedReturnDays = exact.defaultReturnDays.takeIf { it > 0 },
                    confidence = 0.96f,
                )
            }

            // 2. Sliding 2-word then 1-word phrase match inside a longer product title
            val words = expanded.split(' ').filter { it.length >= 2 }
            for (i in 0 until words.size - 1) {
                val bigram = "${words[i]} ${words[i + 1]}"
                OfflineCatalog.data.productByLower[bigram]?.let { hit ->
                    return ClassificationResult(
                        category = categoryFor(hit.category, hit.subcategory),
                        subcategory = hit.subcategory,
                        matchedProduct = hit.name,
                        matchedBrand = brand?.name,
                        suggestedWarrantyMonths = hit.defaultWarrantyMonths.takeIf { it > 0 },
                        suggestedReturnDays = hit.defaultReturnDays.takeIf { it > 0 },
                        confidence = 0.90f,
                    )
                }
            }

            // 3. Single token noun matches (right-to-left because English head nouns sit at the end)
            for (word in words.asReversed()) {
                OfflineCatalog.data.productByLower[word]?.let { hit ->
                    return ClassificationResult(
                        category = categoryFor(hit.category, hit.subcategory),
                        subcategory = hit.subcategory,
                        matchedProduct = hit.name,
                        matchedBrand = brand?.name,
                        suggestedWarrantyMonths = hit.defaultWarrantyMonths.takeIf { it > 0 },
                        suggestedReturnDays = hit.defaultReturnDays.takeIf { it > 0 },
                        confidence = 0.80f,
                    )
                }
            }

            // 4. Token bag overlap against catalog entries
            val bestOverlap = OfflineCatalog.suggestProducts(expanded, limit = 1).firstOrNull()
            if (bestOverlap != null) {
                val hitTokens = bestOverlap.normalizedName.split(' ').toSet()
                val queryTokens = words.toSet()
                val shared = hitTokens.intersect(queryTokens).size
                if (shared > 0 && shared >= minOf(hitTokens.size, queryTokens.size)) {
                    return ClassificationResult(
                        category = categoryFor(bestOverlap.category, bestOverlap.subcategory),
                        subcategory = bestOverlap.subcategory,
                        matchedProduct = bestOverlap.name,
                        matchedBrand = brand?.name,
                        suggestedWarrantyMonths = bestOverlap.defaultWarrantyMonths.takeIf { it > 0 },
                        suggestedReturnDays = bestOverlap.defaultReturnDays.takeIf { it > 0 },
                        confidence = 0.72f,
                    )
                }
            }
        }

        // 5. Fallback to brand default category
        if (brand != null) {
            return ClassificationResult(
                category = canonicalizeCategory(brand.defaultCategory),
                matchedBrand = brand.name,
                confidence = 0.60f,
            )
        }

        // 6. A name no product explains is not given the shop's category: each product is its
        // own record, and one shop sells many kinds of thing.
        return ClassificationResult(category = "Other", confidence = 0.1f)
    }

    /** Classifies an entire receipt by aggregating item votes plus title/merchant cues. */
    fun classifyReceipt(
        productTitle: String?,
        itemNames: List<String>,
        merchantName: String?,
    ): ClassificationResult {
        val inputs = buildList {
            if (!productTitle.isNullOrBlank()) add(productTitle)
            addAll(itemNames)
        }.distinct()

        if (inputs.isEmpty()) {
            return classifyProduct("", merchantName.orEmpty())
        }

        val votes = HashMap<String, Float>()
        var bestResult: ClassificationResult? = null
        inputs.forEachIndexed { index, name ->
            val res = classifyProduct(name)
            if (res.category != "Other" || bestResult == null) {
                if (res.confidence > (bestResult?.confidence ?: 0f)) {
                    bestResult = res
                }
            }
            val weight = if (index == 0) 1.25f else 1.0f
            if (res.category != "Other") {
                votes[res.category] = (votes[res.category] ?: 0f) + res.confidence * weight
            }
        }

        val winner = votes.maxByOrNull { it.value }?.key
        return if (winner != null) {
            val matching = bestResult?.takeIf { it.category == winner }
            ClassificationResult(
                category = winner,
                subcategory = matching?.subcategory,
                matchedProduct = matching?.matchedProduct,
                matchedBrand = matching?.matchedBrand,
                suggestedWarrantyMonths = matching?.suggestedWarrantyMonths,
                suggestedReturnDays = matching?.suggestedReturnDays,
                confidence = matching?.confidence ?: 0.75f,
            )
        } else {
            // Nothing on the receipt is a known product: the shop itself is the only hint left.
            merchantHint(merchantName)?.let { hint ->
                return ClassificationResult(category = hint, confidence = 0.55f)
            }
            classifyProduct(inputs.first())
        }
    }

    private fun merchantHint(merchantName: String?): String? {
        val normMerchant = OfflineCatalog.normalizeText(merchantName.orEmpty())
        if (normMerchant.isBlank()) return null
        return OfflineDictionaries.merchantCategoryHints.entries
            .firstOrNull { (key, _) -> normMerchant.contains(key) }
            ?.let { (_, category) -> canonicalizeCategory(category) }
    }

    fun isKnownProductLine(line: String): Boolean {
        val clean = OfflineCatalog.normalizeText(line)
        if (clean.length < 2) return false
        val expanded = OfflineCatalog.expandAbbreviations(clean)
        if (OfflineCatalog.data.productByLower.containsKey(expanded)) return true
        val tokens = expanded.split(' ').filter { it.length >= 2 }
        return tokens.any { tok ->
            OfflineCatalog.data.productByLower.containsKey(tok) ||
                OfflineCatalog.data.brandByLower.containsKey(tok)
        }
    }

    /**
     * A catalog entry's category, with the kitchen part of Home Appliances (cookers, blenders,
     * coffee makers) reported as Kitchen Appliances.
     */
    private fun categoryFor(category: String, subcategory: String?): String {
        val base = canonicalizeCategory(category)
        val kitchen = base == "Home Appliances" &&
            subcategory != null &&
            (subcategory.startsWith("Kitchen") || subcategory == "Coffee & Tea")
        return if (kitchen) "Kitchen Appliances" else base
    }

    fun canonicalizeCategory(raw: String): String {
        val lower = raw.trim().lowercase()
        return OfflineDictionaries.legacyCategoryAliases[lower] ?: raw
    }
}
