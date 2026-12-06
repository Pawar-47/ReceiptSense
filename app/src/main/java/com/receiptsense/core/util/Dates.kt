package com.receiptsense.core.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Dates are stored as local dates (epoch days) and rendered in the device zone, so a
 * purchase made on Dec 1 still reads Dec 1 after a flight.
 */
object Dates {

    private val mediumFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

    private val shortFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

    private val weekdayFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

    fun format(date: LocalDate): String = date.format(mediumFormatter)

    fun formatShort(date: LocalDate): String = date.format(shortFormatter)

    fun formatWithWeekday(date: LocalDate): String = date.format(weekdayFormatter)

    fun formatFull(date: LocalDate): String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))

    fun toLocalDate(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        instant.atZone(zone).toLocalDate()

    fun daysBetween(from: LocalDate, to: LocalDate): Long = ChronoUnit.DAYS.between(from, to)

    /** "3 days left", "Due today", "Overdue by 2 days" — plain words, never alarmist. */
    fun countdown(target: LocalDate, today: LocalDate = LocalDate.now()): String {
        val days = daysBetween(today, target)
        return when {
            days > 1 -> "$days days left"
            days == 1L -> "1 day left"
            days == 0L -> "Due today"
            days == -1L -> "Overdue by 1 day"
            else -> "Overdue by ${-days} days"
        }
    }

    /** Short badge label for dense lists. */
    fun countdownShort(target: LocalDate, today: LocalDate = LocalDate.now()): String {
        val days = daysBetween(today, target)
        return when {
            days > 1 -> "$days days"
            days == 1L -> "1 day"
            days == 0L -> "Today"
            else -> "${-days}d over"
        }
    }

    fun isOverdue(target: LocalDate, today: LocalDate = LocalDate.now()): Boolean = target.isBefore(today)

    fun isWithinDays(target: LocalDate, days: Long, today: LocalDate = LocalDate.now()): Boolean {
        val diff = daysBetween(today, target)
        return diff in 0..days
    }
}
