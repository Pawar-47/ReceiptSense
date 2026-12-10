package com.receiptsense.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.receiptsense.data.db.entity.ActivityEventEntity
import com.receiptsense.data.db.entity.ClaimEntity
import com.receiptsense.data.db.entity.ClaimWithPurchase
import com.receiptsense.data.db.entity.RepairRecordEntity
import com.receiptsense.data.db.entity.WarrantyEntity
import com.receiptsense.data.db.entity.WarrantyWithPurchase
import com.receiptsense.domain.model.ClaimStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ProtectionDao {

    // Warranties

    @Query("SELECT * FROM warranties WHERE purchaseId = :purchaseId ORDER BY startDate")
    fun observeWarranties(purchaseId: Long): Flow<List<WarrantyEntity>>

    @Query("SELECT * FROM warranties WHERE purchaseId = :purchaseId ORDER BY startDate")
    suspend fun getWarranties(purchaseId: Long): List<WarrantyEntity>

    @Transaction
    @Query("SELECT * FROM warranties ORDER BY endDate IS NULL, endDate ASC")
    fun observeAllWarrantiesWithPurchase(): Flow<List<WarrantyWithPurchase>>

    @Query("SELECT * FROM warranties WHERE id = :id")
    suspend fun getWarrantyById(id: Long): WarrantyEntity?

    @Query("SELECT COUNT(*) FROM warranties")
    fun observeWarrantyCount(): Flow<Int>

    @Insert
    suspend fun insertWarranty(warranty: WarrantyEntity): Long

    @Update
    suspend fun updateWarranty(warranty: WarrantyEntity)

    @Delete
    suspend fun deleteWarranty(warranty: WarrantyEntity)

    @Query("SELECT * FROM warranties")
    suspend fun getAllWarranties(): List<WarrantyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllWarranties(warranties: List<WarrantyEntity>)

    // Claims

    @Query("SELECT * FROM claims WHERE purchaseId = :purchaseId ORDER BY openedDate DESC")
    fun observeClaimsForPurchase(purchaseId: Long): Flow<List<ClaimEntity>>

    @Transaction
    @Query("SELECT * FROM claims ORDER BY openedDate DESC")
    fun observeAllClaimsWithPurchase(): Flow<List<ClaimWithPurchase>>

    @Query("SELECT * FROM claims WHERE status IN (:statuses) ORDER BY openedDate DESC")
    fun observeClaimsByStatus(statuses: List<ClaimStatus>): Flow<List<ClaimEntity>>

    @Query("SELECT COUNT(*) FROM claims WHERE status IN (:statuses)")
    fun observeClaimCount(statuses: List<ClaimStatus>): Flow<Int>

    @Query("SELECT * FROM claims WHERE id = :id")
    suspend fun getClaimById(id: Long): ClaimEntity?

    @Query("SELECT * FROM claims WHERE id = :id")
    fun observeClaimById(id: Long): Flow<ClaimEntity?>

    @Insert
    suspend fun insertClaim(claim: ClaimEntity): Long

    @Update
    suspend fun updateClaim(claim: ClaimEntity)

    @Delete
    suspend fun deleteClaim(claim: ClaimEntity)

    @Query("SELECT * FROM claims")
    suspend fun getAllClaims(): List<ClaimEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllClaims(claims: List<ClaimEntity>)

    // Repairs

    @Query("SELECT * FROM repair_records WHERE purchaseId = :purchaseId ORDER BY serviceDate DESC")
    fun observeRepairsForPurchase(purchaseId: Long): Flow<List<RepairRecordEntity>>

    @Query("SELECT * FROM repair_records WHERE claimId = :claimId ORDER BY serviceDate DESC")
    fun observeRepairsForClaim(claimId: Long): Flow<List<RepairRecordEntity>>

    @Query("SELECT COALESCE(SUM(costMinor), 0) FROM repair_records WHERE purchaseId = :purchaseId")
    fun observeRepairSpend(purchaseId: Long): Flow<Long>

    @Query("SELECT * FROM repair_records ORDER BY serviceDate DESC")
    suspend fun getAllRepairs(): List<RepairRecordEntity>

    @Insert
    suspend fun insertRepair(repair: RepairRecordEntity): Long

    @Update
    suspend fun updateRepair(repair: RepairRecordEntity)

    @Delete
    suspend fun deleteRepair(repair: RepairRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllRepairs(repairs: List<RepairRecordEntity>)

    // Activity timeline

    @Query("SELECT * FROM activity_events WHERE purchaseId = :purchaseId ORDER BY occurredAt DESC")
    fun observeActivity(purchaseId: Long): Flow<List<ActivityEventEntity>>

    @Query("SELECT * FROM activity_events WHERE claimId = :claimId ORDER BY occurredAt DESC")
    fun observeActivityForClaim(claimId: Long): Flow<List<ActivityEventEntity>>

    @Query("SELECT * FROM activity_events ORDER BY occurredAt DESC")
    suspend fun getAllActivity(): List<ActivityEventEntity>

    @Insert
    suspend fun insertActivity(event: ActivityEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllActivity(events: List<ActivityEventEntity>)

    @Query("UPDATE activity_events SET claimId = NULL WHERE claimId = :claimId")
    suspend fun detachActivityFromClaim(claimId: Long)

    @Query("DELETE FROM activity_events WHERE id = :id")
    suspend fun deleteActivity(id: Long)
}
