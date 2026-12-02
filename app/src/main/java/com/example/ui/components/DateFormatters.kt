package com.example.ui.components

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateFormatters {
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    private val shortDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    private val fullDateFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.getDefault())
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    private val dayHeaderFormatter = DateTimeFormatter.ofPattern("EEEE", Locale.getDefault())
    private val dateTimeShortFormatter = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())

    fun formatTime(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val zdt = Instant.ofEpochMilli(millis).atZone(zoneId)
        return zdt.format(timeFormatter)
    }

    fun formatLocalTime(time: LocalTime): String = time.format(timeFormatter)

    fun formatShortDate(date: LocalDate): String = date.format(shortDateFormatter)

    fun formatFullDate(date: LocalDate): String = date.format(fullDateFormatter)

    fun formatMonthYear(yearMonth: YearMonth): String = yearMonth.format(monthYearFormatter)

    fun formatDayOfWeek(date: LocalDate): String = date.format(dayHeaderFormatter)

    fun formatDateTimeShort(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val zdt = Instant.ofEpochMilli(millis).atZone(zoneId)
        val date = zdt.toLocalDate()
        val today = LocalDate.now(zoneId)
        return when (date) {
            today -> "Today, ${zdt.format(timeFormatter)}"
            today.plusDays(1) -> "Tomorrow, ${zdt.format(timeFormatter)}"
            today.minusDays(1) -> "Yesterday, ${zdt.format(timeFormatter)}"
            else -> zdt.format(dateTimeShortFormatter)
        }
    }

    fun greetingForHour(hour: Int): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Quiet night"
    }

    fun toLocalDate(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
}
