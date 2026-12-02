package com.example

import android.app.Application
import android.content.Context
import com.example.data.local.DayoraDatabase
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.ReminderRepository
import com.example.domain.BackupManager
import com.example.notifications.AlarmScheduler
import com.example.notifications.NotificationChannels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Simple manual dependency container keeping architecture clean without external DI overhead.
 */
class DayoraAppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: DayoraDatabase by lazy { DayoraDatabase.getInstance(appContext) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(appContext) }
    val alarmScheduler: AlarmScheduler by lazy {
        AlarmScheduler(
            context = appContext,
            reminderDao = database.reminderDao(),
            preferencesRepository = preferencesRepository
        )
    }
    val reminderRepository: ReminderRepository by lazy {
        ReminderRepository(
            reminderDao = database.reminderDao(),
            categoryDao = database.categoryDao(),
            historyDao = database.reminderHistoryDao(),
            alarmScheduler = alarmScheduler
        )
    }
    val backupManager: BackupManager by lazy {
        BackupManager(
            context = appContext,
            reminderRepository = reminderRepository,
            preferencesRepository = preferencesRepository,
            alarmScheduler = alarmScheduler
        )
    }
}

class DayoraApplication : Application() {
    lateinit var container: DayoraAppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = DayoraAppContainer(this)
        NotificationChannels.ensureCreated(this)
        appScope.launch {
            container.reminderRepository.ensureDefaultCategories()
        }
    }

    companion object {
        fun from(context: Context): DayoraApplication =
            context.applicationContext as DayoraApplication
    }
}
