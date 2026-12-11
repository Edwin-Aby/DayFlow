package com.example

import android.Manifest
import android.content.Context
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VoiceChat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VoiceChat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.LocalAuthManager
import com.example.auth.LocalUserSession
import com.example.data.ScheduleRepository
import com.example.model.DailyHabit
import com.example.model.ReminderOption
import com.example.model.ScheduleTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.model.ThemeMode
import com.example.notifications.DayFlowNotificationManager
import com.example.notifications.TaskReminderScheduler
import com.example.ui.components.AmbientLiquidBackdrop
import com.example.ui.components.HabitEditorSheet
import com.example.ui.components.LiquidLensFloatingNavBar
import com.example.ui.components.LiquidNavItem
import com.example.ui.components.ProfileAndNotificationsSheet
import com.example.ui.components.RewardCelebrationOverlay
import com.example.ui.components.TaskEditorSheet
import com.example.ui.components.bounceScale
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.example.ui.screens.TodayOverview
import com.example.widget.DayFlowWidget
import com.example.ui.screens.TodayScreen
import kotlinx.coroutines.delay
import com.example.ui.screens.AiCoachScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.HabitsScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SummaryScreen
import com.example.ui.theme.DayFlowTheme
import com.example.util.DateUtils
import com.example.viewmodel.AiCoachViewModel
import com.example.viewmodel.ScheduleViewModel
import com.example.viewmodel.TaskViewModel

private enum class DayFlowTab {
    TODAY,
    SCHEDULE,
    FOCUS,
    HABITS,
    COACH
}

