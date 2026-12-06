package com.receiptsense.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.receiptsense.data.db.entity.DeadlineEntity
import com.receiptsense.data.db.entity.DeadlineWithPurchase
import com.receiptsense.data.db.entity.ReminderEntity
import com.receiptsense.domain.model.DeadlineStatus
import com.receiptsense.domain.model.ReminderState
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface DeadlineDao {

    @Transaction
    @Query("SELECT * FROM deadlines WHERE status = :status ORDER BY dueDate ASC")
    fun observeByStatus(status: DeadlineStatus): Flow<List<DeadlineWithPurchase>>

    @Transaction
    @Query("SELECT * FROM deadlines ORDER BY dueDate ASC")
    fun observeAllWithPurchase(): Flow<List<DeadlineWithPurchase>>

    @Query("SELECT * FROM deadlines WHERE purchaseId = :purchaseId ORDER BY dueDate ASC")
    fun observeForPurchase(purchaseId: Long): Flow<List<DeadlineEntity>>

    @Query("SELECT * FROM deadlines WHERE purchaseId = :purchaseId ORDER BY dueDate ASC")
    suspend fun getForPurchase(purchaseId: Long): List<DeadlineEntity>

    @Query("SELECT * FROM deadlines WHERE status = :status ORDER BY dueDate ASC")
    suspend fun getByStatus(status: DeadlineStatus): List<DeadlineEntity>

    @Query("SELECT * FROM deadlines WHERE id = :id")
    suspend fun getById(id: Long): DeadlineEntity?

    @Query("SELECT * FROM deadlines WHERE status = :status AND dueDate BETWEEN :from AND :to ORDER BY dueDate ASC")
    suspend fun getBetween(status: DeadlineStatus, from: LocalDate, to: LocalDate): List<DeadlineEntity>

    @Insert
    suspend fun insert(deadline: DeadlineEntity): Long

    @Update
    suspend fun update(deadline: DeadlineEntity)

    @Delete
    suspend fun delete(deadline: DeadlineEntity)

    @Query("DELETE FROM deadlines WHERE purchaseId = :purchaseId")
    suspend fun deleteForPurchase(purchaseId: Long)

    @Query("SELECT * FROM deadlines")
    suspend fun getAll(): List<DeadlineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(deadlines: List<DeadlineEntity>)

    // Reminders

    @Insert
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Update
    suspend fun updateReminder(reminder: ReminderEntity)

    @Query("SELECT * FROM reminders WHERE state = :state ORDER BY triggerAt ASC")
    suspend fun getByState(state: ReminderState): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE state = :state AND triggerAt <= :now ORDER BY triggerAt ASC")
    suspend fun getDue(state: ReminderState, now: java.time.Instant): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE deadlineId = :deadlineId ORDER BY triggerAt ASC")
    fun observeForDeadline(deadlineId: Long): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE deadlineId = :deadlineId ORDER BY triggerAt ASC")
    suspend fun getForDeadline(deadlineId: Long): List<ReminderEntity>

    @Query("DELETE FROM reminders WHERE deadlineId = :deadlineId")
    suspend fun deleteRemindersFor(deadlineId: Long)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminder(id: Long)

    @Query("SELECT * FROM reminders")
    suspend fun getAllReminders(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllReminders(reminders: List<ReminderEntity>)
}
