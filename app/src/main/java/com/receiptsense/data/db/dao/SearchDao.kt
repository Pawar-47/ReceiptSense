package com.receiptsense.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import com.receiptsense.data.db.entity.PurchaseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchDao {

    /**
     * Full-text search over merchant, product, notes, serial, order number, item names
     * and OCR text. Callers pass a user-typed phrase; [buildMatchQuery] turns it into a
     * safe FTS expression.
     */
    @Query(
        """
        SELECT * FROM purchases
        WHERE id IN (SELECT rowid FROM purchases_fts WHERE purchases_fts MATCH :matchQuery)
        ORDER BY purchaseDate DESC, id DESC
        """,
    )
    fun search(matchQuery: String): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE totalAmountMinor = :amountMinor ORDER BY purchaseDate DESC")
    fun findByExactAmount(amountMinor: Long): Flow<List<PurchaseEntity>>
}
