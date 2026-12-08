package com.receiptsense.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.receiptsense.data.db.entity.BrandLexiconEntity
import com.receiptsense.data.db.entity.ProductLexiconEntity
import com.receiptsense.data.db.entity.SynonymLexiconEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OfflineLexiconDao {

    @Query("SELECT COUNT(*) FROM product_lexicon")
    suspend fun productCount(): Int

    @Query(
        """
        SELECT * FROM product_lexicon
        WHERE id IN (SELECT rowid FROM product_lexicon_fts WHERE product_lexicon_fts MATCH :matchQuery)
        LIMIT :limit
        """,
    )
    fun searchFts(matchQuery: String, limit: Int = 12): Flow<List<ProductLexiconEntity>>

    @Query(
        """
        SELECT * FROM product_lexicon
        WHERE normalizedName LIKE :prefix || '%'
        ORDER BY LENGTH(normalizedName) ASC
        LIMIT :limit
        """,
    )
    suspend fun suggestByPrefix(prefix: String, limit: Int = 8): List<ProductLexiconEntity>

    @Query("SELECT * FROM product_lexicon WHERE category = :category ORDER BY name ASC LIMIT :limit")
    fun observeByCategory(category: String, limit: Int = 50): Flow<List<ProductLexiconEntity>>

    @Query("SELECT * FROM brand_lexicon WHERE normalizedName = :normalized LIMIT 1")
    suspend fun findBrand(normalized: String): BrandLexiconEntity?

    @Query("SELECT * FROM synonym_lexicon WHERE abbreviation = :abbr LIMIT 1")
    suspend fun findSynonym(abbr: String): SynonymLexiconEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProducts(items: List<ProductLexiconEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBrands(items: List<BrandLexiconEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSynonyms(items: List<SynonymLexiconEntity>)
}
