package com.receiptsense.data.repository

import androidx.room.withTransaction
import com.receiptsense.data.db.ReceiptSenseDatabase
import com.receiptsense.data.db.dao.ProtectionDao
import com.receiptsense.data.db.dao.PurchaseDao
import com.receiptsense.data.db.entity.ActivityEventEntity
import com.receiptsense.data.db.entity.ClaimEntity
import com.receiptsense.data.db.entity.ClaimWithPurchase
import com.receiptsense.data.db.entity.RepairRecordEntity
import com.receiptsense.data.db.entity.WarrantyEntity
import com.receiptsense.data.db.entity.WarrantyWithPurchase
import com.receiptsense.domain.model.ActivityType
import com.receiptsense.domain.model.ClaimStatus
import com.receiptsense.domain.model.ClaimType
import com.receiptsense.domain.model.RepairStatus
import com.receiptsense.domain.model.WarrantyType
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/** Warranties, claims, repairs and the activity timeline that ties them together. */
@Singleton
class ProtectionRepository @Inject constructor(
    private val database: ReceiptSenseDatabase,
    private val protectionDao: ProtectionDao,
    private val purchaseDao: PurchaseDao,
    private val clock: Clock,
) {

    companion object {
        val OPEN_CLAIM_STATUSES = listOf(
            ClaimStatus.OPEN,
            ClaimStatus.AWAITING_RESPONSE,
            ClaimStatus.IN_PROGRESS,
        )
    }

    // Warranties

    fun observeWarranties(purchaseId: Long): Flow<List<WarrantyEntity>> =
        protectionDao.observeWarranties(purchaseId)

    fun observeAllWarranties(): Flow<List<WarrantyWithPurchase>> =
        protectionDao.observeAllWarrantiesWithPurchase()

    fun observeWarrantyCount(): Flow<Int> = protectionDao.observeWarrantyCount()

    suspend fun getWarranty(id: Long): WarrantyEntity? = protectionDao.getWarrantyById(id)

    suspend fun addWarranty(
        purchaseId: Long,
        type: WarrantyType,
        provider: String,
        startDate: LocalDate,
        endDate: LocalDate?,
        partsCovered: Boolean,
        labourCovered: Boolean,
        terms: String,
        serialNumber: String,
        notes: String,
        purchaseItemId: Long? = null,
    ): Long = database.withTransaction {
        requireOwnedItem(purchaseId, purchaseItemId)
        val now = Instant.now(clock)
        val id = protectionDao.insertWarranty(
            WarrantyEntity(
                purchaseId = purchaseId,
                purchaseItemId = purchaseItemId,
                type = type,
                provider = provider.trim(),
                startDate = startDate,
                endDate = endDate,
                partsCovered = partsCovered,
                labourCovered = labourCovered,
                terms = terms.trim(),
                serialNumber = serialNumber.trim(),
                notes = notes.trim(),
                createdAt = now,
                updatedAt = now,
            ),
        )
        protectionDao.insertActivity(
            ActivityEventEntity(
                purchaseId = purchaseId,
                type = ActivityType.WARRANTY_ADDED,
                title = "Warranty added",
                detail = type.label,
                occurredAt = now,
            ),
        )
        id
    }

    suspend fun updateWarranty(warranty: WarrantyEntity) {
        protectionDao.updateWarranty(warranty.copy(updatedAt = Instant.now(clock)))
    }

    suspend fun deleteWarranty(warranty: WarrantyEntity) = protectionDao.deleteWarranty(warranty)

    // Claims

    fun observeAllClaims(): Flow<List<ClaimWithPurchase>> = protectionDao.observeAllClaimsWithPurchase()

    fun observeOpenClaims(): Flow<List<ClaimEntity>> =
        protectionDao.observeClaimsByStatus(OPEN_CLAIM_STATUSES)

    fun observeOpenClaimCount(): Flow<Int> = protectionDao.observeClaimCount(OPEN_CLAIM_STATUSES)

    fun observeClaimsForPurchase(purchaseId: Long): Flow<List<ClaimEntity>> =
        protectionDao.observeClaimsForPurchase(purchaseId)

    fun observeClaim(id: Long): Flow<ClaimEntity?> = protectionDao.observeClaimById(id)

    suspend fun getClaim(id: Long): ClaimEntity? = protectionDao.getClaimById(id)

    suspend fun createClaim(
        purchaseId: Long,
        type: ClaimType,
        problem: String,
        referenceNumber: String,
        contactName: String,
        contactPhone: String,
        contactEmail: String,
        openedDate: LocalDate,
        currencyCode: String,
        notes: String = "",
        purchaseItemId: Long? = null,
    ): Long = database.withTransaction {
        requireOwnedItem(purchaseId, purchaseItemId)
        val now = Instant.now(clock)
        val id = protectionDao.insertClaim(
            ClaimEntity(
                purchaseId = purchaseId,
                purchaseItemId = purchaseItemId,
                type = type,
                status = ClaimStatus.OPEN,
                problem = problem.trim(),
                referenceNumber = referenceNumber.trim(),
                contactName = contactName.trim(),
                contactPhone = contactPhone.trim(),
                contactEmail = contactEmail.trim(),
                openedDate = openedDate,
                currencyCode = currencyCode,
                notes = notes.trim(),
                createdAt = now,
                updatedAt = now,
            ),
        )
        protectionDao.insertActivity(
            ActivityEventEntity(
                purchaseId = purchaseId,
                claimId = id,
                type = ActivityType.CLAIM_OPENED,
                title = "Claim opened",
                detail = type.label,
                occurredAt = now,
            ),
        )
        id
    }

    suspend fun updateClaimStatus(claimId: Long, status: ClaimStatus) = database.withTransaction {
        val claim = protectionDao.getClaimById(claimId) ?: return@withTransaction
        val now = Instant.now(clock)
        val closed = if (status.isClosed) LocalDate.now(clock) else claim.closedDate
        protectionDao.updateClaim(claim.copy(status = status, closedDate = closed, updatedAt = now))
        protectionDao.insertActivity(
            ActivityEventEntity(
                purchaseId = claim.purchaseId,
                claimId = claimId,
                type = if (status.isClosed) ActivityType.CLAIM_RESOLVED else ActivityType.CLAIM_UPDATED,
                title = "Claim status changed",
                detail = status.label,
                occurredAt = now,
            ),
        )
    }

    suspend fun updateClaim(claim: ClaimEntity) {
        protectionDao.updateClaim(claim.copy(updatedAt = Instant.now(clock)))
    }

    suspend fun deleteClaim(claim: ClaimEntity) = database.withTransaction {
        protectionDao.deleteClaim(claim)
        protectionDao.detachActivityFromClaim(claim.id)
    }

    // Repairs

    fun observeRepairs(purchaseId: Long): Flow<List<RepairRecordEntity>> =
        protectionDao.observeRepairsForPurchase(purchaseId)

    fun observeRepairsForClaim(claimId: Long): Flow<List<RepairRecordEntity>> =
        protectionDao.observeRepairsForClaim(claimId)

    fun observeRepairSpend(purchaseId: Long): Flow<Long> = protectionDao.observeRepairSpend(purchaseId)

    suspend fun addRepair(
        purchaseId: Long,
        claimId: Long?,
        serviceDate: LocalDate,
        description: String,
        provider: String,
        costMinor: Long,
        currencyCode: String,
        status: RepairStatus,
        notes: String,
    ): Long = database.withTransaction {
        require(purchaseDao.getById(purchaseId) != null) { "Purchase does not exist." }
        if (claimId != null) {
            val claim = protectionDao.getClaimById(claimId)
            require(claim?.purchaseId == purchaseId) { "Claim does not belong to this purchase." }
        }
        val now = Instant.now(clock)
        val id = protectionDao.insertRepair(
            RepairRecordEntity(
                purchaseId = purchaseId,
                claimId = claimId,
                serviceDate = serviceDate,
                description = description.trim(),
                provider = provider.trim(),
                costMinor = costMinor,
                currencyCode = currencyCode,
                status = status,
                notes = notes.trim(),
                createdAt = now,
            ),
        )
        protectionDao.insertActivity(
            ActivityEventEntity(
                purchaseId = purchaseId,
                claimId = claimId,
                type = ActivityType.REPAIR_LOGGED,
                title = "Repair recorded",
                detail = description.trim(),
                occurredAt = now,
            ),
        )
        id
    }

    suspend fun deleteRepair(repair: RepairRecordEntity) = protectionDao.deleteRepair(repair)

    // Timeline

    private suspend fun requireOwnedItem(purchaseId: Long, purchaseItemId: Long?) {
        require(purchaseDao.getById(purchaseId) != null) { "Purchase does not exist." }
        if (purchaseItemId != null) {
            require(purchaseDao.getItemsFor(purchaseId).any { it.id == purchaseItemId }) {
                "Product does not belong to this purchase."
            }
        }
    }

    fun observeActivity(purchaseId: Long): Flow<List<ActivityEventEntity>> =
        protectionDao.observeActivity(purchaseId)

    fun observeActivityForClaim(claimId: Long): Flow<List<ActivityEventEntity>> =
        protectionDao.observeActivityForClaim(claimId)

    suspend fun addNote(purchaseId: Long, note: String, claimId: Long? = null) {
        protectionDao.insertActivity(
            ActivityEventEntity(
                purchaseId = purchaseId,
                claimId = claimId,
                type = ActivityType.NOTE,
                title = "Note",
                detail = note.trim(),
                occurredAt = Instant.now(clock),
            ),
        )
    }
}
