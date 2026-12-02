package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.DayoraApplication
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.ReminderHistoryEntity
import com.example.data.local.model.CalendarViewMode
import com.example.data.local.model.ThemeMode
import com.example.data.local.model.WeekStartDay
import com.example.data.preferences.PreferencesRepository
import com.example.data.preferences.UserPreferences
import com.example.data.repository.ReminderRepository
import com.example.domain.BackupManager
import com.example.notifications.AlarmScheduler
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReminderEditorState(
    val editingReminder: ReminderEntity? = null,
    val preselectedDate: LocalDate? = null
)

sealed interface UiEvent {
    data class ShowSnackbar(
        val message: String,
        val deletedReminder: ReminderEntity? = null
    ) : UiEvent
}

data class DayoraUiState(
    val nowMillis: Long = System.currentTimeMillis(),
    val reminders: List<ReminderEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val history: List<ReminderHistoryEntity> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val selectedCalendarDate: LocalDate = LocalDate.now(),
    val editorState: ReminderEditorState? = null
) {
    val categoryMap: Map<Long, CategoryEntity>
        get() = categories.associateBy { it.id }

    val pendingCount: Int
        get() = reminders.count { !it.isCompleted }

    val completedCount: Int
        get() = reminders.count { it.isCompleted } + history.size
}

class DayoraViewModel(
    private val reminderRepository: ReminderRepository,
    private val preferencesRepository: PreferencesRepository,
    private val alarmScheduler: AlarmScheduler,
    private val backupManager: BackupManager
) : ViewModel() {

    private val tickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(15_000L)
        }
    }

    private val selectedCalendarDate = MutableStateFlow(LocalDate.now())
    private val editorState = MutableStateFlow<ReminderEditorState?>(null)

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val dataFlow = combine(
        reminderRepository.allRemindersFlow,
        reminderRepository.categoriesFlow,
        reminderRepository.historyFlow,
        preferencesRepository.preferencesFlow
    ) { reminders, categories, history, prefs ->
        DataBundle(reminders, categories, history, prefs)
    }

    val uiState: StateFlow<DayoraUiState> = combine(
        tickerFlow,
        dataFlow,
        selectedCalendarDate,
        editorState
    ) { now, bundle, calDate, editor ->
        DayoraUiState(
            nowMillis = now,
            reminders = bundle.reminders,
            categories = bundle.categories,
            history = bundle.history,
            preferences = bundle.preferences,
            selectedCalendarDate = calDate,
            editorState = editor
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DayoraUiState()
    )

    fun selectCalendarDate(date: LocalDate) {
        selectedCalendarDate.value = date
    }

    fun openNewReminder(preselectedDate: LocalDate? = null) {
        editorState.value = ReminderEditorState(
            editingReminder = null,
            preselectedDate = preselectedDate
        )
    }

    fun openEditReminder(reminder: ReminderEntity) {
        editorState.value = ReminderEditorState(
            editingReminder = reminder,
            preselectedDate = null
        )
    }

    fun openReminderById(reminderId: Long) {
        if (reminderId <= 0L) return
        viewModelScope.launch {
            val found = reminderRepository.getReminderById(reminderId)
            if (found != null) {
                editorState.value = ReminderEditorState(editingReminder = found)
            }
        }
    }

    fun closeEditor() {
        editorState.value = null
    }

    fun saveReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            reminderRepository.saveReminder(
                reminder = reminder,
                notificationsEnabled = prefs.notificationsEnabled
            )
            editorState.value = null
            _events.emit(
                UiEvent.ShowSnackbar(
                    if (reminder.id == 0L) "Reminder scheduled" else "Reminder updated"
                )
            )
        }
    }

    fun toggleReminderCompletion(reminder: ReminderEntity) {
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            if (reminder.isCompleted) {
                reminderRepository.reopenReminder(reminder.id, prefs.notificationsEnabled)
                _events.emit(UiEvent.ShowSnackbar("Moved back to pending"))
            } else {
                reminderRepository.completeReminder(reminder.id, prefs.notificationsEnabled)
                _events.emit(
                    UiEvent.ShowSnackbar(
                        if (reminder.recurrenceType.name != "NONE") {
                            "Completed and scheduled next occurrence"
                        } else {
                            "Reminder completed"
                        }
                    )
                )
            }
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            reminderRepository.deleteReminder(reminder)
            if (editorState.value?.editingReminder?.id == reminder.id) {
                editorState.value = null
            }
            _events.emit(
                UiEvent.ShowSnackbar(
                    message = "Reminder deleted",
                    deletedReminder = reminder
                )
            )
        }
    }

    fun restoreDeletedReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            reminderRepository.saveReminder(
                reminder = reminder.copy(id = 0L),
                notificationsEnabled = prefs.notificationsEnabled
            )
        }
    }

    fun deleteHistoryEntry(entryId: Long) {
        viewModelScope.launch {
            reminderRepository.deleteHistoryEntry(entryId)
        }
    }

    fun createCategory(name: String, colorHex: Long, iconKey: String) {
        viewModelScope.launch {
            reminderRepository.createCategory(name, colorHex, iconKey)
            _events.emit(UiEvent.ShowSnackbar("Category \"$name\" added"))
        }
    }

    fun updateCategory(category: CategoryEntity) {
        viewModelScope.launch {
            reminderRepository.updateCategory(category)
        }
    }

    fun deleteCustomCategory(categoryId: Long) {
        viewModelScope.launch {
            reminderRepository.deleteCustomCategory(categoryId)
            _events.emit(UiEvent.ShowSnackbar("Category deleted"))
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setUseDynamicColor(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setNotificationsEnabled(enabled)
            alarmScheduler.rescheduleAllPending()
        }
    }

    fun setDefaultSnoozeMinutes(minutes: Int) {
        viewModelScope.launch { preferencesRepository.setDefaultSnoozeMinutes(minutes) }
    }

    fun setWeekStartDay(day: WeekStartDay) {
        viewModelScope.launch { preferencesRepository.setWeekStartDay(day) }
    }

    fun setDefaultCalendarView(mode: CalendarViewMode) {
        viewModelScope.launch { preferencesRepository.setDefaultCalendarView(mode) }
    }

    fun canScheduleExactAlarms(): Boolean = alarmScheduler.canScheduleExactAlarms()

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val result = backupManager.exportToUri(uri)
            result.onSuccess { count ->
                _events.emit(UiEvent.ShowSnackbar("Exported $count reminders to backup"))
            }.onFailure {
                _events.emit(UiEvent.ShowSnackbar("Backup export failed"))
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val result = backupManager.importFromUri(uri)
            result.onSuccess { summary ->
                _events.emit(
                    UiEvent.ShowSnackbar(
                        "Restored ${summary.remindersCount} reminders & ${summary.categoriesCount} categories"
                    )
                )
            }.onFailure {
                _events.emit(UiEvent.ShowSnackbar("Invalid backup file"))
            }
        }
    }

    private data class DataBundle(
        val reminders: List<ReminderEntity>,
        val categories: List<CategoryEntity>,
        val history: List<ReminderHistoryEntity>,
        val preferences: UserPreferences
    )

    companion object {
        fun factory(app: DayoraApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return DayoraViewModel(
                        reminderRepository = app.container.reminderRepository,
                        preferencesRepository = app.container.preferencesRepository,
                        alarmScheduler = app.container.alarmScheduler,
                        backupManager = app.container.backupManager
                    ) as T
                }
            }
    }
}
