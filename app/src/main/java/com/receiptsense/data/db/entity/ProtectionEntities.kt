package com.receiptsense.data.db.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.receiptsense.core.serialization.InstantIsoSerializer
import com.receiptsense.core.serialization.LocalDateIsoSerializer
import com.receiptsense.core.serialization.NullableInstantIsoSerializer
import com.receiptsense.core.serialization.NullableLocalDateIsoSerializer
import com.receiptsense.domain.model.ActivityType
import com.receiptsense.domain.model.ClaimStatus
import com.receiptsense.domain.model.ClaimType
import com.receiptsense.domain.model.DeadlineStatus
import com.receiptsense.domain.model.DeadlineType
import com.receiptsense.domain.model.ReminderState
import com.receiptsense.domain.model.RepairStatus
import com.receiptsense.domain.model.WarrantyType
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.Serializable

/**
 * A date that matters for a purchase. Warranty coverage is a separate concept
 * ([WarrantyEntity]); a deadline only tracks when something is due.
 */
@Entity(
    tableName = "deadlines",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["purchaseId"]),
        Index(value = ["purchaseItemId"]),
        Index(value = ["dueDate"]),
        Index(value = ["status"]),
    ],
)
@Serializable
data class DeadlineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseId: Long,
    /**
     * The product on the receipt this deadline belongs to, or null when it belongs to the
     * whole receipt. Four products can each carry their own return window this way.
     */
    val purchaseItemId: Long? = null,
    val type: DeadlineType,
    val status: DeadlineStatus = DeadlineStatus.ACTIVE,
    @Serializable(with = NullableLocalDateIsoSerializer::class)
    val startDate: LocalDate? = null,
    @Serializable(with = LocalDateIsoSerializer::class)
    val dueDate: LocalDate,
    val notes: String = "",
    @Serializable(with = InstantIsoSerializer::class)
    val createdAt: Instant,
    @Serializable(with = InstantIsoSerializer::class)
    val updatedAt: Instant,
)

/** One scheduled notification for one deadline. A deadline may have many. */
@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = DeadlineEntity::class,
            parentColumns = ["id"],
            childColumns = ["deadlineId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["deadlineId"]), Index(value = ["triggerAt"]), Index(value = ["state"])],
)
@Serializable
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deadlineId: Long,
    @Serializable(with = InstantIsoSerializer::class)
    val triggerAt: Instant,
    /** Days before the due date, or null for a custom one-off reminder. */
    val offsetDays: Int? = null,
    val state: ReminderState = ReminderState.SCHEDULED,
    @Serializable(with = NullableInstantIsoSerializer::class)
    val firedAt: Instant? = null,
    @Serializable(with = InstantIsoSerializer::class)
    val createdAt: Instant,
)

/**
 * A coverage period. One product can carry several independent coverages
 * (manufacturer, seller, extended), so this is never folded into a deadline.
 */
@Entity(
    tableName = "warranties",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["purchaseId"]),
        Index(value = ["purchaseItemId"]),
        Index(value = ["endDate"]),
    ],
)
@Serializable
data class WarrantyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseId: Long,
    /**
     * The product on the receipt this coverage belongs to, or null for the whole receipt, so
     * two products on one receipt can end their cover on different days.
     */
    val purchaseItemId: Long? = null,
    val type: WarrantyType = WarrantyType.MANUFACTURER,
    val provider: String = "",
    @Serializable(with = LocalDateIsoSerializer::class)
    val startDate: LocalDate,
    @Serializable(with = NullableLocalDateIsoSerializer::class)
    val endDate: LocalDate? = null,
    val partsCovered: Boolean = true,
    val labourCovered: Boolean = true,
    val terms: String = "",
    val serialNumber: String = "",
    /** Optional attachment that holds the warranty document. */
    val documentAttachmentId: Long? = null,
    val notes: String = "",
    @Serializable(with = InstantIsoSerializer::class)
    val createdAt: Instant,
    @Serializable(with = InstantIsoSerializer::class)
    val updatedAt: Instant,
)

@Entity(
    tableName = "claims",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["purchaseId"]), Index(value = ["status"]), Index(value = ["openedDate"])],
)
@Serializable
data class ClaimEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseId: Long,
    /**
     * The product on the receipt this claim is about, or null when it concerns the whole
     * purchase, so a receipt with several products keeps a claim per product.
     */
    val purchaseItemId: Long? = null,
    val type: ClaimType = ClaimType.REPAIR,
    val status: ClaimStatus = ClaimStatus.OPEN,
    val problem: String = "",
    val referenceNumber: String = "",
    val contactName: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    @Serializable(with = LocalDateIsoSerializer::class)
    val openedDate: LocalDate,
    @Serializable(with = NullableLocalDateIsoSerializer::class)
    val closedDate: LocalDate? = null,
    val resolution: String = "",
    val refundAmountMinor: Long? = null,
    val currencyCode: String = "USD",
    val notes: String = "",
    @Serializable(with = InstantIsoSerializer::class)
    val createdAt: Instant,
    @Serializable(with = InstantIsoSerializer::class)
    val updatedAt: Instant,
)

@Entity(
    tableName = "repair_records",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ClaimEntity::class,
            parentColumns = ["id"],
            childColumns = ["claimId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index(value = ["purchaseId"]), Index(value = ["claimId"]), Index(value = ["serviceDate"])],
)
@Serializable
data class RepairRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseId: Long,
    val claimId: Long? = null,
    @Serializable(with = LocalDateIsoSerializer::class)
    val serviceDate: LocalDate,
    val description: String,
    val provider: String = "",
    val costMinor: Long = 0,
    val currencyCode: String = "USD",
    val status: RepairStatus = RepairStatus.COMPLETED,
    val notes: String = "",
    @Serializable(with = InstantIsoSerializer::class)
    val createdAt: Instant,
)

/** Chronological timeline entry for a purchase or a claim. */
@Entity(
    tableName = "activity_events",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["purchaseId"]), Index(value = ["claimId"]), Index(value = ["occurredAt"])],
)
@Serializable
data class ActivityEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseId: Long,
    val claimId: Long? = null,
    val type: ActivityType,
    val title: String,
    val detail: String = "",
    @Serializable(with = InstantIsoSerializer::class)
    val occurredAt: Instant,
)

data class DeadlineWithPurchase(
    @Embedded val deadline: DeadlineEntity,
    @Relation(parentColumn = "purchaseId", entityColumn = "id")
    val purchase: PurchaseEntity?,
)

data class ClaimWithPurchase(
    @Embedded val claim: ClaimEntity,
    @Relation(parentColumn = "purchaseId", entityColumn = "id")
    val purchase: PurchaseEntity?,
)

data class WarrantyWithPurchase(
    @Embedded val warranty: WarrantyEntity,
    @Relation(parentColumn = "purchaseId", entityColumn = "id")
    val purchase: PurchaseEntity?,
)
