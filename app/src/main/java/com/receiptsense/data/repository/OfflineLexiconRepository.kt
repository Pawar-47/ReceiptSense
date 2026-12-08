package com.receiptsense.data.repository

import com.receiptsense.data.db.dao.OfflineLexiconDao
import com.receiptsense.data.db.entity.BrandLexiconEntity
import com.receiptsense.data.db.entity.ProductLexiconEntity
import com.receiptsense.data.db.entity.SynonymLexiconEntity
import com.receiptsense.domain.intelligence.OfflineCatalog
import com.receiptsense.domain.intelligence.OfflineClassifier
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Coordinates the offline product, brand, and synonym Room tables with the bundled catalog
 * for instant, zero-network classification and form autocomplete.
 */
@Singleton
class OfflineLexiconRepository @Inject constructor(
    private val dao: OfflineLexiconDao,
) {
    private val seedMutex = Mutex()
    @Volatile
    private var seeded = false

    suspend fun ensureSeeded() {
        if (seeded) return
        withContext(Dispatchers.IO) {
            seedMutex.withLock {
                if (seeded) return@withLock
                if (dao.productCount() == 0) {
                    val catalog = OfflineCatalog.data
                    catalog.products
                        .map {
                            ProductLexiconEntity(
                                name = it.name,
                                normalizedName = it.normalizedName,
                                category = it.category,
                                subcategory = it.subcategory,
                                defaultWarrantyMonths = it.defaultWarrantyMonths,
                                defaultReturnDays = it.defaultReturnDays,
                            )
                        }
                        .chunked(500)
                        .forEach { batch -> dao.insertProducts(batch) }

                    dao.insertBrands(
                        catalog.brands.map {
                            BrandLexiconEntity(
                                name = it.name,
                                normalizedName = it.normalizedName,
                                defaultCategory = it.defaultCategory,
                            )
                        },
                    )
                    dao.insertSynonyms(
                        catalog.synonyms.map { (abbr, expansion) ->
                            SynonymLexiconEntity(abbreviation = abbr, expansion = expansion)
                        },
                    )
                }
                seeded = true
            }
        }
    }

    suspend fun suggestProducts(query: String, limit: Int = 8): List<OfflineCatalog.CatalogProduct> =
        withContext(Dispatchers.Default) {
            val clean = OfflineCatalog.normalizeText(query)
            if (clean.length < 2) return@withContext emptyList()
            ensureSeeded()
            val dbMatches = dao.suggestByPrefix(clean, limit)
            if (dbMatches.size >= limit) {
                return@withContext dbMatches.map {
                    OfflineCatalog.CatalogProduct(
                        name = it.name,
                        normalizedName = it.normalizedName,
                        category = it.category,
                        subcategory = it.subcategory,
                        defaultWarrantyMonths = it.defaultWarrantyMonths,
                        defaultReturnDays = it.defaultReturnDays,
                    )
                }
            }
            OfflineCatalog.suggestProducts(query, limit)
        }

    fun searchCatalog(query: String, limit: Int = 12): Flow<List<ProductLexiconEntity>> {
        val tokens = OfflineCatalog.normalizeText(query)
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { "${it}*" }
        return dao.searchFts(tokens.ifBlank { "\"\"" }, limit)
    }

    fun classifyProduct(
        productName: String,
        merchantName: String = "",
    ): OfflineClassifier.ClassificationResult =
        OfflineClassifier.classifyProduct(productName, merchantName)

    fun classifyReceipt(
        productTitle: String?,
        itemNames: List<String>,
        merchantName: String?,
    ): OfflineClassifier.ClassificationResult =
        OfflineClassifier.classifyReceipt(productTitle, itemNames, merchantName)
}
