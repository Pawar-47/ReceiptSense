package com.receiptsense.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.receiptsense.core.serialization.InstantIsoSerializer
import com.receiptsense.core.serialization.LocalDateIsoSerializer
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.Serializable

@Entity(
    tableName = "merchants",
    indices = [Index(value = ["name"], unique = true)],
)
@Serializable
data class MerchantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val website: String = "",
    val notes: String = "",
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["name"], unique = true)],
)
@Serializable
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String = "category",
    val colorHex: String = "#0F766E",
    val sortOrder: Int = 0,
    val isDefault: Boolean = false,
)

/**
 * A purchase is the root of everything ReceiptSense protects: its items, documents,
 * deadlines, warranties and claims all hang off it.
 */
@Entity(
    tableName = "purchases",
    foreignKeys = [
        ForeignKey(
            entity = MerchantEntity::class,
            parentColumns = ["id"],
            childColumns = ["merchantId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["merchantId"]),
        Index(value = ["categoryId"]),
        Index(value = ["purchaseDate"]),
        Index(value = ["isArchived"]),
    ],
)
@Serializable
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val merchantId: Long? = null,
    val merchantName: String = "",
    @Serializable(with = LocalDateIsoSerializer::class)
    val purchaseDate: LocalDate,
    val totalAmountMinor: Long = 0,
    val currencyCode: String = "USD",
    val categoryId: Long? = null,
    val serialNumber: String = "",
    val orderNumber: String = "",
    val notes: String = "",
    /** Raw OCR text kept for search. Never used to overwrite user-entered values. */
    val ocrText: String = "",
    /** Denormalised item names so full-text search reaches line items. */
    val itemsText: String = "",
    val isArchived: Boolean = false,
    @Serializable(with = InstantIsoSerializer::class)
    val createdAt: Instant,
    @Serializable(with = InstantIsoSerializer::class)
    val updatedAt: Instant,
)

@Entity(
    tableName = "purchase_items",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["purchaseId"])],
)
@Serializable
data class PurchaseItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseId: Long,
    val name: String,
    val quantity: Double = 1.0,
    val unitPriceMinor: Long = 0,
    val totalMinor: Long = 0,
    val notes: String = "",
    val position: Int = 0,
    /** The category this product was classified into, kept per product. Null when unknown. */
    val categoryName: String? = null,
    /** The model number printed for this product alone, when the receipt names one. */
    @ColumnInfo(defaultValue = "")
    val modelNumber: String = "",
    /** The serial number or IMEI printed for this product alone, when the receipt gives one. */
    @ColumnInfo(defaultValue = "")
    val serialNumber: String = "",
)

/** A page of a scanned receipt. The original capture is always preserved untouched. */
@Entity(
    tableName = "receipt_documents",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["purchaseId"]), Index(value = ["sha256"])],
)
@Serializable
data class ReceiptDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseId: Long,
    /** Path relative to the app's private documents directory. */
    val storagePath: String,
    val mimeType: String = "image/jpeg",
    val pageIndex: Int = 0,
    val byteSize: Long = 0,
    val sha256: String = "",
    val isOriginal: Boolean = true,
    @Serializable(with = InstantIsoSerializer::class)
    val createdAt: Instant,
)

/** Any supporting file that is not a receipt page. */
@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["purchaseId"]), Index(value = ["claimId"])],
)
@Serializable
data class AttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseId: Long,
    val claimId: Long? = null,
    val kind: com.receiptsense.domain.model.AttachmentKind =
        com.receiptsense.domain.model.AttachmentKind.OTHER,
    val displayName: String,
    val storagePath: String,
    val mimeType: String = "application/octet-stream",
    val byteSize: Long = 0,
    @Serializable(with = InstantIsoSerializer::class)
    val createdAt: Instant,
)

/**
 * Full-text index over the fields people actually search by. Room keeps it in sync
 * through triggers on [PurchaseEntity].
 */
@Fts4(contentEntity = PurchaseEntity::class, tokenizer = "unicode61")
@Entity(tableName = "purchases_fts")
data class PurchaseFtsEntity(
    val title: String,
    val merchantName: String,
    val notes: String,
    val ocrText: String,
    val itemsText: String,
    val serialNumber: String,
    val orderNumber: String,
)

data class PurchaseWithItems(
    @Embedded val purchase: PurchaseEntity,
    @Relation(parentColumn = "id", entityColumn = "purchaseId")
    val items: List<PurchaseItemEntity>,
)

data class PurchaseFull(
    @Embedded val purchase: PurchaseEntity,
    @Relation(parentColumn = "id", entityColumn = "purchaseId")
    val items: List<PurchaseItemEntity>,
    @Relation(parentColumn = "id", entityColumn = "purchaseId")
    val documents: List<ReceiptDocumentEntity>,
    @Relation(parentColumn = "id", entityColumn = "purchaseId")
    val attachments: List<AttachmentEntity>,
)
