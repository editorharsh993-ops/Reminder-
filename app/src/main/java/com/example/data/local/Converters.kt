package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.local.model.Priority
import com.example.data.local.model.RecurrenceType

/**
 * Room type converters for storing enums cleanly as text.
 */
class Converters {
    @TypeConverter
    fun fromPriority(priority: Priority): String = priority.name

    @TypeConverter
    fun toPriority(raw: String): Priority =
        runCatching { Priority.valueOf(raw) }.getOrDefault(Priority.MEDIUM)

    @TypeConverter
    fun fromRecurrenceType(type: RecurrenceType): String = type.name

    @TypeConverter
    fun toRecurrenceType(raw: String): RecurrenceType =
        runCatching { RecurrenceType.valueOf(raw) }.getOrDefault(RecurrenceType.NONE)
}
