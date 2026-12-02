package com.example.data.repository

import com.example.data.local.DayoraDatabase
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.ReminderDao
import com.example.data.local.dao.ReminderHistoryDao
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.ReminderHistoryEntity
import com.example.data.local.model.RecurrenceType
import com.example.domain.RecurrenceEngine
import com.example.notifications.AlarmScheduler
import kotlinx.coroutines.flow.Flow

/**
 * Single source of truth coordinating Room persistence and exact alarm scheduling.
 */
class ReminderRepository(
    private val reminderDao: ReminderDao,
    private val categoryDao: CategoryDao,
    private val historyDao: ReminderHistoryDao,
    private val alarmScheduler: AlarmScheduler
) {
    val allRemindersFlow: Flow<List<ReminderEntity>> = reminderDao.observeAll()
    val categoriesFlow: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val historyFlow: Flow<List<ReminderHistoryEntity>> = historyDao.observeAll()

    suspend fun ensureDefaultCategories() {
        if (categoryDao.count() == 0) {
            categoryDao.insertAll(DayoraDatabase.PREDEFINED_CATEGORIES)
        }
    }

    suspend fun getReminderById(id: Long): ReminderEntity? = reminderDao.getById(id)

    suspend fun getAllRemindersSync(): List<ReminderEntity> = reminderDao.getAllSync()

    suspend fun getAllCategoriesSync(): List<CategoryEntity> {
        ensureDefaultCategories()
        return categoryDao.getAllSync()
    }

    suspend fun getAllHistorySync(): List<ReminderHistoryEntity> = historyDao.getAllSync()

    suspend fun saveReminder(reminder: ReminderEntity, notificationsEnabled: Boolean = true): Long {
        val now = System.currentTimeMillis()
        return if (reminder.id == 0L) {
            val newEntity = reminder.copy(createdAtMillis = now, updatedAtMillis = now)
            val newId = reminderDao.insert(newEntity)
            val persisted = newEntity.copy(id = newId)
            if (notificationsEnabled && !persisted.isCompleted) {
                alarmScheduler.schedule(persisted)
            }
            newId
        } else {
            val updated = reminder.copy(updatedAtMillis = now)
            reminderDao.update(updated)
            if (notificationsEnabled && !updated.isCompleted) {
                alarmScheduler.schedule(updated)
            } else {
                alarmScheduler.cancel(updated.id)
            }
            updated.id
        }
    }

    suspend fun deleteReminder(reminder: ReminderEntity) {
        alarmScheduler.cancel(reminder.id)
        reminderDao.deleteById(reminder.id)
    }

    /**
     * Marks a reminder as completed.
     * - For non-recurring reminders, sets [ReminderEntity.isCompleted] = true and cancels alarm.
     * - For recurring reminders, records a snapshot in [ReminderHistoryEntity], advances
     *   [ReminderEntity.dueAtMillis] to the next occurrence, clears snooze, and schedules the next alarm.
     */
    suspend fun completeReminder(reminderId: Long, notificationsEnabled: Boolean = true) {
        val existing = reminderDao.getById(reminderId) ?: return
        val now = System.currentTimeMillis()
        alarmScheduler.cancel(existing.id)

        if (existing.recurrenceType != RecurrenceType.NONE) {
            historyDao.insert(
                ReminderHistoryEntity(
                    reminderId = existing.id,
                    title = existing.title,
                    description = existing.description,
                    notes = existing.notes,
                    categoryId = existing.categoryId,
                    priority = existing.priority,
                    scheduledAtMillis = existing.dueAtMillis,
                    completedAtMillis = now
                )
            )
            val nextMillis = RecurrenceEngine.computeNextOccurrenceMillis(
                currentDueMillis = existing.dueAtMillis,
                recurrenceType = existing.recurrenceType,
                customDaysMask = existing.customDaysMask,
                nowMillis = now
            )
            if (nextMillis != null) {
                val advanced = existing.copy(
                    dueAtMillis = nextMillis,
                    snoozedUntilMillis = null,
                    isCompleted = false,
                    completedAtMillis = null,
                    updatedAtMillis = now
                )
                reminderDao.update(advanced)
                if (notificationsEnabled) {
                    alarmScheduler.schedule(advanced)
                }
                return
            }
        }

        val completed = existing.copy(
            isCompleted = true,
            completedAtMillis = now,
            snoozedUntilMillis = null,
            updatedAtMillis = now
        )
        reminderDao.update(completed)
    }

    suspend fun reopenReminder(reminderId: Long, notificationsEnabled: Boolean = true) {
        val existing = reminderDao.getById(reminderId) ?: return
        val reopened = existing.copy(
            isCompleted = false,
            completedAtMillis = null,
            updatedAtMillis = System.currentTimeMillis()
        )
        reminderDao.update(reopened)
        if (notificationsEnabled) {
            alarmScheduler.schedule(reopened)
        }
    }

    suspend fun snoozeReminder(
        reminderId: Long,
        minutes: Int,
        notificationsEnabled: Boolean = true
    ) {
        val existing = reminderDao.getById(reminderId) ?: return
        if (existing.isCompleted) return
        val now = System.currentTimeMillis()
        val snoozedAt = now + minutes.coerceAtLeast(1) * 60_000L
        val updated = existing.copy(
            snoozedUntilMillis = snoozedAt,
            updatedAtMillis = now
        )
        reminderDao.update(updated)
        if (notificationsEnabled) {
            alarmScheduler.schedule(updated)
        }
    }

    suspend fun deleteHistoryEntry(entryId: Long) {
        historyDao.deleteById(entryId)
    }

    suspend fun createCategory(name: String, colorHex: Long, iconKey: String): Long {
        return categoryDao.insert(
            CategoryEntity(
                name = name.trim(),
                colorHex = colorHex,
                iconKey = iconKey,
                isPredefined = false
            )
        )
    }

    suspend fun updateCategory(category: CategoryEntity) {
        categoryDao.update(category)
    }

    suspend fun deleteCustomCategory(categoryId: Long) {
        // Reassign reminders in this custom category to "Other" (id = 6L) before deleting.
        val all = reminderDao.getAllSync()
        all.filter { it.categoryId == categoryId }.forEach { reminder ->
            reminderDao.update(reminder.copy(categoryId = 6L))
        }
        categoryDao.deleteCustomById(categoryId)
    }

    suspend fun replaceAllData(
        categories: List<CategoryEntity>,
        reminders: List<ReminderEntity>,
        history: List<ReminderHistoryEntity>
    ) {
        val existing = reminderDao.getPendingSync()
        existing.forEach { alarmScheduler.cancel(it.id) }

        reminderDao.deleteAll()
        historyDao.deleteAll()
        categoryDao.deleteAll()

        val restoredCategories = categories.ifEmpty { DayoraDatabase.PREDEFINED_CATEGORIES }
        categoryDao.insertAll(restoredCategories)
        if (reminders.isNotEmpty()) {
            reminderDao.insertAll(reminders)
        }
        if (history.isNotEmpty()) {
            historyDao.insertAll(history)
        }
    }
}
