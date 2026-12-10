package com.receiptsense.data.repository

import androidx.room.withTransaction
import com.receiptsense.data.db.ReceiptSenseDatabase
import com.receiptsense.data.db.dao.PurchaseDao
import com.receiptsense.data.db.dao.SearchDao
import com.receiptsense.data.db.entity.ActivityEventEntity
import com.receiptsense.data.db.entity.AttachmentEntity
import com.receiptsense.data.db.entity.MerchantEntity
import com.receiptsense.data.db.entity.PurchaseEntity
import com.receiptsense.data.db.entity.PurchaseItemEntity
import com.receiptsense.data.db.entity.ReceiptDocumentEntity
import com.receiptsense.domain.model.ActivityType
import com.receiptsense.domain.model.DeadlineStatus
import com.receiptsense.domain.model.DeadlineType
import com.receiptsense.domain.receipt.ReceiptIdentity
import com.receiptsense.scanner.ReceiptFileStore
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Owns the purchase aggregate: the record, its line items, its receipt pages and its
 * attachments. Every write keeps the search index columns current.
 */
@Singleton
class PurchaseRepository @Inject constructor(
    private val database: ReceiptSenseDatabase,
    private val purchaseDao: PurchaseDao,
    private val searchDao: SearchDao,
    private val fileStore: ReceiptFileStore,
    private val clock: Clock,
) {

    data class ItemDraft(
        val id: Long = 0,
        val name: String,
        val quantity: Double = 1.0,
        val unitPriceMinor: Long = 0,
        val totalMinor: Long = 0,
        /** The category this product was classified into, kept per product. */
        val categoryName: String? = null,
        /** The model and serial number printed for this product alone, when the receipt gave them. */
        val modelNumber: String = "",
        val serialNumber: String = "",
        /** A note kept about this product alone. Empty keeps whatever is already stored. */
        val notes: String = "",
    )

    data class Draft(
        val id: Long = 0,
        val title: String = "",
        val merchantName: String = "",
        val purchaseDate: LocalDate = LocalDate.now(),
        val totalAmountMinor: Long = 0,
        val currencyCode: String = "USD",
        val categoryId: Long? = null,
        val serialNumber: String = "",
        val orderNumber: String = "",
        val notes: String = "",
        val ocrText: String = "",
        val items: List<ItemDraft> = emptyList(),
    ) {
        val isNew: Boolean get() = id == 0L
    }

    fun observePurchases(): Flow<List<PurchaseEntity>> = purchaseDao.observeActive()

    /** The active purchases with their products, so one receipt stays one purchase. */
    fun observePurchasesWithItems(): Flow<List<com.receiptsense.data.db.entity.PurchaseWithItems>> =
        purchaseDao.observeActiveWithItems()

    fun observeRecentWithItems(
        limit: Int = 3,
    ): Flow<List<com.receiptsense.data.db.entity.PurchaseWithItems>> =
        purchaseDao.observeRecentWithItems(limit)

    fun observeSummaries(): Flow<List<com.receiptsense.data.db.model.PurchaseSummary>> =
        purchaseDao.observeSummaries(
            activeStatus = DeadlineStatus.ACTIVE.name,
            returnType = DeadlineType.RETURN.name,
            openStatuses = ProtectionRepository.OPEN_CLAIM_STATUSES.map { it.name },
        )

    fun observeAllSummaries(): Flow<List<com.receiptsense.data.db.model.PurchaseSummary>> =
        purchaseDao.observeAllSummaries(
            activeStatus = DeadlineStatus.ACTIVE.name,
            returnType = DeadlineType.RETURN.name,
            openStatuses = ProtectionRepository.OPEN_CLAIM_STATUSES.map { it.name },
        )

    fun observeAll(): Flow<List<PurchaseEntity>> = purchaseDao.observeAll()

    fun observeArchived(): Flow<List<PurchaseEntity>> = purchaseDao.observeArchived()

    fun observeCount(): Flow<Int> = purchaseDao.observeCount()

    fun observeProtectedValueMinor(): Flow<Long> = purchaseDao.observeProtectedValueMinor()

    fun observeRecent(limit: Int = 3): Flow<List<PurchaseEntity>> = purchaseDao.observeRecent(limit)

    fun observePurchase(id: Long): Flow<PurchaseEntity?> = purchaseDao.observeById(id)

    fun observeItems(purchaseId: Long) = purchaseDao.observeItems(purchaseId)

    /** A one-off read of a receipt's products, for pickers that load on selection. */
    suspend fun getItemsOnce(purchaseId: Long) = purchaseDao.getItemsFor(purchaseId)

    fun observeDocuments(purchaseId: Long) = purchaseDao.observeDocuments(purchaseId)

    fun observeAttachments(purchaseId: Long) = purchaseDao.observeAttachments(purchaseId)

    fun observeMerchants() = purchaseDao.observeMerchants()

    suspend fun getPurchase(id: Long): PurchaseEntity? = purchaseDao.getById(id)

    suspend fun count(): Int = purchaseDao.count()

    suspend fun getDraft(id: Long): Draft = database.withTransaction {
        val purchase = purchaseDao.getById(id) ?: return@withTransaction Draft()
        val items = purchaseDao.observeItems(id).first()
        Draft(
            id = purchase.id,
            title = purchase.title,
            merchantName = purchase.merchantName,
            purchaseDate = purchase.purchaseDate,
            totalAmountMinor = purchase.totalAmountMinor,
            currencyCode = purchase.currencyCode,
            categoryId = purchase.categoryId,
            serialNumber = purchase.serialNumber,
            orderNumber = purchase.orderNumber,
            notes = purchase.notes,
            ocrText = purchase.ocrText,
            items = items.map {
                ItemDraft(
                    id = it.id,
                    name = it.name,
                    quantity = it.quantity,
                    unitPriceMinor = it.unitPriceMinor,
                    totalMinor = it.totalMinor,
                    categoryName = it.categoryName,
                    modelNumber = it.modelNumber,
                    serialNumber = it.serialNumber,
                    notes = it.notes,
                )
            },
        )
    }

    /** Saves a purchase and its items in one transaction, then records a timeline event. */
    suspend fun save(draft: Draft): Long = database.withTransaction {
        val now = Instant.now(clock)
        val itemsText = draft.items.joinToString(" ") { it.name }.trim()
        val merchantId = resolveMerchant(draft.merchantName)

        val purchaseId: Long
        if (draft.isNew) {
            val entity = PurchaseEntity(
                title = draft.title.trim(),
                merchantId = merchantId,
                merchantName = draft.merchantName.trim(),
                purchaseDate = draft.purchaseDate,
                totalAmountMinor = draft.totalAmountMinor,
                currencyCode = draft.currencyCode,
                categoryId = draft.categoryId,
                serialNumber = draft.serialNumber.trim(),
                orderNumber = draft.orderNumber.trim(),
                notes = draft.notes.trim(),
                ocrText = draft.ocrText,
                itemsText = itemsText,
                createdAt = now,
                updatedAt = now,
            )
            purchaseId = purchaseDao.insert(entity)
            purchaseDao.insertActivityEvent(
                ActivityEventEntity(
                    purchaseId = purchaseId,
                    type = ActivityType.PURCHASE_CREATED,
                    title = "Purchase added",
                    detail = entity.title,
                    occurredAt = now,
                ),
            )
        } else {
            val existing = purchaseDao.getById(draft.id) ?: return@withTransaction draft.id
            purchaseDao.update(
                existing.copy(
                    title = draft.title.trim(),
                    merchantId = merchantId,
                    merchantName = draft.merchantName.trim(),
                    purchaseDate = draft.purchaseDate,
                    totalAmountMinor = draft.totalAmountMinor,
                    currencyCode = draft.currencyCode,
                    categoryId = draft.categoryId,
                    serialNumber = draft.serialNumber.trim(),
                    orderNumber = draft.orderNumber.trim(),
                    notes = draft.notes.trim(),
                    ocrText = draft.ocrText.ifBlank { existing.ocrText },
                    itemsText = itemsText,
                    updatedAt = now,
                ),
            )
            purchaseId = draft.id
            purchaseDao.insertActivityEvent(
                ActivityEventEntity(
                    purchaseId = purchaseId,
                    type = ActivityType.PURCHASE_UPDATED,
                    title = "Purchase updated",
                    detail = draft.title.trim(),
                    occurredAt = now,
                ),
            )
        }

        val keptIds = draft.items.mapNotNull { item -> item.id.takeIf { it > 0L } }
        require(keptIds.size == keptIds.distinct().size) {
            "A product was submitted more than once."
        }
        if (!draft.isNew) {
            val existingItemIds = purchaseDao.getItemsFor(purchaseId).map { it.id }.toSet()
            require(keptIds.all { it in existingItemIds }) {
                "A product no longer belongs to this purchase. Reload and try again."
            }
            val removedItemIds = existingItemIds.filterNot { it in keptIds }
            if (removedItemIds.isNotEmpty()) {
                // These tables intentionally reference purchaseItemId without a Room FK.
                // Remove stale protection dates/coverage and preserve claims as purchase-level.
                purchaseDao.deleteDeadlinesForItems(removedItemIds)
                purchaseDao.deleteWarrantiesForItems(removedItemIds)
                purchaseDao.detachClaimsFromItems(removedItemIds)
            }
            if (keptIds.isEmpty()) {
                purchaseDao.deleteItemsFor(purchaseId)
            } else {
                purchaseDao.deleteItemsNotIn(purchaseId, keptIds)
            }
        }
        val toUpdate = mutableListOf<PurchaseItemEntity>()
        val toInsert = mutableListOf<PurchaseItemEntity>()
        // An edit rewrites the items it shows; a note kept on an item it did not show stays.
        val keptNotes = if (draft.isNew) {
            emptyMap()
        } else {
            purchaseDao.getItemsFor(purchaseId).associate { it.id to it.notes }
        }
        draft.items.forEachIndexed { index, item ->
            val entity = PurchaseItemEntity(
                id = if (draft.isNew) 0L else item.id,
                purchaseId = purchaseId,
                name = item.name.trim(),
                quantity = item.quantity,
                unitPriceMinor = item.unitPriceMinor,
                totalMinor = item.totalMinor,
                notes = item.notes.ifBlank { keptNotes[item.id].orEmpty() },
                position = index,
                categoryName = item.categoryName?.trim()?.takeIf { it.isNotEmpty() },
                modelNumber = item.modelNumber.trim(),
                serialNumber = item.serialNumber.trim(),
            )
            if (entity.id > 0L) toUpdate += entity else toInsert += entity
        }
        if (toUpdate.isNotEmpty()) purchaseDao.updateItems(toUpdate)
        if (toInsert.isNotEmpty()) purchaseDao.insertItems(toInsert)
        purchaseId
    }

    suspend fun setArchived(id: Long, archived: Boolean) {
        val purchase = purchaseDao.getById(id) ?: return
        purchaseDao.update(purchase.copy(isArchived = archived, updatedAt = Instant.now(clock)))
    }

    suspend fun delete(id: Long) {
        // The rows cascade with the purchase; the files go with it too, so a deleted receipt
        // leaves nothing behind in private storage — and no photograph of a purchase someone
        // deleted stays on the phone.
        val documents = purchaseDao.getDocuments(id)
        val attachments = purchaseDao.getAttachments(id)
        purchaseDao.deleteById(id)
        documents.forEach { document -> fileStore.delete(document.storagePath) }
        attachments.forEach { attachment -> fileStore.delete(attachment.storagePath) }
    }

    suspend fun getDocuments(purchaseId: Long): List<ReceiptDocumentEntity> =
        purchaseDao.getDocuments(purchaseId)

    suspend fun getDocument(id: Long): ReceiptDocumentEntity? =
        purchaseDao.getDocumentById(id)

    suspend fun getAttachment(id: Long): AttachmentEntity? =
        purchaseDao.getAttachmentById(id)

    suspend fun nextPageIndex(purchaseId: Long): Int =
        purchaseDao.maxPageIndex(purchaseId) + 1

    suspend fun addDocument(document: ReceiptDocumentEntity): Long =
        purchaseDao.insertDocument(document)

    suspend fun addAttachment(attachment: AttachmentEntity): Long =
        purchaseDao.insertAttachment(attachment)

    suspend fun deleteDocument(id: Long) = purchaseDao.deleteDocument(id)

    suspend fun deleteAttachment(id: Long) = purchaseDao.deleteAttachment(id)

    suspend fun findByHash(sha256: String): ReceiptDocumentEntity? = purchaseDao.findByHash(sha256)

    /**
     * The receipt already in the vault, if this is it. The saved files differ — it was
     * photographed again — but the shop, the day, the amount and the printed reference
     * that [ReceiptIdentity] compares are the same.
     */
    suspend fun findSameReceipt(
        merchantName: String,
        orderNumber: String,
        purchaseDate: LocalDate?,
        totalMinor: Long?,
    ): PurchaseEntity? {
        val candidate = ReceiptIdentity.Fingerprint(
            merchant = merchantName,
            reference = orderNumber,
            date = purchaseDate,
            totalMinor = totalMinor,
        )
        return purchaseDao.observeActive().first().firstOrNull { purchase ->
            ReceiptIdentity.sameReceipt(
                candidate,
                ReceiptIdentity.Fingerprint(
                    merchant = purchase.merchantName,
                    reference = purchase.orderNumber,
                    date = purchase.purchaseDate,
                    totalMinor = purchase.totalAmountMinor,
                ),
            )
        }
    }

    suspend fun recordActivity(
        purchaseId: Long,
        type: ActivityType,
        title: String,
        detail: String = "",
        claimId: Long? = null,
    ) {
        database.withTransaction {
            val event = ActivityEventEntity(
                purchaseId = purchaseId,
                claimId = claimId,
                type = type,
                title = title,
                detail = detail,
                occurredAt = Instant.now(clock),
            )
            purchaseDao.insertActivityEvent(event)
        }
    }

    fun search(query: String): Flow<List<PurchaseEntity>> = searchDao.search(query)

    private suspend fun resolveMerchant(name: String): Long? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val existing = purchaseDao.findMerchant(trimmed)
        if (existing != null) return existing.id
        val id = purchaseDao.insertMerchant(MerchantEntity(name = trimmed))
        return if (id > 0) id else purchaseDao.findMerchant(trimmed)?.id
    }
}
