package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.model.Priority
import com.example.data.local.model.RecurrenceType
import kotlinx.serialization.Serializable

/**
 * Primary Room entity representing a user reminder stored locally.
 *
 * @property customDaysMask Bitmask for Monday (bit 0) through Sunday (bit 6) when [recurrenceType]
 * is [RecurrenceType.CUSTOM_DAYS].
 */
@Serializable
@Entity(
    tableName = "reminders",
    indices = [
        Index(value = ["dueAtMillis"]),
        Index(value = ["categoryId"]),
        Index(value = ["isCompleted"])
    ]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val notes: String = "",
    val dueAtMillis: Long,
    val priority: Priority = Priority.MEDIUM,
    val categoryId: Long = 1L,
    val recurrenceType: RecurrenceType = RecurrenceType.NONE,
    val customDaysMask: Int = 0,
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val snoozedUntilMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    /**
     * Effective trigger time in epoch milliseconds, preferring active snooze over scheduled due time.
     */
    fun effectiveTriggerMillis(): Long = snoozedUntilMillis ?: dueAtMillis
}
