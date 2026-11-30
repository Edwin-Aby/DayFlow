package com.example

import android.Manifest
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.VoiceChat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.VoiceChat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.auth.LocalAuthManager
import com.example.data.ScheduleRepository
import com.example.model.DailyHabit
import com.example.model.ScheduleTask
import com.example.model.ThemeMode
import com.example.notifications.DayFlowNotificationManager
import com.example.notifications.TaskReminderScheduler
import com.example.ui.components.HabitEditorSheet
import com.example.ui.components.ProfileAndNotificationsSheet
import com.example.ui.components.RewardCelebrationOverlay
import com.example.ui.components.TaskEditorSheet
import com.example.ui.screens.AiCoachScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HabitsScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SummaryScreen
import com.example.ui.theme.DayFlowTheme
import com.example.viewmodel.AiCoachViewModel
import com.example.viewmodel.ScheduleViewModel

private enum class DayFlowTab {
    SCHEDULE,
    HABITS,
    SUMMARY,
    COACH
}

private const val PREFS_NAME = "dayflow_ui_prefs"
private const val KEY_THEME_MODE = "theme_mode"
private const val KEY_DYNAMIC_COLOR = "use_dynamic_color"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check before Compose UI, ViewModels, or Firebase AI calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        DayFlowNotificationManager.ensureChannel(applicationContext)

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initialMode = ThemeMode.entries.firstOrNull {
            it.name == prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        } ?: ThemeMode.SYSTEM
        val initialDynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, false)

        setContent {
            var themeMode by remember { mutableStateOf(initialMode) }
            var useDynamicColor by remember { mutableStateOf(initialDynamicColor) }
            val useDarkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(useDarkTheme) {
                val barStyle = if (useDarkTheme) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            DayFlowTheme(
                darkTheme = useDarkTheme,
                dynamicColor = useDynamicColor
            ) {
                AppContent(
                    themeMode = themeMode,
                    isDarkTheme = useDarkTheme,
                    onSelectThemeMode = { nextMode ->
                        themeMode = nextMode
                        prefs.edit().putString(KEY_THEME_MODE, nextMode.name).apply()
                    },
                    useDynamicColor = useDynamicColor,
                    onToggleDynamicColor = { enabled ->
                        useDynamicColor = enabled
                        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
                    }
                )
            }
        }
    }
}

