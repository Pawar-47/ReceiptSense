package com.receiptsense.domain.reminder

import com.receiptsense.data.db.entity.DeadlineEntity
import com.receiptsense.domain.model.DeadlineStatus
import com.receiptsense.domain.model.DeadlineType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderPolicyTest {

    private val utc = ZoneId.of("UTC")

    private fun deadline(dueDate: LocalDate) = DeadlineEntity(
        id = 1,
        purchaseId = 1,
        type = DeadlineType.RETURN,
        status = DeadlineStatus.ACTIVE,
        dueDate = dueDate,
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2026-01-01T00:00:00Z"),
    )

    @Test
    fun `trigger on the due date lands at the configured hour`() {
        val at = ReminderPolicy.triggerAt(
            dueDate = LocalDate.of(2026, 12, 4),
            offsetDays = 0,
            hour = 9,
            minute = 30,
            zone = utc,
        )
        assertEquals(Instant.parse("2026-12-04T09:30:00Z"), at)
    }

    @Test
    fun `trigger crosses a month boundary correctly`() {
        val at = ReminderPolicy.triggerAt(
            dueDate = LocalDate.of(2026, 3, 1),
            offsetDays = 3,
            hour = 9,
            zone = utc,
        )
        assertEquals(Instant.parse("2026-02-26T09:00:00Z"), at)
    }

    @Test
    fun `trigger handles a leap day`() {
        val at = ReminderPolicy.triggerAt(
            dueDate = LocalDate.of(2028, 3, 1),
            offsetDays = 1,
            hour = 9,
            zone = utc,
        )
        assertEquals(Instant.parse("2028-02-29T09:00:00Z"), at)
    }

    @Test
    fun `schedule drops offsets that are already in the past`() {
        val now = Instant.parse("2026-12-02T00:00:00Z")
        val instants = ReminderPolicy.schedule(
            deadline = deadline(LocalDate.of(2026, 12, 4)),
            offsets = listOf(7, 3, 1, 0),
            hour = 9,
            minute = 0,
            now = now,
            zone = utc,
        )
        assertEquals(listOf(Instant.parse("2026-12-03T09:00:00Z"), Instant.parse("2026-12-04T09:00:00Z")), instants)
    }

    @Test
    fun `stale reminders are recognised after the grace window`() {
        val triggerAt = Instant.parse("2026-12-01T09:00:00Z")
        assertFalse(ReminderPolicy.isStale(triggerAt, Instant.parse("2026-12-02T09:00:00Z")))
        assertTrue(ReminderPolicy.isStale(triggerAt, Instant.parse("2026-12-04T09:00:00Z")))
    }
}
