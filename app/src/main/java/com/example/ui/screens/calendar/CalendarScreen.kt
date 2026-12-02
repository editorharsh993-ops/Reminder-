package com.example.ui.screens.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.model.CalendarViewMode
import com.example.domain.CalendarGridCalculator
import com.example.ui.DayoraUiState
import com.example.ui.components.DateFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ReminderCard
import com.example.ui.components.priorityColor
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * Full-featured Calendar screen supporting Monthly (default, Monday-start) and Weekly views,
 * aligned weekday columns, reminder dot indicators, date agenda list, and adaptive two-pane layout.
 */
@Composable
fun CalendarScreen(
    uiState: DayoraUiState,
    isExpandedWidth: Boolean,
    onSelectDate: (LocalDate) -> Unit,
    onAddReminderForDate: (LocalDate) -> Unit,
    onEditReminder: (ReminderEntity) -> Unit,
    onToggleComplete: (ReminderEntity) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val zoneId = ZoneId.systemDefault()
    val today = remember(uiState.nowMillis) { DateFormatters.toLocalDate(uiState.nowMillis, zoneId) }

    var viewMode by remember(uiState.preferences.defaultCalendarView) {
        mutableStateOf(uiState.preferences.defaultCalendarView)
    }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(uiState.selectedCalendarDate)) }

    LaunchedEffect(uiState.selectedCalendarDate) {
        visibleMonth = YearMonth.from(uiState.selectedCalendarDate)
    }

    val remindersByDate = remember(uiState.reminders) {
        uiState.reminders
            .filter { !it.isCompleted }
            .groupBy { DateFormatters.toLocalDate(it.effectiveTriggerMillis(), zoneId) }
    }

    val selectedDateReminders = remember(uiState.reminders, uiState.selectedCalendarDate) {
        uiState.reminders
            .filter { DateFormatters.toLocalDate(it.effectiveTriggerMillis(), zoneId) == uiState.selectedCalendarDate }
            .sortedWith(compareBy<ReminderEntity> { it.isCompleted }.thenBy { it.effectiveTriggerMillis() })
    }

    val calendarCard: @Composable (Modifier) -> Unit = { cardModifier ->
        CalendarGridCard(
            modifier = cardModifier,
            viewMode = viewMode,
            onViewModeChange = { viewMode = it },
            visibleMonth = visibleMonth,
            selectedDate = uiState.selectedCalendarDate,
            today = today,
            weekStartDay = uiState.preferences.weekStartDay,
            remindersByDate = remindersByDate,
            onPreviousPeriod = {
                if (viewMode == CalendarViewMode.MONTHLY) {
                    visibleMonth = visibleMonth.minusMonths(1)
                } else {
                    val prevWeek = uiState.selectedCalendarDate.minusWeeks(1)
                    onSelectDate(prevWeek)
                    visibleMonth = YearMonth.from(prevWeek)
                }
            },
            onNextPeriod = {
                if (viewMode == CalendarViewMode.MONTHLY) {
                    visibleMonth = visibleMonth.plusMonths(1)
                } else {
                    val nextWeek = uiState.selectedCalendarDate.plusWeeks(1)
                    onSelectDate(nextWeek)
                    visibleMonth = YearMonth.from(nextWeek)
                }
            },
            onJumpToday = {
                visibleMonth = YearMonth.from(today)
                onSelectDate(today)
            },
            onDateClick = { clicked ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelectDate(clicked)
                visibleMonth = YearMonth.from(clicked)
            }
        )
    }

    if (isExpandedWidth) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight()
            ) {
                calendarCard(Modifier.fillMaxWidth())
            }
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                item(key = "agenda_header") {
                    SelectedDateHeader(
                        selectedDate = uiState.selectedCalendarDate,
                        count = selectedDateReminders.size,
                        onAddForDate = { onAddReminderForDate(uiState.selectedCalendarDate) }
                    )
                }
                if (selectedDateReminders.isEmpty()) {
                    item(key = "agenda_empty") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            EmptyStateView(
                                imageRes = R.drawable.img_empty_calendar,
                                title = "No reminders on this day",
                                subtitle = "Add an event or task directly for ${DateFormatters.formatShortDate(uiState.selectedCalendarDate)}.",
                                actionLabel = "Add for This Date",
                                onActionClick = { onAddReminderForDate(uiState.selectedCalendarDate) }
                            )
                        }
                    }
                } else {
                    items(selectedDateReminders, key = { it.id }) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            category = uiState.categoryMap[reminder.categoryId],
                            nowMillis = uiState.nowMillis,
                            onToggleComplete = { onToggleComplete(reminder) },
                            onClick = { onEditReminder(reminder) },
                            onDelete = { onDeleteReminder(reminder) }
                        )
                    }
                }
            }
        }
    } else {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "calendar_card") {
                    calendarCard(Modifier.fillMaxWidth())
                }
                item(key = "agenda_header") {
                    SelectedDateHeader(
                        selectedDate = uiState.selectedCalendarDate,
                        count = selectedDateReminders.size,
                        onAddForDate = { onAddReminderForDate(uiState.selectedCalendarDate) }
                    )
                }
                if (selectedDateReminders.isEmpty()) {
                    item(key = "agenda_empty") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            EmptyStateView(
                                imageRes = R.drawable.img_empty_calendar,
                                title = "No reminders on this day",
                                subtitle = "Tap below to schedule something for ${DateFormatters.formatShortDate(uiState.selectedCalendarDate)}.",
                                actionLabel = "Add for This Date",
                                onActionClick = { onAddReminderForDate(uiState.selectedCalendarDate) }
                            )
                        }
                    }
                } else {
                    items(selectedDateReminders, key = { it.id }) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            category = uiState.categoryMap[reminder.categoryId],
                            nowMillis = uiState.nowMillis,
                            onToggleComplete = { onToggleComplete(reminder) },
                            onClick = { onEditReminder(reminder) },
                            onDelete = { onDeleteReminder(reminder) }
                        )
                    }
                }
                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }
}

