package com.example.data.local.model

import kotlinx.serialization.Serializable

/**
 * Priority level assigned to each reminder.
 */
@Serializable
enum class Priority(val sortWeight: Int, val label: String) {
    LOW(1, "Low"),
    MEDIUM(2, "Medium"),
    HIGH(3, "High")
}

/**
 * Supported recurrence schedules for reminders.
 */
@Serializable
enum class RecurrenceType(val label: String) {
    NONE("Once"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
    CUSTOM_DAYS("Custom Days")
}

/**
 * Application appearance modes.
 */
@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

/**
 * Default calendar view modes.
 */
@Serializable
enum class CalendarViewMode(val label: String) {
    MONTHLY("Monthly"),
    WEEKLY("Weekly")
}

/**
 * First day of the week shown in calendar grids.
 */
@Serializable
enum class WeekStartDay(val label: String) {
    MONDAY("Monday"),
    SUNDAY("Sunday")
}

/**
 * Status filters on the All Reminders screen.
 */
enum class ReminderStatusFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    OVERDUE("Overdue"),
    HISTORY("History")
}

/**
 * Sort options on the All Reminders screen.
 */
enum class ReminderSortOrder(val label: String) {
    DATE_ASC("Earliest first"),
    DATE_DESC("Latest first"),
    PRIORITY_DESC("Highest priority")
}
