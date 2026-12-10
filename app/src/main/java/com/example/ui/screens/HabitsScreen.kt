package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DailyHabit
import com.example.model.HabitTimeOfDay
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.bounceScale
import com.example.ui.components.liquidLensBorder
import com.example.ui.components.liquidOpticalSheen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalDayFlowColors
import com.example.util.DateUtils
import com.example.viewmodel.HabitsDashboardUiState
import kotlin.math.max

@Composable
fun HabitsScreen(
    uiState: HabitsDashboardUiState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSelectTimeFilter: (HabitTimeOfDay?) -> Unit,
    onToggleHabitDate: (DailyHabit, String) -> Unit,
    onEditHabit: (DailyHabit) -> Unit,
    onAddHabit: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "habits_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "DAILY RITUALS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Habits & Streaks",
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
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.AccountCircle,
                            contentDescription = "Reminders and account",
                            isDarkTheme = isDarkTheme,
                            onClick = onOpenProfile,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item(key = "progress_hero") {
                HabitStreakProgressCard(uiState = uiState, isDarkTheme = isDarkTheme)
            }

            if (uiState.errorMessage != null) {
                item(key = "habits_error") {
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
                item(key = "habits_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (uiState.habits.isEmpty() && uiState.totalHabitsCount == 0) {
                item(key = "habits_empty") {
                    HabitsEmptyState(onAddHabit = onAddHabit)
                }
            } else {
                item(key = "time_filter_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = uiState.selectedTimeFilter == null,
                            onClick = { onSelectTimeFilter(null) },
                            label = { Text("All Day") }
                        )
                        HabitTimeOfDay.entries.forEach { slot ->
                            FilterChip(
                                selected = uiState.selectedTimeFilter == slot,
                                onClick = { onSelectTimeFilter(slot) },
                                label = { Text(slot.displayName) }
                            )
                        }
                    }
                }

                item(key = "section_label") {
                    Text(
                        text = "Today's Check-In (${uiState.completedTodayCount}/${uiState.totalHabitsCount})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                if (uiState.habits.isEmpty()) {
                    item(key = "filtered_habits_empty") {
                        Text(
                            text = "No habits scheduled for ${uiState.selectedTimeFilter?.displayName ?: "this filter"}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    }
                } else {
                    items(
                        items = uiState.habits,
                        key = { it.id }
                    ) { habit ->
                        HabitStreakCard(
                            habit = habit,
                            todayKey = uiState.todayKey,
                            last7DaysKeys = uiState.last7DaysKeys,
                            isDarkTheme = isDarkTheme,
                            onToggleDate = { dateKey -> onToggleHabitDate(habit, dateKey) },
                            onClick = { onEditHabit(habit) },
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(200),
                                fadeOutSpec = tween(160),
                                placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitStreakProgressCard(
    uiState: HabitsDashboardUiState,
    isDarkTheme: Boolean
) {
    val extendedColors = LocalDayFlowColors.current
    val targetProgress = if (uiState.totalHabitsCount > 0) {
        uiState.completedTodayCount.toFloat() / uiState.totalHabitsCount.toFloat()
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "habitRingProgress"
    )
    val ringColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val barActiveColor = MaterialTheme.colorScheme.secondary
    val barIdleColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDarkTheme) 0.80f else 0.88f).compositeOver(MaterialTheme.colorScheme.background)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = liquidLensBorder(isDarkTheme = isDarkTheme),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .liquidOpticalSheen(isDarkTheme = isDarkTheme)
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Circular Progress Ring
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(92.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 10.dp.toPx()
                        val diameter = size.minDimension - strokeWidth
                        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${uiState.completedTodayCount}/${uiState.totalHabitsCount}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "today",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.width(18.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = extendedColors.streakAmber.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val flamePulseTransition = rememberInfiniteTransition(label = "bestFlamePulse")
                                val flameScale by flamePulseTransition.animateFloat(
                                    initialValue = 1.0f,
                                    targetValue = if (uiState.bestActiveStreak > 0) 1.15f else 1.0f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(durationMillis = 850),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "bestFlameScale"
                                )
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = extendedColors.streakAmber,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer {
                                            scaleX = flameScale
                                            scaleY = flameScale
                                        }
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "${uiState.bestActiveStreak} day streak",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = extendedColors.streakAmber
                                )
                            }
                        }
                    }

                    Text(
                        text = "${uiState.weeklyCheckInsCount} total check-ins in the last 7 days",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // 7-Day Consistency Bar Chart
            Text(
                text = "7-Day Consistency",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))

            val maxCount = max(1, uiState.totalHabitsCount)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                val count = uiState.dailyCompletionCounts.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.45f).coerceAtMost(28.dp.toPx())
                val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                uiState.dailyCompletionCounts.forEachIndexed { idx, value ->
                    val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                    // Background track
                    drawRoundRect(
                        color = barIdleColor,
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = radius
                    )
                    if (value > 0) {
                        val ratio = (value.toFloat() / maxCount.toFloat()).coerceIn(0.12f, 1f)
                        val barHeight = size.height * ratio
                        drawRoundRect(
                            color = barActiveColor,
                            topLeft = Offset(left, size.height - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = radius
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                uiState.last7DaysKeys.forEach { dayKey ->
                    val isToday = dayKey == uiState.todayKey
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isToday) "Today" else DateUtils.formatShortDayLabel(dayKey),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (isToday) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitStreakCard(
    habit: DailyHabit,
    todayKey: String,
    last7DaysKeys: List<String>,
    isDarkTheme: Boolean = false,
    onToggleDate: (String) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalDayFlowColors.current
    val category = habit.categoryEnum()
    val catColor = extendedColors.colorFor(category)
    val isDoneToday = habit.isCompletedOn(todayKey)
    val currentStreak = habit.currentStreak(todayKey)
    val bestStreak = habit.bestStreak()
    val cardFlameTransition = rememberInfiniteTransition(label = "habitFlame_${habit.id}")
    val cardFlameScale by cardFlameTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (currentStreak > 0) 1.16f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "habitFlameScale"
    )

    val cardInteraction = remember { MutableInteractionSource() }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkTheme) 0.78f else 0.88f).compositeOver(MaterialTheme.colorScheme.background)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = liquidLensBorder(
            isDarkTheme = isDarkTheme,
            accent = if (isDoneToday) MaterialTheme.colorScheme.primary else catColor.copy(alpha = 0.45f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .bounceScale(cardInteraction, pressedScale = 0.985f)
            .clip(MaterialTheme.shapes.medium)
            .clickable(
                interactionSource = cardInteraction,
                indication = ripple(),
                onClick = onClick
            )
            .testTag("habit_card_${habit.id}")
    ) {
        Column(
            modifier = Modifier
                .liquidOpticalSheen(isDarkTheme = isDarkTheme)
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(catColor.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = category.icon,
                        contentDescription = null,
                        tint = catColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = habit.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${category.displayName} • ${habit.preferredTimeEnum().displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Today Check-Off Button
                val buttonBg by animateColorAsState(
                    targetValue = if (isDoneToday) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    label = "habitToggleBg"
                )
                Surface(
                    color = buttonBg,
                    shape = CircleShape,
                    border = if (!isDoneToday) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
                    } else null,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { onToggleDate(todayKey) }
                        .testTag("toggle_habit_today_${habit.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = if (isDoneToday) "Checked off today" else "Check off habit",
                            tint = if (isDoneToday) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Streak metrics + 7-day dot matrix
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = extendedColors.streakAmber.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = extendedColors.streakAmber,
                                modifier = Modifier
                                    .size(14.dp)
                                    .graphicsLayer {
                                        scaleX = cardFlameScale
                                        scaleY = cardFlameScale
                                    }
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "${currentStreak}d streak",
                                style = MaterialTheme.typography.labelSmall,
                                color = extendedColors.streakAmber
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        val milestone = when {
                            bestStreak >= 30 -> "Master 30d"
                            bestStreak >= 14 -> "Ritual 14d"
                            bestStreak >= 7 -> "Week 7d"
                            bestStreak >= 3 -> "Spark 3d"
                            else -> "Best ${bestStreak}d"
                        }
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = milestone,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 7-day interactive dot matrix
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    last7DaysKeys.forEach { dayKey ->
                        val done = habit.isCompletedOn(dayKey)
                        val isToday = dayKey == todayKey
                        val dotBg by animateColorAsState(
                            targetValue = when {
                                done -> catColor
                                isToday -> MaterialTheme.colorScheme.surfaceContainerHigh
                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            animationSpec = tween(200),
                            label = "habitDotColor"
                        )
                        val dotScale by animateFloatAsState(
                            targetValue = if (done) 1.0f else 0.9f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "habitDotPop"
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer {
                                    scaleX = dotScale
                                    scaleY = dotScale
                                }
                                .clip(CircleShape)
                                .background(dotBg)
                                .clickable { onToggleDate(dayKey) }
                        ) {
                            Text(
                                text = DateUtils.formatShortDayLabel(dayKey),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (done) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitsEmptyState(onAddHabit: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Repeat,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.empty_habits_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.empty_habits_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAddHabit,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("empty_add_habit_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Add First Habit")
            }
        }
    }
}
