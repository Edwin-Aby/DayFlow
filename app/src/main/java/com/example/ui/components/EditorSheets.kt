package com.example.ui.components

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Output
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.CoachConfigStore
import com.example.ai.CoachProviderPreset
import com.example.auth.LocalAuthManager
import com.example.auth.LocalUserSession
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch
import com.example.model.DailyHabit
import com.example.model.HabitTimeOfDay
import com.example.model.ReminderOption
import com.example.model.ScheduleTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.model.TaskRecurrence
import com.example.model.ThemeMode
import com.example.notifications.DayFlowNotificationManager
import com.example.ui.theme.LocalDayFlowColors
import com.example.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    existingTask: ScheduleTask?,
    initialDateKey: String,
    initialStartMinute: Int? = null,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        notes: String,
        dateKey: String,
        startMinute: Int,
        durationMinutes: Int,
        category: TaskCategory,
        priority: TaskPriority,
        reminderOption: ReminderOption,
        tags: List<String>,
        recurrence: TaskRecurrence
    ) -> Unit,
    onDelete: ((ScheduleTask) -> Unit)? = null,
    onDeleteFuture: ((ScheduleTask) -> Unit)? = null
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extendedColors = LocalDayFlowColors.current

    var title by remember(existingTask) { mutableStateOf(existingTask?.title ?: "") }
    var notes by remember(existingTask) { mutableStateOf(existingTask?.notes ?: "") }
    var dateKey by remember(existingTask, initialDateKey) {
        mutableStateOf(existingTask?.dateKey ?: initialDateKey)
    }
    var startMinute by remember(existingTask, initialStartMinute) {
        mutableIntStateOf(existingTask?.startMinute?.toInt() ?: initialStartMinute ?: 540)
    }
    var durationMinutes by remember(existingTask) {
        mutableIntStateOf(existingTask?.durationMinutes?.toInt() ?: 30)
    }
    var category by remember(existingTask) {
        mutableStateOf(existingTask?.categoryEnum() ?: TaskCategory.WORK)
    }
    var priority by remember(existingTask) {
        mutableStateOf(existingTask?.priorityEnum() ?: TaskPriority.MEDIUM)
    }
    var reminderOption by remember(existingTask) {
        mutableStateOf(existingTask?.reminderEnum() ?: ReminderOption.FIFTEEN_MIN)
    }
    var tags by remember(existingTask) {
        mutableStateOf(existingTask?.tags ?: emptyList())
    }
    var tagInput by remember { mutableStateOf("") }
    var recurrence by remember(existingTask) {
        mutableStateOf(existingTask?.recurrenceEnum() ?: TaskRecurrence.NONE)
    }
    var showDeleteChoice by remember { mutableStateOf(false) }

    var showTimePicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf<String?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        // Keep a fully expanded sheet below the status bar instead of underneath the clock.
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingTask == null) "Schedule Task" else "Edit Task",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (existingTask != null && onDelete != null) {
                    TextButton(
                        onClick = {
                            if (existingTask.isRecurring && onDeleteFuture != null) showDeleteChoice = true
                            else onDelete(existingTask)
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("delete_task_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete task",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (existingTask == null) {
                Text(
                    text = "Quick Presets",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val presets = listOf(
                        TaskPreset("Deep Focus", 60, TaskCategory.WORK, TaskPriority.HIGH),
                        TaskPreset("Team Sync", 30, TaskCategory.WORK, TaskPriority.MEDIUM),
                        TaskPreset("Workout", 45, TaskCategory.HEALTH, TaskPriority.MEDIUM),
                        TaskPreset("Study Block", 45, TaskCategory.LEARNING, TaskPriority.MEDIUM)
                    )
                    presets.forEach { preset ->
                        FilterChip(
                            selected = title == preset.title,
                            onClick = {
                                title = preset.title
                                durationMinutes = preset.durationMinutes
                                category = preset.category
                                priority = preset.priority
                                titleError = null
                            },
                            label = { Text("${preset.title} · ${preset.durationMinutes}m") }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    if (it.length <= 120) {
                        title = it
                        titleError = null
                    }
                },
                label = { Text("Task title") },
                placeholder = { Text("e.g., Design system review") },
                isError = titleError != null,
                supportingText = titleError?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_title_input")
            )

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 500) notes = it },
                label = { Text("Notes (optional)") },
                placeholder = { Text("Add agenda, location, or details") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_notes_input")
            )

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Date & Start Time",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("task_date_picker_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(DateUtils.formatHeaderDate(dateKey))
                }

                OutlinedButton(
                    onClick = { showTimePicker = true },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("task_time_picker_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccessTime,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(DateUtils.formatMinutes(startMinute))
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Duration",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(15, 30, 45, 60, 90, 120).forEach { mins ->
                    FilterChip(
                        selected = durationMinutes == mins,
                        onClick = { durationMinutes = mins },
                        label = { Text(DateUtils.formatDuration(mins)) }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Category",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TaskCategory.entries.forEach { cat ->
                    val catColor = extendedColors.colorFor(cat)
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        leadingIcon = {
                            Icon(
                                imageVector = cat.icon,
                                contentDescription = null,
                                tint = if (category == cat) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(cat.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = catColor.copy(alpha = 0.16f),
                            selectedLabelColor = catColor
                        )
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Priority",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TaskPriority.entries.forEach { item ->
                    val pColor = extendedColors.colorFor(item)
                    FilterChip(
                        selected = priority == item,
                        onClick = { priority = item },
                        label = { Text(item.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = pColor.copy(alpha = 0.16f),
                            selectedLabelColor = pColor
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Repeat",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TaskRecurrence.entries.forEach { option ->
                    FilterChip(
                        selected = recurrence == option,
                        onClick = { recurrence = option },
                        leadingIcon = if (option != TaskRecurrence.NONE && recurrence == option) {
                            { Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = { Text(option.displayName) },
                        modifier = Modifier.testTag("repeat_${option.name}")
                    )
                }
            }
            if (existingTask?.isRecurring == true && recurrence != existingTask.recurrenceEnum()) {
                Text(
                    text = if (recurrence == TaskRecurrence.NONE) "Later occurrences will be removed." else "Later occurrences will follow the new rule.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Reminder",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ReminderOption.entries.forEach { option ->
                    FilterChip(
                        selected = reminderOption == option,
                        onClick = {
                            reminderOption = option
                            if (option != ReminderOption.NONE &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !DayFlowNotificationManager.hasNotificationPermission(context)
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        label = { Text(option.label) }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Tags (searchable with #tag)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val suggestedTags = listOf("deepwork", "meeting", "urgent", "wellness", "errand", "focus")
                val allChips = (tags + suggestedTags).distinct()
                allChips.forEach { tag ->
                    val isSelected = tag in tags
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            tags = if (isSelected) {
                                tags.filterNot { it == tag }
                            } else if (tags.size < 10) {
                                (tags + tag).distinct()
                            } else {
                                tags
                            }
                        },
                        label = { Text("#$tag") }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { if (it.length <= 24) tagInput = it },
                    placeholder = { Text("Add custom tag (e.g. sprint)") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("task_tag_input")
                )
                OutlinedButton(
                    onClick = {
                        val cleaned = tagInput.trim().removePrefix("#").lowercase()
                        if (cleaned.isNotEmpty() && cleaned !in tags && tags.size < 10) {
                            tags = tags + cleaned
                        }
                        tagInput = ""
                    },
                    enabled = tagInput.isNotBlank() && tags.size < 10,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Add")
                }
            }

            Spacer(Modifier.height(22.dp))

            Button(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isEmpty()) {
                        titleError = "Please enter a task title"
                        return@Button
                    }
                    onSave(
                        trimmed,
                        notes.trim(),
                        dateKey,
                        startMinute,
                        durationMinutes,
                        category,
                        priority,
                        reminderOption,
                        tags,
                        recurrence
                    )
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("save_task_button")
            ) {
                Text(
                    text = if (existingTask == null) "Save to Schedule" else "Update Task",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (showDeleteChoice && existingTask != null) {
        AlertDialog(
            onDismissRequest = { showDeleteChoice = false },
            title = { Text("Delete repeating task") },
            text = { Text("\"${existingTask.title}\" repeats ${existingTask.recurrenceEnum().displayName.lowercase()}.") },
            confirmButton = {
                TextButton(
                    onClick = { showDeleteChoice = false; onDeleteFuture?.invoke(existingTask) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("This and future") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteChoice = false; onDelete?.invoke(existingTask) }) { Text("Only this one") }
            }
        )
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = startMinute / 60,
            initialMinute = startMinute % 60
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Start Time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        startMinute = timePickerState.hour * 60 + timePickerState.minute
                        showTimePicker = false
                    }
                ) {
                    Text("Set Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDatePicker) {
        val initialMillis = remember(dateKey) { DateUtils.dateKeyToEpochMillis(dateKey) }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateKey = DateUtils.epochMillisToDateKey(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Select")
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HabitEditorSheet(
    existingHabit: DailyHabit?,
    onDismiss: () -> Unit,
    onSave: (title: String, category: TaskCategory, preferredTime: HabitTimeOfDay) -> Unit,
    onDelete: ((DailyHabit) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extendedColors = LocalDayFlowColors.current

    var title by remember(existingHabit) { mutableStateOf(existingHabit?.title ?: "") }
    var category by remember(existingHabit) {
        mutableStateOf(existingHabit?.categoryEnum() ?: TaskCategory.HEALTH)
    }
    var preferredTime by remember(existingHabit) {
        mutableStateOf(existingHabit?.preferredTimeEnum() ?: HabitTimeOfDay.MORNING)
    }
    var titleError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        // Keep a fully expanded sheet below the status bar instead of underneath the clock.
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingHabit == null) "New Daily Habit" else "Edit Daily Habit",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (existingHabit != null && onDelete != null) {
                    TextButton(
                        onClick = { onDelete(existingHabit) },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("delete_habit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete habit",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (existingHabit == null) {
                Text(
                    text = "Suggested Habits",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        Triple("Drink 2L Water", TaskCategory.HEALTH, HabitTimeOfDay.MORNING),
                        Triple("20m Reading", TaskCategory.LEARNING, HabitTimeOfDay.EVENING),
                        Triple("Morning Walk", TaskCategory.HEALTH, HabitTimeOfDay.MORNING),
                        Triple("Plan Tomorrow", TaskCategory.PERSONAL, HabitTimeOfDay.EVENING)
                    ).forEach { (presetTitle, presetCat, presetSlot) ->
                        FilterChip(
                            selected = title == presetTitle,
                            onClick = {
                                title = presetTitle
                                category = presetCat
                                preferredTime = presetSlot
                                titleError = null
                            },
                            label = { Text(presetTitle) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    if (it.length <= 80) {
                        title = it
                        titleError = null
                    }
                },
                label = { Text("Habit name") },
                placeholder = { Text("e.g., 20 min reading, Drink 2L water") },
                isError = titleError != null,
                supportingText = titleError?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("habit_title_input")
            )

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Category",
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TaskCategory.entries.forEach { cat ->
                    val catColor = extendedColors.colorFor(cat)
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        leadingIcon = {
                            Icon(
                                imageVector = cat.icon,
                                contentDescription = null,
                                tint = if (category == cat) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(cat.displayName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = catColor.copy(alpha = 0.16f),
                            selectedLabelColor = catColor
                        )
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Preferred Time of Day",
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HabitTimeOfDay.entries.forEach { slot ->
                    FilterChip(
                        selected = preferredTime == slot,
                        onClick = { preferredTime = slot },
                        label = { Text(slot.displayName) }
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Button(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isEmpty()) {
                        titleError = "Please enter a habit name"
                        return@Button
                    }
                    onSave(trimmed, category, preferredTime)
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("save_habit_button")
            ) {
                Text(
                    text = if (existingHabit == null) "Start Habit" else "Save Changes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileAndNotificationsSheet(
    session: LocalUserSession,
    authManager: LocalAuthManager,
    themeMode: ThemeMode,
    onSelectThemeMode: (ThemeMode) -> Unit,
    useDynamicColor: Boolean,
    onToggleDynamicColor: (Boolean) -> Unit,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onSendTestNotification: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onAddWidget: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val isDeviceSecure = remember(context) {
        (context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isDeviceSecure == true
    }

    val coachConfigStore = remember(context) { CoachConfigStore.getInstance(context) }
    val initialCoachConfig = remember(coachConfigStore) { coachConfigStore.config.value }

    var showPinDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var regeneratedKey by remember { mutableStateOf<String?>(null) }
    var securityStatusMessage by remember { mutableStateOf<String?>(null) }

    var proxyUrlInput by remember(initialCoachConfig) { mutableStateOf(initialCoachConfig.proxyUrl) }
    var customKeyInput by remember(initialCoachConfig) { mutableStateOf(initialCoachConfig.customApiKey) }
    var selectedPreset by remember(initialCoachConfig) { mutableStateOf(initialCoachConfig.providerPreset) }
    var preferByok by remember(initialCoachConfig) { mutableStateOf(initialCoachConfig.preferByokOverProxy) }
    var coachSaveMessage by remember { mutableStateOf<String?>(null) }
    var coachSaveIsError by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        // Keep a fully expanded sheet below the status bar instead of underneath the clock.
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "Preferences & Security",
                style = MaterialTheme.typography.headlineSmall
            )

            Spacer(Modifier.height(14.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "@${session.username}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Role: ${session.role} • Authorized Local Workspace",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Sign-In & Authorization",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Device Lock Unlock",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = if (!isDeviceSecure) {
                                    "Requires screen lock in Android Settings"
                                } else if (session.deviceUnlockEnabled) {
                                    "Enabled for quick biometric/PIN sign-in"
                                } else {
                                    "Allow unlocking with device biometric or PIN"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = session.deviceUnlockEnabled,
                            enabled = isDeviceSecure,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    authManager.setDeviceUnlockEnabled(enabled)
                                        .onSuccess {
                                            securityStatusMessage = if (enabled) {
                                                "Device Lock sign-in enabled."
                                            } else {
                                                "Device Lock sign-in disabled."
                                            }
                                        }
                                        .onFailure { err ->
                                            securityStatusMessage = err.localizedMessage
                                        }
                                }
                            },
                            modifier = Modifier.testTag("device_unlock_switch")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showPinDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("manage_pin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pin,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (session.hasQuickPin) "Change PIN" else "Set PIN")
                        }
                        OutlinedButton(
                            onClick = { showPasswordDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("change_password_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Password")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                authManager.regenerateRecoveryKey()
                                    .onSuccess { key -> regeneratedKey = key }
                                    .onFailure { err -> securityStatusMessage = err.localizedMessage }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("regenerate_recovery_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Generate New Recovery Key")
                    }

                    if (securityStatusMessage != null) {
                        Text(
                            text = securityStatusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onSelectThemeMode(mode) },
                                label = { Text(mode.displayName) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("theme_mode_${mode.name}")
                            )
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Material 3 Dynamic Color",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = if (useDynamicColor) {
                                        "Adapting colors from system wallpaper"
                                    } else {
                                        "Using Focus Indigo & Calm Sage palette"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = useDynamicColor,
                                onCheckedChange = onToggleDynamicColor,
                                modifier = Modifier.testTag("dynamic_color_switch")
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (hasNotificationPermission) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Rounded.NotificationsOff
                            },
                            contentDescription = null,
                            tint = if (hasNotificationPermission) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasNotificationPermission) {
                                    "Local Reminders Active"
                                } else {
                                    "Notifications Disabled"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (hasNotificationPermission) {
                                    "Upcoming scheduled tasks trigger local device alerts."
                                } else {
                                    "Grant permission to receive task alerts before start time."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    if (!hasNotificationPermission) {
                        Button(
                            onClick = onRequestNotificationPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Text("Enable Notifications")
                        }
                    } else {
                        OutlinedButton(
                            onClick = onSendTestNotification,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("send_test_notification_button")
                        ) {
                            Text("Send Test Reminder")
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // AI Coach Connection (Free Proxy URL + Optional Power-User BYOK Key)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.SmartToy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AI Coach Connection",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Use a free Cloudflare Proxy URL (zero leaked keys) or your own API key.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = proxyUrlInput,
                        onValueChange = {
                            proxyUrlInput = it
                            coachSaveMessage = null
                        },
                        label = { Text("Proxy URL (recommended for shared APKs)") },
                        placeholder = { Text("https://dayflow-coach.yourname.workers.dev") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("coach_proxy_url_input")
                    )

                    Text(
                        text = "Direct Key Provider Preset (BYOK)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CoachProviderPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = selectedPreset == preset,
                                onClick = {
                                    selectedPreset = preset
                                    coachSaveMessage = null
                                },
                                label = { Text(preset.displayName) }
                            )
                        }
                    }
                    Text(
                        text = selectedPreset.hintText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = customKeyInput,
                        onValueChange = {
                            customKeyInput = it
                            coachSaveMessage = null
                        },
                        label = { Text("Optional Personal API Key (stored on-device)") },
                        placeholder = { Text("sk-... (never backed up to cloud)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("coach_byok_input")
                    )

                    if (customKeyInput.isNotBlank() && proxyUrlInput.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Prefer Personal Key over Proxy",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Switch(
                                checked = preferByok,
                                onCheckedChange = { preferByok = it }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (customKeyInput.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    coachConfigStore.clearCustomKey()
                                    customKeyInput = ""
                                    preferByok = false
                                    coachSaveIsError = false
                                    coachSaveMessage = "Personal API key cleared."
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Clear Key")
                            }
                        }
                        Button(
                            onClick = {
                                coachConfigStore.updateConfig(
                                    proxyUrl = proxyUrlInput,
                                    customApiKey = customKeyInput,
                                    providerPreset = selectedPreset,
                                    preferByokOverProxy = preferByok
                                ).onSuccess { saved ->
                                    coachSaveIsError = false
                                    coachSaveMessage = "Saved: ${saved.activeEndpointSummary}"
                                }.onFailure { err ->
                                    coachSaveIsError = true
                                    coachSaveMessage = err.localizedMessage
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("save_coach_config_button")
                        ) {
                            Text("Save Coach Setup")
                        }
                    }

                    if (coachSaveMessage != null) {
                        Text(
                            text = coachSaveMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (coachSaveIsError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(14.dp))

            if (onAddWidget != null) {
                Text(
                    text = "Home-screen widget",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "See your next tasks and check off habits without opening the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onAddWidget,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_widget_button")
                ) {
                    Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add to home screen")
                }
                Spacer(Modifier.height(18.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(14.dp))
            }

            Text(
                text = "Backup & restore",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Save your tasks and habits to a file (Downloads, Drive…) and restore them on any phone. " +
                    "Restoring merges into this account; nothing is deleted. Passwords are never included.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onExportBackup,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_backup_button")
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Back up")
                }
                OutlinedButton(
                    onClick = onImportBackup,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("import_backup_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Restore")
                }
            }

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(14.dp))

            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Output,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }

    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (session.hasQuickPin) "Update Quick PIN" else "Set Quick PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { next ->
                            if (next.length <= 8 && next.all { it.isDigit() }) {
                                pinInput = next
                                pinError = null
                            }
                        },
                        label = { Text("4–8 digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        isError = pinError != null,
                        supportingText = pinError?.let { { Text(it) } }
                    )
                    if (session.hasQuickPin) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    authManager.clearQuickPin()
                                        .onSuccess {
                                            securityStatusMessage = "Quick PIN removed."
                                            showPinDialog = false
                                        }
                                        .onFailure { err -> pinError = err.localizedMessage }
                                }
                            }
                        ) {
                            Text("Remove Quick PIN", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            authManager.updateQuickPin(pinInput)
                                .onSuccess {
                                    securityStatusMessage = "Quick PIN saved."
                                    showPinDialog = false
                                }
                                .onFailure { err -> pinError = err.localizedMessage }
                        }
                    }
                ) {
                    Text("Save PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showPasswordDialog) {
        var currentPw by remember { mutableStateOf("") }
        var newPw by remember { mutableStateOf("") }
        var confirmPw by remember { mutableStateOf("") }
        var pwError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            title = { Text("Change Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentPw,
                        onValueChange = { currentPw = it; pwError = null },
                        label = { Text("Current password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newPw,
                        onValueChange = { newPw = it; pwError = null },
                        label = { Text("New password (6+ chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = confirmPw,
                        onValueChange = { confirmPw = it; pwError = null },
                        label = { Text("Confirm new password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        isError = pwError != null,
                        supportingText = pwError?.let { { Text(it) } }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            authManager.changePassword(currentPw, newPw, confirmPw)
                                .onSuccess {
                                    securityStatusMessage = "Password updated."
                                    showPasswordDialog = false
                                }
                                .onFailure { err -> pwError = err.localizedMessage }
                        }
                    }
                ) {
                    Text("Update")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasswordDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (regeneratedKey != null) {
        val keyValue = regeneratedKey.orEmpty()
        AlertDialog(
            onDismissRequest = { regeneratedKey = null },
            title = { Text("New Recovery Key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Your previous recovery key is now invalidated. Store this key somewhere safe:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = keyValue,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { regeneratedKey = null }) {
                    Text("Done")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(keyValue))
                        securityStatusMessage = "Recovery key copied."
                    }
                ) {
                    Text("Copy")
                }
            }
        )
    }
}

private data class TaskPreset(
    val title: String,
    val durationMinutes: Int,
    val category: TaskCategory,
    val priority: TaskPriority
)

