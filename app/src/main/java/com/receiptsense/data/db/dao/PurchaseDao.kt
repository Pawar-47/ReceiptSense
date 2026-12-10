package com.receiptsense.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.receiptsense.data.db.entity.ActivityEventEntity
import com.receiptsense.data.db.entity.AttachmentEntity
import com.receiptsense.data.db.entity.MerchantEntity
import com.receiptsense.data.db.entity.PurchaseEntity
import com.receiptsense.data.db.entity.PurchaseFull
import com.receiptsense.data.db.entity.PurchaseItemEntity
import com.receiptsense.data.db.entity.PurchaseWithItems
import com.receiptsense.data.db.entity.ReceiptDocumentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PurchaseDao {

    @Query("SELECT * FROM purchases WHERE isArchived = 0 ORDER BY purchaseDate DESC, id DESC")
    fun observeActive(): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases ORDER BY purchaseDate DESC, id DESC")
    fun observeAll(): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE isArchived = 1 ORDER BY purchaseDate DESC, id DESC")
    fun observeArchived(): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE id = :id")
    fun observeById(id: Long): Flow<PurchaseEntity?>

    @Query("SELECT * FROM purchases WHERE id = :id")
    suspend fun getById(id: Long): PurchaseEntity?

    @Transaction
    @Query("SELECT * FROM purchases WHERE id = :id")
    fun observeFull(id: Long): Flow<PurchaseFull?>

    @Transaction
    @Query("SELECT * FROM purchases WHERE id = :id")
    suspend fun getFull(id: Long): PurchaseFull?

    @Query("SELECT COUNT(*) FROM purchases")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM purchases")
    suspend fun count(): Int

    @Query("SELECT COALESCE(SUM(totalAmountMinor), 0) FROM purchases WHERE isArchived = 0")
    fun observeProtectedValueMinor(): Flow<Long>

    @Query("SELECT * FROM purchases WHERE isArchived = 0 ORDER BY updatedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<PurchaseEntity>>

    // One receipt is one purchase, whatever it contains: these keep its products with it.

    @Transaction
    @Query("SELECT * FROM purchases WHERE isArchived = 0 ORDER BY purchaseDate DESC, id DESC")
    fun observeActiveWithItems(): Flow<List<PurchaseWithItems>>

    @Transaction
    @Query("SELECT * FROM purchases WHERE isArchived = 0 ORDER BY updatedAt DESC LIMIT :limit")
    fun observeRecentWithItems(limit: Int): Flow<List<PurchaseWithItems>>

    /**
     * The list screen needs each purchase with its next return window, its furthest warranty
     * end and how many claims are open. Done in one query so the list stays a single flow.
     */
    @Query(
        """
        SELECT p.*,
            (SELECT MIN(d.dueDate) FROM deadlines d
                WHERE d.purchaseId = p.id AND d.status = :activeStatus AND d.type = :returnType) AS nextReturnDue,
            (SELECT MAX(w.endDate) FROM warranties w WHERE w.purchaseId = p.id) AS warrantyEnd,
            (SELECT COUNT(*) FROM claims c WHERE c.purchaseId = p.id AND c.status IN (:openStatuses)) AS openClaims,
            (SELECT COUNT(*) FROM purchase_items i WHERE i.purchaseId = p.id) AS itemCount,
            (SELECT GROUP_CONCAT(i.name, ', ') FROM purchase_items i WHERE i.purchaseId = p.id) AS itemNames
        FROM purchases p
        WHERE p.isArchived = 0
        ORDER BY p.purchaseDate DESC, p.id DESC
        """,
    )
    fun observeSummaries(
        activeStatus: String,
        returnType: String,
        openStatuses: List<String>,
    ): Flow<List<com.receiptsense.data.db.model.PurchaseSummary>>

    @Query(
        """
        SELECT p.*,
            (SELECT MIN(d.dueDate) FROM deadlines d
                WHERE d.purchaseId = p.id AND d.status = :activeStatus AND d.type = :returnType) AS nextReturnDue,
            (SELECT MAX(w.endDate) FROM warranties w WHERE w.purchaseId = p.id) AS warrantyEnd,
            (SELECT COUNT(*) FROM claims c WHERE c.purchaseId = p.id AND c.status IN (:openStatuses)) AS openClaims,
            (SELECT COUNT(*) FROM purchase_items i WHERE i.purchaseId = p.id) AS itemCount,
            (SELECT GROUP_CONCAT(i.name, ', ') FROM purchase_items i WHERE i.purchaseId = p.id) AS itemNames
        FROM purchases p
        ORDER BY p.purchaseDate DESC, p.id DESC
        """,
    )
    fun observeAllSummaries(
        activeStatus: String,
        returnType: String,
        openStatuses: List<String>,
    ): Flow<List<com.receiptsense.data.db.model.PurchaseSummary>>

    @Insert
    suspend fun insert(purchase: PurchaseEntity): Long

    @Update
    suspend fun update(purchase: PurchaseEntity)

    @Delete
    suspend fun delete(purchase: PurchaseEntity)

    @Query("DELETE FROM purchases WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM purchases")
    suspend fun getAll(): List<PurchaseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(purchases: List<PurchaseEntity>)

    // Items

    @Insert
    suspend fun insertItems(items: List<PurchaseItemEntity>)

    @Insert
    suspend fun insertItem(item: PurchaseItemEntity): Long

    @Update
    suspend fun updateItems(items: List<PurchaseItemEntity>)

    @Query("DELETE FROM purchase_items WHERE purchaseId = :purchaseId")
    suspend fun deleteItemsFor(purchaseId: Long)

    @Query("DELETE FROM purchase_items WHERE purchaseId = :purchaseId AND id NOT IN (:keepIds)")
    suspend fun deleteItemsNotIn(purchaseId: Long, keepIds: List<Long>)

    // Item protections are not FK-cascaded, so explicitly clean them up when a product is removed.
    @Query("DELETE FROM deadlines WHERE purchaseItemId IN (:itemIds)")
    suspend fun deleteDeadlinesForItems(itemIds: List<Long>)

    @Query("DELETE FROM warranties WHERE purchaseItemId IN (:itemIds)")
    suspend fun deleteWarrantiesForItems(itemIds: List<Long>)

    // Keep claim history, but detach it from a product that no longer exists.
    @Query("UPDATE claims SET purchaseItemId = NULL WHERE purchaseItemId IN (:itemIds)")
    suspend fun detachClaimsFromItems(itemIds: List<Long>)

    @Query("SELECT * FROM purchase_items WHERE purchaseId = :purchaseId ORDER BY position")
    fun observeItems(purchaseId: Long): Flow<List<PurchaseItemEntity>>

    @Query("SELECT * FROM purchase_items WHERE purchaseId = :purchaseId ORDER BY position")
    suspend fun getItemsFor(purchaseId: Long): List<PurchaseItemEntity>

    @Query("SELECT * FROM purchase_items")
    suspend fun getAllItems(): List<PurchaseItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllItems(items: List<PurchaseItemEntity>)

    // Receipt pages

    @Insert
    suspend fun insertDocument(document: ReceiptDocumentEntity): Long

    @Query("SELECT * FROM receipt_documents WHERE purchaseId = :purchaseId ORDER BY pageIndex")
    fun observeDocuments(purchaseId: Long): Flow<List<ReceiptDocumentEntity>>

    @Query("SELECT * FROM receipt_documents WHERE purchaseId = :purchaseId ORDER BY pageIndex")
    suspend fun getDocuments(purchaseId: Long): List<ReceiptDocumentEntity>

    @Query("SELECT * FROM receipt_documents WHERE id = :id LIMIT 1")
    suspend fun getDocumentById(id: Long): ReceiptDocumentEntity?

    @Query("SELECT COALESCE(MAX(pageIndex), -1) FROM receipt_documents WHERE purchaseId = :purchaseId")
    suspend fun maxPageIndex(purchaseId: Long): Int

    @Query("SELECT * FROM receipt_documents ORDER BY purchaseId, pageIndex")
    suspend fun getAllDocuments(): List<ReceiptDocumentEntity>

    @Query("SELECT * FROM receipt_documents WHERE sha256 = :sha256 LIMIT 1")
    suspend fun findByHash(sha256: String): ReceiptDocumentEntity?

    @Query("DELETE FROM receipt_documents WHERE id = :id")
    suspend fun deleteDocument(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllDocuments(documents: List<ReceiptDocumentEntity>)

    // Attachments

    @Insert
    suspend fun insertAttachment(attachment: AttachmentEntity): Long

    @Query("SELECT * FROM attachments WHERE purchaseId = :purchaseId ORDER BY createdAt")
    fun observeAttachments(purchaseId: Long): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE purchaseId = :purchaseId ORDER BY createdAt")
    suspend fun getAttachments(purchaseId: Long): List<AttachmentEntity>

    @Query("SELECT * FROM attachments WHERE id = :id LIMIT 1")
    suspend fun getAttachmentById(id: Long): AttachmentEntity?

    @Query("SELECT * FROM attachments")
    suspend fun getAllAttachments(): List<AttachmentEntity>

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun deleteAttachment(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllAttachments(attachments: List<AttachmentEntity>)

    // Merchants

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMerchant(merchant: MerchantEntity): Long

    @Query("SELECT * FROM merchants WHERE name = :name LIMIT 1")
    suspend fun findMerchant(name: String): MerchantEntity?

    @Query("SELECT * FROM merchants ORDER BY name")
    fun observeMerchants(): Flow<List<MerchantEntity>>

    @Query("SELECT * FROM merchants ORDER BY name")
    suspend fun getMerchants(): List<MerchantEntity>

    // Timeline

    @Insert
    suspend fun insertActivityEvent(event: ActivityEventEntity): Long
}
