package com.example.ui.screens.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.ReminderEntity
import com.example.domain.CalendarGridCalculator
import com.example.ui.DayoraUiState
import com.example.ui.components.DateFormatters
import com.example.ui.components.DayoraLogo
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ReminderCard
import com.example.ui.theme.SuccessAccent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale

/**
 * Home dashboard presenting DAYORA greeting, live day/date/time, pending & completed counters,
 * Quick Add CTA, 7-day calendar preview, overdue alerts, today's schedule, and upcoming events.
 */
@Composable
fun HomeScreen(
    uiState: DayoraUiState,
    onQuickAdd: () -> Unit,
    onOpenCalendarForDate: (LocalDate) -> Unit,
    onOpenAllReminders: () -> Unit,
    onEditReminder: (ReminderEntity) -> Unit,
    onToggleComplete: (ReminderEntity) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val zoneId = ZoneId.systemDefault()
    val nowZdt = remember(uiState.nowMillis) {
        Instant.ofEpochMilli(uiState.nowMillis).atZone(zoneId)
    }
    val today = nowZdt.toLocalDate()

    val reminderDatesMap = remember(uiState.reminders) {
        uiState.reminders
            .filter { !it.isCompleted }
            .groupBy { DateFormatters.toLocalDate(it.effectiveTriggerMillis(), zoneId) }
    }

    val overdueReminders = remember(uiState.reminders, uiState.nowMillis) {
        uiState.reminders
            .filter { !it.isCompleted && it.effectiveTriggerMillis() < uiState.nowMillis }
            .sortedBy { it.effectiveTriggerMillis() }
    }

    val todayReminders = remember(uiState.reminders, today, uiState.nowMillis) {
        uiState.reminders
            .filter {
                !it.isCompleted &&
                    DateFormatters.toLocalDate(it.effectiveTriggerMillis(), zoneId) == today &&
                    it.effectiveTriggerMillis() >= uiState.nowMillis
            }
            .sortedBy { it.effectiveTriggerMillis() }
    }

    val upcomingReminders = remember(uiState.reminders, today) {
        uiState.reminders
            .filter {
                !it.isCompleted &&
                    DateFormatters.toLocalDate(it.effectiveTriggerMillis(), zoneId).isAfter(today)
            }
            .sortedBy { it.effectiveTriggerMillis() }
            .take(5)
    }

    val weekPreviewDates = remember(today, uiState.preferences.weekStartDay) {
        CalendarGridCalculator.buildWeekStrip(today, uiState.preferences.weekStartDay)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Header: DAYORA Logo + Live Clock + Date + Greeting
            item(key = "header") {
                HomeGreetingHeader(
                    nowZdt = nowZdt,
                    onQuickAdd = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onQuickAdd()
                    }
                )
            }

            // Counters Row: Pending & Completed
            item(key = "counters") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DashboardStatCard(
                        label = "Pending",
                        count = uiState.pendingCount,
                        icon = Icons.Rounded.PendingActions,
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = onOpenAllReminders,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pending_counter_card")
                    )
                    DashboardStatCard(
                        label = "Completed",
                        count = uiState.completedCount,
                        icon = Icons.Rounded.CheckCircleOutline,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        accentColor = SuccessAccent,
                        onClick = onOpenAllReminders,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("completed_counter_card")
                    )
                }
            }

            // 7-Day Calendar Preview Card
            item(key = "calendar_preview") {
                CalendarPreviewCard(
                    today = today,
                    weekDates = weekPreviewDates,
                    remindersByDate = reminderDatesMap,
                    onDateSelected = { date ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenCalendarForDate(date)
                    },
                    onOpenFullCalendar = { onOpenCalendarForDate(today) }
                )
            }

            // Overdue Reminders Section (if any)
            if (overdueReminders.isNotEmpty()) {
                item(key = "overdue_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Overdue (${overdueReminders.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                items(
                    items = overdueReminders,
                    key = { "overdue_${it.id}" }
                ) { reminder ->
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

            // Today's Upcoming Reminders Section
            item(key = "today_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Today's Schedule",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "${todayReminders.size} remaining",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (todayReminders.isEmpty() && overdueReminders.isEmpty()) {
                item(key = "today_empty") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        EmptyStateView(
                            imageRes = R.drawable.img_empty_today,
                            title = "A calm, open day ahead",
                            subtitle = "Tap Quick Add to schedule a reminder for today.",
                            actionLabel = "Add Reminder",
                            onActionClick = onQuickAdd
                        )
                    }
                }
            } else if (todayReminders.isEmpty()) {
                item(key = "today_all_clear") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No more reminders left for later today.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(
                    items = todayReminders,
                    key = { "today_${it.id}" }
                ) { reminder ->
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

            // Upcoming Events Section
            item(key = "upcoming_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Upcoming Events",
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(onClick = onOpenAllReminders) {
                        Text("View all")
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (upcomingReminders.isEmpty()) {
                item(key = "upcoming_empty") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Nothing scheduled ahead yet",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Plan upcoming tasks from the calendar or Quick Add.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                items(
                    items = upcomingReminders,
                    key = { "upcoming_${it.id}" }
                ) { reminder ->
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

@Composable
private fun HomeGreetingHeader(
    nowZdt: ZonedDateTime,
    onQuickAdd: () -> Unit
) {
    val today = nowZdt.toLocalDate()
    val greeting = DateFormatters.greetingForHour(nowZdt.hour)
    val timeText = DateFormatters.formatLocalTime(nowZdt.toLocalTime())

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DayoraLogo(badgeSize = 30.dp, showWordmark = true)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = DateFormatters.formatFullDate(today),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onQuickAdd,
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_add_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Quick Add Reminder",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun DashboardStatCard(
    label: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: androidx.compose.ui.graphics.Color,
    accentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column {
                AnimatedContent(targetState = count, label = "stat_$label") { value ->
                    Text(
                        text = value.toString(),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CalendarPreviewCard(
    today: LocalDate,
    weekDates: List<LocalDate>,
    remindersByDate: Map<LocalDate, List<ReminderEntity>>,
    onDateSelected: (LocalDate) -> Unit,
    onOpenFullCalendar: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "This Week",
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(
                    onClick = onOpenFullCalendar,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Full Calendar")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                weekDates.forEach { date ->
                    val isToday = date == today
                    val hasReminders = !remindersByDate[date].isNullOrEmpty()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onDateSelected(date) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                                .take(2),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isToday) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isToday) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = date.dayOfMonth.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isToday) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hasReminders) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        androidx.compose.ui.graphics.Color.Transparent
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}
