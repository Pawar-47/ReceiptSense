package com.receiptsense.domain.intelligence

import java.util.Locale

/**
 * In-memory fast index of the bundled offline reference catalog (`offline_catalog.tsv`).
 * Available synchronously to both pure-Kotlin OCR heuristics and UI/Repository autocomplete
 * without network calls or Android Context requirements.
 */
object OfflineCatalog {

    data class CatalogProduct(
        val name: String,
        val normalizedName: String,
        val category: String,
        val subcategory: String,
        val defaultWarrantyMonths: Int,
        val defaultReturnDays: Int,
    )

    data class CatalogBrand(
        val name: String,
        val normalizedName: String,
        val defaultCategory: String,
    )

    data class CatalogData(
        val products: List<CatalogProduct>,
        val productByLower: Map<String, CatalogProduct>,
        val tokenToProducts: Map<String, List<CatalogProduct>>,
        val brands: List<CatalogBrand>,
        val brandByLower: Map<String, CatalogBrand>,
        val synonyms: Map<String, String>,
    )

    val data: CatalogData by lazy { loadCatalog() }

    val products: List<CatalogProduct> get() = data.products
    val brands: List<CatalogBrand> get() = data.brands
    val synonyms: Map<String, String> get() = data.synonyms

    fun suggestProducts(query: String, limit: Int = 8): List<CatalogProduct> {
        val clean = normalizeText(query)
        if (clean.length < 2) return emptyList()
        val expanded = expandAbbreviations(clean)
        val tokens = expanded.split(' ').filter { it.length >= 2 }

        val candidates = LinkedHashMap<String, Pair<CatalogProduct, Int>>()

        data.productByLower[expanded]?.let { exact ->
            candidates[exact.normalizedName] = exact to 1000
        }

        // Prefix hits on full product list (fast ~4k linear scan only when typing)
        for (product in data.products) {
            if (candidates.size >= limit * 4) break
            when {
                product.normalizedName.startsWith(expanded) ->
                    candidates.putIfAbsent(product.normalizedName, product to 500 - product.normalizedName.length)
                tokens.all { tok -> product.normalizedName.contains(tok) } ->
                    candidates.putIfAbsent(product.normalizedName, product to 250 - product.normalizedName.length)
            }
        }

        if (candidates.size < limit && tokens.isNotEmpty()) {
            for (token in tokens) {
                val indexed = data.tokenToProducts[token].orEmpty()
                for (product in indexed) {
                    val overlap = tokens.count { product.normalizedName.contains(it) }
                    val score = overlap * 100 - product.normalizedName.length
                    val prev = candidates[product.normalizedName]?.second ?: Int.MIN_VALUE
                    if (score > prev) candidates[product.normalizedName] = product to score
                }
            }
        }

        return candidates.values
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    fun findBrandInText(text: String): CatalogBrand? {
        val lower = normalizeText(text)
        if (lower.isBlank()) return null
        val words = lower.split(' ').filter { it.isNotBlank() }
        // Check 2-word then 1-word brand matches
        for (i in 0 until words.size - 1) {
            val pair = "${words[i]} ${words[i + 1]}"
            data.brandByLower[pair]?.let { return it }
        }
        for (word in words) {
            data.brandByLower[word]?.let { return it }
        }
        return null
    }

    fun expandAbbreviations(normalizedText: String): String {
        val tokens = normalizedText.split(' ').filter { it.isNotBlank() }
        if (tokens.isEmpty()) return normalizedText
        return tokens.joinToString(" ") { token ->
            data.synonyms[token] ?: token
        }
    }

    fun normalizeText(raw: String): String =
        raw.lowercase(Locale.ROOT)
            .replace(Regex("""[^\p{L}\p{N}\s\-+/]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun loadCatalog(): CatalogData {
        val productList = ArrayList<CatalogProduct>(4200)
        val productMap = HashMap<String, CatalogProduct>(4200)
        val tokenMap = HashMap<String, MutableList<CatalogProduct>>(2048)
        val brandList = ArrayList<CatalogBrand>(256)
        val brandMap = HashMap<String, CatalogBrand>(256)
        val synonymMap = HashMap<String, String>(160)

        val stream = OfflineCatalog::class.java.classLoader?.getResourceAsStream("offline_catalog.tsv")
            ?: OfflineCatalog::class.java.getResourceAsStream("/offline_catalog.tsv")

        if (stream != null) {
            stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { rawLine ->
                    if (rawLine.isBlank()) return@forEach
                    val parts = rawLine.split('\t')
                    when (parts.firstOrNull()) {
                        "P" -> if (parts.size >= 6) {
                            val name = parts[1].trim()
                            val norm = normalizeText(name)
                            val cat = parts[2].trim()
                            val sub = parts[3].trim()
                            val wMonths = parts[4].trim().toIntOrNull() ?: 0
                            val rDays = parts[5].trim().toIntOrNull() ?: 30
                            val entry = CatalogProduct(name, norm, cat, sub, wMonths, rDays)
                            productList.add(entry)
                            productMap.putIfAbsent(norm, entry)
                            norm.split(' ').forEach { tok ->
                                if (tok.length >= 2) {
                                    tokenMap.getOrPut(tok) { ArrayList(4) }.add(entry)
                                }
                            }
                        }
                        "B" -> if (parts.size >= 3) {
                            val name = parts[1].trim()
                            val norm = normalizeText(name)
                            val cat = parts[2].trim()
                            val brand = CatalogBrand(name, norm, cat)
                            brandList.add(brand)
                            brandMap.putIfAbsent(norm, brand)
                        }
                        "S" -> if (parts.size >= 3) {
                            synonymMap[normalizeText(parts[1])] = normalizeText(parts[2])
                        }
                    }
                }
            }
        }

        return CatalogData(
            products = productList,
            productByLower = productMap,
            tokenToProducts = tokenMap,
            brands = brandList,
            brandByLower = brandMap,
            synonyms = synonymMap,
        )
    }
}
