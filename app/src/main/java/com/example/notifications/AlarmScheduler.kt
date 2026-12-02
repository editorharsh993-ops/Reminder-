package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.local.dao.ReminderDao
import com.example.data.local.entity.ReminderEntity
import com.example.data.preferences.PreferencesRepository

/**
 * Schedules, updates, and cancels exact local alarms via Android's [AlarmManager].
 */
class AlarmScheduler(
    private val context: Context,
    private val reminderDao: ReminderDao,
    private val preferencesRepository: PreferencesRepository
) {
    private val alarmManager: AlarmManager?
        get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        val manager = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun schedule(reminder: ReminderEntity) {
        if (reminder.isCompleted || reminder.id <= 0L) {
            if (reminder.id > 0L) cancel(reminder.id)
            return
        }
        val manager = alarmManager ?: return
        val now = System.currentTimeMillis()
        val rawTrigger = reminder.effectiveTriggerMillis()
        // Do not schedule stale overdue reminders on bulk reschedule, but allow slight clock skew
        if (rawTrigger < now - 60_000L) {
            return
        }
        val triggerAt = maxOf(rawTrigger, now + 500L)
        val pendingIntent = buildTriggerPendingIntent(reminder.id)

        try {
            if (canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            } else {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent
            )
        }
    }

    fun cancel(reminderId: Long) {
        if (reminderId <= 0L) return
        val manager = alarmManager ?: return
        val pendingIntent = buildTriggerPendingIntent(reminderId)
        manager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    suspend fun rescheduleAllPending() {
        val prefs = preferencesRepository.getPreferencesSync()
        val pending = reminderDao.getPendingSync()
        if (!prefs.notificationsEnabled) {
            pending.forEach { cancel(it.id) }
            return
        }
        pending.forEach { schedule(it) }
    }

    private fun buildTriggerPendingIntent(reminderId: Long): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ReminderAlarmReceiver.ACTION_TRIGGER_REMINDER
            putExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, reminderId)
        }
        val requestCode = (reminderId and 0x7FFFFFFFL).toInt()
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
