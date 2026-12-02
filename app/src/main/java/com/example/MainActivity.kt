package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.notifications.ReminderAlarmReceiver
import com.example.ui.DayoraApp
import com.example.ui.DayoraViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: DayoraViewModel by viewModels {
        DayoraViewModel.factory(DayoraApplication.from(this))
    }

    private var deepLinkReminderId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkReminderId = extractReminderId(intent)

        setContent {
            DayoraApp(
                viewModel = viewModel,
                initialReminderId = deepLinkReminderId
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val id = extractReminderId(intent)
        if (id != null && id > 0L) {
            deepLinkReminderId = id
            viewModel.openReminderById(id)
        }
    }

    private fun extractReminderId(intent: Intent?): Long? {
        if (intent == null) return null
        val openId = intent.getLongExtra(ReminderAlarmReceiver.EXTRA_OPEN_REMINDER_ID, -1L)
        if (openId > 0L) return openId
        val fallbackId = intent.getLongExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, -1L)
        return fallbackId.takeIf { it > 0L }
    }
}