private const val PREFS_NAME = "dayflow_ui_prefs"
private const val KEY_THEME_MODE = "theme_mode"
private const val KEY_DYNAMIC_COLOR = "use_dynamic_color"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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

    // Keep the home-screen widget in step with who is signed in.
    LaunchedEffect(currentSession?.userId) {
        DayFlowWidget.refresh(context)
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
                    session = session,
                    authManager = authManager,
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

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class) // WindowInsets.isImeVisible
@Composable
private fun DayFlowMainScreen(
    session: LocalUserSession,
    authManager: LocalAuthManager,
    onSignOut: () -> Unit,
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleLightDark: () -> Unit,
    useDynamicColor: Boolean,
    onToggleDynamicColor: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val currentUserId = session.userId

    val taskViewModel: TaskViewModel = viewModel(
        key = "tasks_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                TaskViewModel(
                    repository = ScheduleRepository(app),
                    reminderScheduler = TaskReminderScheduler(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val viewModel: ScheduleViewModel = viewModel(
        key = "schedule_$currentUserId",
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

    val dayScheduleState by taskViewModel.dayScheduleState.collectAsStateWithLifecycle()
    val currentTasks by taskViewModel.currentTasksSnapshot.collectAsStateWithLifecycle()
    val focusTimerState by viewModel.focusTimerState.collectAsStateWithLifecycle()
    val focusDashboardState by viewModel.focusDashboardState.collectAsStateWithLifecycle()
    val habitsState by viewModel.habitsDashboardState.collectAsStateWithLifecycle()
    val summaryState by viewModel.summaryState.collectAsStateWithLifecycle()
    val rewardSummary by viewModel.rewardSummary.collectAsStateWithLifecycle()
    val activeCelebration by viewModel.activeCelebration.collectAsStateWithLifecycle()
    val currentHabits by viewModel.currentHabitsSnapshot.collectAsStateWithLifecycle()
    val coachState by coachViewModel.uiState.collectAsStateWithLifecycle()

    val todayPendingTasks = remember(currentTasks) {
        val today = DateUtils.todayKey()
        currentTasks
            .filter { !it.completed && it.dateKey <= today }
            .sortedWith(compareBy<ScheduleTask> { it.dateKey }.thenBy { it.startMinute })
    }

    val snackbarHostState = remember { SnackbarHostState() }

    // Refresh the home-screen widget after task/habit changes (short delay coalesces bursts of edits).
    LaunchedEffect(currentTasks, currentHabits) {
        delay(400)
        DayFlowWidget.refresh(context)
    }

    LaunchedEffect(taskViewModel) {
        taskViewModel.feedbackEvents.collect { event ->
            val hasUndo = event.canUndoDelete || event.undo != null
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = if (hasUndo) "Undo" else null,
                duration = if (hasUndo) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                if (event.canUndoDelete) taskViewModel.undoDeleteTask() else event.undo?.invoke()
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.feedbackEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.focusCompletionChimes.collect {
            runCatching {
                val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
                tg.startTone(ToneGenerator.TONE_PROP_ACK, 300)
                tg.release()
            }
        }
    }

    var selectedTab by remember { mutableStateOf(DayFlowTab.TODAY) }
    var showSummary by remember { mutableStateOf(false) }
    val selectTab: (DayFlowTab) -> Unit = { target ->
        if (selectedTab != target) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            selectedTab = target
        }
    }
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

    BackHandler(enabled = showSummary || selectedTab != DayFlowTab.TODAY) {
        if (showSummary) showSummary = false else selectedTab = DayFlowTab.TODAY
    }

    // Minute-ticking clock for Today's "now / up next" logic (and day rollover at midnight).
    var clockTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            val cal = java.util.Calendar.getInstance()
            delay(60_000L - (cal.get(java.util.Calendar.SECOND) * 1_000L + cal.get(java.util.Calendar.MILLISECOND)))
            clockTick++
        }
    }
    val todayOverview = remember(currentTasks, currentHabits, focusDashboardState, rewardSummary, clockTick) {
        val today = DateUtils.todayKey()
        val cal = java.util.Calendar.getInstance()
        TodayOverview(
            username = session.username,
            todayKey = today,
            nowMinute = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE),
            todayTasks = currentTasks.filter { it.dateKey == today },
            overdueCount = currentTasks.count { !it.completed && it.dateKey < today && !it.isRecurring },
            habits = currentHabits,
            focusedMinutesToday = focusDashboardState.focusedMinutesToday,
            focusGoalMinutes = focusDashboardState.dailyGoalMinutes,
            rewardSummary = rewardSummary
        )
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { taskViewModel.exportBackup(context.contentResolver, it) } }
    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { taskViewModel.importBackup(context.contentResolver, it) } }

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotifPermission = true
        }
    }

    val navItems = listOf(
        LiquidNavItem(
            label = "Today",
            selectedIcon = Icons.Rounded.Home,
            unselectedIcon = Icons.Outlined.Home,
            testTag = "nav_today"
        ),
        LiquidNavItem(
            label = "Plan",
            selectedIcon = Icons.Rounded.CalendarToday,
            unselectedIcon = Icons.Outlined.CalendarToday,
            testTag = "nav_schedule"
        ),
        LiquidNavItem(
            label = stringResource(R.string.tab_focus),
            selectedIcon = Icons.Rounded.Timer,
            unselectedIcon = Icons.Outlined.Timer,
            testTag = "nav_focus"
        ),
        LiquidNavItem(
            label = stringResource(R.string.tab_habits),
            selectedIcon = Icons.Rounded.LocalFireDepartment,
            unselectedIcon = Icons.Outlined.LocalFireDepartment,
            testTag = "nav_habits"
        ),
        LiquidNavItem(
            label = stringResource(R.string.tab_coach),
            selectedIcon = Icons.Rounded.VoiceChat,
            unselectedIcon = Icons.Outlined.VoiceChat,
            testTag = "nav_coach"
        )
    )

    // Liquid Lens: everything below the floating bar is the blur source; the bar blurs it.
    val hazeState = remember { HazeState() }
    val imeVisible = WindowInsets.isImeVisible

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp
        // Space the floating bar occupies, so the + button and snackbars sit above it.
        val barClearance = if (useRail || imeVisible) 0.dp else 84.dp

        Box(modifier = Modifier.fillMaxSize().hazeSource(state = hazeState)) {
            AmbientLiquidBackdrop(isDarkTheme = isDarkTheme, hour = remember(clockTick) {
                java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            })

            Scaffold(
                containerColor = Color.Transparent,
                // Content runs under the floating bar (lists pad their own bottom) so the glass has something to blur.
                contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState, modifier = Modifier.padding(bottom = barClearance))
                },
                floatingActionButton = {
                    AnimatedVisibility(
                        visible = selectedTab == DayFlowTab.SCHEDULE || selectedTab == DayFlowTab.HABITS,
                        enter = scaleIn(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        ) + fadeIn(tween(180)),
                        exit = scaleOut(tween(140)) + fadeOut(tween(140))
                    ) {
                        val fabInteraction = remember { MutableInteractionSource() }
                        FloatingActionButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (selectedTab == DayFlowTab.SCHEDULE) {
                                    editingTask = null
                                    prefilledStartMinute = null
                                    showTaskEditor = true
                                } else {
                                    editingHabit = null
                                    showHabitEditor = true
                                }
                            },
                            interactionSource = fabInteraction,
                            shape = RoundedCornerShape(18.dp),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .padding(bottom = barClearance)
                                .bounceScale(fabInteraction, pressedScale = 0.90f)
                                .testTag("fab_add")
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
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            navItems.forEachIndexed { idx, item ->
                                val selected = selectedTab.ordinal == idx
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectTab(DayFlowTab.entries[idx]) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label) }
                                )
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = selectedTab,
                        modifier = Modifier.weight(1f),
                        transitionSpec = {
                            val forward = targetState.ordinal >= initialState.ordinal
                            val enterSlide = { fullWidth: Int -> if (forward) fullWidth / 12 else -fullWidth / 12 }
                            val exitSlide = { fullWidth: Int -> if (forward) -fullWidth / 16 else fullWidth / 16 }
                            (slideInHorizontally(animationSpec = tween(220), initialOffsetX = enterSlide) +
                                fadeIn(animationSpec = tween(220))) togetherWith
                                (slideOutHorizontally(animationSpec = tween(170), targetOffsetX = exitSlide) +
                                    fadeOut(animationSpec = tween(160)))
                        },
                        label = "tabContentTransition"
                    ) { currentTab ->
                        when (currentTab) {
                            DayFlowTab.TODAY -> {
                                TodayScreen(
                                    overview = todayOverview,
                                    isDarkTheme = isDarkTheme,
                                    onToggleTheme = onToggleLightDark,
                                    onOpenProfile = { showProfileSheet = true },
                                    onQuickAdd = { text ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        taskViewModel.quickAdd(text)
                                    },
                                    onToggleTask = { task ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        taskViewModel.toggleTaskWithUndo(task)
                                    },
                                    onSnooze = { task ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        taskViewModel.snoozeTask(task)
                                    },
                                    onDeferTomorrow = { task ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        taskViewModel.rescheduleTaskToTomorrow(task)
                                    },
                                    onEditTask = { task ->
                                        editingTask = task
                                        prefilledStartMinute = null
                                        showTaskEditor = true
                                    },
                                    onStartFocus = { task ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.startFocusSession(task)
                                        selectedTab = DayFlowTab.FOCUS
                                    },
                                    onToggleHabit = { habit ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.toggleHabitOnDate(habit, DateUtils.todayKey())
                                    },
                                    onMoveOverdueToToday = taskViewModel::rescheduleAllOverdueToToday,
                                    onOpenProgress = { showSummary = true },
                                    onOpenPlanner = { selectTab(DayFlowTab.SCHEDULE) },
                                    onAddHabit = {
                                        editingHabit = null
                                        showHabitEditor = true
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            DayFlowTab.SCHEDULE -> {
                                ScheduleScreen(
                                    uiState = dayScheduleState,
                                    rewardSummary = rewardSummary,
                                    focusTimerState = focusTimerState,
                                    isDarkTheme = isDarkTheme,
                                    hasNotificationPermission = hasNotifPermission,
                                    onRequestNotificationPermission = requestNotifications,
                                    onToggleTheme = onToggleLightDark,
                                    onSelectDate = taskViewModel::selectDate,
                                    onJumpToToday = taskViewModel::jumpToToday,
                                    onSelectCategory = taskViewModel::selectCategoryFilter,
                                    onSelectPriority = taskViewModel::selectPriorityFilter,
                                    onSearchQueryChange = taskViewModel::updateSearchQuery,
                                    onSearchScopeChange = taskViewModel::setSearchScopeAllDays,
                                    onClearFilters = taskViewModel::clearFilters,
                                    onToggleTask = { task ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        taskViewModel.toggleTaskCompletion(task)
                                    },
                                    onEditTask = { task ->
                                        editingTask = task
                                        prefilledStartMinute = null
                                        showTaskEditor = true
                                    },
                                    onDuplicateTask = taskViewModel::duplicateTask,
                                    onStartFocus = { task ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.startFocusSession(task)
                                        selectedTab = DayFlowTab.FOCUS
                                    },
                                    onToggleFocusPause = viewModel::toggleFocusPause,
                                    onAddFiveMinutesFocus = viewModel::addFiveMinutesToFocus,
                                    onCompleteFocusedTask = viewModel::completeFocusedTask,
                                    onStopFocus = viewModel::stopFocusTimer,
                                    onRescheduleToToday = taskViewModel::rescheduleTaskToToday,
                                    onRescheduleToTomorrow = taskViewModel::rescheduleTaskToTomorrow,
                                    onRescheduleAllOverdue = taskViewModel::rescheduleAllOverdueToToday,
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
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            DayFlowTab.FOCUS -> {
                                FocusScreen(
                                    focusTimerState = focusTimerState,
                                    dashboardState = focusDashboardState,
                                    todayPendingTasks = todayPendingTasks,
                                    isDarkTheme = isDarkTheme,
                                    onToggleTheme = onToggleLightDark,
                                    onSelectPreset = viewModel::selectFocusPreset,
                                    onIntentionChange = viewModel::updateFocusIntention,
                                    onSelectLinkedTask = viewModel::selectFocusLinkedTask,
                                    onToggleSoundChime = viewModel::toggleFocusSoundChime,
                                    onGoalMinutesChange = viewModel::updateDailyFocusGoalMinutes,
                                    onStartSession = { task ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.startFocusSession(task)
                                    },
                                    onTogglePause = viewModel::toggleFocusPause,
                                    onAddFiveMinutes = viewModel::addFiveMinutesToFocus,
                                    onCompleteSession = { markDone ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.completeFocusSession(markDone)
                                    },
                                    onStopSession = viewModel::stopFocusTimer,
                                    onOpenProfile = { showProfileSheet = true },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            DayFlowTab.HABITS -> {
                                HabitsScreen(
                                    uiState = habitsState,
                                    isDarkTheme = isDarkTheme,
                                    onToggleTheme = onToggleLightDark,
                                    onSelectTimeFilter = viewModel::selectHabitTimeFilter,
                                    onToggleHabitDate = { habit, dateKey ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.toggleHabitOnDate(habit, dateKey)
                                    },
                                    onEditHabit = { habit ->
                                        editingHabit = habit
                                        showHabitEditor = true
                                    },
                                    onAddHabit = {
                                        editingHabit = null
                                        showHabitEditor = true
                                    },
                                    onOpenProfile = { showProfileSheet = true },
                                    modifier = Modifier.fillMaxSize()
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
                                    onApplySuggestedTask = { messageId, suggestionIndex, suggestion ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val targetDate = dayScheduleState.selectedDateKey
                                        val occupied = currentTasks
                                            .filter { it.dateKey == targetDate }
                                            .map { it.startMinute.toInt() to it.durationMinutes.toInt() }
                                        val freeSlot = DateUtils.findNextFreeSlot(
                                            occupiedIntervals = occupied,
                                            searchStartMinute = 9 * 60,
                                            searchEndMinute = 22 * 60,
                                            minGapMinutes = suggestion.durationMinutes.coerceIn(15, 180)
                                        )
                                        taskViewModel.saveTask(
                                            existingTask = null,
                                            title = suggestion.title,
                                            notes = "Added from DayFlow AI Coach",
                                            dateKey = targetDate,
                                            startMinute = freeSlot?.first ?: (9 * 60),
                                            durationMinutes = suggestion.durationMinutes.coerceIn(15, 180),
                                            category = TaskCategory.WORK,
                                            priority = TaskPriority.MEDIUM,
                                            reminderOption = ReminderOption.FIFTEEN_MIN,
                                            tags = listOf("coach")
                                        )
                                        coachViewModel.markSuggestedTaskApplied(messageId, suggestionIndex)
                                    },
                                    onClearChat = coachViewModel::clearConversation,
                                    onCheckConnection = coachViewModel::refreshProxyHealth,
                                    onOpenProfile = { showProfileSheet = true },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !useRail && !imeVisible && !showSummary,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            LiquidLensFloatingNavBar(
                items = navItems,
                selectedIndex = selectedTab.ordinal,
                isDarkTheme = isDarkTheme,
                onSelect = { idx -> selectTab(DayFlowTab.entries[idx]) },
                hazeState = hazeState
            )
        }

        // Progress & badges opens as a full page from Today (keeps the bottom bar to 5 clear tabs).
        AnimatedVisibility(
            visible = showSummary,
            enter = slideInHorizontally { it / 6 } + fadeIn(tween(200)),
            exit = slideOutHorizontally { it / 6 } + fadeOut(tween(160))
        ) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, top = 4.dp)) {
                        IconButton(onClick = { showSummary = false }, modifier = Modifier.testTag("summary_back")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Today")
                        }
                        Text("Progress", style = MaterialTheme.typography.titleMedium)
                    }
                    SummaryScreen(
                        uiState = summaryState,
                        rewardSummary = rewardSummary,
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleLightDark,
                        onOpenProfile = { showProfileSheet = true },
                        modifier = Modifier.weight(1f)
                    )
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
            onSave = { title, notes, dateKey, startMin, durationMin, category, priority, reminder, tags, recurrence ->
                taskViewModel.saveTask(
                    existingTask = editingTask,
                    title = title,
                    notes = notes,
                    dateKey = dateKey,
                    startMinute = startMin,
                    durationMinutes = durationMin,
                    category = category,
                    priority = priority,
                    reminderOption = reminder,
                    tags = tags,
                    recurrence = recurrence
                )
                showTaskEditor = false
                editingTask = null
                prefilledStartMinute = null
            },
            onDelete = { task ->
                taskViewModel.deleteTask(task)
                showTaskEditor = false
                editingTask = null
                prefilledStartMinute = null
            },
            onDeleteFuture = { task ->
                taskViewModel.deleteTaskAndFuture(task)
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
            session = session,
            authManager = authManager,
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
                taskViewModel.clearLocalReminders()
                viewModel.stopFocusTimer()
                onSignOut()
            },
            onDismiss = { showProfileSheet = false },
            onExportBackup = {
                showProfileSheet = false
                exportBackupLauncher.launch("dayflow-backup-${DateUtils.todayKey()}.json")
            },
            onImportBackup = {
                showProfileSheet = false
                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            },
            onAddWidget = {
                showProfileSheet = false
                if (!DayFlowWidget.requestPin(context)) {
                    android.widget.Toast.makeText(
                        context,
                        "Long-press your home screen, tap Widgets, then choose DayFlow.",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }
}
