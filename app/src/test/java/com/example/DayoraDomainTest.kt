package com.example

import com.example.data.local.model.RecurrenceType
import com.example.data.local.model.WeekStartDay
import com.example.domain.CalendarGridCalculator
import com.example.domain.RecurrenceEngine
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayoraDomainTest {

    private val utcZone = ZoneId.of("UTC")

    @Test
    fun `daily recurrence advances to next future day preserving time`() {
        val base = ZonedDateTime.of(2026, 12, 2, 9, 30, 0, 0, utcZone)
            .toInstant().toEpochMilli()
        val next = RecurrenceEngine.computeNextOccurrenceMillis(
            currentDueMillis = base,
            recurrenceType = RecurrenceType.DAILY,
            customDaysMask = 0,
            nowMillis = base + 60_000L,
            zoneId = utcZone
        )
        assertNotNull(next)
        val nextZdt = Instant.ofEpochMilli(next!!).atZone(utcZone)
        assertEquals(LocalDate.of(2026, 12, 3), nextZdt.toLocalDate())
        assertEquals(LocalTime.of(9, 30), nextZdt.toLocalTime())
    }

    @Test
    fun `monthly recurrence clamps Jan 31 to Feb 28 in non-leap year`() {
        val jan31 = ZonedDateTime.of(2026, 1, 31, 8, 0, 0, 0, utcZone)
            .toInstant().toEpochMilli()
        val next = RecurrenceEngine.computeNextOccurrenceMillis(
            currentDueMillis = jan31,
            recurrenceType = RecurrenceType.MONTHLY,
            customDaysMask = 0,
            nowMillis = jan31 + 1000L,
            zoneId = utcZone
        )
        assertNotNull(next)
        val nextZdt = Instant.ofEpochMilli(next!!).atZone(utcZone)
        assertEquals(LocalDate.of(2026, 2, 28), nextZdt.toLocalDate())
    }

    @Test
    fun `custom days recurrence picks next enabled weekday`() {
        // 2026-12-02 is Wednesday
        val wed = ZonedDateTime.of(2026, 12, 2, 14, 0, 0, 0, utcZone)
            .toInstant().toEpochMilli()
        val mask = RecurrenceEngine.bitForDay(DayOfWeek.MONDAY) or
            RecurrenceEngine.bitForDay(DayOfWeek.FRIDAY)
        val next = RecurrenceEngine.computeNextOccurrenceMillis(
            currentDueMillis = wed,
            recurrenceType = RecurrenceType.CUSTOM_DAYS,
            customDaysMask = mask,
            nowMillis = wed + 1000L,
            zoneId = utcZone
        )
        assertNotNull(next)
        val nextZdt = Instant.ofEpochMilli(next!!).atZone(utcZone)
        assertEquals(DayOfWeek.FRIDAY, nextZdt.dayOfWeek)
        assertEquals(LocalDate.of(2026, 12, 4), nextZdt.toLocalDate())
    }

    @Test
    fun `one-time recurrence returns null`() {
        val base = 1_700_000_000_000L
        assertNull(
            RecurrenceEngine.computeNextOccurrenceMillis(
                currentDueMillis = base,
                recurrenceType = RecurrenceType.NONE,
                customDaysMask = 0,
                nowMillis = base,
                zoneId = utcZone
            )
        )
    }

    @Test
    fun `calendar grid aligns 42 cells starting on Monday or Sunday`() {
        val dec2026 = YearMonth.of(2026, 12) // Dec 1, 2026 is Tuesday
        val mondayGrid = CalendarGridCalculator.buildMonthGrid(dec2026, WeekStartDay.MONDAY)
        assertEquals(42, mondayGrid.size)
        assertEquals(DayOfWeek.MONDAY, mondayGrid.first().dayOfWeek)
        assertEquals(LocalDate.of(2026, 11, 30), mondayGrid.first())
        assertTrue(mondayGrid.contains(LocalDate.of(2026, 12, 31)))

        val sundayGrid = CalendarGridCalculator.buildMonthGrid(dec2026, WeekStartDay.SUNDAY)
        assertEquals(42, sundayGrid.size)
        assertEquals(DayOfWeek.SUNDAY, sundayGrid.first().dayOfWeek)
        assertEquals(LocalDate.of(2026, 11, 29), sundayGrid.first())
    }
}
