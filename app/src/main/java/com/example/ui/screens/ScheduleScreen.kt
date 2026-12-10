package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ReminderOption
import com.example.model.RewardEngine
import com.example.model.RewardSummary
import com.example.model.ScheduleTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.model.ThemeMode
import com.example.ui.components.FlowPointsPill
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.bounceScale
import com.example.ui.components.liquidLensBorder
import com.example.ui.components.liquidOpticalSheen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalDayFlowColors
import com.example.util.DateUtils
import com.example.viewmodel.DayScheduleUiState
import com.example.viewmodel.FocusTimerState
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    uiState: DayScheduleUiState,
    rewardSummary: RewardSummary,
    focusTimerState: FocusTimerState?,
    isDarkTheme: Boolean,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onToggleTheme: () -> Unit,
    onSelectDate: (String) -> Unit,
    onJumpToToday: () -> Unit,
    onSelectCategory: (TaskCategory?) -> Unit,
    onSelectPriority: (TaskPriority?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchScopeChange: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
    onToggleTask: (ScheduleTask) -> Unit,
    onEditTask: (ScheduleTask) -> Unit,
    onDuplicateTask: (ScheduleTask) -> Unit,
    onStartFocus: (ScheduleTask) -> Unit,
    onToggleFocusPause: () -> Unit,
    onAddFiveMinutesFocus: () -> Unit,
    onCompleteFocusedTask: () -> Unit,
    onStopFocus: () -> Unit,
    onRescheduleToToday: (ScheduleTask) -> Unit,
    onRescheduleToTomorrow: (ScheduleTask) -> Unit,
    onRescheduleAllOverdue: () -> Unit,
    onBookFreeSlot: (Int) -> Unit,
    onAddTask: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Wall clock that ticks on each minute boundary so the NOW marker, the "upcoming" highlight
    // and "today" stay correct while the screen stays open (including across midnight).
    var clockMinuteTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            val cal = Calendar.getInstance()
            delay(60_000L - (cal.get(Calendar.SECOND) * 1_000L + cal.get(Calendar.MILLISECOND)))
            clockMinuteTick++
        }
    }
    val todayKey = remember(clockMinuteTick) { DateUtils.todayKey() }
    val weekDays = remember(uiState.selectedDateKey) {
        DateUtils.weekDayKeys(uiState.selectedDateKey)
    }
    var showDatePicker by remember { mutableStateOf(false) }
    // Search & filters stay tucked away until asked for (or while one is active).
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val searchVisible = searchOpen || uiState.searchQuery.isNotBlank() ||
        uiState.selectedCategory != null || uiState.selectedPriority != null

    val nowMinute = remember(uiState.selectedDateKey, clockMinuteTick) {
        val cal = Calendar.getInstance()
        cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }
    val isViewingToday = uiState.selectedDateKey == todayKey && !uiState.isGlobalSearchActive
    val firstUpcomingIndex = remember(uiState.dayTasks, isViewingToday, nowMinute) {
        if (!isViewingToday || uiState.dayTasks.isEmpty()) -1
        else uiState.dayTasks.indexOfFirst { it.startMinute.toInt() >= nowMinute }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                ScheduleTopHeader(
                    selectedDateKey = uiState.selectedDateKey,
                    todayKey = todayKey,
                    rewardSummary = rewardSummary,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme,
                    onJumpToToday = onJumpToToday,
                    onOpenDatePicker = { showDatePicker = true },
                    onOpenProfile = onOpenProfile,
                    isSearchOpen = searchVisible,
                    onToggleSearch = {
                        if (searchVisible) {
                            onClearFilters()
                            searchOpen = false
                        } else {
                            searchOpen = true
                        }
                    }
                )
            }

            if (!hasNotificationPermission) {
                item(key = "notif_banner") {
                    NotificationPermissionCard(onAllowClick = onRequestNotificationPermission)
                }
            }

            if (focusTimerState != null) {
                item(key = "focus_banner") {
                    ActiveFocusTimerCard(
                        state = focusTimerState,
                        onTogglePause = onToggleFocusPause,
                        onAddFiveMinutes = onAddFiveMinutesFocus,
                        onComplete = onCompleteFocusedTask,
                        onStop = onStopFocus
                    )
                }
            }

            if (uiState.overduePendingCount > 0 && !uiState.isGlobalSearchActive) {
                item(key = "overdue_banner") {
                    OverdueCatchUpBanner(
                        overdueCount = uiState.overduePendingCount,
                        onMoveAllToToday = onRescheduleAllOverdue
                    )
                }
            }

            item(key = "date_strip") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(weekDays, key = { it }) { dateKey ->
                        DayStripPill(
                            dateKey = dateKey,
                            isSelected = dateKey == uiState.selectedDateKey,
                            isToday = dateKey == todayKey,
                            pendingCount = uiState.taskCountsByDate[dateKey] ?: 0,
                            isDarkTheme = isDarkTheme,
                            onClick = { onSelectDate(dateKey) }
                        )
                    }
                }
            }

            item(key = "summary_card") {
                AnimatedContent(
                    targetState = uiState.selectedDateKey,
                    transitionSpec = {
                        val forward = targetState >= initialState
                        val enterOffset = { w: Int -> if (forward) w / 10 else -w / 10 }
                        val exitOffset = { w: Int -> if (forward) -w / 14 else w / 14 }
                        (slideInHorizontally(animationSpec = tween(220), initialOffsetX = enterOffset) +
                            fadeIn(animationSpec = tween(220))) togetherWith
                            (slideOutHorizontally(animationSpec = tween(160), targetOffsetX = exitOffset) +
                                fadeOut(animationSpec = tween(150)))
                    },
                    label = "dayMomentumSlide"
                ) { _ ->
                    DayMomentumCard(
                        allDayCount = uiState.allDayTaskCount,
                        completedCount = uiState.completedDayTaskCount,
                        nextReminderTask = uiState.nextReminderTask,
                        nextFreeSlot = uiState.nextFreeSlot,
                        isDarkTheme = isDarkTheme,
                        onBookFreeSlot = onBookFreeSlot
                    )
                }
            }

            if (searchVisible) item(key = "search_bar") {
                GlobalSearchSection(
                    searchQuery = uiState.searchQuery,
                    searchScopeAllDays = uiState.searchScopeAllDays,
                    isGlobalSearchActive = uiState.isGlobalSearchActive,
                    matchCount = uiState.dayTasks.size,
                    availableTags = uiState.availableTags,
                    onSearchQueryChange = onSearchQueryChange,
                    onSearchScopeChange = onSearchScopeChange
                )
            }

            // Filters are noise on an empty day; keep them while any filter is active so it can be cleared.
            val hasActiveFilter = uiState.selectedCategory != null || uiState.selectedPriority != null
            if (searchVisible && (uiState.allDayTaskCount > 0 || hasActiveFilter || uiState.isGlobalSearchActive)) {
                item(key = "filters") {
                    ScheduleFilterSection(
                        selectedCategory = uiState.selectedCategory,
                        selectedPriority = uiState.selectedPriority,
                        hasSearch = uiState.searchQuery.isNotBlank(),
                        onSelectCategory = onSelectCategory,
                        onSelectPriority = onSelectPriority,
                        onClearFilters = onClearFilters
                    )
                }
            }

            if (uiState.errorMessage != null) {
                item(key = "error_card") {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            if (uiState.isLoading) {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (uiState.dayTasks.isEmpty()) {
                item(key = "empty_state") {
                    val hasActiveFilters =
                        uiState.selectedCategory != null ||
                            uiState.selectedPriority != null ||
                            uiState.searchQuery.isNotBlank()
                    ScheduleEmptyState(
                        hasActiveFilters = hasActiveFilters,
                        onClearFilters = onClearFilters,
                        onAddTask = onAddTask
                    )
                }
            } else {
                itemsIndexed(
                    items = uiState.dayTasks,
                    key = { _, task -> task.id }
                ) { index, task ->
                    val haptic = LocalHapticFeedback.current
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            when (value) {
                                SwipeToDismissBoxValue.StartToEnd -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleTask(task)
                                    false
                                }
                                SwipeToDismissBoxValue.EndToStart -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRescheduleToTomorrow(task)
                                    false
                                }
                                SwipeToDismissBoxValue.Settled -> false
                            }
                        }
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(200),
                            fadeOutSpec = tween(160),
                            placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        )
                    ) {
                        if (isViewingToday && index == firstUpcomingIndex) {
                            NowTimelineMarker(nowMinute = nowMinute)
                        }
                        SwipeToDismissBox(
                            state = dismissState,
                            backgroundContent = {
                                val direction = dismissState.dismissDirection
                                val bgColor = when (direction) {
                                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.tertiaryContainer
                                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                                }
                                val fgColor = when (direction) {
                                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.onPrimaryContainer
                                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.onTertiaryContainer
                                    SwipeToDismissBoxValue.Settled -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(MaterialTheme.shapes.medium)
                                        .background(bgColor)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = if (direction == SwipeToDismissBoxValue.EndToStart) {
                                        Alignment.CenterEnd
                                    } else {
                                        Alignment.CenterStart
                                    }
                                ) {
                                    if (direction == SwipeToDismissBoxValue.StartToEnd) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = fgColor
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (task.completed) "Reopen" else "Complete",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = fgColor
                                            )
                                        }
                                    } else if (direction == SwipeToDismissBoxValue.EndToStart) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "Tomorrow (+1d)",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = fgColor
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.EventRepeat,
                                                contentDescription = null,
                                                tint = fgColor
                                            )
                                        }
                                    }
                                }
                            }
                        ) {
                            TaskTimelineRow(
                                task = task,
                                todayKey = todayKey,
                                showDateBadge = uiState.isGlobalSearchActive,
                                isPastDate = task.dateKey < todayKey,
                                isFocused = focusTimerState?.taskId == task.id,
                                isLast = index == uiState.dayTasks.lastIndex,
                                isDarkTheme = isDarkTheme,
                                onToggleComplete = { onToggleTask(task) },
                                onStartFocus = { onStartFocus(task) },
                                onDuplicate = { onDuplicateTask(task) },
                                onTagClick = { tag -> onSearchQueryChange("#$tag") },
                                onRescheduleToToday = { onRescheduleToToday(task) },
                                onRescheduleToTomorrow = { onRescheduleToTomorrow(task) },
                                onClick = { onEditTask(task) }
                            )
                        }
                    }
                }
            }

            if (!uiState.isLoading && uiState.recentCompletedTasks.isNotEmpty() && !uiState.isGlobalSearchActive) {
                item(key = "recent_history") {
                    RecentTodoHistoryCard(
                        recentTasks = uiState.recentCompletedTasks,
                        todayKey = todayKey,
                        onRestoreTask = { task -> onToggleTask(task) },
                        onClickTask = { task -> onEditTask(task) }
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(uiState.selectedDateKey) {
            DateUtils.dateKeyToEpochMillis(uiState.selectedDateKey)
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onSelectDate(DateUtils.epochMillisToDateKey(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Jump to Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun ScheduleTopHeader(
    selectedDateKey: String,
    todayKey: String,
    rewardSummary: RewardSummary,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onJumpToToday: () -> Unit,
    onOpenDatePicker: () -> Unit,
    onOpenProfile: () -> Unit,
    isSearchOpen: Boolean = false,
    onToggleSearch: () -> Unit = {}
) {
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "GOOD MORNING"
            hour < 17 -> "GOOD AFTERNOON"
            else -> "GOOD EVENING"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Plan",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(2.dp))
                AnimatedContent(
                    targetState = selectedDateKey,
                    transitionSpec = {
                        val forward = targetState >= initialState
                        val enterSlide = { fullWidth: Int -> if (forward) fullWidth / 10 else -fullWidth / 10 }
                        val exitSlide = { fullWidth: Int -> if (forward) -fullWidth / 12 else fullWidth / 12 }
                        (slideInHorizontally(animationSpec = tween(210), initialOffsetX = enterSlide) +
                            fadeIn(animationSpec = tween(210))) togetherWith
                            (slideOutHorizontally(animationSpec = tween(150), targetOffsetX = exitSlide) +
                                fadeOut(animationSpec = tween(150)))
                    },
                    label = "headerDateTransition"
                ) { animatedDateKey ->
                    Text(
                        text = DateUtils.formatHeaderDate(animatedDateKey, todayKey),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(visible = selectedDateKey != todayKey) {
                    TextButton(
                        onClick = onJumpToToday,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("jump_today_button")
                    ) {
                        Text("Today")
                    }
                }
                LiquidGlassIconButton(
                    icon = if (isSearchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = if (isSearchOpen) "Close search and filters" else "Search and filter tasks",
                    isDarkTheme = isDarkTheme,
                    onClick = onToggleSearch,
                    tint = if (isSearchOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("toggle_search_button")
                )
                LiquidGlassIconButton(
                    icon = Icons.Rounded.CalendarMonth,
                    contentDescription = "Choose date",
                    isDarkTheme = isDarkTheme,
                    onClick = onOpenDatePicker,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("open_date_picker_button")
                )
                LiquidGlassIconButton(
                    icon = Icons.Rounded.AccountCircle,
                    contentDescription = "Preferences and account",
                    isDarkTheme = isDarkTheme,
                    onClick = onOpenProfile,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("open_profile_button")
                )
            }
        }
    }
}

@Composable
private fun GlobalSearchSection(
    searchQuery: String,
    searchScopeAllDays: Boolean,
    isGlobalSearchActive: Boolean,
    matchCount: Int,
    availableTags: List<String>,
    onSearchQueryChange: (String) -> Unit,
    onSearchScopeChange: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Global search by task title or #tag...") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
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
                focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("task_search_input")
        )

        if (availableTags.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tag,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                availableTags.forEach { tag ->
                    val tagToken = "#$tag"
                    val active = searchQuery.trim().equals(tagToken, ignoreCase = true) ||
                        searchQuery.trim().equals(tag, ignoreCase = true)
                    FilterChip(
                        selected = active,
                        onClick = {
                            onSearchQueryChange(if (active) "" else tagToken)
                        },
                        label = { Text(tagToken) },
                        modifier = Modifier.testTag("search_tag_chip_$tag")
                    )
                }
            }
        }

        AnimatedVisibility(visible = searchQuery.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isGlobalSearchActive) {
                        "$matchCount ${if (matchCount == 1) "match" else "matches"} across all dates"
                    } else {
                        "$matchCount ${if (matchCount == 1) "match" else "matches"} on selected day"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = searchScopeAllDays,
                        onClick = { onSearchScopeChange(true) },
                        label = { Text("All Dates") },
                        modifier = Modifier.testTag("search_scope_all")
                    )
                    FilterChip(
                        selected = !searchScopeAllDays,
                        onClick = { onSearchScopeChange(false) },
                        label = { Text("This Day") },
                        modifier = Modifier.testTag("search_scope_day")
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveFocusTimerCard(
    state: FocusTimerState,
    onTogglePause: () -> Unit,
    onAddFiveMinutes: () -> Unit,
    onComplete: () -> Unit,
    onStop: () -> Unit
) {
    val mins = state.remainingSeconds / 60
    val secs = state.remainingSeconds % 60
    val timeText = String.format(Locale.US, "%02d:%02d", mins, secs)
    val progress = if (state.totalSeconds > 0) {
        1f - (state.remainingSeconds.toFloat() / state.totalSeconds.toFloat())
    } else 1f

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_focus_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (state.isRunning) "FOCUS SESSION" else "PAUSED",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        )
                        Text(
                            text = state.taskTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50.dp))
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalIconButton(
                        onClick = onTogglePause,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (state.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isRunning) "Pause timer" else "Resume timer"
                        )
                    }
                    TextButton(onClick = onAddFiveMinutes) {
                        Text("+5m", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    IconButton(onClick = onStop) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = "Stop focus timer",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Button(
                    onClick = onComplete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Finish Task")
                }
            }
        }
    }
}

@Composable
private fun NowTimelineMarker(nowMinute: Int) {
    val infiniteTransition = rememberInfiniteTransition(label = "nowBeacon")
    val beaconAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nowBeaconAlpha"
    )
    val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nowBeaconScale"
    )
    val beaconColor = MaterialTheme.colorScheme.secondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = beaconColor,
            shape = RoundedCornerShape(50.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(10.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = Color.White.copy(alpha = (1.1f - beaconAlpha).coerceIn(0.15f, 0.55f)),
                            radius = (size.minDimension / 2f) * haloScale
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = beaconAlpha),
                            radius = size.minDimension * 0.28f
                        )
                    }
                }
                Text(
                    text = "NOW · ${DateUtils.formatMinutesShort24(nowMinute)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondary
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        HorizontalDivider(
            color = beaconColor.copy(alpha = 0.6f),
            thickness = 1.5.dp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun NotificationPermissionCard(onAllowClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.permission_notifications_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = stringResource(R.string.permission_notifications_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onAllowClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("allow_notifications_button")
            ) {
                Text(stringResource(R.string.allow_notifications))
            }
        }
    }
}

