package com.example.notifications

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.app.NotificationManagerCompat
import com.example.DayoraApplication
import com.example.ui.theme.DayoraTheme
import kotlinx.coroutines.launch

/**
 * Lightweight translucent dialog activity launched from a notification action so users can pick
 * a quick snooze interval (5, 10, or 30 minutes) without interrupting their current workflow.
 */
class SnoozePickerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val reminderId = intent.getLongExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, -1L)
        val reminderTitle = intent.getStringExtra(ReminderAlarmReceiver.EXTRA_REMINDER_TITLE).orEmpty()

        if (reminderId <= 0L) {
            finish()
            return
        }

        val app = DayoraApplication.from(this)

        setContent {
            val scope = rememberCoroutineScope()
            DayoraTheme {
                Dialog(onDismissRequest = { finish() }) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Snooze,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Snooze Reminder",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            if (reminderTitle.isNotBlank()) {
                                Text(
                                    text = reminderTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            listOf(5, 10, 30).forEach { minutes ->
                                FilledTonalButton(
                                    onClick = {
                                        scope.launch {
                                            val prefs = app.container.preferencesRepository.getPreferencesSync()
                                            app.container.reminderRepository.snoozeReminder(
                                                reminderId = reminderId,
                                                minutes = minutes,
                                                notificationsEnabled = prefs.notificationsEnabled
                                            )
                                            NotificationManagerCompat.from(this@SnoozePickerActivity)
                                                .cancel(ReminderAlarmReceiver.notificationId(reminderId))
                                            Toast.makeText(
                                                this@SnoozePickerActivity,
                                                "Snoozed for $minutes minutes",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            finish()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors()
                                ) {
                                    Text("$minutes minutes")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { finish() }) {
                                    Text("Cancel")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
