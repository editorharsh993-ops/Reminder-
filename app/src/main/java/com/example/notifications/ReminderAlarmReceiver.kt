package com.example.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.DayoraApplication
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * BroadcastReceiver handling scheduled reminder triggers as well as direct notification
 * actions (Mark Done and Snooze).
 */
class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0L) return

        val action = intent.action ?: return
        val pendingResult = goAsync()
        val app = DayoraApplication.from(context)

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                NotificationChannels.ensureCreated(context)
                val prefs = app.container.preferencesRepository.getPreferencesSync()

                when (action) {
                    ACTION_TRIGGER_REMINDER -> {
                        if (!prefs.notificationsEnabled) return@launch
                        if (!NotificationChannels.hasPostNotificationsPermission(context)) return@launch

                        val reminder = app.container.reminderRepository.getReminderById(reminderId)
                            ?: return@launch
                        if (reminder.isCompleted) return@launch

                        val category = app.container.reminderRepository
                            .getAllCategoriesSync()
                            .firstOrNull { it.id == reminder.categoryId }

                        val channelId = NotificationChannels.channelIdForPriority(reminder.priority)
                        val bodyText = buildString {
                            if (reminder.description.isNotBlank()) {
                                append(reminder.description.trim())
                            } else if (category != null) {
                                append(category.name)
                            }
                            if (reminder.notes.isNotBlank()) {
                                if (isNotEmpty()) append("\n")
                                append(reminder.notes.trim())
                            }
                        }.ifBlank { "Scheduled reminder" }

                        val openAppIntent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(EXTRA_OPEN_REMINDER_ID, reminder.id)
                        }
                        val contentPendingIntent = PendingIntent.getActivity(
                            context,
                            notificationCode(reminder.id, 0),
                            openAppIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )

                        val doneIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                            this.action = ACTION_MARK_COMPLETE
                            putExtra(EXTRA_REMINDER_ID, reminder.id)
                        }
                        val donePendingIntent = PendingIntent.getBroadcast(
                            context,
                            notificationCode(reminder.id, 1),
                            doneIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )

                        val quickMinutes = prefs.defaultSnoozeMinutes
                        val quickSnoozeIntent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                            this.action = ACTION_SNOOZE
                            putExtra(EXTRA_REMINDER_ID, reminder.id)
                            putExtra(EXTRA_SNOOZE_MINUTES, quickMinutes)
                        }
                        val quickSnoozePendingIntent = PendingIntent.getBroadcast(
                            context,
                            notificationCode(reminder.id, 2),
                            quickSnoozeIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )

                        val pickerIntent = Intent(context, SnoozePickerActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(EXTRA_REMINDER_ID, reminder.id)
                            putExtra(EXTRA_REMINDER_TITLE, reminder.title)
                        }
                        val pickerPendingIntent = PendingIntent.getActivity(
                            context,
                            notificationCode(reminder.id, 3),
                            pickerIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )

                        val notification = NotificationCompat.Builder(context, channelId)
                            .setSmallIcon(R.drawable.ic_stat_dayora)
                            .setContentTitle(reminder.title)
                            .setContentText(bodyText)
                            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
                            .setSubText(category?.name ?: "DAYORA")
                            .setPriority(
                                if (reminder.priority == com.example.data.local.model.Priority.HIGH) {
                                    NotificationCompat.PRIORITY_HIGH
                                } else {
                                    NotificationCompat.PRIORITY_DEFAULT
                                }
                            )
                            .setAutoCancel(true)
                            .setContentIntent(contentPendingIntent)
                            .addAction(0, context.getString(R.string.action_mark_done), donePendingIntent)
                            .addAction(0, "Snooze ${quickMinutes}m", quickSnoozePendingIntent)
                            .addAction(0, context.getString(R.string.action_snooze_options), pickerPendingIntent)
                            .build()

                        NotificationManagerCompat.from(context)
                            .notify(notificationId(reminder.id), notification)
                    }

                    ACTION_MARK_COMPLETE -> {
                        app.container.reminderRepository.completeReminder(
                            reminderId = reminderId,
                            notificationsEnabled = prefs.notificationsEnabled
                        )
                        NotificationManagerCompat.from(context).cancel(notificationId(reminderId))
                    }

                    ACTION_SNOOZE -> {
                        val minutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, prefs.defaultSnoozeMinutes)
                        app.container.reminderRepository.snoozeReminder(
                            reminderId = reminderId,
                            minutes = minutes,
                            notificationsEnabled = prefs.notificationsEnabled
                        )
                        NotificationManagerCompat.from(context).cancel(notificationId(reminderId))
                    }
                }
            } catch (_: SecurityException) {
                // Notification permission may have been revoked after scheduling.
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_REMINDER = "com.example.dayora.ACTION_TRIGGER_REMINDER"
        const val ACTION_MARK_COMPLETE = "com.example.dayora.ACTION_MARK_COMPLETE"
        const val ACTION_SNOOZE = "com.example.dayora.ACTION_SNOOZE"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
        const val EXTRA_OPEN_REMINDER_ID = "extra_open_reminder_id"

        fun notificationId(reminderId: Long): Int = (reminderId and 0x7FFFFFFFL).toInt()

        private fun notificationCode(reminderId: Long, slot: Int): Int {
            return ((reminderId * 10L + slot) and 0x7FFFFFFFL).toInt()
        }
    }
}
