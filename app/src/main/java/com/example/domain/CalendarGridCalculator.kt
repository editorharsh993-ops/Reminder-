package com.example.domain

import com.example.data.local.model.WeekStartDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * Generates aligned 7-column Monthly (42 cells) and Weekly (7 cells) calendar grids
 * honoring the user's configured [WeekStartDay].
 */
object CalendarGridCalculator {

    fun orderedWeekdays(weekStartDay: WeekStartDay): List<DayOfWeek> {
        val start = firstDayOfWeek(weekStartDay)
        return (0 until 7).map { offset ->
            start.plus(offset.toLong())
        }
    }

    fun buildMonthGrid(yearMonth: YearMonth, weekStartDay: WeekStartDay): List<LocalDate> {
        val firstDay = yearMonth.atDay(1)
        val startOfWeek = firstDayOfWeek(weekStartDay)
        val leadingDays = (firstDay.dayOfWeek.value - startOfWeek.value + 7) % 7
        val gridStart = firstDay.minusDays(leadingDays.toLong())
        return (0 until 42).map { index -> gridStart.plusDays(index.toLong()) }
    }

    fun buildWeekStrip(anchorDate: LocalDate, weekStartDay: WeekStartDay): List<LocalDate> {
        val startOfWeek = firstDayOfWeek(weekStartDay)
        val leadingDays = (anchorDate.dayOfWeek.value - startOfWeek.value + 7) % 7
        val weekStart = anchorDate.minusDays(leadingDays.toLong())
        return (0 until 7).map { index -> weekStart.plusDays(index.toLong()) }
    }

    private fun firstDayOfWeek(weekStartDay: WeekStartDay): DayOfWeek =
        when (weekStartDay) {
            WeekStartDay.MONDAY -> DayOfWeek.MONDAY
            WeekStartDay.SUNDAY -> DayOfWeek.SUNDAY
        }
}
