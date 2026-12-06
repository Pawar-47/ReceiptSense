package com.receiptsense.data.repository

import com.receiptsense.data.db.dao.DeadlineDao
import com.receiptsense.data.db.entity.DeadlineEntity
import com.receiptsense.data.db.entity.DeadlineWithPurchase
import com.receiptsense.domain.model.DeadlineStatus
import com.receiptsense.domain.model.DeadlineType
import com.receiptsense.domain.reminder.ReminderEngine
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Deadlines are dates that matter. Warranty coverage is modelled separately; a warranty
 * often produces a deadline, but the two are never the same record.
 */
@Singleton
class DeadlineRepository @Inject constructor(
    private val deadlineDao: DeadlineDao,
    private val reminderEngine: ReminderEngine,
    private val clock: Clock,
) {

    fun observeActive(): Flow<List<DeadlineWithPurchase>> =
        deadlineDao.observeByStatus(DeadlineStatus.ACTIVE)

    fun observeAll(): Flow<List<DeadlineWithPurchase>> = deadlineDao.observeAllWithPurchase()

    fun observeForPurchase(purchaseId: Long): Flow<List<DeadlineEntity>> =
        deadlineDao.observeForPurchase(purchaseId)

    suspend fun get(id: Long): DeadlineEntity? = deadlineDao.getById(id)

    suspend fun forPurchase(purchaseId: Long): List<DeadlineEntity> =
        deadlineDao.getForPurchase(purchaseId)

    suspend fun create(
        purchaseId: Long,
        type: DeadlineType,
        dueDate: LocalDate,
        startDate: LocalDate? = null,
        notes: String = "",
        purchaseItemId: Long? = null,
    ): Long {
        val now = Instant.now(clock)
        val id = deadlineDao.insert(
            DeadlineEntity(
                purchaseId = purchaseId,
                purchaseItemId = purchaseItemId,
                type = type,
                startDate = startDate,
                dueDate = dueDate,
                notes = notes,
                createdAt = now,
                updatedAt = now,
            ),
        )
        reminderEngine.sync(id)
        return id
    }

    suspend fun update(deadline: DeadlineEntity) {
        deadlineDao.update(deadline.copy(updatedAt = Instant.now(clock)))
        reminderEngine.sync(deadline.id)
    }

    suspend fun markHandled(id: Long) {
        val deadline = deadlineDao.getById(id) ?: return
        deadlineDao.update(
            deadline.copy(status = DeadlineStatus.HANDLED, updatedAt = Instant.now(clock)),
        )
        reminderEngine.cancel(id)
    }

    suspend fun reopen(id: Long) {
        val deadline = deadlineDao.getById(id) ?: return
        deadlineDao.update(
            deadline.copy(status = DeadlineStatus.ACTIVE, updatedAt = Instant.now(clock)),
        )
        reminderEngine.sync(id)
    }

    suspend fun delete(deadline: DeadlineEntity) {
        reminderEngine.cancel(deadline.id)
        deadlineDao.delete(deadline)
    }

    suspend fun snooze(deadlineId: Long, days: Long) = reminderEngine.snooze(deadlineId, days)

    /** Rebuilds every alarm. Called after a reboot, an app update or a settings change. */
    suspend fun rescheduleAll() = reminderEngine.syncAll()

    suspend fun pruneStaleReminders() = reminderEngine.pruneStale()
}
