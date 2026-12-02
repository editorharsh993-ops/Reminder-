package com.example

import android.app.AlarmManager
import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DayoraDatabase
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.model.Priority
import com.example.data.local.model.RecurrenceType
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.ReminderRepository
import com.example.domain.BackupManager
import com.example.notifications.AlarmScheduler
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches DAYORA`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("DAYORA", context.getString(R.string.app_name))
    }

    @Test
    fun `navigation across all 4 tabs and creating a reminder works end to end`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_add_button").assertIsDisplayed()

        // Open Quick Add and create a reminder
        composeTestRule.onNodeWithTag("quick_add_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reminder_title_input").performTextInput("Morning Stretch")
        composeTestRule.onNodeWithTag("priority_high").performClick()
        composeTestRule.onNodeWithTag("save_reminder_button").performClick()
        composeTestRule.waitForIdle()

        // Navigate to All Reminders and verify it appears
        composeTestRule.onNodeWithTag("nav_all_reminders").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Morning Stretch").assertIsDisplayed()

        // Navigate to Calendar and Settings
        composeTestRule.onNodeWithTag("nav_calendar").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("calendar_mode_monthly").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("export_backup_button"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("export_backup_button").assertIsDisplayed()
    }

    @Test
    fun `room persistence, recurring completion history, alarm scheduling, and backup round-trip`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DayoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefsRepo = PreferencesRepository(context)
            val scheduler = AlarmScheduler(context, db.reminderDao(), prefsRepo)
            val repo = ReminderRepository(
                reminderDao = db.reminderDao(),
                categoryDao = db.categoryDao(),
                historyDao = db.reminderHistoryDao(),
                alarmScheduler = scheduler
            )
            repo.ensureDefaultCategories()
            val categories = repo.getAllCategoriesSync()
            assertEquals(6, categories.size)

            val futureMillis = System.currentTimeMillis() + 3_600_000L
            val id = repo.saveReminder(
                ReminderEntity(
                    title = "Take Vitamins",
                    description = "With breakfast",
                    notes = "Vitamin D3",
                    dueAtMillis = futureMillis,
                    priority = Priority.HIGH,
                    categoryId = 4L,
                    recurrenceType = RecurrenceType.DAILY
                )
            )
            assertTrue(id > 0L)

            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            assertTrue(shadowOf(alarmManager).scheduledAlarms.isNotEmpty())

            // Complete recurring reminder: records history and advances next due time
            repo.completeReminder(id)
            val updated = repo.getReminderById(id)
            assertNotNull(updated)
            assertTrue(!updated!!.isCompleted)
            assertTrue(updated.dueAtMillis > futureMillis)
            assertEquals(1, repo.getAllHistorySync().size)

            // Backup export & restore
            val backupFile = File(context.cacheDir, "test_backup.json")
            val backupUri = Uri.fromFile(backupFile)
            val backupManager = BackupManager(context, repo, prefsRepo, scheduler)
            val exported = backupManager.exportToUri(backupUri)
            assertEquals(1, exported.getOrThrow())

            db.reminderDao().deleteAll()
            assertEquals(0, repo.getAllRemindersSync().size)

            val imported = backupManager.importFromUri(backupUri)
            assertEquals(1, imported.getOrThrow().remindersCount)
            assertEquals("Take Vitamins", repo.getAllRemindersSync().first().title)
        } finally {
            db.close()
        }
    }
}
