package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
    val badgeBronze: Color,
    val badgeSilver: Color,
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
        badgeBronze = BadgeBronzeLight,
        badgeSilver = BadgeSilverLight,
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
    badgeBronze = BadgeBronzeLight,
    badgeSilver = BadgeSilverLight,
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
    badgeBronze = BadgeBronzeDark,
    badgeSilver = BadgeSilverDark,
    isDark = true
)

private val FocusLightColorScheme = lightColorScheme(
    primary = FocusPrimaryLight,
    onPrimary = FocusOnPrimaryLight,
    primaryContainer = FocusPrimaryContainerLight,
    onPrimaryContainer = FocusOnPrimaryContainerLight,
    secondary = FocusSecondaryLight,
    onSecondary = FocusOnSecondaryLight,
    secondaryContainer = FocusSecondaryContainerLight,
    onSecondaryContainer = FocusOnSecondaryContainerLight,
    tertiary = FocusTertiaryLight,
    onTertiary = FocusOnTertiaryLight,
    tertiaryContainer = FocusTertiaryContainerLight,
    onTertiaryContainer = FocusOnTertiaryContainerLight,
    background = FocusBackgroundLight,
    onBackground = FocusOnBackgroundLight,
    surface = FocusSurfaceLight,
    onSurface = FocusOnSurfaceLight,
    surfaceVariant = FocusSurfaceVariantLight,
    onSurfaceVariant = FocusOnSurfaceVariantLight,
    surfaceContainerLow = FocusSurfaceContainerLowLight,
    surfaceContainer = FocusSurfaceContainerLight,
    surfaceContainerHigh = FocusSurfaceContainerHighLight,
    outline = FocusOutlineLight,
    outlineVariant = FocusOutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val FocusDarkColorScheme = darkColorScheme(
    primary = FocusPrimaryDark,
    onPrimary = FocusOnPrimaryDark,
    primaryContainer = FocusPrimaryContainerDark,
    onPrimaryContainer = FocusOnPrimaryContainerDark,
    secondary = FocusSecondaryDark,
    onSecondary = FocusOnSecondaryDark,
    secondaryContainer = FocusSecondaryContainerDark,
    onSecondaryContainer = FocusOnSecondaryContainerDark,
    tertiary = FocusTertiaryDark,
    onTertiary = FocusOnTertiaryDark,
    tertiaryContainer = FocusTertiaryContainerDark,
    onTertiaryContainer = FocusOnTertiaryContainerDark,
    background = FocusBackgroundDark,
    onBackground = FocusOnBackgroundDark,
    surface = FocusSurfaceDark,
    onSurface = FocusOnSurfaceDark,
    surfaceVariant = FocusSurfaceVariantDark,
    onSurfaceVariant = FocusOnSurfaceVariantDark,
    surfaceContainerLow = FocusSurfaceContainerLowDark,
    surfaceContainer = FocusSurfaceContainerDark,
    surfaceContainerHigh = FocusSurfaceContainerHighDark,
    outline = FocusOutlineDark,
    outlineVariant = FocusOutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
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
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FocusDarkColorScheme
        else -> FocusLightColorScheme
    }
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
