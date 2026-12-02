package com.example.domain

import com.example.data.local.model.RecurrenceType
import java.time.DayOfWeek
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale

/**
 * Pure domain utility calculating subsequent trigger timestamps and display labels
 * for recurring reminders.
 */
object RecurrenceEngine {

    /**
     * Bitmask helper converting a [DayOfWeek] to its 0-indexed bit (Mon = bit 0 .. Sun = bit 6).
     */
    fun bitForDay(dayOfWeek: DayOfWeek): Int = 1 shl (dayOfWeek.value - 1)

    fun isDaySelected(mask: Int, dayOfWeek: DayOfWeek): Boolean =
        (mask and bitForDay(dayOfWeek)) != 0

    fun toggleDay(mask: Int, dayOfWeek: DayOfWeek): Int =
        mask xor bitForDay(dayOfWeek)

    fun selectedDays(mask: Int): List<DayOfWeek> =
        DayOfWeek.entries.filter { isDaySelected(mask, it) }

    /**
     * Computes the next occurrence strictly after both [currentDueMillis] and [nowMillis].
     * Returns null if [recurrenceType] is [RecurrenceType.NONE].
     */
    fun computeNextOccurrenceMillis(
        currentDueMillis: Long,
        recurrenceType: RecurrenceType,
        customDaysMask: Int,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (recurrenceType == RecurrenceType.NONE) return null

        val anchor = Instant.ofEpochMilli(currentDueMillis).atZone(zoneId)
        val threshold = maxOf(currentDueMillis, nowMillis)

        return when (recurrenceType) {
            RecurrenceType.NONE -> null
            RecurrenceType.DAILY -> {
                var candidate = anchor.plusDays(1)
                while (candidate.toInstant().toEpochMilli() <= threshold) {
                    candidate = candidate.plusDays(1)
                }
                candidate.toInstant().toEpochMilli()
            }
            RecurrenceType.WEEKLY -> {
                var candidate = anchor.plusWeeks(1)
                while (candidate.toInstant().toEpochMilli() <= threshold) {
                    candidate = candidate.plusWeeks(1)
                }
                candidate.toInstant().toEpochMilli()
            }
            RecurrenceType.MONTHLY -> {
                val targetDay = anchor.dayOfMonth
                var monthsAhead = 1L
                var candidate = clampDayInMonth(anchor, monthsAhead, targetDay)
                while (candidate.toInstant().toEpochMilli() <= threshold && monthsAhead < 2400L) {
                    monthsAhead++
                    candidate = clampDayInMonth(anchor, monthsAhead, targetDay)
                }
                candidate.toInstant().toEpochMilli()
            }
            RecurrenceType.YEARLY -> {
                var yearsAhead = 1L
                var candidate = clampDayInYear(anchor, yearsAhead)
                while (candidate.toInstant().toEpochMilli() <= threshold && yearsAhead < 200L) {
                    yearsAhead++
                    candidate = clampDayInYear(anchor, yearsAhead)
                }
                candidate.toInstant().toEpochMilli()
            }
            RecurrenceType.CUSTOM_DAYS -> {
                val effectiveMask = if (customDaysMask == 0) bitForDay(anchor.dayOfWeek) else customDaysMask
                var candidate = anchor.plusDays(1)
                var steps = 0
                while (steps < 730) {
                    val millis = candidate.toInstant().toEpochMilli()
                    if (isDaySelected(effectiveMask, candidate.dayOfWeek) && millis > threshold) {
                        return millis
                    }
                    candidate = candidate.plusDays(1)
                    steps++
                }
                anchor.plusWeeks(1).toInstant().toEpochMilli()
            }
        }
    }

    private fun clampDayInMonth(
        anchor: ZonedDateTime,
        monthsAhead: Long,
        desiredDayOfMonth: Int
    ): ZonedDateTime {
        val baseMonth = YearMonth.from(anchor).plusMonths(monthsAhead)
        val safeDay = desiredDayOfMonth.coerceAtMost(baseMonth.lengthOfMonth())
        return anchor
            .withYear(baseMonth.year)
            .withMonth(baseMonth.monthValue)
            .withDayOfMonth(safeDay)
    }

    private fun clampDayInYear(anchor: ZonedDateTime, yearsAhead: Long): ZonedDateTime {
        val nextYear = anchor.year + yearsAhead.toInt()
        val ym = YearMonth.of(nextYear, anchor.monthValue)
        val safeDay = anchor.dayOfMonth.coerceAtMost(ym.lengthOfMonth())
        return anchor.withYear(nextYear).withDayOfMonth(safeDay)
    }

    /**
     * Human-readable summary for display inside reminder cards and editor chips.
     */
    fun formatSummary(
        recurrenceType: RecurrenceType,
        customDaysMask: Int,
        locale: Locale = Locale.getDefault()
    ): String {
        return when (recurrenceType) {
            RecurrenceType.NONE -> "One-time"
            RecurrenceType.DAILY -> "Daily"
            RecurrenceType.WEEKLY -> "Weekly"
            RecurrenceType.MONTHLY -> "Monthly"
            RecurrenceType.YEARLY -> "Yearly"
            RecurrenceType.CUSTOM_DAYS -> {
                val days = selectedDays(customDaysMask)
                if (days.isEmpty()) {
                    "Custom days"
                } else {
                    days.joinToString(", ") {
                        it.getDisplayName(TextStyle.SHORT, locale)
                    }
                }
            }
        }
    }
}
