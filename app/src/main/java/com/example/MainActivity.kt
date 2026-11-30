package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.LocalFireDepartment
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.ScheduleRepository
import com.example.model.DailyHabit
import com.example.model.ScheduleTask
import com.example.notifications.DayFlowNotificationManager
import com.example.notifications.TaskReminderScheduler
import com.example.ui.components.HabitEditorSheet
import com.example.ui.components.ProfileAndNotificationsSheet
import com.example.ui.components.TaskEditorSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HabitsScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SummaryScreen
import com.example.ui.theme.DayFlowTheme
import com.example.viewmodel.ScheduleViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class DayFlowTab {
    SCHEDULE,
    HABITS,
    SUMMARY
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DayFlowNotificationManager.ensureChannel(applicationContext)

        setContent {
            DayFlowTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            DayFlowMainScreen(
                currentUserId = user.uid,
                userDisplayName = user.displayName,
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun DayFlowMainScreen(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ScheduleViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ScheduleViewModel(
                    repository = ScheduleRepository(db),
                    reminderScheduler = TaskReminderScheduler(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val dayScheduleState by viewModel.dayScheduleState.collectAsStateWithLifecycle()
    val focusTimerState by viewModel.focusTimerState.collectAsStateWithLifecycle()
    val habitsState by viewModel.habitsDashboardState.collectAsStateWithLifecycle()
    val summaryState by viewModel.summaryState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.feedbackEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var selectedTab by remember { mutableStateOf(DayFlowTab.SCHEDULE) }
    var showTaskEditor by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<ScheduleTask?>(null) }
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
                    }
                }
            },
            floatingActionButton = {
                if (selectedTab != DayFlowTab.SUMMARY) {
                    FloatingActionButton(
                        onClick = {
                            if (selectedTab == DayFlowTab.SCHEDULE) {
                                editingTask = null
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
                    }
                }

                when (selectedTab) {
                    DayFlowTab.SCHEDULE -> {
                        ScheduleScreen(
                            uiState = dayScheduleState,
                            focusTimerState = focusTimerState,
                            hasNotificationPermission = hasNotifPermission,
                            onRequestNotificationPermission = requestNotifications,
                            onSelectDate = viewModel::selectDate,
                            onJumpToToday = viewModel::jumpToToday,
                            onSelectCategory = viewModel::selectCategoryFilter,
                            onSelectPriority = viewModel::selectPriorityFilter,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onClearFilters = viewModel::clearFilters,
                            onToggleTask = viewModel::toggleTaskCompletion,
                            onEditTask = { task ->
                                editingTask = task
                                showTaskEditor = true
                            },
                            onStartFocus = viewModel::startFocusTimer,
                            onToggleFocusPause = viewModel::toggleFocusPause,
                            onAddFiveMinutesFocus = viewModel::addFiveMinutesToFocus,
                            onCompleteFocusedTask = viewModel::completeFocusedTask,
                            onStopFocus = viewModel::stopFocusTimer,
                            onRescheduleToToday = viewModel::rescheduleTaskToToday,
                            onAddTask = {
                                editingTask = null
                                showTaskEditor = true
                            },
                            onOpenProfile = { showProfileSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    DayFlowTab.HABITS -> {
                        HabitsScreen(
                            uiState = habitsState,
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
                            onOpenProfile = { showProfileSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showTaskEditor) {
        TaskEditorSheet(
            existingTask = editingTask,
            initialDateKey = dayScheduleState.selectedDateKey,
            onDismiss = {
                showTaskEditor = false
                editingTask = null
            },
            onSave = { title, notes, dateKey, startMin, durationMin, category, priority, reminder ->
                viewModel.saveTask(
                    existingTask = editingTask,
                    title = title,
                    notes = notes,
                    dateKey = dateKey,
                    startMinute = startMin,
                    durationMinutes = durationMin,
                    category = category,
                    priority = priority,
                    reminderOption = reminder
                )
                showTaskEditor = false
                editingTask = null
            },
            onDelete = { task ->
                viewModel.deleteTask(task)
                showTaskEditor = false
                editingTask = null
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
            userEmail = userEmail,
            hasNotificationPermission = hasNotifPermission,
            onRequestNotificationPermission = requestNotifications,
            onSendTestNotification = {
                DayFlowNotificationManager.showTestNotification(context)
                showProfileSheet = false
            },
            onSignOut = {
                showProfileSheet = false
                signOut(
                    credentialManager = credentialManager,
                    scope = scope,
                    beforeFirebaseSignOut = { viewModel.clearLocalReminders() }
                )
            },
            onDismiss = { showProfileSheet = false }
        )
    }
}
