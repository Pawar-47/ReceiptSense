package com.receiptsense.domain.reminder

import com.receiptsense.data.db.dao.DeadlineDao
import com.receiptsense.data.db.dao.PurchaseDao
import com.receiptsense.data.db.entity.DeadlineEntity
import com.receiptsense.data.db.entity.ReminderEntity
import com.receiptsense.data.repository.SettingsRepository
import com.receiptsense.domain.model.DeadlineStatus
import com.receiptsense.domain.model.DeadlineType
import com.receiptsense.domain.model.ReminderState
import com.receiptsense.notifications.AlarmScheduler
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns the reminder lifecycle for a deadline: rebuild the reminder rows, cancel stale
 * alarms, place new ones. Safe to call repeatedly — it always reconciles from scratch,
 * which is what makes reboots, app updates and timezone changes recoverable.
 */
@Singleton
class ReminderEngine @Inject constructor(
    private val deadlineDao: DeadlineDao,
    private val purchaseDao: PurchaseDao,
    private val settingsRepository: SettingsRepository,
    private val alarmScheduler: AlarmScheduler,
    private val clock: Clock,
) {

    suspend fun sync(deadlineId: Long) {
        val deadline = deadlineDao.getById(deadlineId) ?: return
        val settings = settingsRepository.current()
        val now = Instant.now(clock)

        cancelExisting(deadlineId)

        if (!settings.notificationsEnabled) return
        if (deadline.status != DeadlineStatus.ACTIVE) return
        if (deadline.dueDate.isBefore(java.time.LocalDate.now(clock).minusDays(1))) return

        val instants = ReminderPolicy.schedule(
            deadline = deadline,
            offsets = settings.reminderOffsets,
            hour = settings.reminderHour,
            minute = settings.reminderMinute,
            now = now,
        )

        val purchaseTitle = purchaseDao.getById(deadline.purchaseId)?.title ?: "Purchase"
        val title = titleFor(deadline.type)
        val body = bodyFor(deadline.type, purchaseTitle, deadline.dueDate)

        instants.forEach { triggerAt ->
            val id = deadlineDao.insertReminder(
                ReminderEntity(
                    deadlineId = deadlineId,
                    triggerAt = triggerAt,
                    offsetDays = settings.reminderOffsets.firstOrNull { offset ->
                        ReminderPolicy.triggerAt(
                            deadline.dueDate,
                            offset,
                            settings.reminderHour,
                            settings.reminderMinute,
                            clock.zone,
                        ) == triggerAt
                    },
                    state = ReminderState.SCHEDULED,
                    createdAt = now,
                ),
            )
            alarmScheduler.schedule(
                reminderId = id,
                triggerAt = triggerAt,
                title = title,
                body = body,
                deadlineId = deadlineId,
            )
        }
    }

    suspend fun cancel(deadlineId: Long) {
        cancelExisting(deadlineId)
    }

    /** One extra reminder on a later day, without touching the deadline's normal schedule. */
    suspend fun snooze(deadlineId: Long, days: Long) {
        val deadline = deadlineDao.getById(deadlineId) ?: return
        if (deadline.status != DeadlineStatus.ACTIVE || days <= 0L) return
        val settings = settingsRepository.current()
        // Reminders are off: an alarm would fire only to be dropped, so none is placed.
        if (!settings.notificationsEnabled) return
        val now = Instant.now(clock)
        val at = java.time.LocalDate.now(clock)
            .plusDays(days)
            .atTime(settings.reminderHour, settings.reminderMinute)
            .atZone(clock.zone)
            .toInstant()
        val purchaseTitle = purchaseDao.getById(deadline.purchaseId)?.title ?: "Purchase"
        val id = deadlineDao.insertReminder(
            ReminderEntity(
                deadlineId = deadlineId,
                triggerAt = at,
                offsetDays = null,
                state = ReminderState.SCHEDULED,
                createdAt = now,
            ),
        )
        alarmScheduler.schedule(
            reminderId = id,
            triggerAt = at,
            title = titleFor(deadline.type),
            body = bodyFor(deadline.type, purchaseTitle, deadline.dueDate),
            deadlineId = deadlineId,
        )
    }

    /** Reconciles every active deadline. Used at boot, after updates and by the daily worker. */
    suspend fun syncAll() {
        deadlineDao.getAll().forEach { deadline -> sync(deadline.id) }
    }

    /** Drops reminders whose moment has long passed so the list does not grow forever. */
    suspend fun pruneStale() {
        val now = Instant.now(clock)
        deadlineDao.getByState(ReminderState.SCHEDULED)
            .filter { ReminderPolicy.isStale(it.triggerAt, now) }
            .forEach { reminder ->
                deadlineDao.updateReminder(
                    reminder.copy(state = ReminderState.CANCELLED, firedAt = reminder.triggerAt),
                )
                alarmScheduler.cancel(reminder.id)
            }
    }

    private suspend fun cancelExisting(deadlineId: Long) {
        deadlineDao.getForDeadline(deadlineId).forEach { reminder ->
            alarmScheduler.cancel(reminder.id)
        }
        deadlineDao.deleteRemindersFor(deadlineId)
    }

    private fun titleFor(type: DeadlineType): String = when (type) {
        DeadlineType.RETURN -> "Return window closing"
        DeadlineType.EXCHANGE -> "Exchange window closing"
        DeadlineType.WARRANTY -> "Warranty ending"
        DeadlineType.EXTENDED_WARRANTY -> "Extended warranty ending"
        DeadlineType.REPAIR -> "Repair deadline"
        DeadlineType.REPLACEMENT -> "Replacement deadline"
        DeadlineType.SUBSCRIPTION_RENEWAL -> "Subscription renewing"
        DeadlineType.MAINTENANCE -> "Maintenance due"
        DeadlineType.CUSTOM -> "Deadline approaching"
    }

    private fun bodyFor(type: DeadlineType, purchaseTitle: String, dueDate: java.time.LocalDate): String {
        val days = com.receiptsense.core.util.Dates.countdown(dueDate, java.time.LocalDate.now(clock))
        return when (type) {
            DeadlineType.RETURN -> "$purchaseTitle — $days to return it"
            DeadlineType.EXCHANGE -> "$purchaseTitle — $days to exchange it"
            else -> "$purchaseTitle — $days"
        }
    }

    fun nextReminderLabel(deadline: DeadlineEntity): String =
        ReminderPolicy.defaultOffsets.firstOrNull()?.let { "$it days before" } ?: "Custom"
}
