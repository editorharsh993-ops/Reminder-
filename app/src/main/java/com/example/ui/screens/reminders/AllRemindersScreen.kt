package com.example.ui.screens.reminders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.ReminderHistoryEntity
import com.example.data.local.model.Priority
import com.example.data.local.model.ReminderSortOrder
import com.example.data.local.model.ReminderStatusFilter
import com.example.ui.DayoraUiState
import com.example.ui.components.CategoryIcons
import com.example.ui.components.DateFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ReminderCard
import com.example.ui.components.priorityColor
import com.example.ui.theme.SuccessAccent

private sealed interface HistoryDisplayItem {
    val sortTimestamp: Long
    val key: String

    data class CompletedReminder(val reminder: ReminderEntity) : HistoryDisplayItem {
        override val sortTimestamp: Long = reminder.completedAtMillis ?: reminder.updatedAtMillis
        override val key: String = "done_${reminder.id}"
    }

    data class RecurringSnapshot(val entry: ReminderHistoryEntity) : HistoryDisplayItem {
        override val sortTimestamp: Long = entry.completedAtMillis
        override val key: String = "hist_${entry.id}"
    }
}

/**
 * Searchable, filterable, sortable All Reminders & History view.
 */
@Composable
fun AllRemindersScreen(
    uiState: DayoraUiState,
    onAddReminder: () -> Unit,
    onEditReminder: (ReminderEntity) -> Unit,
    onToggleComplete: (ReminderEntity) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    onDeleteHistoryEntry: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(ReminderStatusFilter.ALL) }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var selectedPriority by remember { mutableStateOf<Priority?>(null) }
    var sortOrder by remember { mutableStateOf(ReminderSortOrder.DATE_ASC) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val filteredReminders = remember(
        uiState.reminders,
        uiState.nowMillis,
        searchQuery,
        statusFilter,
        selectedCategoryId,
        selectedPriority,
        sortOrder
    ) {
        if (statusFilter == ReminderStatusFilter.HISTORY) {
            emptyList()
        } else {
            val query = searchQuery.trim().lowercase()
            val base = uiState.reminders.filter { rem ->
                val matchesQuery = query.isEmpty() ||
                    rem.title.lowercase().contains(query) ||
                    rem.description.lowercase().contains(query) ||
                    rem.notes.lowercase().contains(query)
                val matchesCategory = selectedCategoryId == null || rem.categoryId == selectedCategoryId
                val matchesPriority = selectedPriority == null || rem.priority == selectedPriority
                val matchesStatus = when (statusFilter) {
                    ReminderStatusFilter.ALL -> true
                    ReminderStatusFilter.PENDING -> !rem.isCompleted
                    ReminderStatusFilter.OVERDUE -> !rem.isCompleted && rem.effectiveTriggerMillis() < uiState.nowMillis
                    ReminderStatusFilter.HISTORY -> rem.isCompleted
                }
                matchesQuery && matchesCategory && matchesPriority && matchesStatus
            }
            when (sortOrder) {
                ReminderSortOrder.DATE_ASC -> base.sortedWith(
                    compareBy<ReminderEntity> { it.isCompleted }.thenBy { it.effectiveTriggerMillis() }
                )
                ReminderSortOrder.DATE_DESC -> base.sortedWith(
                    compareBy<ReminderEntity> { it.isCompleted }.thenByDescending { it.effectiveTriggerMillis() }
                )
                ReminderSortOrder.PRIORITY_DESC -> base.sortedWith(
                    compareBy<ReminderEntity> { it.isCompleted }
                        .thenByDescending { it.priority.sortWeight }
                        .thenBy { it.effectiveTriggerMillis() }
                )
            }
        }
    }

    val historyItems = remember(
        uiState.reminders,
        uiState.history,
        searchQuery,
        statusFilter,
        selectedCategoryId,
        selectedPriority
    ) {
        if (statusFilter != ReminderStatusFilter.HISTORY) {
            emptyList()
        } else {
            val query = searchQuery.trim().lowercase()
            val completedSingles = uiState.reminders
                .filter { it.isCompleted }
                .filter { rem ->
                    (query.isEmpty() || rem.title.lowercase().contains(query) || rem.description.lowercase().contains(query)) &&
                        (selectedCategoryId == null || rem.categoryId == selectedCategoryId) &&
                        (selectedPriority == null || rem.priority == selectedPriority)
                }
                .map { HistoryDisplayItem.CompletedReminder(it) }

            val recurringHistory = uiState.history
                .filter { entry ->
                    (query.isEmpty() || entry.title.lowercase().contains(query) || entry.description.lowercase().contains(query)) &&
                        (selectedCategoryId == null || entry.categoryId == selectedCategoryId) &&
                        (selectedPriority == null || entry.priority == selectedPriority)
                }
                .map { HistoryDisplayItem.RecurringSnapshot(it) }

            (completedSingles + recurringHistory).sortedByDescending { it.sortTimestamp }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "title_and_sort") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "All Reminders",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Box {
                        TextButton(
                            onClick = { sortMenuExpanded = true },
                            modifier = Modifier.testTag("sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Sort reminders",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(sortOrder.label)
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            ReminderSortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(order.label) },
                                    onClick = {
                                        sortOrder = order
                                        sortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Search Bar
            item(key = "search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by title or notes…") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_reminders_input")
                )
            }

            // Status Tabs
            item(key = "status_filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReminderStatusFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = statusFilter == filter,
                            onClick = { statusFilter = filter },
                            label = { Text(filter.label) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("filter_status_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            // Category & Priority Filters
            item(key = "category_priority_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = { selectedCategoryId = null },
                            label = { Text("All Categories") },
                            shape = RoundedCornerShape(12.dp)
                        )
                        uiState.categories.forEach { cat ->
                            val catColor = Color(cat.colorHex)
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = {
                                    selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                                },
                                label = { Text(cat.name) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = CategoryIcons.iconForKey(cat.iconKey),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = catColor.copy(alpha = 0.16f),
                                    selectedLabelColor = catColor,
                                    selectedLeadingIconColor = catColor
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedPriority == null,
                            onClick = { selectedPriority = null },
                            label = { Text("All Priorities") },
                            shape = RoundedCornerShape(12.dp)
                        )
                        Priority.entries.forEach { priority ->
                            val pColor = priorityColor(priority)
                            FilterChip(
                                selected = selectedPriority == priority,
                                onClick = {
                                    selectedPriority = if (selectedPriority == priority) null else priority
                                },
                                label = { Text(priority.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = pColor.copy(alpha = 0.16f),
                                    selectedLabelColor = pColor
                                ),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }
            }

            // Content List
            if (statusFilter == ReminderStatusFilter.HISTORY) {
                if (historyItems.isEmpty()) {
                    item(key = "empty_history") {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            EmptyStateView(
                                imageRes = R.drawable.img_empty_reminders,
                                title = "No completed history yet",
                                subtitle = "Completed one-time and recurring reminders appear here."
                            )
                        }
                    }
                } else {
                    items(historyItems, key = { it.key }) { item ->
                        when (item) {
                            is HistoryDisplayItem.CompletedReminder -> {
                                ReminderCard(
                                    reminder = item.reminder,
                                    category = uiState.categoryMap[item.reminder.categoryId],
                                    nowMillis = uiState.nowMillis,
                                    onToggleComplete = { onToggleComplete(item.reminder) },
                                    onClick = { onEditReminder(item.reminder) },
                                    onDelete = { onDeleteReminder(item.reminder) }
                                )
                            }
                            is HistoryDisplayItem.RecurringSnapshot -> {
                                RecurringHistoryCard(
                                    entry = item.entry,
                                    category = uiState.categoryMap[item.entry.categoryId],
                                    onDelete = { onDeleteHistoryEntry(item.entry.id) }
                                )
                            }
                        }
                    }
                }
            } else {
                if (filteredReminders.isEmpty()) {
                    item(key = "empty_filtered") {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            EmptyStateView(
                                imageRes = R.drawable.img_empty_reminders,
                                title = if (searchQuery.isNotBlank() || selectedCategoryId != null || selectedPriority != null) {
                                    "No matching reminders"
                                } else {
                                    "Your reminder list is clear"
                                },
                                subtitle = if (searchQuery.isNotBlank() || selectedCategoryId != null || selectedPriority != null) {
                                    "Try clearing your search or filter selections."
                                } else {
                                    "Create your first reminder to stay organized offline."
                                },
                                actionLabel = if (searchQuery.isBlank() && selectedCategoryId == null && selectedPriority == null) {
                                    "Create Reminder"
                                } else {
                                    null
                                },
                                onActionClick = onAddReminder
                            )
                        }
                    }
                } else {
                    items(filteredReminders, key = { it.id }) { reminder ->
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

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun RecurringHistoryCard(
    entry: ReminderHistoryEntity,
    category: CategoryEntity?,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Completed",
                tint = SuccessAccent,
                modifier = Modifier.size(22.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("Completed ")
                        append(DateFormatters.formatDateTimeShort(entry.completedAtMillis))
                        if (category != null) {
                            append(" • ")
                            append(category.name)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Remove history entry",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
