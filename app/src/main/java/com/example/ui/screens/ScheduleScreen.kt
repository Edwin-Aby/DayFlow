package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ReminderOption
import com.example.model.ScheduleTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalDayFlowColors
import com.example.util.DateUtils
import com.example.viewmodel.DayScheduleUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    uiState: DayScheduleUiState,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onSelectDate: (String) -> Unit,
    onJumpToToday: () -> Unit,
    onSelectCategory: (TaskCategory?) -> Unit,
    onSelectPriority: (TaskPriority?) -> Unit,
    onClearFilters: () -> Unit,
    onToggleTask: (ScheduleTask) -> Unit,
    onEditTask: (ScheduleTask) -> Unit,
    onAddTask: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayKey = remember { DateUtils.todayKey() }
    val weekDays = remember(uiState.selectedDateKey) {
        DateUtils.weekDayKeys(uiState.selectedDateKey)
    }
    var showDatePicker by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                ScheduleTopHeader(
                    selectedDateKey = uiState.selectedDateKey,
                    todayKey = todayKey,
                    onJumpToToday = onJumpToToday,
                    onOpenDatePicker = { showDatePicker = true },
                    onOpenProfile = onOpenProfile
                )
            }

            if (!hasNotificationPermission) {
                item(key = "notif_banner") {
                    NotificationPermissionCard(onAllowClick = onRequestNotificationPermission)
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
                            onClick = { onSelectDate(dateKey) }
                        )
                    }
                }
            }

            item(key = "summary_card") {
                DayMomentumCard(
                    allDayCount = uiState.allDayTaskCount,
                    completedCount = uiState.completedDayTaskCount,
                    nextReminderTask = uiState.nextReminderTask
                )
            }

            item(key = "filters") {
                ScheduleFilterSection(
                    selectedCategory = uiState.selectedCategory,
                    selectedPriority = uiState.selectedPriority,
                    onSelectCategory = onSelectCategory,
                    onSelectPriority = onSelectPriority,
                    onClearFilters = onClearFilters
                )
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
                        uiState.selectedCategory != null || uiState.selectedPriority != null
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
                    TaskTimelineRow(
                        task = task,
                        isLast = index == uiState.dayTasks.lastIndex,
                        onToggleComplete = { onToggleTask(task) },
                        onClick = { onEditTask(task) }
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
    onJumpToToday: () -> Unit,
    onOpenDatePicker: () -> Unit,
    onOpenProfile: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "DAYFLOW SCHEDULE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = DateUtils.formatHeaderDate(selectedDateKey, todayKey),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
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
            IconButton(
                onClick = onOpenDatePicker,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_date_picker_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = "Choose date",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onOpenProfile,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_profile_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = "Reminders and account",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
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
private fun DayStripPill(
    dateKey: String,
    isSelected: Boolean,
    isToday: Boolean,
    pendingCount: Int,
    onClick: () -> Unit
) {
    val (dow, dom) = remember(dateKey) { DateUtils.formatDayPill(dateKey) }
    val containerColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primary
            isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surface
        },
        label = "dayPillBg"
    )
    val contentColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        isToday -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.medium,
        border = if (!isSelected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        } else null,
        modifier = Modifier
            .width(56.dp)
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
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
    nextReminderTask: ScheduleTask?
) {
    val progress = if (allDayCount > 0) completedCount.toFloat() / allDayCount else 0f

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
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
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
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
            }
        }
    }
}

@Composable
private fun ScheduleFilterSection(
    selectedCategory: TaskCategory?,
    selectedPriority: TaskPriority?,
    onSelectCategory: (TaskCategory?) -> Unit,
    onSelectPriority: (TaskPriority?) -> Unit,
    onClearFilters: () -> Unit
) {
    val extendedColors = LocalDayFlowColors.current
    val hasActiveFilter = selectedCategory != null || selectedPriority != null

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

        // Category filter row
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

        // Priority filter row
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

@Composable
private fun TaskTimelineRow(
    task: ScheduleTask,
    isLast: Boolean,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit
) {
    val extendedColors = LocalDayFlowColors.current
    val category = task.categoryEnum()
    val priority = task.priorityEnum()
    val reminder = task.reminderEnum()
    val catColor = extendedColors.colorFor(category)
    val priColor = extendedColors.colorFor(priority)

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

        // Task Card
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = if (task.completed) {
                    MaterialTheme.colorScheme.surfaceContainerLow
                } else {
                    MaterialTheme.colorScheme.surface
                }
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .weight(1f)
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onClick)
                .testTag("task_card_${task.id}")
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                // Category color spine
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .fillMaxHeight()
                        .background(if (task.completed) catColor.copy(alpha = 0.35f) else catColor)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Category pill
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

                        // Priority pill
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

                    Spacer(Modifier.height(8.dp))

                    Row(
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
                    }
                }

                // Completion Toggle Button (48dp minimum touch target)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(end = 6.dp, top = 6.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onToggleComplete)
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
                Image(
                    painter = painterResource(id = R.drawable.img_morning_hero),
                    contentDescription = "Calm morning planner illustration",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
                Spacer(Modifier.height(16.dp))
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
