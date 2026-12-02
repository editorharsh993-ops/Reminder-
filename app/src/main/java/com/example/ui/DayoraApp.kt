package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.entity.ReminderEntity
import com.example.notifications.NotificationChannels
import com.example.ui.components.DayoraLogo
import com.example.ui.components.ReminderEditorSheet
import com.example.ui.screens.calendar.CalendarScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.reminders.AllRemindersScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.theme.DayoraTheme
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object CalendarRoute
@Serializable data object AllRemindersRoute
@Serializable data object SettingsRoute

private data class TopLevelDestination<T : Any>(
    val route: T,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_DESTINATIONS = listOf(
    TopLevelDestination(
        route = HomeRoute,
        label = "Home",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    TopLevelDestination(
        route = CalendarRoute,
        label = "Calendar",
        selectedIcon = Icons.Rounded.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "nav_calendar"
    ),
    TopLevelDestination(
        route = AllRemindersRoute,
        label = "All Reminders",
        selectedIcon = Icons.AutoMirrored.Rounded.ListAlt,
        unselectedIcon = Icons.AutoMirrored.Outlined.ListAlt,
        testTag = "nav_all_reminders"
    ),
    TopLevelDestination(
        route = SettingsRoute,
        label = "Settings",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

/**
 * Root DAYORA composable hosting adaptive navigation (NavigationBar on compact screens,
 * NavigationRail on medium/expanded screens), Snackbars with Undo, and the ReminderEditorSheet.
 */
@Composable
fun DayoraApp(
    viewModel: DayoraViewModel,
    initialReminderId: Long? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingSaveAfterPermission by remember { mutableStateOf<ReminderEntity?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        pendingSaveAfterPermission?.let { pending ->
            viewModel.saveReminder(pending)
            pendingSaveAfterPermission = null
        }
    }

    LaunchedEffect(initialReminderId) {
        if (initialReminderId != null && initialReminderId > 0L) {
            viewModel.openReminderById(initialReminderId)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = if (event.deletedReminder != null) "Undo" else null,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed && event.deletedReminder != null) {
                        viewModel.restoreDeletedReminder(event.deletedReminder)
                    }
                }
            }
        }
    }

    DayoraTheme(
        themeMode = uiState.preferences.themeMode,
        dynamicColor = uiState.preferences.useDynamicColor
    ) {
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = backStackEntry?.destination
        val isSettingsTab = currentDestination?.hasRoute(SettingsRoute::class) == true

        fun navigateToTab(route: Any) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            val isExpanded = maxWidth >= 840.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (!isSettingsTab) {
                        FloatingActionButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val preselected = if (currentDestination?.hasRoute(CalendarRoute::class) == true) {
                                    uiState.selectedCalendarDate
                                } else {
                                    null
                                }
                                viewModel.openNewReminder(preselected)
                            },
                            shape = RoundedCornerShape(18.dp),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_reminder")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add reminder"
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            TOP_DESTINATIONS.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, maxLines = 1) },
                                    alwaysShowLabel = true,
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface,
                            header = {
                                DayoraLogo(
                                    badgeSize = 28.dp,
                                    showWordmark = false,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                        ) {
                            Spacer(modifier = Modifier.weight(0.2f))
                            TOP_DESTINATIONS.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, maxLines = 1) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable<HomeRoute> {
                            HomeScreen(
                                uiState = uiState,
                                onQuickAdd = { viewModel.openNewReminder() },
                                onOpenCalendarForDate = { date ->
                                    viewModel.selectCalendarDate(date)
                                    navigateToTab(CalendarRoute)
                                },
                                onOpenAllReminders = { navigateToTab(AllRemindersRoute) },
                                onEditReminder = { viewModel.openEditReminder(it) },
                                onToggleComplete = { viewModel.toggleReminderCompletion(it) },
                                onDeleteReminder = { viewModel.deleteReminder(it) }
                            )
                        }

                        composable<CalendarRoute> {
                            CalendarScreen(
                                uiState = uiState,
                                isExpandedWidth = isExpanded,
                                onSelectDate = { viewModel.selectCalendarDate(it) },
                                onAddReminderForDate = { viewModel.openNewReminder(it) },
                                onEditReminder = { viewModel.openEditReminder(it) },
                                onToggleComplete = { viewModel.toggleReminderCompletion(it) },
                                onDeleteReminder = { viewModel.deleteReminder(it) }
                            )
                        }

                        composable<AllRemindersRoute> {
                            AllRemindersScreen(
                                uiState = uiState,
                                onAddReminder = { viewModel.openNewReminder() },
                                onEditReminder = { viewModel.openEditReminder(it) },
                                onToggleComplete = { viewModel.toggleReminderCompletion(it) },
                                onDeleteReminder = { viewModel.deleteReminder(it) },
                                onDeleteHistoryEntry = { viewModel.deleteHistoryEntry(it) }
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                uiState = uiState,
                                canScheduleExactAlarms = viewModel.canScheduleExactAlarms(),
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetUseDynamicColor = viewModel::setUseDynamicColor,
                                onSetNotificationsEnabled = viewModel::setNotificationsEnabled,
                                onSetDefaultSnoozeMinutes = viewModel::setDefaultSnoozeMinutes,
                                onSetWeekStartDay = viewModel::setWeekStartDay,
                                onSetDefaultCalendarView = viewModel::setDefaultCalendarView,
                                onCreateCategory = viewModel::createCategory,
                                onUpdateCategory = viewModel::updateCategory,
                                onDeleteCustomCategory = viewModel::deleteCustomCategory,
                                onExportBackup = viewModel::exportBackup,
                                onImportBackup = viewModel::importBackup
                            )
                        }
                    }
                }
            }
        }

        val editor = uiState.editorState
        if (editor != null) {
            ReminderEditorSheet(
                initialReminder = editor.editingReminder,
                initialDate = editor.preselectedDate,
                categories = uiState.categories,
                onDismiss = { viewModel.closeEditor() },
                onSave = { reminder ->
                    if (uiState.preferences.notificationsEnabled &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !NotificationChannels.hasPostNotificationsPermission(context)
                    ) {
                        pendingSaveAfterPermission = reminder
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.saveReminder(reminder)
                    }
                },
                onDelete = { reminder -> viewModel.deleteReminder(reminder) },
                onCreateCategory = viewModel::createCategory
            )
        }
    }
}
