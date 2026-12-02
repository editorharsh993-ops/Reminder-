package com.example.domain

import android.content.Context
import android.net.Uri
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.ReminderHistoryEntity
import com.example.data.preferences.PreferencesRepository
import com.example.data.preferences.UserPreferences
import com.example.data.repository.ReminderRepository
import com.example.notifications.AlarmScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class DayoraBackupPayload(
    val version: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val categories: List<CategoryEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val history: List<ReminderHistoryEntity> = emptyList(),
    val preferences: UserPreferences = UserPreferences()
)

data class BackupImportSummary(
    val remindersCount: Int,
    val categoriesCount: Int,
    val historyCount: Int
)

/**
 * Handles JSON export and import via Android's Storage Access Framework without requiring
 * broad external storage permissions.
 */
class BackupManager(
    private val context: Context,
    private val reminderRepository: ReminderRepository,
    private val preferencesRepository: PreferencesRepository,
    private val alarmScheduler: AlarmScheduler
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = DayoraBackupPayload(
                version = 1,
                exportedAtMillis = System.currentTimeMillis(),
                categories = reminderRepository.getAllCategoriesSync(),
                reminders = reminderRepository.getAllRemindersSync(),
                history = reminderRepository.getAllHistorySync(),
                preferences = preferencesRepository.getPreferencesSync()
            )
            val encoded = json.encodeToString(DayoraBackupPayload.serializer(), payload)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(encoded.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Unable to open destination file")
            payload.reminders.size
        }
    }

    suspend fun importFromUri(uri: Uri): Result<BackupImportSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to read backup file")
            val payload = json.decodeFromString(DayoraBackupPayload.serializer(), raw)
            reminderRepository.replaceAllData(
                categories = payload.categories,
                reminders = payload.reminders,
                history = payload.history
            )
            preferencesRepository.restorePreferences(payload.preferences)
            alarmScheduler.rescheduleAllPending()
            BackupImportSummary(
                remindersCount = payload.reminders.size,
                categoriesCount = payload.categories.size,
                historyCount = payload.history.size
            )
        }
    }
}