@Composable
private fun OverdueCatchUpBanner(
    overdueCount: Int,
    onMoveAllToToday: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("overdue_catchup_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.EventRepeat,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$overdueCount overdue ${if (overdueCount == 1) "task" else "tasks"}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = "Roll them forward to Today in one tap.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onMoveAllToToday,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("move_overdue_today_button")
            ) {
                Text("Move to Today")
            }
        }
    }
}

@Composable
private fun DayStripPill(
    dateKey: String,
    isSelected: Boolean,
    isToday: Boolean,
    pendingCount: Int,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val (dow, dom) = remember(dateKey) { DateUtils.formatDayPill(dateKey) }
    val containerColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primary
            isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f).compositeOver(MaterialTheme.colorScheme.background)
            else -> MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkTheme) 0.76f else 0.84f).compositeOver(MaterialTheme.colorScheme.background)
        },
        label = "dayPillBg"
    )
    val pillScale by animateFloatAsState(
        targetValue = if (isSelected) 1.04f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "dayPillScale"
    )
    val contentColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        isToday -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = if (isSelected) 6.dp else 1.dp,
        border = if (!isSelected) {
            liquidLensBorder(isDarkTheme = isDarkTheme)
        } else {
            BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
        },
        modifier = Modifier
            .width(58.dp)
            .minimumInteractiveComponentSize()
            .bounceScale(interactionSource, pressedScale = 0.92f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick
            )
            .testTag("date_chip_$dateKey")
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = dow,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.8f)
            )
            Text(
                text = dom,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(
                        if (pendingCount > 0) {
                            if (isSelected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.secondary
                        } else {
                            androidx.compose.ui.graphics.Color.Transparent
                        }
                    )
            )
        }
    }
}

