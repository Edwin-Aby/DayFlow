package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class LiquidNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

/**
 * Spring-physics press squish paired with standard Material ripple without stealing click events.
 */
fun Modifier.bounceScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bouncePressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Subtle hairline border used across cards. (Kept under its original name so every screen picks up
 * the clean, minimal style without per-call changes.)
 */
@Composable
fun liquidLensBorder(
    isDarkTheme: Boolean,
    accent: Color = MaterialTheme.colorScheme.outlineVariant,
    width: Dp = 1.dp
): BorderStroke = BorderStroke(
    width = width.coerceAtMost(1.dp),
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkTheme) 0.6f else 0.9f)
)

/** Formerly a glossy sheen; the minimal style draws nothing extra. */
@Suppress("UNUSED_PARAMETER")
fun Modifier.liquidOpticalSheen(isDarkTheme: Boolean): Modifier = this

/**
 * Flat card: solid surface, hairline border, no shadow or gloss.
 */
@Composable
fun LiquidGlassCard(
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    accentTint: Color = MaterialTheme.colorScheme.primary,
    accentStrength: Float = 0.08f,
    elevation: Dp = 0.dp,
    borderWidth: Dp = 1.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val clickableMod = if (onClick != null) {
        Modifier
            .bounceScale(interactionSource, pressedScale = 0.98f)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accentTint),
                onClick = onClick
            )
    } else {
        Modifier
    }
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = liquidLensBorder(isDarkTheme = isDarkTheme, width = borderWidth),
        modifier = modifier
            .clip(shape)
            .then(clickableMod)
    ) {
        Box(content = content)
    }
}

/**
 * Circular header action button: quiet tonal circle.
 */
@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    accentGlow: Color = MaterialTheme.colorScheme.primary
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .bounceScale(interactionSource, pressedScale = 0.9f)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = accentGlow),
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** Two-colour palette for the background aurora, chosen by time of day. */
fun auroraColorsFor(hour: Int, isDarkTheme: Boolean): Pair<Color, Color> = when (hour) {
    in 5..10 -> Color(0xFFFFB38A) to Color(0xFF8EC5FF)   // dawn: peach + soft sky
    in 11..16 -> Color(0xFF6EA8FF) to Color(0xFF6EE7C8)  // day: sky + mint
    in 17..20 -> Color(0xFFA78BFA) to Color(0xFFFF8FA3)  // evening: violet + coral
    else -> if (isDarkTheme) Color(0xFF5B6CFF) to Color(0xFF2DD4BF) else Color(0xFF7C8CFF) to Color(0xFF5EEAD4) // night
}

/**
 * Living background behind the Liquid Lens glass: two soft light blobs in time-of-day colours that
 * drift slowly. Drawing-only (no relayout/recomposition per frame); Android's "remove animations"
 * setting freezes it.
 */
@Composable
fun AmbientLiquidBackdrop(
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    hour: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
) {
    val (c1, c2) = remember(hour, isDarkTheme) { auroraColorsFor(hour, isDarkTheme) }
    val a1 by animateColorAsState(c1, tween(1200), label = "aurora1")
    val a2 by animateColorAsState(c2, tween(1200), label = "aurora2")
    val strength = if (isDarkTheme) 0.20f else 0.22f
    val transition = rememberInfiniteTransition(label = "aurora")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 24_000), RepeatMode.Reverse),
        label = "auroraDrift"
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        val r = size.maxDimension * 0.55f
        val p1 = Offset(size.width * (0.15f + 0.30f * drift), size.height * (0.08f + 0.06f * drift))
        val p2 = Offset(size.width * (0.90f - 0.25f * drift), size.height * (0.30f - 0.08f * drift))
        drawCircle(Brush.radialGradient(listOf(a1.copy(alpha = strength), Color.Transparent), p1, r), r, p1)
        drawCircle(Brush.radialGradient(listOf(a2.copy(alpha = strength * 0.85f), Color.Transparent), p2, r * 0.9f), r * 0.9f, p2)
    }
}

/**
 * Liquid Lens navigation: a floating glass capsule that blurs the content scrolling behind it
 * (real backdrop blur on Android 12+, frosted tint below) with a lens that springs between tabs
 * and stretches slightly while it travels.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun LiquidLensFloatingNavBar(
    items: List<LiquidNavItem>,
    selectedIndex: Int,
    isDarkTheme: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    val shape = RoundedCornerShape(30.dp)
    val glassTint = MaterialTheme.colorScheme.surface
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .shadow(elevation = 18.dp, shape = shape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.25f))
                .clip(shape)
                .then(
                    if (hazeState != null) {
                        Modifier.hazeEffect(state = hazeState, style = HazeMaterials.thin(containerColor = glassTint))
                    } else {
                        Modifier.background(glassTint.copy(alpha = 0.92f))
                    }
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDarkTheme) 0.22f else 0.75f),
                            Color.White.copy(alpha = if (isDarkTheme) 0.04f else 0.20f)
                        )
                    ),
                    shape = shape
                )
                .padding(6.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val count = items.size.coerceAtLeast(1)
                val slot = maxWidth / count
                val target = slot * selectedIndex.coerceIn(0, count - 1)
                val lensX by animateDpAsState(
                    targetValue = target,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                    label = "lensX"
                )
                // Liquid stretch: wider while travelling, settles back to a round pill on arrival.
                val travel = ((target - lensX).value / slot.value).let { kotlin.math.abs(it) }.coerceAtMost(1f)
                Box(
                    modifier = Modifier
                        .offset(x = lensX)
                        .width(slot)
                        .height(54.dp)
                        .graphicsLayer {
                            scaleX = 1f + 0.22f * travel
                            scaleY = 1f - 0.08f * travel
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkTheme) 0.38f else 0.16f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkTheme) 0.22f else 0.08f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (isDarkTheme) 0.35f else 0.9f),
                                    Color.White.copy(alpha = 0.05f)
                                )
                            ),
                            shape = RoundedCornerShape(24.dp)
                        )
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    items.forEachIndexed { index, item ->
                        val isSelected = index == selectedIndex
                        val interactionSource = remember { MutableInteractionSource() }
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(200),
                            label = "navTint_$index"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.12f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                            label = "navIcon_$index"
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .bounceScale(interactionSource, pressedScale = 0.9f)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { onSelect(index) }
                                )
                                .testTag(item.testTag)
                        ) {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = contentColor,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
