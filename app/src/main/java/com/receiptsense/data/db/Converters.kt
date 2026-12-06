package com.receiptsense.data.db

import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalDate

/**
 * Dates are stored as epoch days and instants as epoch milliseconds so that records survive
 * timezone changes without drifting. The UI converts to the device zone at the edge.
 */
class Converters {

    @TypeConverter
    fun fromEpochDay(value: LocalDate?): Long? = value?.toEpochDay()

    @TypeConverter
    fun toLocalDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun fromInstant(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun toInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)
}
