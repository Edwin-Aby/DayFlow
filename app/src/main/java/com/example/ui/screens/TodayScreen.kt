package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DailyHabit
import com.example.model.RewardSummary
import com.example.model.ScheduleTask
import com.example.model.TaskRecurrence
import com.example.ui.theme.LocalDayFlowColors
import com.example.util.DateUtils
import com.example.util.QuickAddParser
import java.util.Calendar

/** Everything the Today screen shows, derived by the caller from existing state. */
data class TodayOverview(
    val username: String,
    val todayKey: String,
    val nowMinute: Int,
    val todayTasks: List<ScheduleTask>,
    val overdueCount: Int,
    val habits: List<DailyHabit>,
    val focusedMinutesToday: Int,
    val focusGoalMinutes: Int,
    val rewardSummary: RewardSummary
) {
    val pendingTasks = todayTasks.filter { !it.completed }.sortedBy { it.startMinute }
    val doneCount = todayTasks.count { it.completed }

    /** The task in progress now, else the next one to start, else the first still pending. */
    val upNext: ScheduleTask? = pendingTasks.firstOrNull { nowMinute < it.startMinute + it.durationMinutes }
        ?: pendingTasks.firstOrNull()

    val habitsDone = habits.count { it.isCompletedOn(todayKey) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    overview: TodayOverview,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenProfile: () -> Unit,
    onQuickAdd: (String) -> Boolean,
    onToggleTask: (ScheduleTask) -> Unit,
    onEditTask: (ScheduleTask) -> Unit,
    onStartFocus: (ScheduleTask) -> Unit,
    onToggleHabit: (DailyHabit) -> Unit,
    onMoveOverdueToToday: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenPlanner: () -> Unit,
    onAddHabit: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("today_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "header") {
            TodayHeader(overview, isDarkTheme, onToggleTheme, onOpenProfile)
        }
        item(key = "quick_add") {
            QuickAddBar(todayKey = overview.todayKey, onQuickAdd = onQuickAdd)
        }
        if (overview.overdueCount > 0) {
            item(key = "overdue") {
                OverdueRow(count = overview.overdueCount, onMove = onMoveOverdueToToday)
            }
        }
        item(key = "up_next") {
            UpNextCard(
                task = overview.upNext,
                nowMinute = overview.nowMinute,
                hasAnyTasksToday = overview.todayTasks.isNotEmpty(),
                onStartFocus = onStartFocus,
                onDone = onToggleTask,
                onOpen = onEditTask,
                onOpenPlanner = onOpenPlanner
            )
        }
        item(key = "progress") {
            DayProgressCard(overview = overview, onOpenProgress = onOpenProgress)
        }
        item(key = "habits") {
            HabitsStrip(
                habits = overview.habits,
                todayKey = overview.todayKey,
                onToggle = onToggleHabit,
                onAddHabit = onAddHabit
            )
        }
        val rest = overview.pendingTasks.filter { it.id != overview.upNext?.id }
        val done = overview.todayTasks.filter { it.completed }
        if (rest.isNotEmpty() || done.isNotEmpty()) {
            item(key = "list_title") {
                SectionTitle(
                    title = "Later today",
                    action = "Open planner",
                    onAction = onOpenPlanner
                )
            }
            items(rest, key = { "later_${it.id}" }) { task ->
                CompactTaskRow(task = task, onToggle = onToggleTask, onOpen = onEditTask)
            }
            items(done, key = { "done_${it.id}" }) { task ->
                CompactTaskRow(task = task, onToggle = onToggleTask, onOpen = onEditTask)
            }
        }
    }
}

@Composable
private fun TodayHeader(
    overview: TodayOverview,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val greeting = when (overview.nowMinute / 60) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Hello"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${dayName(overview.todayKey)}, ${DateUtils.formatShortMonthDay(overview.todayKey)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "$greeting, ${overview.username.replaceFirstChar { it.uppercase() }}",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onToggleTheme) {
            Icon(
                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                contentDescription = if (isDarkTheme) "Switch to light mode" else "Switch to dark mode",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onOpenProfile, modifier = Modifier.testTag("today_profile_button")) {
            Icon(
                imageVector = Icons.Rounded.AccountCircle,
                contentDescription = "Profile and settings",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

private fun dayName(dateKey: String): String {
    val millis = DateUtils.dateKeyToEpochMillis(dateKey) ?: return ""
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, java.util.Locale.getDefault()).orEmpty()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAddBar(todayKey: String, onQuickAdd: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val parsed = remember(text, todayKey) { QuickAddParser.parse(text, todayKey) }
    val submit = {
        if (onQuickAdd(text)) {
            text = ""
            focusManager.clearFocus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .animateContentSize()
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextField(
                    value = text,
                    onValueChange = { if (it.length <= 160) text = it },
                    placeholder = { Text("Add a task, e.g. Gym 6pm 45m", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_input")
                )
                FilledIconButton(
                    onClick = { submit() },
                    enabled = parsed != null,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .testTag("quick_add_submit")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add task")
                }
            }
        }
        AnimatedVisibility(visible = parsed != null) {
            val p = parsed ?: return@AnimatedVisibility
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 8.dp, start = 4.dp)
            ) {
                PreviewChip(DateUtils.formatHeaderDate(p.dateKey, todayKey).substringBefore(","))
                PreviewChip(p.startMinute?.let { DateUtils.formatMinutes(it) } ?: "Next free slot")
                PreviewChip(DateUtils.formatDuration(p.durationMinutes ?: 30))
                p.category?.let { PreviewChip(it.displayName) }
                p.priority?.let { PreviewChip("${it.displayName} priority") }
                if (p.recurrence != TaskRecurrence.NONE) PreviewChip(p.recurrence.displayName)
            }
        }
    }
}

@Composable
private fun PreviewChip(label: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun OverdueRow(count: Int, onMove: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.EventRepeat,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "$count unfinished ${if (count == 1) "task" else "tasks"} from earlier days",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onMove) { Text("Move to today") }
        }
    }
}

