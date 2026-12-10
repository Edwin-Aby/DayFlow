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
 * Specular glass highlight border inspired by Apple Liquid Lens surfaces tuned for Material 3.
 */
@Composable
fun liquidLensBorder(
    isDarkTheme: Boolean,
    accent: Color = MaterialTheme.colorScheme.outlineVariant,
    width: Dp = 1.dp
): BorderStroke {
    val topSpecular = if (isDarkTheme) {
        Color.White.copy(alpha = 0.26f)
    } else {
        Color.White.copy(alpha = 0.92f)
    }
    val midRefraction = accent.copy(alpha = if (isDarkTheme) 0.28f else 0.36f)
    val bottomEdge = if (isDarkTheme) {
        Color.White.copy(alpha = 0.08f)
    } else {
        accent.copy(alpha = 0.55f)
    }
    return BorderStroke(
        width = width,
        brush = Brush.verticalGradient(listOf(topSpecular, midRefraction, bottomEdge))
    )
}

/**
 * Subtle diagonal optical sheen over translucent glass surfaces.
 */
fun Modifier.liquidOpticalSheen(isDarkTheme: Boolean): Modifier = drawWithContent {
    drawContent()
    val topGlint = if (isDarkTheme) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.34f)
    val bottomGlint = if (isDarkTheme) Color.White.copy(alpha = 0.02f) else Color.White.copy(alpha = 0.08f)
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(topGlint, Color.Transparent, Color.Transparent, bottomGlint),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )
    )
}

/**
 * Reusable Liquid Lens frosted glass container with specular rim + diagonal optical refraction.
 */
@Composable
fun LiquidGlassCard(
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    accentTint: Color = MaterialTheme.colorScheme.primary,
    accentStrength: Float = 0.08f,
    elevation: Dp = 4.dp,
    borderWidth: Dp = 1.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val topBase = if (isDarkTheme) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
    }
    val bottomBase = if (isDarkTheme) {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.90f)
    }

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
        // Opaque base: a translucent surface with a shadow lets the shadow bleed through as an inset box.
        color = MaterialTheme.colorScheme.background,
        shadowElevation = elevation,
        border = liquidLensBorder(isDarkTheme = isDarkTheme, accent = accentTint, width = borderWidth),
        modifier = modifier
            .clip(shape)
            .then(clickableMod)
    ) {
        Box(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(topBase, bottomBase)))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accentTint.copy(alpha = accentStrength),
                            Color.Transparent
                        ),
                        center = Offset(120f, 40f),
                        radius = 780f
                    )
                )
                .liquidOpticalSheen(isDarkTheme = isDarkTheme),
            content = content
        )
    }
}

/**
 * Tactile circular Liquid Lens droplet button for header actions (Theme, Calendar, Share, Profile).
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
    val bgTop = if (isDarkTheme) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
    }
    val bgBottom = if (isDarkTheme) {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .bounceScale(interactionSource, pressedScale = 0.88f)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .border(liquidLensBorder(isDarkTheme = isDarkTheme, accent = accentGlow), CircleShape)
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

/**
 * Soft drifting color orbs providing luminous chromatic refraction behind translucent Liquid Lens cards.
 */
@Composable
fun AmbientLiquidBackdrop(
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val transition = rememberInfiniteTransition(label = "ambientLiquidOrbs")
    val driftX by transition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.86f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 13000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbDriftX"
    )
    val driftY by transition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.46f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbDriftY"
    )
    val driftZ by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 15500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbDriftZ"
    )

    val alphaBoost = if (isDarkTheme) 0.18f else 0.14f

    Canvas(modifier = modifier.fillMaxSize()) {
        val r1 = size.minDimension * 0.68f
        val r2 = size.minDimension * 0.58f
        val r3 = size.minDimension * 0.54f
        val r4 = size.minDimension * 0.44f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = alphaBoost), Color.Transparent),
                center = Offset(size.width * driftX, size.height * 0.14f),
                radius = r1
            ),
            radius = r1,
            center = Offset(size.width * driftX, size.height * 0.14f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = alphaBoost * 0.95f), Color.Transparent),
                center = Offset(size.width * (1f - driftX * 0.72f), size.height * driftY),
                radius = r2
            ),
            radius = r2,
            center = Offset(size.width * (1f - driftX * 0.72f), size.height * driftY)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tertiary.copy(alpha = alphaBoost * 0.85f), Color.Transparent),
                center = Offset(size.width * driftZ, size.height * (0.86f - driftY * 0.28f)),
                radius = r3
            ),
            radius = r3,
            center = Offset(size.width * driftZ, size.height * (0.86f - driftY * 0.28f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = alphaBoost * 0.65f), Color.Transparent),
                center = Offset(size.width * (0.9f - driftZ * 0.6f), size.height * 0.62f),
                radius = r4
            ),
            radius = r4,
            center = Offset(size.width * (0.9f - driftZ * 0.6f), size.height * 0.62f)
        )
    }
}

/**
 * Floating translucent Liquid Lens navigation dock with a spring-gliding optical lens capsule.
 */
@Composable
fun LiquidLensFloatingNavBar(
    items: List<LiquidNavItem>,
    selectedIndex: Int,
    isDarkTheme: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val surfaceGlassTop = if (isDarkTheme) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.84f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)
    }
    val surfaceGlassBottom = if (isDarkTheme) {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.95f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.background,
            shadowElevation = 14.dp,
            border = liquidLensBorder(isDarkTheme = isDarkTheme, accent = primary, width = 1.2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(surfaceGlassTop, surfaceGlassBottom))
                    )
                    .liquidOpticalSheen(isDarkTheme = isDarkTheme)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                val count = items.size.coerceAtLeast(1)
                val slotWidth = maxWidth / count
                val lensOffsetX by animateDpAsState(
                    targetValue = slotWidth * selectedIndex.coerceIn(0, count - 1),
                    animationSpec = spring(
                        dampingRatio = 0.68f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "liquidLensCapsuleOffset"
                )

                // Gliding optical Liquid Lens capsule with specular meniscus
                Box(
                    modifier = Modifier
                        .offset(x = lensOffsetX)
                        .width(slotWidth)
                        .height(54.dp)
                        .padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    primary.copy(alpha = if (isDarkTheme) 0.34f else 0.22f),
                                    secondary.copy(alpha = if (isDarkTheme) 0.20f else 0.12f),
                                    primary.copy(alpha = if (isDarkTheme) 0.14f else 0.08f)
                                )
                            )
                        )
                        .border(
                            width = 1.2.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isDarkTheme) 0.42f else 0.88f),
                                    primary.copy(alpha = 0.28f),
                                    Color.White.copy(alpha = if (isDarkTheme) 0.12f else 0.35f)
                                )
                            ),
                            shape = RoundedCornerShape(24.dp)
                        )
                ) {
                    // Subtle optical crown reflection inside the active lens
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(50.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (isDarkTheme) 0.18f else 0.55f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        val isSelected = index == selectedIndex
                        val interactionSource = remember { MutableInteractionSource() }
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.15f else 1.0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "navIconScale_$index"
                        )
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = tween(180),
                            label = "navTint_$index"
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .minimumInteractiveComponentSize()
                                .bounceScale(interactionSource, pressedScale = 0.90f)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = ripple(bounded = true, color = primary),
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
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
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
