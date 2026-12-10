package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import com.example.ui.components.auroraColorsFor
import kotlinx.coroutines.delay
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
    modifier: Modifier = Modifier,
    onSnooze: (ScheduleTask) -> Unit = {},
    onDeferTomorrow: (ScheduleTask) -> Unit = {}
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
            Box(Modifier.staggerIn(0)) { TodayHeader(overview, isDarkTheme, onToggleTheme, onOpenProfile) }
        }
        item(key = "quick_add") {
            Box(Modifier.staggerIn(1)) { QuickAddBar(todayKey = overview.todayKey, onQuickAdd = onQuickAdd) }
        }
        if (overview.overdueCount > 0) {
            item(key = "overdue") {
                Box(Modifier.animateItem()) { OverdueRow(count = overview.overdueCount, onMove = onMoveOverdueToToday) }
            }
        }
        item(key = "up_next") {
            Box(Modifier.staggerIn(2)) {
                UpNextCard(
                    task = overview.upNext,
                    nowMinute = overview.nowMinute,
                    hasAnyTasksToday = overview.todayTasks.isNotEmpty(),
                    isDarkTheme = isDarkTheme,
                    onStartFocus = onStartFocus,
                    onDone = onToggleTask,
                    onSnooze = onSnooze,
                    onOpen = onEditTask,
                    onOpenPlanner = onOpenPlanner
                )
            }
        }
        item(key = "progress") {
            Box(Modifier.staggerIn(3)) { DayProgressCard(overview = overview, onOpenProgress = onOpenProgress) }
        }
        item(key = "habits") {
            Box(Modifier.staggerIn(4)) { HabitsStrip(
                habits = overview.habits,
                todayKey = overview.todayKey,
                onToggle = onToggleHabit,
                onAddHabit = onAddHabit
            ) }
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
            // Same key for a task whether pending or done, so completing it animates the move.
            items(rest + done, key = { "task_${it.id}" }) { task ->
                Box(Modifier.animateItem()) {
                    CompactTaskRow(task = task, onToggle = onToggleTask, onOpen = onEditTask, onDefer = onDeferTomorrow)
                }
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
    isDarkTheme: Boolean,
    onStartFocus: (ScheduleTask) -> Unit,
    onDone: (ScheduleTask) -> Unit,
    onSnooze: (ScheduleTask) -> Unit,
    onOpen: (ScheduleTask) -> Unit,
    onOpenPlanner: () -> Unit
) {
    // Liquid hero: gradient in the same time-of-day colours as the background, with a glass rim.
    val (c1, c2) = remember(nowMinute / 60, isDarkTheme) { auroraColorsFor(nowMinute / 60, isDarkTheme) }
    val base = if (isDarkTheme) Color(0xFF0B1020) else Color.White
    val start1 by animateColorAsState(lerp(c1, base, if (isDarkTheme) 0.50f else 0.30f), tween(900), label = "hero1")
    val start2 by animateColorAsState(lerp(c2, base, if (isDarkTheme) 0.58f else 0.42f), tween(900), label = "hero2")
    val fg = if (isDarkTheme) Color.White else Color(0xFF101828)
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(start1, start2)))
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = if (isDarkTheme) 0.28f else 0.85f), Color.White.copy(alpha = 0.05f))),
                shape
            )
            .testTag("up_next_card")
    ) {
        AnimatedContent(
            targetState = task,
            contentKey = { it?.id },
            transitionSpec = {
                (fadeIn(tween(260)) + slideInVertically(tween(320)) { it / 6 }) togetherWith
                    (fadeOut(tween(180)) + slideOutVertically(tween(220)) { -it / 8 })
            },
            label = "upNextSwap"
        ) { current ->
            if (current == null) {
                Column(modifier = Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = fg)
                    Text(
                        text = if (hasAnyTasksToday) "All done for today" else "Nothing planned yet",
                        style = MaterialTheme.typography.headlineSmall,
                        color = fg
                    )
                    Text(
                        text = if (hasAnyTasksToday) "Great work. Enjoy the rest of your day." else "Type a task above, or open the planner to block out your day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = fg.copy(alpha = 0.78f)
                    )
                    if (!hasAnyTasksToday) {
                        TextButton(onClick = onOpenPlanner, contentPadding = PaddingValues(0.dp)) {
                            Text("Open planner", color = fg)
                        }
                    }
                }
                return@AnimatedContent
            }
            val startMin = current.startMinute.toInt()
            val endMin = startMin + current.durationMinutes.toInt()
            val inProgress = nowMinute in startMin until endMin
            val label = when {
                inProgress -> "Now · ${endMin - nowMinute} min left"
                nowMinute < startMin -> "Up next · in ${DateUtils.formatDuration(startMin - nowMinute)}"
                else -> "Up next · was due ${DateUtils.formatMinutes(startMin)}"
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(current) }
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LiveDot(active = inProgress, color = LocalDayFlowColors.current.colorFor(current.categoryEnum()))
                    Spacer(Modifier.width(8.dp))
                    Text(text = label, style = MaterialTheme.typography.labelLarge, color = fg.copy(alpha = 0.85f))
                }
                Text(
                    text = current.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = fg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${DateUtils.formatMinutes(startMin)} – ${DateUtils.formatMinutes(endMin.coerceAtMost(1439))} · ${current.categoryEnum().displayName}" +
                        if (current.isRecurring) " · ${current.recurrenceEnum().displayName}" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = fg.copy(alpha = 0.78f)
                )
                if (inProgress) {
                    val fraction by animateFloatAsState(
                        targetValue = ((nowMinute - startMin).toFloat() / (endMin - startMin).coerceAtLeast(1)).coerceIn(0f, 1f),
                        animationSpec = tween(600),
                        label = "upNextProgress"
                    )
                    LinearProgressIndicator(
                        progress = { fraction },
                        color = fg,
                        trackColor = fg.copy(alpha = 0.18f),
                        drawStopIndicator = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { onStartFocus(current) },
                        colors = ButtonDefaults.buttonColors(containerColor = fg, contentColor = if (isDarkTheme) Color(0xFF101828) else Color.White),
                        modifier = Modifier.testTag("up_next_focus")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Focus")
                    }
                    OutlinedButton(
                        onClick = { onDone(current) },
                        border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = fg),
                        modifier = Modifier.testTag("up_next_done")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Done")
                    }
                    TextButton(
                        onClick = { onSnooze(current) },
                        colors = ButtonDefaults.textButtonColors(contentColor = fg),
                        modifier = Modifier.testTag("up_next_snooze")
                    ) {
                        Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("+15m")
                    }
                }
            }
        }
    }
}

