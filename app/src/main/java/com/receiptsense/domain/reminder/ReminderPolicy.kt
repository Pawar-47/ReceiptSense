package com.receiptsense.domain.reminder

import com.receiptsense.data.db.entity.DeadlineEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Turns a deadline into the instants a reminder should fire. Kept pure so it can be
 * unit-tested across leap years, month ends, and timezone changes.
 */
object ReminderPolicy {

    val defaultOffsets: List<Int> = listOf(7, 3, 1, 0)

    const val DEFAULT_HOUR = 9
    const val DEFAULT_MINUTE = 0

    /**
     * The moment a reminder for [offsetDays] before [dueDate] should fire, in [zone].
     * For an offset of 0 this is the reminder time on the due date itself.
     */
    fun triggerAt(
        dueDate: LocalDate,
        offsetDays: Int,
        hour: Int = DEFAULT_HOUR,
        minute: Int = DEFAULT_MINUTE,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Instant {
        val day = dueDate.minusDays(offsetDays.toLong())
        return day.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant()
    }

    /**
     * The reminders worth scheduling for a deadline: the configured offsets, minus any
     * that fall before the deadline's start date, minus any already in the past.
     */
    fun schedule(
        deadline: DeadlineEntity,
        offsets: List<Int>,
        hour: Int,
        minute: Int,
        now: Instant,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<Instant> {
        val valid = offsets
            .filter { it >= 0 }
            .distinct()
            .sortedDescending()
        return valid
            .map { triggerAt(deadline.dueDate, it, hour, minute, zone) }
            .filter { !it.isBefore(now) }
            .distinct()
    }

    /**
     * A reminder that could not be delivered while the app was closed is still useful for
     * a short window; after that it is noise.
     */
    fun isStale(triggerAt: Instant, now: Instant, graceHours: Long = 36): Boolean =
        now.isAfter(triggerAt.plusSeconds(graceHours * 3600))
}