@Composable
private fun DayMomentumCard(
    allDayCount: Int,
    completedCount: Int,
    nextReminderTask: ScheduleTask?,
    nextFreeSlot: Pair<Int, Int>?,
    isDarkTheme: Boolean,
    onBookFreeSlot: (Int) -> Unit
) {
    val extendedColors = LocalDayFlowColors.current
    val progress = if (allDayCount > 0) completedCount.toFloat() / allDayCount else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "momentumProgress"
    )
    val hourOfDay = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val heroAccent = when {
        hourOfDay < 12 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        hourOfDay < 17 -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)
        else -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.44f)
    }
    val ringColor = MaterialTheme.colorScheme.primary
    val ringTrack = MaterialTheme.colorScheme.surfaceContainerHigh

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkTheme) 0.80f else 0.88f).compositeOver(MaterialTheme.colorScheme.background)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = liquidLensBorder(isDarkTheme = isDarkTheme),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            heroAccent,
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.82f)
                        )
                    )
                )
                .liquidOpticalSheen(isDarkTheme = isDarkTheme)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (allDayCount == 0) {
                                "No tasks scheduled yet"
                            } else {
                                "$completedCount of $allDayCount tasks completed"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (nextReminderTask != null) {
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Next alert: ${nextReminderTask.title} (${DateUtils.formatMinutes(nextReminderTask.startMinute.toInt())})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (allDayCount > 0) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 5.dp.toPx()
                                drawArc(
                                    color = ringTrack,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = animatedProgress * 360f,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "${(progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (allDayCount > 0) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    if (allDayCount >= 2 && completedCount == allDayCount) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = extendedColors.streakAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Daily Sweep achieved (+50 bonus pts)!",
                                style = MaterialTheme.typography.labelSmall,
                                color = extendedColors.streakAmber
                            )
                        }
                    }
                }

                if (nextFreeSlot != null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Next open slot: ${DateUtils.formatMinutes(nextFreeSlot.first)} (${DateUtils.formatDuration(nextFreeSlot.second)} free)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { onBookFreeSlot(nextFreeSlot.first) },
                                modifier = Modifier.testTag("book_free_slot_button")
                            ) {
                                Text("Book")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleFilterSection(
    selectedCategory: TaskCategory?,
    selectedPriority: TaskPriority?,
    hasSearch: Boolean,
    onSelectCategory: (TaskCategory?) -> Unit,
    onSelectPriority: (TaskPriority?) -> Unit,
    onClearFilters: () -> Unit
) {
    val extendedColors = LocalDayFlowColors.current
    val hasActiveFilter = selectedCategory != null || selectedPriority != null || hasSearch

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.FilterList,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Filter by Category & Priority",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = hasActiveFilter) {
                TextButton(
                    onClick = onClearFilters,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("clear_filters_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Clear")
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text("All Categories") },
                modifier = Modifier.testTag("filter_category_ALL")
            )
            TaskCategory.entries.forEach { category ->
                val catColor = extendedColors.colorFor(category)
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { onSelectCategory(category) },
                    leadingIcon = {
                        Icon(
                            imageVector = category.icon,
                            contentDescription = null,
                            tint = if (selectedCategory == category) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(category.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = catColor.copy(alpha = 0.16f),
                        selectedLabelColor = catColor
                    ),
                    modifier = Modifier.testTag("filter_category_${category.name}")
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
                onClick = { onSelectPriority(null) },
                label = { Text("Any Priority") },
                modifier = Modifier.testTag("filter_priority_ALL")
            )
            TaskPriority.entries.forEach { priority ->
                val pColor = extendedColors.colorFor(priority)
                FilterChip(
                    selected = selectedPriority == priority,
                    onClick = { onSelectPriority(priority) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(pColor)
                        )
                    },
                    label = { Text("${priority.displayName} Priority") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = pColor.copy(alpha = 0.16f),
                        selectedLabelColor = pColor
                    ),
                    modifier = Modifier.testTag("filter_priority_${priority.name}")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskTimelineRow(
    task: ScheduleTask,
    todayKey: String,
    showDateBadge: Boolean,
    isPastDate: Boolean,
    isFocused: Boolean,
    isLast: Boolean,
    onToggleComplete: () -> Unit,
    onStartFocus: () -> Unit,
    onDuplicate: () -> Unit,
    onTagClick: (String) -> Unit,
    onRescheduleToToday: () -> Unit,
    onRescheduleToTomorrow: () -> Unit,
    isDarkTheme: Boolean = false,
    onClick: () -> Unit
) {
    val extendedColors = LocalDayFlowColors.current
    val category = task.categoryEnum()
    val priority = task.priorityEnum()
    val reminder = task.reminderEnum()
    val catColor = extendedColors.colorFor(category)
    val priColor = extendedColors.colorFor(priority)
    val pointValue = remember(task) { RewardEngine.pointsForTask(task) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Left Time Rail
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(62.dp)
                .padding(top = 8.dp)
        ) {
            Text(
                text = DateUtils.formatMinutesShort24(task.startMinute.toInt()),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily
                ),
                color = if (task.completed) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onBackground
                }
            )
            Text(
                text = DateUtils.formatDuration(task.durationMinutes.toInt()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!isLast) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(42.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        val cardInteraction = remember { MutableInteractionSource() }
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = when {
                    isFocused -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDarkTheme) 0.42f else 0.36f).compositeOver(MaterialTheme.colorScheme.background)
                    task.completed -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDarkTheme) 0.72f else 0.80f).compositeOver(MaterialTheme.colorScheme.background)
                    else -> MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkTheme) 0.78f else 0.88f).compositeOver(MaterialTheme.colorScheme.background)
                }
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = liquidLensBorder(
                isDarkTheme = isDarkTheme,
                accent = if (isFocused) MaterialTheme.colorScheme.primary else catColor.copy(alpha = 0.55f),
                width = if (isFocused) 1.5.dp else 1.dp
            ),
            modifier = Modifier
                .weight(1f)
                .bounceScale(cardInteraction, pressedScale = 0.985f)
                .clip(MaterialTheme.shapes.medium)
                .clickable(
                    interactionSource = cardInteraction,
                    indication = ripple(),
                    onClick = onClick
                )
                .testTag("task_card_${task.id}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // Intrinsic height so the category stripe's fillMaxHeight() has a height to fill.
                    .height(IntrinsicSize.Min)
                    .liquidOpticalSheen(isDarkTheme = isDarkTheme)
            ) {
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .fillMaxHeight()
                        .background(if (task.completed) catColor.copy(alpha = 0.35f) else catColor)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 14.dp, top = 12.dp, bottom = 10.dp, end = 6.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (showDateBadge) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (task.dateKey == todayKey) {
                                        "Today"
                                    } else {
                                        DateUtils.formatShortMonthDay(task.dateKey)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Surface(
                            color = catColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = null,
                                    tint = catColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = category.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = catColor
                                )
                            }
                        }

                        Surface(
                            color = priColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = priority.displayName.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = priColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }

                        Surface(
                            color = extendedColors.streakAmber.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "+${pointValue}p",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = extendedColors.streakAmber,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (task.completed) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )

                    if (task.notes.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = task.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (task.tags.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            task.tags.forEach { tag ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(50.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50.dp))
                                        .clickable { onTagClick(tag) }
                                ) {
                                    Text(
                                        text = "#$tag",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // FlowRow: on narrow phones the actions wrap below the time/reminder info
                    // instead of crushing the Focus button into an unreadable sliver.
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.align(Alignment.CenterVertically),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = DateUtils.formatMinutes(task.startMinute.toInt()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (reminder != ReminderOption.NONE && !task.completed) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsNone,
                                        contentDescription = "Reminder set",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = reminder.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            if (task.isRecurring) {
                                Icon(
                                    imageVector = Icons.Rounded.Repeat,
                                    contentDescription = "Repeats ${task.recurrenceEnum().displayName.lowercase()}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.align(Alignment.CenterVertically),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onDuplicate,
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("duplicate_task_${task.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Duplicate task",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }

                            if (!task.completed) {
                                if (isPastDate) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = onRescheduleToToday)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.EventRepeat,
                                                contentDescription = "Move to today",
                                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "Today",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                        }
                                    }
                                } else {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = onRescheduleToTomorrow)
                                            .testTag("defer_tomorrow_${task.id}")
                                    ) {
                                        Text(
                                            text = "+1d",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                        )
                                    }

                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = onStartFocus)
                                            .testTag("start_focus_${task.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = "Start focus timer",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = "Focus",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(end = 6.dp, top = 6.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(
                            onClickLabel = if (task.completed) "Reopen task" else "Complete task",
                            role = Role.Checkbox,
                            onClick = onToggleComplete
                        )
                        .semantics {
                            contentDescription = if (task.completed) {
                                "Completed: ${task.title}"
                            } else {
                                "Mark ${task.title} complete"
                            }
                        }
                        .testTag("toggle_task_${task.id}")
                ) {
                    val circleBg by animateColorAsState(
                        targetValue = if (task.completed) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "taskCheckBg"
                    )
                    Surface(
                        color = circleBg,
                        shape = CircleShape,
                        border = if (!task.completed) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
                        } else null,
                        modifier = Modifier.size(28.dp)
                    ) {
                        if (task.completed) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Mark incomplete",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentTodoHistoryCard(
    recentTasks: List<ScheduleTask>,
    todayKey: String,
    onRestoreTask: (ScheduleTask) -> Unit,
    onClickTask: (ScheduleTask) -> Unit
) {
    val extendedColors = LocalDayFlowColors.current
    var expanded by remember { mutableStateOf(true) }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .animateContentSize()
            .testTag("recent_history_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Recent To-Do History",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${recentTasks.size} completed ${if (recentTasks.size == 1) "task" else "tasks"} logged",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse history" else "Expand history",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    recentTasks.forEach { task ->
                        val catColor = extendedColors.colorFor(task.categoryEnum())
                        val pts = RewardEngine.pointsForTask(task)
                        val dateLabel = if (task.dateKey == todayKey) {
                            "Today"
                        } else {
                            DateUtils.formatShortMonthDay(task.dateKey)
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable { onClickTask(task) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(catColor)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textDecoration = TextDecoration.LineThrough
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$dateLabel • ${DateUtils.formatMinutes(task.startMinute.toInt())} • ${task.categoryEnum().displayName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    color = extendedColors.streakAmber.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "+$pts",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = extendedColors.streakAmber,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onRestoreTask(task) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                                        contentDescription = "Restore to active to-do list",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleEmptyState(
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit,
    onAddTask: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!hasActiveFilters) {
                // Compact icon instead of the large hero image (the same art already greets users at sign-in).
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            Text(
                text = if (hasActiveFilters) {
                    stringResource(R.string.empty_filter_title)
                } else {
                    stringResource(R.string.empty_schedule_title)
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (hasActiveFilters) {
                    stringResource(R.string.empty_filter_subtitle)
                } else {
                    stringResource(R.string.empty_schedule_subtitle)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))

            if (hasActiveFilters) {
                OutlinedButton(
                    onClick = onClearFilters,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Clear Filters")
                }
            } else {
                Button(
                    onClick = onAddTask,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("empty_add_task_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Add First Task")
                }
            }
        }
    }
}
