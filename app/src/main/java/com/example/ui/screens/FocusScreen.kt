package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ScheduleTask
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.bounceScale
import com.example.ui.components.liquidLensBorder
import com.example.ui.components.liquidOpticalSheen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalDayFlowColors
import com.example.util.DateUtils
import com.example.viewmodel.FocusModeDashboardState
import com.example.viewmodel.FocusTimerState
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private data class FocusPreset(
    val minutes: Int,
    val label: String,
    val isBreak: Boolean = false
)

private val FOCUS_PRESETS = listOf(
    FocusPreset(15, "Sprint 15m"),
    FocusPreset(25, "Pomodoro 25m"),
    FocusPreset(50, "Deep Work 50m"),
    FocusPreset(5, "Reset Break 5m", isBreak = true)
)

@Composable
fun FocusScreen(
    focusTimerState: FocusTimerState?,
    dashboardState: FocusModeDashboardState,
    todayPendingTasks: List<ScheduleTask>,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSelectPreset: (minutes: Int, label: String, isBreak: Boolean) -> Unit,
    onIntentionChange: (String) -> Unit,
    onSelectLinkedTask: (ScheduleTask?) -> Unit,
    onToggleSoundChime: () -> Unit,
    onGoalMinutesChange: (Int) -> Unit,
    onStartSession: (ScheduleTask?) -> Unit,
    onTogglePause: () -> Unit,
    onAddFiveMinutes: () -> Unit,
    onCompleteSession: (markTaskDone: Boolean) -> Unit,
    onStopSession: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedTask = remember(dashboardState.linkedTaskId, todayPendingTasks) {
        dashboardState.linkedTaskId?.let { id ->
            todayPendingTasks.firstOrNull { it.id == id }
        }
    }
    var zenModeEnabled by rememberSaveable { mutableStateOf(false) }
    val isZenActive = focusTimerState != null && zenModeEnabled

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "focus_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FOCUS SANCTUARY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Deep Focus Mode",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassIconButton(
                            icon = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = if (isDarkTheme) "Switch to Light mode" else "Switch to Dark mode",
                            isDarkTheme = isDarkTheme,
                            onClick = onToggleTheme,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("focus_theme_toggle")
                        )
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.AccountCircle,
                            contentDescription = "Preferences and account",
                            isDarkTheme = isDarkTheme,
                            onClick = onOpenProfile,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("focus_profile_button")
                        )
                    }
                }
            }

            item(key = "focus_dial") {
                FocusDialCard(
                    timerState = focusTimerState,
                    dashboardState = dashboardState,
                    selectedTask = selectedTask,
                    isDarkTheme = isDarkTheme,
                    zenModeEnabled = zenModeEnabled,
                    onToggleZenMode = { zenModeEnabled = !zenModeEnabled },
                    onSelectPreset = onSelectPreset,
                    onIntentionChange = onIntentionChange,
                    onClearLinkedTask = { onSelectLinkedTask(null) },
                    onStartSession = { onStartSession(selectedTask) },
                    onTogglePause = onTogglePause,
                    onAddFiveMinutes = onAddFiveMinutes,
                    onCompleteSession = onCompleteSession,
                    onStopSession = onStopSession
                )
            }

            item(key = "focus_goal_card") {
                AnimatedVisibility(
                    visible = !isZenActive,
                    enter = fadeIn(tween(220)) + expandVertically(),
                    exit = fadeOut(tween(180)) + shrinkVertically()
                ) {
                    FocusGoalStatsCard(
                        dashboardState = dashboardState,
                        isDarkTheme = isDarkTheme,
                        onToggleSoundChime = onToggleSoundChime,
                        onGoalMinutesChange = onGoalMinutesChange
                    )
                }
            }

            item(key = "breathing_reset") {
                AnimatedVisibility(
                    visible = !isZenActive,
                    enter = fadeIn(tween(220)) + expandVertically(),
                    exit = fadeOut(tween(180)) + shrinkVertically()
                ) {
                    BoxBreathingResetCard(isDarkTheme = isDarkTheme)
                }
            }

            item(key = "queue_header") {
                AnimatedVisibility(
                    visible = !isZenActive,
                    enter = fadeIn(tween(220)) + expandVertically(),
                    exit = fadeOut(tween(180)) + shrinkVertically()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Today's Focus Queue",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${todayPendingTasks.size} pending",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (todayPendingTasks.isEmpty()) {
                item(key = "queue_empty") {
                    AnimatedVisibility(
                        visible = !isZenActive,
                        enter = fadeIn(tween(220)) + expandVertically(),
                        exit = fadeOut(tween(180)) + shrinkVertically()
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.large,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SelfImprovement,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Your task queue is clear today",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Use any Pomodoro preset above for untethered deep work.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                items(todayPendingTasks, key = { it.id }) { task ->
                    AnimatedVisibility(
                        visible = !isZenActive,
                        enter = fadeIn(tween(220)) + expandVertically(),
                        exit = fadeOut(tween(180)) + shrinkVertically()
                    ) {
                        val extendedColors = LocalDayFlowColors.current
                        val catColor = extendedColors.colorFor(task.categoryEnum())
                        val isLinked = dashboardState.linkedTaskId == task.id ||
                            focusTimerState?.taskId == task.id
                        val queueInteraction = remember { MutableInteractionSource() }

                        Surface(
                            color = if (isLinked) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDarkTheme) 0.44f else 0.40f).compositeOver(MaterialTheme.colorScheme.background)
                            } else {
                                MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkTheme) 0.78f else 0.88f).compositeOver(MaterialTheme.colorScheme.background)
                            },
                            shape = MaterialTheme.shapes.medium,
                            shadowElevation = 2.dp,
                            border = liquidLensBorder(
                                isDarkTheme = isDarkTheme,
                                accent = if (isLinked) MaterialTheme.colorScheme.primary else catColor.copy(alpha = 0.5f),
                                width = if (isLinked) 1.5.dp else 1.dp
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bounceScale(queueInteraction, pressedScale = 0.985f)
                                .clip(MaterialTheme.shapes.medium)
                                .clickable(
                                    interactionSource = queueInteraction,
                                    indication = ripple()
                                ) {
                                    if (focusTimerState == null) {
                                        onSelectLinkedTask(if (isLinked) null else task)
                                    }
                                }
                                .testTag("focus_queue_task_${task.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(catColor)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${DateUtils.formatMinutes(task.startMinute.toInt())} • ${DateUtils.formatDuration(task.durationMinutes.toInt())} • ${task.priorityEnum().displayName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                FilledTonalButton(
                                    onClick = { onStartSession(task) },
                                    enabled = focusTimerState == null,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Focus")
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
private fun FocusDialCard(
    timerState: FocusTimerState?,
    dashboardState: FocusModeDashboardState,
    selectedTask: ScheduleTask?,
    isDarkTheme: Boolean,
    zenModeEnabled: Boolean,
    onToggleZenMode: () -> Unit,
    onSelectPreset: (minutes: Int, label: String, isBreak: Boolean) -> Unit,
    onIntentionChange: (String) -> Unit,
    onClearLinkedTask: () -> Unit,
    onStartSession: () -> Unit,
    onTogglePause: () -> Unit,
    onAddFiveMinutes: () -> Unit,
    onCompleteSession: (markTaskDone: Boolean) -> Unit,
    onStopSession: () -> Unit
) {
    val activeRemaining = timerState?.remainingSeconds ?: (dashboardState.selectedDurationMinutes * 60)
    val activeTotal = timerState?.totalSeconds?.coerceAtLeast(1) ?: (dashboardState.selectedDurationMinutes * 60).coerceAtLeast(1)
    val progress = if (timerState == null) {
        0f
    } else {
        1f - (activeRemaining.toFloat() / activeTotal.toFloat())
    }.coerceIn(0f, 1f)

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 350),
        label = "focusDialProgress"
    )

    val isTimerRunning = timerState?.isRunning == true
    val haloTransition = rememberInfiniteTransition(label = "focusHaloTransition")
    val haloScale by haloTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "focusHaloScale"
    )
    val haloAlpha by haloTransition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.34f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "focusHaloAlpha"
    )

    val mins = activeRemaining / 60
    val secs = activeRemaining % 60
    val minsText = String.format(Locale.US, "%02d", mins)
    val secsText = String.format(Locale.US, "%02d", secs)

    val ringColor = if (timerState?.isBreak == true || (timerState == null && dashboardState.isBreakMode)) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDarkTheme) 0.82f else 0.88f).compositeOver(MaterialTheme.colorScheme.background)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = liquidLensBorder(isDarkTheme = isDarkTheme, accent = ringColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("focus_dial_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ringColor.copy(alpha = if (isDarkTheme) 0.22f else 0.14f),
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.84f)
                        )
                    )
                )
                .liquidOpticalSheen(isDarkTheme = isDarkTheme)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = ringColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Text(
                            text = when {
                                timerState == null -> selectedTask?.let { "LINKED TASK • ${it.title}" }
                                    ?: dashboardState.selectedModeLabel.uppercase()
                                timerState.isRunning -> "${timerState.modeLabel.uppercase()} • ACTIVE"
                                timerState.remainingSeconds == 0 -> "SESSION COMPLETE"
                                else -> "${timerState.modeLabel.uppercase()} • PAUSED"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = ringColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }

                    if (timerState != null) {
                        Spacer(Modifier.width(8.dp))
                        FilterChip(
                            selected = zenModeEnabled,
                            onClick = onToggleZenMode,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.SelfImprovement,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Zen") },
                            modifier = Modifier.testTag("focus_zen_mode_chip")
                        )
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(216.dp)
                ) {
                    if (isTimerRunning) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = haloScale
                                    scaleY = haloScale
                                }
                                .background(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            ringColor.copy(alpha = haloAlpha),
                                            ringColor.copy(alpha = haloAlpha * 0.35f),
                                            Color.Transparent
                                        )
                                    ),
                                    shape = CircleShape
                                )
                        )
                    }
                    Canvas(modifier = Modifier.size(204.dp)) {
                        val strokeWidth = 14.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = animatedProgress * 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AnimatedContent(
                                targetState = minsText,
                                transitionSpec = {
                                    (slideInVertically(tween(180)) { it / 2 } + fadeIn(tween(180))) togetherWith
                                        (slideOutVertically(tween(140)) { -it / 2 } + fadeOut(tween(140)))
                                },
                                label = "timerMinutesRoll"
                            ) { value ->
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = ":",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            AnimatedContent(
                                targetState = secsText,
                                transitionSpec = {
                                    (slideInVertically(tween(160)) { it / 2 } + fadeIn(tween(160))) togetherWith
                                        (slideOutVertically(tween(120)) { -it / 2 } + fadeOut(tween(120)))
                                },
                                label = "timerSecondsRoll"
                            ) { value ->
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Text(
                            text = timerState?.taskTitle ?: selectedTask?.title ?: "Stay in flow",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 150.dp)
                        )
                    }
                }

                if (timerState == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FOCUS_PRESETS.forEach { preset ->
                            val selected = dashboardState.selectedDurationMinutes == preset.minutes &&
                                dashboardState.selectedModeLabel == preset.label
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onSelectPreset(preset.minutes, preset.label, preset.isBreak)
                                },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("focus_preset_${preset.minutes}")
                            )
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Custom duration",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${dashboardState.selectedDurationMinutes} min",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = dashboardState.selectedDurationMinutes.toFloat(),
                            onValueChange = { raw ->
                                val stepped = ((raw / 5f).roundToInt() * 5).coerceIn(5, 90)
                                onSelectPreset(stepped, "Custom ${stepped}m", false)
                            },
                            valueRange = 5f..90f,
                            steps = 16,
                            modifier = Modifier.testTag("focus_duration_slider")
                        )
                    }

                    OutlinedTextField(
                        value = dashboardState.sessionIntention,
                        onValueChange = onIntentionChange,
                        placeholder = { Text("Session intention (e.g., Ship API integration)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("focus_intention_input")
                    )

                    if (selectedTask != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Linked to: ${selectedTask.title}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onClearLinkedTask) {
                                Text("Unlink")
                            }
                        }
                    }

                    val startInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = onStartSession,
                        interactionSource = startInteraction,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .minimumInteractiveComponentSize()
                            .bounceScale(startInteraction, pressedScale = 0.96f)
                            .testTag("focus_start_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (selectedTask != null) {
                                "Start Task Focus (${dashboardState.selectedDurationMinutes}m)"
                            } else {
                                "Start ${dashboardState.selectedDurationMinutes}m Focus"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    if (timerState.intention.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Intention: ${timerState.intention}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(
                            onClick = onTogglePause,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("focus_pause_resume_button")
                        ) {
                            Icon(
                                imageVector = if (timerState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (timerState.isRunning) "Pause" else "Resume"
                            )
                        }

                        OutlinedButton(
                            onClick = onAddFiveMinutes,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("+5m")
                        }

                        OutlinedButton(
                            onClick = onStopSession,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Stop")
                        }
                    }

                    // Primary action on its own full-width row: four buttons in one row overflowed on
                    // phones and wrapped "Finish" one letter per line.
                    Button(
                        onClick = { onCompleteSession(timerState.taskId != null) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("focus_complete_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (timerState.taskId != null) "Finish Task" else "Log Session")
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusGoalStatsCard(
    dashboardState: FocusModeDashboardState,
    isDarkTheme: Boolean,
    onToggleSoundChime: () -> Unit,
    onGoalMinutesChange: (Int) -> Unit
) {
    val extendedColors = LocalDayFlowColors.current
    val goalProgress = (dashboardState.focusedMinutesToday.toFloat() /
        dashboardState.dailyGoalMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkTheme) 0.78f else 0.88f).compositeOver(MaterialTheme.colorScheme.background)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = liquidLensBorder(isDarkTheme = isDarkTheme),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .liquidOpticalSheen(isDarkTheme = isDarkTheme)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Today's Focus Goal",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${dashboardState.completedSessionsToday} sessions • ${dashboardState.focusedMinutesToday}m / ${dashboardState.dailyGoalMinutes}m",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "${(goalProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            LinearProgressIndicator(
                progress = { goalProgress },
                color = if (goalProgress >= 1f) extendedColors.streakAmber else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Daily target:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(60, 90, 120).forEach { target ->
                        FilterChip(
                            selected = dashboardState.dailyGoalMinutes == target,
                            onClick = { onGoalMinutesChange(target) },
                            label = { Text("${target}m") }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (dashboardState.soundChimeEnabled) {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        },
                        contentDescription = "Completion chime",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Switch(
                        checked = dashboardState.soundChimeEnabled,
                        onCheckedChange = { onToggleSoundChime() },
                        modifier = Modifier.testTag("focus_chime_switch")
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxBreathingResetCard(isDarkTheme: Boolean) {
    var active by remember { mutableStateOf(false) }
    var tickSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(active) {
        if (active) {
            while (true) {
                delay(1000L)
                tickSeconds++
            }
        } else {
            tickSeconds = 0
        }
    }

    val cyclePos = tickSeconds % 12
    val phaseLabel = when {
        !active -> "Tap Start for a 60s attention reset"
        cyclePos < 4 -> "Inhale slowly (${4 - cyclePos}s)"
        cyclePos < 8 -> "Hold gently (${8 - cyclePos}s)"
        else -> "Exhale smoothly (${12 - cyclePos}s)"
    }
    val targetScale = when {
        !active -> 0.55f
        cyclePos < 4 -> 0.55f + 0.45f * ((cyclePos + 1) / 4f)
        cyclePos < 8 -> 1.0f
        else -> 1.0f - 0.45f * ((cyclePos - 7) / 4f)
    }
    val breathFraction by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = 900),
        label = "breathRing"
    )

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkTheme) 0.78f else 0.88f).compositeOver(MaterialTheme.colorScheme.background)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = liquidLensBorder(isDarkTheme = isDarkTheme, accent = MaterialTheme.colorScheme.secondary),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidOpticalSheen(isDarkTheme = isDarkTheme)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(54.dp)
                ) {
                    val ringTint = MaterialTheme.colorScheme.secondary
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = ringTint.copy(alpha = 0.16f),
                            radius = (size.minDimension / 2f) * breathFraction
                        )
                        drawCircle(
                            color = ringTint,
                            radius = (size.minDimension / 2f) * breathFraction,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Air,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "4-4-4 Box Breathing",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = phaseLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FilledTonalButton(
                onClick = { active = !active },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("box_breathing_toggle")
            ) {
                Text(if (active) "Stop" else "Start")
            }
        }
    }
}