/** Category dot that gently pulses while the task is happening now. */
@Composable
private fun LiveDot(active: Boolean, color: Color) {
    val pulse = if (active) {
        rememberInfiniteTransition(label = "liveDot").animateFloat(
            initialValue = 0.35f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "liveDotAlpha"
        ).value
    } else 1f
    Box(
        Modifier
            .size(9.dp)
            .graphicsLayer { alpha = pulse }
            .clip(CircleShape)
            .background(color)
    )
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
        // Numbers roll up/down when they change.
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                (slideInVertically(spring(stiffness = 500f)) { it } + fadeIn()) togetherWith
                    (slideOutVertically(spring(stiffness = 500f)) { -it } + fadeOut())
            },
            label = "statRoll"
        ) { v ->
            Text(
                text = v,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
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

/** Animates sections in once, one after another, when Today appears. */
@Composable
private fun Modifier.staggerIn(index: Int): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 55L)
        progress.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 260f))
    }
    return this.graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * 28.dp.toPx()
    }
}

/**
 * Task row: tap to open, tap the circle to complete. Swipe right to complete, swipe left to move
 * it to tomorrow (both undoable from the snackbar). The circle springs when checked.
 */
@Composable
private fun CompactTaskRow(
    task: ScheduleTask,
    onToggle: (ScheduleTask) -> Unit,
    onOpen: (ScheduleTask) -> Unit,
    onDefer: (ScheduleTask) -> Unit
) {
    val colors = LocalDayFlowColors.current
    val latestTask by rememberUpdatedState(task)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> onToggle(latestTask)
                SwipeToDismissBoxValue.EndToStart -> if (!latestTask.completed) onDefer(latestTask)
                SwipeToDismissBoxValue.Settled -> Unit
            }
            false // spring back; the list itself animates the change
        },
        positionalThreshold = { it * 0.35f }
    )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromEndToStart = !task.completed,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp),
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val (bg, icon, text, alignment) = when (direction) {
                SwipeToDismissBoxValue.EndToStart -> SwipeVisual(MaterialTheme.colorScheme.tertiaryContainer, Icons.Rounded.EventRepeat, "Tomorrow", Alignment.CenterEnd)
                else -> SwipeVisual(MaterialTheme.colorScheme.secondaryContainer, Icons.Rounded.Check, if (task.completed) "Reopen" else "Done", Alignment.CenterStart)
            }
            Box(
                contentAlignment = alignment,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(bg)
                    .padding(horizontal = 20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(text, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    ) {
        val checkScale by animateFloatAsState(
            targetValue = if (task.completed) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
            label = "checkPop"
        )
        val circleColor by animateColorAsState(
            if (task.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
            label = "checkFill"
        )
        val titleColor by animateColorAsState(
            if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            label = "titleFade"
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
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
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(circleColor)
                    ) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .size(16.dp)
                                .graphicsLayer { scaleX = checkScale; scaleY = checkScale }
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = titleColor,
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
}

private data class SwipeVisual(
    val background: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val label: String,
    val alignment: Alignment
)
