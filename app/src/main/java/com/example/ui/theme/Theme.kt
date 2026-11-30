package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.TaskCategory
import com.example.model.TaskPriority

@Immutable
data class DayFlowExtendedColors(
    val work: Color,
    val personal: Color,
    val health: Color,
    val learning: Color,
    val errands: Color,
    val priorityHigh: Color,
    val priorityMedium: Color,
    val priorityLow: Color,
    val streakAmber: Color,
    val isDark: Boolean
) {
    fun colorFor(category: TaskCategory): Color = when (category) {
        TaskCategory.WORK -> work
        TaskCategory.PERSONAL -> personal
        TaskCategory.HEALTH -> health
        TaskCategory.LEARNING -> learning
        TaskCategory.ERRANDS -> errands
    }

    fun colorFor(priority: TaskPriority): Color = when (priority) {
        TaskPriority.HIGH -> priorityHigh
        TaskPriority.MEDIUM -> priorityMedium
        TaskPriority.LOW -> priorityLow
    }
}

val LocalDayFlowColors = staticCompositionLocalOf {
    DayFlowExtendedColors(
        work = CatWorkLight,
        personal = CatPersonalLight,
        health = CatHealthLight,
        learning = CatLearningLight,
        errands = CatErrandsLight,
        priorityHigh = PriorityHighLight,
        priorityMedium = PriorityMediumLight,
        priorityLow = PriorityLowLight,
        streakAmber = StreakAmberLight,
        isDark = false
    )
}

private val LightExtendedColors = DayFlowExtendedColors(
    work = CatWorkLight,
    personal = CatPersonalLight,
    health = CatHealthLight,
    learning = CatLearningLight,
    errands = CatErrandsLight,
    priorityHigh = PriorityHighLight,
    priorityMedium = PriorityMediumLight,
    priorityLow = PriorityLowLight,
    streakAmber = StreakAmberLight,
    isDark = false
)

private val DarkExtendedColors = DayFlowExtendedColors(
    work = CatWorkDark,
    personal = CatPersonalDark,
    health = CatHealthDark,
    learning = CatLearningDark,
    errands = CatErrandsDark,
    priorityHigh = PriorityHighDark,
    priorityMedium = PriorityMediumDark,
    priorityLow = PriorityLowDark,
    streakAmber = StreakAmberDark,
    isDark = true
)

private val LightColorScheme = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = ForestOnPrimary,
    primaryContainer = ForestPrimaryContainer,
    onPrimaryContainer = ForestOnPrimaryContainer,
    secondary = TerracottaSecondary,
    onSecondary = TerracottaOnSecondary,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = TerracottaOnContainer,
    tertiary = SlateTertiary,
    onTertiary = SlateOnTertiary,
    tertiaryContainer = SlateContainer,
    onTertiaryContainer = SlateOnContainer,
    background = CreamBackground,
    onBackground = CreamOnBackground,
    surface = PaperSurface,
    onSurface = PaperOnSurface,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = WarmOnSurfaceVariant,
    surfaceContainerLow = WarmSurfaceContainerLow,
    surfaceContainer = WarmSurfaceContainer,
    surfaceContainerHigh = WarmSurfaceContainerHigh,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = ForestDarkPrimary,
    onPrimary = ForestDarkOnPrimary,
    primaryContainer = ForestDarkPrimaryContainer,
    onPrimaryContainer = ForestDarkOnPrimaryContainer,
    secondary = TerracottaDarkSecondary,
    onSecondary = TerracottaDarkOnSecondary,
    secondaryContainer = TerracottaDarkContainer,
    onSecondaryContainer = TerracottaDarkOnContainer,
    tertiary = SlateDarkTertiary,
    onTertiary = SlateDarkOnTertiary,
    tertiaryContainer = SlateDarkContainer,
    onTertiaryContainer = SlateDarkOnContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

val DayFlowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DayFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalDayFlowColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DayFlowTypography,
            shapes = DayFlowShapes,
            content = content
        )
    }
}
