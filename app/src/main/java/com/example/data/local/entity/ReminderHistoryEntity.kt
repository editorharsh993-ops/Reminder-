package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.Priority
import kotlinx.serialization.Serializable

/**
 * Room entity preserving completed occurrences of recurring reminders so history stays intact
 * even after the active reminder advances to its next occurrence.
 */
@Serializable
@Entity(
    tableName = "reminder_history",
    indices = [Index(value = ["completedAtMillis"])]
)
data class ReminderHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val reminderId: Long,
    val title: String,
    val description: String = "",
    val notes: String = "",
    val categoryId: Long,
    val priority: Priority,
    val scheduledAtMillis: Long,
    val completedAtMillis: Long
)