@Composable
private fun CalendarGridCard(
    viewMode: CalendarViewMode,
    onViewModeChange: (CalendarViewMode) -> Unit,
    visibleMonth: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    weekStartDay: com.example.data.local.model.WeekStartDay,
    remindersByDate: Map<LocalDate, List<ReminderEntity>>,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onJumpToday: () -> Unit,
    onDateClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val weekdays = remember(weekStartDay) { CalendarGridCalculator.orderedWeekdays(weekStartDay) }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mode Switcher: Monthly / Weekly
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                CalendarViewMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = viewMode == mode,
                        onClick = { onViewModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = CalendarViewMode.entries.size
                        ),
                        modifier = Modifier.testTag("calendar_mode_${mode.name.lowercase()}")
                    ) {
                        Text(mode.label)
                    }
                }
            }

            // Month & Navigation Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = DateFormatters.formatMonthYear(visibleMonth),
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (selectedDate != today || visibleMonth != YearMonth.from(today)) {
                        Spacer(modifier = Modifier.width(6.dp))
                        TextButton(
                            onClick = onJumpToday,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Today")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onPreviousPeriod,
                        modifier = Modifier.testTag("calendar_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous"
                        )
                    }
                    IconButton(
                        onClick = onNextPeriod,
                        modifier = Modifier.testTag("calendar_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next"
                        )
                    }
                }
            }

            // Weekday Header Row (always 7 equal columns)
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdays.forEach { day ->
                    Text(
                        text = day.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Smooth transition between Monthly and Weekly grids
            AnimatedContent(
                targetState = Triple(viewMode, visibleMonth, if (viewMode == CalendarViewMode.WEEKLY) selectedDate else null),
                label = "calendar_grid"
            ) { (mode, month, _) ->
                if (mode == CalendarViewMode.MONTHLY) {
                    val days = remember(month, weekStartDay) {
                        CalendarGridCalculator.buildMonthGrid(month, weekStartDay)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        days.chunked(7).forEach { weekRow ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                weekRow.forEach { date ->
                                    CalendarDayCell(
                                        date = date,
                                        inCurrentMonth = YearMonth.from(date) == month,
                                        isToday = date == today,
                                        isSelected = date == selectedDate,
                                        reminders = remindersByDate[date].orEmpty(),
                                        onClick = { onDateClick(date) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val weekDays = remember(selectedDate, weekStartDay) {
                        CalendarGridCalculator.buildWeekStrip(selectedDate, weekStartDay)
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        weekDays.forEach { date ->
                            CalendarDayCell(
                                date = date,
                                inCurrentMonth = true,
                                isToday = date == today,
                                isSelected = date == selectedDate,
                                reminders = remindersByDate[date].orEmpty(),
                                onClick = { onDateClick(date) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    inCurrentMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    reminders: List<ReminderEntity>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        isToday -> MaterialTheme.colorScheme.primary
        inCurrentMonth -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    }

    val containerBg = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else -> Color.Transparent
    }

    Column(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(containerBg)
                .then(
                    if (isToday && !isSelected) {
                        Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isToday || isSelected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = textColor
            )
        }

        Spacer(modifier = Modifier.height(3.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.height(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            reminders.take(3).forEach { rem ->
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary else priorityColor(rem.priority)
                        )
                )
            }
        }
    }
}

@Composable
private fun SelectedDateHeader(
    selectedDate: LocalDate,
    count: Int,
    onAddForDate: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = DateFormatters.formatShortDate(selectedDate),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = if (count == 0) "No reminders scheduled" else "$count reminder(s)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FilledTonalButton(
            onClick = onAddForDate,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.filledTonalButtonColors(),
            modifier = Modifier.testTag("calendar_add_for_date_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add")
        }
    }
}
