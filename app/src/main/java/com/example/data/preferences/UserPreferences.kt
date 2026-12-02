package com.example.data.preferences

import com.example.data.local.model.CalendarViewMode
import com.example.data.local.model.ThemeMode
import com.example.data.local.model.WeekStartDay
import kotlinx.serialization.Serializable

/**
 * Persisted user settings stored via Jetpack DataStore.
 */
@Serializable
data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val defaultSnoozeMinutes: Int = 10,
    val weekStartDay: WeekStartDay = WeekStartDay.MONDAY,
    val defaultCalendarView: CalendarViewMode = CalendarViewMode.MONTHLY
)