@Composable
fun AppContent(
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    useDynamicColor: Boolean,
    onToggleDynamicColor: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val authManager = remember(context) { LocalAuthManager.getInstance(context) }
    val currentSession by authManager.currentSession.collectAsStateWithLifecycle()
    val isInitializing by authManager.isInitializing.collectAsStateWithLifecycle()

    LaunchedEffect(authManager) {
        authManager.restoreSession()
    }

    val toggleLightDark: () -> Unit = {
        onSelectThemeMode(if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK)
    }

    when {
        isInitializing -> {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
        currentSession == null -> {
            AuthScreen(
                authManager = authManager,
                isDarkTheme = isDarkTheme,
                onToggleTheme = toggleLightDark,
                onAuthSuccess = {}
            )
        }
        else -> {
            val session = checkNotNull(currentSession)
            key(session.userId) {
                DayFlowMainScreen(
                    currentUserId = session.userId,
                    userDisplayName = session.username,
                    onSignOut = { authManager.signOut() },
                    themeMode = themeMode,
                    isDarkTheme = isDarkTheme,
                    onSelectThemeMode = onSelectThemeMode,
                    onToggleLightDark = toggleLightDark,
                    useDynamicColor = useDynamicColor,
                    onToggleDynamicColor = onToggleDynamicColor
                )
            }
        }
    }
}

@Composable
private fun DayFlowMainScreen(
    currentUserId: String,
    userDisplayName: String?,
    onSignOut: () -> Unit,
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleLightDark: () -> Unit,
    useDynamicColor: Boolean,
    onToggleDynamicColor: (Boolean) -> Unit
) {
    val context = LocalContext.current

    val viewModel: ScheduleViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                ScheduleViewModel(
                    repository = ScheduleRepository(app),
                    reminderScheduler = TaskReminderScheduler(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val coachViewModel: AiCoachViewModel = viewModel(key = "coach_$currentUserId")

    val dayScheduleState by viewModel.dayScheduleState.collectAsStateWithLifecycle()
    val focusTimerState by viewModel.focusTimerState.collectAsStateWithLifecycle()
    val habitsState by viewModel.habitsDashboardState.collectAsStateWithLifecycle()
    val summaryState by viewModel.summaryState.collectAsStateWithLifecycle()
    val rewardSummary by viewModel.rewardSummary.collectAsStateWithLifecycle()
    val activeCelebration by viewModel.activeCelebration.collectAsStateWithLifecycle()
    val currentTasks by viewModel.currentTasksSnapshot.collectAsStateWithLifecycle()
    val currentHabits by viewModel.currentHabitsSnapshot.collectAsStateWithLifecycle()
    val coachState by coachViewModel.uiState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.feedbackEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var selectedTab by remember { mutableStateOf(DayFlowTab.SCHEDULE) }
    var showTaskEditor by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<ScheduleTask?>(null) }
    var prefilledStartMinute by remember { mutableStateOf<Int?>(null) }
    var showHabitEditor by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<DailyHabit?>(null) }
    var showProfileSheet by remember { mutableStateOf(false) }

    var hasNotifPermission by remember {
        mutableStateOf(DayFlowNotificationManager.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    DisposableEffect(context) {
        hasNotifPermission = DayFlowNotificationManager.hasNotificationPermission(context)
        onDispose {}
    }

    BackHandler(enabled = selectedTab != DayFlowTab.SCHEDULE) {
        selectedTab = DayFlowTab.SCHEDULE
    }

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotifPermission = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.navigationBars,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NavigationBarItem(
                                selected = selectedTab == DayFlowTab.SCHEDULE,
                                onClick = { selectedTab = DayFlowTab.SCHEDULE },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == DayFlowTab.SCHEDULE) {
                                            Icons.Rounded.CalendarToday
                                        } else {
                                            Icons.Outlined.CalendarToday
                                        },
                                        contentDescription = stringResource(R.string.tab_schedule)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_schedule)) },
                                modifier = Modifier.testTag("nav_schedule")
                            )
                            NavigationBarItem(
                                selected = selectedTab == DayFlowTab.HABITS,
                                onClick = { selectedTab = DayFlowTab.HABITS },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == DayFlowTab.HABITS) {
                                            Icons.Rounded.LocalFireDepartment
                                        } else {
                                            Icons.Outlined.LocalFireDepartment
                                        },
                                        contentDescription = stringResource(R.string.tab_habits)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_habits)) },
                                modifier = Modifier.testTag("nav_habits")
                            )
                            NavigationBarItem(
                                selected = selectedTab == DayFlowTab.SUMMARY,
                                onClick = { selectedTab = DayFlowTab.SUMMARY },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == DayFlowTab.SUMMARY) {
                                            Icons.Rounded.BarChart
                                        } else {
                                            Icons.Outlined.BarChart
                                        },
                                        contentDescription = stringResource(R.string.tab_summary)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_summary)) },
                                modifier = Modifier.testTag("nav_summary")
                            )
                            NavigationBarItem(
                                selected = selectedTab == DayFlowTab.COACH,
                                onClick = { selectedTab = DayFlowTab.COACH },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == DayFlowTab.COACH) {
                                            Icons.Rounded.VoiceChat
                                        } else {
                                            Icons.Outlined.VoiceChat
                                        },
                                        contentDescription = stringResource(R.string.tab_coach)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_coach)) },
                                modifier = Modifier.testTag("nav_coach")
                            )
                        }
                    }
                },
                floatingActionButton = {
                    if (selectedTab == DayFlowTab.SCHEDULE || selectedTab == DayFlowTab.HABITS) {
                        FloatingActionButton(
                            onClick = {
                                if (selectedTab == DayFlowTab.SCHEDULE) {
                                    editingTask = null
                                    prefilledStartMinute = null
                                    showTaskEditor = true
                                } else {
                                    editingHabit = null
                                    showHabitEditor = true
                                }
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = if (selectedTab == DayFlowTab.SCHEDULE) {
                                    stringResource(R.string.add_task)
                                } else {
                                    stringResource(R.string.add_habit)
                                }
                            )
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
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            NavigationRailItem(
                                selected = selectedTab == DayFlowTab.SCHEDULE,
                                onClick = { selectedTab = DayFlowTab.SCHEDULE },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == DayFlowTab.SCHEDULE) {
                                            Icons.Rounded.CalendarToday
                                        } else {
                                            Icons.Outlined.CalendarToday
                                        },
                                        contentDescription = stringResource(R.string.tab_schedule)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_schedule)) }
                            )
                            NavigationRailItem(
                                selected = selectedTab == DayFlowTab.HABITS,
                                onClick = { selectedTab = DayFlowTab.HABITS },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == DayFlowTab.HABITS) {
                                            Icons.Rounded.LocalFireDepartment
                                        } else {
                                            Icons.Outlined.LocalFireDepartment
                                        },
                                        contentDescription = stringResource(R.string.tab_habits)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_habits)) }
                            )
                            NavigationRailItem(
                                selected = selectedTab == DayFlowTab.SUMMARY,
                                onClick = { selectedTab = DayFlowTab.SUMMARY },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == DayFlowTab.SUMMARY) {
                                            Icons.Rounded.BarChart
                                        } else {
                                            Icons.Outlined.BarChart
                                        },
                                        contentDescription = stringResource(R.string.tab_summary)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_summary)) }
                            )
                            NavigationRailItem(
                                selected = selectedTab == DayFlowTab.COACH,
                                onClick = { selectedTab = DayFlowTab.COACH },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == DayFlowTab.COACH) {
                                            Icons.Rounded.VoiceChat
                                        } else {
                                            Icons.Outlined.VoiceChat
                                        },
                                        contentDescription = stringResource(R.string.tab_coach)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_coach)) }
                            )
                        }
                    }

                    when (selectedTab) {
                        DayFlowTab.SCHEDULE -> {
                            ScheduleScreen(
                                uiState = dayScheduleState,
                                rewardSummary = rewardSummary,
                                focusTimerState = focusTimerState,
                                isDarkTheme = isDarkTheme,
                                hasNotificationPermission = hasNotifPermission,
                                onRequestNotificationPermission = requestNotifications,
                                onToggleTheme = onToggleLightDark,
                                onSelectDate = viewModel::selectDate,
                                onJumpToToday = viewModel::jumpToToday,
                                onSelectCategory = viewModel::selectCategoryFilter,
                                onSelectPriority = viewModel::selectPriorityFilter,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSearchScopeChange = viewModel::setSearchScopeAllDays,
                                onClearFilters = viewModel::clearFilters,
                                onToggleTask = viewModel::toggleTaskCompletion,
                                onEditTask = { task ->
                                    editingTask = task
                                    prefilledStartMinute = null
                                    showTaskEditor = true
                                },
                                onDuplicateTask = viewModel::duplicateTask,
                                onStartFocus = viewModel::startFocusTimer,
                                onToggleFocusPause = viewModel::toggleFocusPause,
                                onAddFiveMinutesFocus = viewModel::addFiveMinutesToFocus,
                                onCompleteFocusedTask = viewModel::completeFocusedTask,
                                onStopFocus = viewModel::stopFocusTimer,
                                onRescheduleToToday = viewModel::rescheduleTaskToToday,
                                onRescheduleToTomorrow = viewModel::rescheduleTaskToTomorrow,
                                onBookFreeSlot = { startMinute ->
                                    editingTask = null
                                    prefilledStartMinute = startMinute
                                    showTaskEditor = true
                                },
                                onAddTask = {
                                    editingTask = null
                                    prefilledStartMinute = null
                                    showTaskEditor = true
                                },
                                onOpenProfile = { showProfileSheet = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        DayFlowTab.HABITS -> {
                            HabitsScreen(
                                uiState = habitsState,
                                isDarkTheme = isDarkTheme,
                                onToggleTheme = onToggleLightDark,
                                onSelectTimeFilter = viewModel::selectHabitTimeFilter,
                                onToggleHabitDate = viewModel::toggleHabitOnDate,
                                onEditHabit = { habit ->
                                    editingHabit = habit
                                    showHabitEditor = true
                                },
                                onAddHabit = {
                                    editingHabit = null
                                    showHabitEditor = true
                                },
                                onOpenProfile = { showProfileSheet = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        DayFlowTab.SUMMARY -> {
                            SummaryScreen(
                                uiState = summaryState,
                                rewardSummary = rewardSummary,
                                isDarkTheme = isDarkTheme,
                                onToggleTheme = onToggleLightDark,
                                onOpenProfile = { showProfileSheet = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        DayFlowTab.COACH -> {
                            AiCoachScreen(
                                uiState = coachState,
                                isDarkTheme = isDarkTheme,
                                onToggleTheme = onToggleLightDark,
                                onSelectRole = coachViewModel::selectRole,
                                onSendMessage = { prompt ->
                                    coachViewModel.sendMessage(
                                        rawPrompt = prompt,
                                        tasks = currentTasks,
                                        habits = currentHabits,
                                        selectedDateKey = dayScheduleState.selectedDateKey
                                    )
                                },
                                onClearChat = coachViewModel::clearConversation,
                                onOpenProfile = { showProfileSheet = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        RewardCelebrationOverlay(
            event = activeCelebration,
            onDismiss = viewModel::dismissCelebration,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    if (showTaskEditor) {
        TaskEditorSheet(
            existingTask = editingTask,
            initialDateKey = dayScheduleState.selectedDateKey,
            initialStartMinute = prefilledStartMinute,
            onDismiss = {
                showTaskEditor = false
                editingTask = null
                prefilledStartMinute = null
            },
            onSave = { title, notes, dateKey, startMin, durationMin, category, priority, reminder, tags ->
                viewModel.saveTask(
                    existingTask = editingTask,
                    title = title,
                    notes = notes,
                    dateKey = dateKey,
                    startMinute = startMin,
                    durationMinutes = durationMin,
                    category = category,
                    priority = priority,
                    reminderOption = reminder,
                    tags = tags
                )
                showTaskEditor = false
                editingTask = null
                prefilledStartMinute = null
            },
            onDelete = { task ->
                viewModel.deleteTask(task)
                showTaskEditor = false
                editingTask = null
                prefilledStartMinute = null
            }
        )
    }

    if (showHabitEditor) {
        HabitEditorSheet(
            existingHabit = editingHabit,
            onDismiss = {
                showHabitEditor = false
                editingHabit = null
            },
            onSave = { title, category, preferredTime ->
                viewModel.saveHabit(
                    existingHabit = editingHabit,
                    title = title,
                    category = category,
                    preferredTime = preferredTime
                )
                showHabitEditor = false
                editingHabit = null
            },
            onDelete = { habit ->
                viewModel.deleteHabit(habit)
                showHabitEditor = false
                editingHabit = null
            }
        )
    }

    if (showProfileSheet) {
        ProfileAndNotificationsSheet(
            userDisplayName = userDisplayName,
            userEmail = null,
            themeMode = themeMode,
            onSelectThemeMode = onSelectThemeMode,
            useDynamicColor = useDynamicColor,
            onToggleDynamicColor = onToggleDynamicColor,
            hasNotificationPermission = hasNotifPermission,
            onRequestNotificationPermission = requestNotifications,
            onSendTestNotification = {
                DayFlowNotificationManager.showTestNotification(context)
                showProfileSheet = false
            },
            onSignOut = {
                showProfileSheet = false
                viewModel.clearLocalReminders()
                onSignOut()
            },
            onDismiss = { showProfileSheet = false }
        )
    }
}
