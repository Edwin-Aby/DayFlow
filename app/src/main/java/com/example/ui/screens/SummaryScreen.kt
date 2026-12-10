package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.RewardSummary
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.RewardShowcaseCard
import com.example.ui.components.liquidLensBorder
import com.example.ui.components.liquidOpticalSheen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalDayFlowColors
import com.example.util.DateUtils
import com.example.viewmodel.CategoryBreakdownItem
import com.example.viewmodel.DailyProductivityPoint
import com.example.viewmodel.PriorityCompletionStat
import com.example.viewmodel.ProductivitySummaryUiState
import kotlin.math.max

private enum class TrendChartMode {
    TREND_AREA,
    STACKED_BARS
}

@Composable
fun SummaryScreen(
    uiState: ProductivitySummaryUiState,
    rewardSummary: RewardSummary,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "summary_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // weight(1f): let the title wrap instead of squeezing the trailing action buttons.
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "LAST 7 DAYS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Productivity Summary",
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
                        val context = LocalContext.current
                        if (!uiState.isLoading) {
                            LiquidGlassIconButton(
                                icon = Icons.Rounded.Share,
                                contentDescription = "Share weekly summary",
                                isDarkTheme = isDarkTheme,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                onClick = {
                                    val report = buildString {
                                        appendLine("DayFlow Weekly Summary (Last 7 Days)")
                                        appendLine("• Flow Points: ${rewardSummary.totalPoints} pts (Level ${rewardSummary.level} ${rewardSummary.levelTitle})")
                                        appendLine("• Badges Unlocked: ${rewardSummary.unlockedBadgeCount}/${rewardSummary.badges.size}")
                                        appendLine("• Tasks Completed: ${uiState.totalCompletedTasks}/${uiState.totalScheduledTasks}")
                                        appendLine("• Habit Check-Ins: ${uiState.totalCompletedHabits} (${uiState.bestActiveStreak}d best streak)")
                                        appendLine("• Focus Logged: ${DateUtils.formatDuration(uiState.totalFocusMinutes)}")
                                        appendLine("• Peak Day: ${uiState.mostProductiveDayLabel}")
                                    }
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "My DayFlow Weekly Summary")
                                        putExtra(Intent.EXTRA_TEXT, report)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Weekly Summary"))
                                },
                                modifier = Modifier.testTag("share_summary_button")
                            )
                        }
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

            if (uiState.errorMessage != null) {
                item(key = "summary_error") {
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
                item(key = "summary_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 56.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else {
                item(key = "rewards_showcase") {
                    RewardShowcaseCard(
                        rewardSummary = rewardSummary,
                        isDarkTheme = isDarkTheme
                    )
                }

                item(key = "kpi_grid") {
                    WeeklyKpiRow(uiState = uiState, isDarkTheme = isDarkTheme)
                }

                item(key = "trend_chart") {
                    WeeklyProductivityTrendCard(
                        dailyPoints = uiState.dailyPoints,
                        isDarkTheme = isDarkTheme
                    )
                }

                item(key = "category_donut") {
                    CategoryBreakdownCard(
                        items = uiState.categoryBreakdown,
                        isDarkTheme = isDarkTheme
                    )
                }

                item(key = "priority_stats") {
                    PriorityCompletionCard(
                        stats = uiState.priorityStats,
                        isDarkTheme = isDarkTheme
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyKpiRow(
    uiState: ProductivitySummaryUiState,
    isDarkTheme: Boolean
) {
    val extendedColors = LocalDayFlowColors.current
    val totalDone = uiState.totalCompletedTasks + uiState.totalCompletedHabits
    val totalPlanned = uiState.totalScheduledTasks + uiState.totalPossibleHabits
    val overallRate = if (totalPlanned > 0) {
        ((totalDone.toFloat() / totalPlanned.toFloat()) * 100).toInt().coerceIn(0, 100)
    } else {
        0
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiStatCard(
                icon = Icons.Rounded.CheckCircleOutline,
                iconTint = MaterialTheme.colorScheme.primary,
                label = "Tasks Completed",
                value = "${uiState.totalCompletedTasks}",
                subtitle = "of ${uiState.totalScheduledTasks} scheduled",
                isDarkTheme = isDarkTheme,
                modifier = Modifier.weight(1f)
            )
            KpiStatCard(
                icon = Icons.Rounded.LocalFireDepartment,
                iconTint = extendedColors.streakAmber,
                label = "Habit Check-Ins",
                value = "${uiState.totalCompletedHabits}",
                subtitle = "${uiState.bestActiveStreak}d best streak",
                isDarkTheme = isDarkTheme,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiStatCard(
                icon = Icons.Rounded.AutoGraph,
                iconTint = MaterialTheme.colorScheme.secondary,
                label = "Weekly Rate",
                value = "$overallRate%",
                subtitle = "Peak: ${uiState.mostProductiveDayLabel}",
                isDarkTheme = isDarkTheme,
                modifier = Modifier.weight(1f)
            )
            KpiStatCard(
                icon = Icons.Rounded.Schedule,
                iconTint = MaterialTheme.colorScheme.tertiary,
                label = "Focus Logged",
                value = DateUtils.formatDuration(uiState.totalFocusMinutes),
                subtitle = "Completed task blocks",
                isDarkTheme = isDarkTheme,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KpiStatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    subtitle: String,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkTheme) 0.78f else 0.88f).compositeOver(MaterialTheme.colorScheme.background)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = liquidLensBorder(isDarkTheme = isDarkTheme, accent = iconTint.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .liquidOpticalSheen(isDarkTheme = isDarkTheme)
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(iconTint.copy(alpha = 0.14f))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WeeklyProductivityTrendCard(
    dailyPoints: List<DailyProductivityPoint>,
    isDarkTheme: Boolean
) {
    var chartMode by remember { mutableStateOf(TrendChartMode.TREND_AREA) }
    var selectedDayIndex by remember(dailyPoints) {
        mutableIntStateOf((dailyPoints.size - 1).coerceAtLeast(0))
    }

    val tasksColor = MaterialTheme.colorScheme.primary
    val habitsColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceBg = MaterialTheme.colorScheme.surface

    var chartRevealed by remember(dailyPoints, chartMode) { mutableStateOf(false) }
    LaunchedEffect(dailyPoints, chartMode) {
        chartRevealed = true
    }
    val animationFraction by animateFloatAsState(
        targetValue = if (chartRevealed) 1f else 0f,
        animationSpec = tween(durationMillis = 550),
        label = "trendChartAnim"
    )

    val selectedPoint = dailyPoints.getOrNull(selectedDayIndex)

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
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "7-Day Completion Trend",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap any day to inspect tasks & habits",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = chartMode == TrendChartMode.TREND_AREA,
                        onClick = { chartMode = TrendChartMode.TREND_AREA },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                                contentDescription = "Trend line view",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Trend") },
                        modifier = Modifier.testTag("chart_mode_trend")
                    )
                    FilterChip(
                        selected = chartMode == TrendChartMode.STACKED_BARS,
                        onClick = { chartMode = TrendChartMode.STACKED_BARS },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = "Stacked bar view",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Bars") },
                        modifier = Modifier.testTag("chart_mode_bars")
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Legend + Selected day detail pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LegendDotLabel(color = tasksColor, label = "Tasks")
                    LegendDotLabel(color = habitsColor, label = "Habits")
                }

                if (selectedPoint != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${selectedPoint.displayDate}: ${selectedPoint.completedTasks}T + ${selectedPoint.completedHabits}H",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (dailyPoints.isNotEmpty()) {
                val maxTotal = max(
                    4,
                    dailyPoints.maxOf { max(it.totalCompleted, max(it.completedTasks, it.completedHabits)) }
                )

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .pointerInput(dailyPoints.size) {
                            detectTapGestures { offset ->
                                val slotWidth = size.width.toFloat() / dailyPoints.size.coerceAtLeast(1)
                                val tapped = (offset.x / slotWidth).toInt()
                                    .coerceIn(0, dailyPoints.lastIndex)
                                selectedDayIndex = tapped
                            }
                        }
                        .testTag("weekly_productivity_chart")
                ) {
                    val count = dailyPoints.size
                    val topPad = 14.dp.toPx()
                    val bottomPad = 8.dp.toPx()
                    val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val slotWidth = size.width / count

                    // Horizontal dashed reference lines (0%, 50%, 100%)
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                    listOf(0f, 0.5f, 1f).forEach { level ->
                        val y = topPad + chartHeight * (1f - level)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (level > 0f) dashEffect else null
                        )
                    }

                    // Active day vertical highlight guide
                    val activeCenterX = selectedDayIndex * slotWidth + slotWidth / 2f
                    drawLine(
                        color = tasksColor.copy(alpha = 0.25f),
                        start = Offset(activeCenterX, topPad),
                        end = Offset(activeCenterX, topPad + chartHeight),
                        strokeWidth = 2.dp.toPx()
                    )

                    if (chartMode == TrendChartMode.STACKED_BARS) {
                        val barWidth = (slotWidth * 0.44f).coerceAtMost(28.dp.toPx())
                        val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        dailyPoints.forEachIndexed { idx, point ->
                            val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                            val taskH = (point.completedTasks.toFloat() / maxTotal) * chartHeight * animationFraction
                            val habitH = (point.completedHabits.toFloat() / maxTotal) * chartHeight * animationFraction
                            val baseY = topPad + chartHeight

                            if (taskH > 0f) {
                                drawRoundRect(
                                    color = tasksColor,
                                    topLeft = Offset(x, baseY - taskH),
                                    size = Size(barWidth, taskH),
                                    cornerRadius = corner
                                )
                            }
                            if (habitH > 0f) {
                                val gap = if (taskH > 0f) 2.dp.toPx() else 0f
                                drawRoundRect(
                                    color = habitsColor,
                                    topLeft = Offset(x, (baseY - taskH - habitH - gap).coerceAtLeast(topPad)),
                                    size = Size(barWidth, habitH),
                                    cornerRadius = corner
                                )
                            }
                        }
                    } else {
                        // Dual smooth paths + area fill for Tasks & Habits
                        val taskPoints = dailyPoints.mapIndexed { idx, point ->
                            val x = idx * slotWidth + slotWidth / 2f
                            val y = topPad + chartHeight * (1f - (point.completedTasks.toFloat() / maxTotal) * animationFraction)
                            Offset(x, y)
                        }
                        val habitPoints = dailyPoints.mapIndexed { idx, point ->
                            val x = idx * slotWidth + slotWidth / 2f
                            val y = topPad + chartHeight * (1f - (point.completedHabits.toFloat() / maxTotal) * animationFraction)
                            Offset(x, y)
                        }

                        drawSmoothAreaAndLine(
                            points = taskPoints,
                            baselineY = topPad + chartHeight,
                            lineColor = tasksColor,
                            surfaceColor = surfaceBg,
                            selectedIndex = selectedDayIndex
                        )
                        drawSmoothAreaAndLine(
                            points = habitPoints,
                            baselineY = topPad + chartHeight,
                            lineColor = habitsColor,
                            surfaceColor = surfaceBg,
                            selectedIndex = selectedDayIndex
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Interactive Day Selector Labels
                Row(modifier = Modifier.fillMaxWidth()) {
                    dailyPoints.forEachIndexed { idx, point ->
                        val isSelected = idx == selectedDayIndex
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                                .clickable { selectedDayIndex = idx }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = point.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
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

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSmoothAreaAndLine(
    points: List<Offset>,
    baselineY: Float,
    lineColor: Color,
    surfaceColor: Color,
    selectedIndex: Int
) {
    if (points.isEmpty()) return

    val linePath = Path().apply {
        moveTo(points.first().x, points.first().y)
        for (i in 0 until points.lastIndex) {
            val p0 = points[i]
            val p1 = points[i + 1]
            val midX = (p0.x + p1.x) / 2f
            cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
        }
    }

    val areaPath = Path().apply {
        addPath(linePath)
        lineTo(points.last().x, baselineY)
        lineTo(points.first().x, baselineY)
        close()
    }

    drawPath(
        path = areaPath,
        brush = Brush.verticalGradient(
            colors = listOf(lineColor.copy(alpha = 0.24f), lineColor.copy(alpha = 0.0f)),
            startY = 0f,
            endY = baselineY
        )
    )

    drawPath(
        path = linePath,
        color = lineColor,
        style = Stroke(
            width = 3.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    points.forEachIndexed { idx, pt ->
        val radius = if (idx == selectedIndex) 5.5.dp.toPx() else 3.5.dp.toPx()
        drawCircle(
            color = surfaceColor,
            radius = radius + 1.5.dp.toPx(),
            center = pt
        )
        drawCircle(
            color = lineColor,
            radius = radius,
            center = pt
        )
    }
}

@Composable
private fun LegendDotLabel(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CategoryBreakdownCard(
    items: List<CategoryBreakdownItem>,
    isDarkTheme: Boolean
) {
    val extendedColors = LocalDayFlowColors.current
    val totalCount = items.sumOf { it.completedCount }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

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
                .padding(16.dp)
        ) {
            Text(
                text = "Completed by Category",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Combined tasks & habits over the past 7 days",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))

            if (items.isEmpty()) {
                Text(
                    text = "Complete tasks or daily habits this week to see your category mix.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Donut Chart
                    var donutRevealed by remember(items) { mutableStateOf(false) }
                    LaunchedEffect(items) {
                        donutRevealed = true
                    }
                    val donutSweepMultiplier by animateFloatAsState(
                        targetValue = if (donutRevealed) 1f else 0f,
                        animationSpec = tween(durationMillis = 580),
                        label = "categoryDonutSweep"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(104.dp)
                    ) {
                        val segmentPairs = items.map { it.fraction to extendedColors.colorFor(it.category) }
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 14.dp.toPx()
                            val diameter = size.minDimension - stroke
                            val topLeft = Offset(stroke / 2f, stroke / 2f)
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = Size(diameter, diameter),
                                style = Stroke(width = stroke)
                            )
                            var startAngle = -90f
                            segmentPairs.forEach { (fraction, segColor) ->
                                val sweep = (fraction * 360f * donutSweepMultiplier).coerceAtLeast(1.5f)
                                drawArc(
                                    color = segColor,
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 2.5f).coerceAtLeast(0.8f),
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = Size(diameter, diameter),
                                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                                )
                                startAngle += sweep
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$totalCount",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "done",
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
                        items.forEach { item ->
                            val color = extendedColors.colorFor(item.category)
                            val pct = (item.fraction * 100).toInt()
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(color)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = item.category.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = "${item.completedCount} ($pct%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val animatedCatRatio by animateFloatAsState(
                                    targetValue = item.fraction.coerceIn(0f, 1f),
                                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                                    label = "catBarAnim_${item.category.name}"
                                )
                                LinearProgressIndicator(
                                    progress = { animatedCatRatio },
                                    color = color,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50.dp))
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
private fun PriorityCompletionCard(
    stats: List<PriorityCompletionStat>,
    isDarkTheme: Boolean
) {
    val extendedColors = LocalDayFlowColors.current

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
                .padding(16.dp)
        ) {
            Text(
                text = "Priority Execution",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Task completion across priority levels (last 7 days)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                stats.forEach { stat ->
                    val pColor = extendedColors.colorFor(stat.priority)
                    val ratio = if (stat.totalCount > 0) {
                        stat.completedCount.toFloat() / stat.totalCount.toFloat()
                    } else {
                        0f
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${stat.priority.displayName} Priority",
                                style = MaterialTheme.typography.labelLarge,
                                color = pColor
                            )
                            Text(
                                text = "${stat.completedCount} / ${stat.totalCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val animatedPriorityRatio by animateFloatAsState(
                            targetValue = ratio.coerceIn(0f, 1f),
                            animationSpec = spring(stiffness = Spring.StiffnessLow),
                            label = "priorityBarAnim_${stat.priority.name}"
                        )
                        LinearProgressIndicator(
                            progress = { animatedPriorityRatio },
                            color = pColor,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50.dp))
                        )
                    }
                }
            }
        }
    }
}