@Composable
private fun UpNextCard(
    task: ScheduleTask?,
    nowMinute: Int,
    hasAnyTasksToday: Boolean,
    onStartFocus: (ScheduleTask) -> Unit,
    onDone: (ScheduleTask) -> Unit,
    onOpen: (ScheduleTask) -> Unit,
    onOpenPlanner: () -> Unit
) {
    val colors = LocalDayFlowColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .testTag("up_next_card")
    ) {
        if (task == null) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    Icons.Rounded.WbSunny,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = if (hasAnyTasksToday) "All done for today" else "Nothing planned yet",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = if (hasAnyTasksToday) "Great work. Enjoy the rest of your day." else "Type a task above, or open the planner to block out your day.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
                if (!hasAnyTasksToday) {
                    TextButton(onClick = onOpenPlanner, contentPadding = PaddingValues(0.dp)) { Text("Open planner") }
                }
            }
            return@Surface
        }

        val start = task.startMinute.toInt()
        val end = start + task.durationMinutes.toInt()
        val inProgress = nowMinute in start until end
        val label = when {
            inProgress -> "Now · ${end - nowMinute} min left"
            nowMinute < start -> "Up next · starts in ${DateUtils.formatDuration(start - nowMinute)}"
            else -> "Up next · was due ${DateUtils.formatMinutes(start)}"
        }
        Column(
            modifier = Modifier
                .clickable { onOpen(task) }
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(colors.colorFor(task.categoryEnum()))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
            }
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${DateUtils.formatMinutes(start)} – ${DateUtils.formatMinutes(end.coerceAtMost(1439))} · ${task.categoryEnum().displayName}" +
                    if (task.isRecurring) " · ${task.recurrenceEnum().displayName}" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { onStartFocus(task) }, modifier = Modifier.testTag("up_next_focus")) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Start focus")
                }
                OutlinedButton(onClick = { onDone(task) }, modifier = Modifier.testTag("up_next_done")) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun DayProgressCard(overview: TodayOverview, onOpenProgress: () -> Unit) {
    val total = overview.todayTasks.size
    val taskProgress by animateFloatAsState(
        targetValue = if (total == 0) 0f else overview.doneCount / total.toFloat(),
        label = "todayTaskProgress"
    )
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .clickable(onClickLabel = "Open progress and badges", onClick = onOpenProgress)
            .testTag("today_progress_card")
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Today's progress",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${overview.rewardSummary.totalPoints} pts · Lv ${overview.rewardSummary.level}",
                    style = MaterialTheme.typography.labelLarge,
                    color = LocalDayFlowColors.current.streakAmber
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            LinearProgressIndicator(
                progress = { taskProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {}
            )
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Stat(value = "${overview.doneCount}/$total", label = "Tasks")
                Stat(value = "${overview.focusedMinutesToday}m", label = "Focus of ${overview.focusGoalMinutes}m")
                Stat(value = "${overview.habitsDone}/${overview.habits.size}", label = "Habits")
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HabitsStrip(
    habits: List<DailyHabit>,
    todayKey: String,
    onToggle: (DailyHabit) -> Unit,
    onAddHabit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionTitle(title = "Habits", action = "Add habit", onAction = onAddHabit)
        if (habits.isEmpty()) {
            Text(
                text = "Build a routine: add a habit like \"Drink water\" or \"Read 10 pages\" and check it off here each day.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(habits, key = { it.id }) { habit ->
                    val done = habit.isCompletedOn(todayKey)
                    val streak = habit.currentStreak(todayKey)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (done) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (done) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clickable(
                                role = Role.Checkbox,
                                onClickLabel = if (done) "Uncheck habit" else "Check off habit"
                            ) { onToggle(habit) }
                            .semantics {
                                contentDescription = "${habit.title}, ${if (done) "done" else "not done"} today, $streak day streak"
                            }
                            .testTag("today_habit_${habit.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (done) MaterialTheme.colorScheme.secondary
                                        else MaterialTheme.colorScheme.surfaceContainerHighest
                                    )
                            ) {
                                if (done) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = habit.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (streak > 0) "$streak day streak" else "Start a streak",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun SectionTitle(title: String, action: String?, onAction: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (action != null) {
            TextButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun CompactTaskRow(task: ScheduleTask, onToggle: (ScheduleTask) -> Unit, onOpen: (ScheduleTask) -> Unit) {
    val colors = LocalDayFlowColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .clickable { onOpen(task) }
            .testTag("today_task_${task.id}")
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onToggle(task) },
                modifier = Modifier.semantics {
                    contentDescription = if (task.completed) "Reopen ${task.title}" else "Mark ${task.title} complete"
                }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            if (task.completed) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                ) {
                    if (task.completed) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (task.completed) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${DateUtils.formatMinutes(task.startMinute.toInt())} · ${DateUtils.formatDuration(task.durationMinutes.toInt())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (task.isRecurring) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Rounded.Repeat,
                            contentDescription = "Repeats",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(colors.colorFor(task.categoryEnum()))
            )
        }
    }
}
