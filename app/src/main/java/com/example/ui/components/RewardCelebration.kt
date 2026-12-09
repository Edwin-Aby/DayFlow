package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BadgeTier
import com.example.model.RewardBadge
import com.example.model.RewardCelebrationEvent
import com.example.model.RewardSummary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalDayFlowColors
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RewardCelebrationOverlay(
    event: RewardCelebrationEvent?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalDayFlowColors.current
    val burstProgress = remember { Animatable(0f) }

    LaunchedEffect(event) {
        if (event != null) {
            burstProgress.snapTo(0f)
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = event != null,
            enter = slideInVertically(
                initialOffsetY = { -it },
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
            ) + scaleIn(initialScale = 0.9f) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
        ) {
            if (event != null) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Confetti particle burst canvas behind the celebration card
                    val confettiColors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.secondary,
                        extendedColors.streakAmber,
                        MaterialTheme.colorScheme.tertiary
                    )
                    Canvas(
                        modifier = Modifier
                            .matchParentSize()
                    ) {
                        val p = burstProgress.value
                        if (p in 0.01f..0.98f) {
                            val origin = Offset(size.width * 0.16f, size.height * 0.5f)
                            val count = if (event.isMilestone) 24 else 14
                            for (i in 0 until count) {
                                val angle = (i.toDouble() / count.toDouble()) * Math.PI * 2.0
                                val dist = (32f + (i % 4) * 26f) * p
                                val cx = origin.x + (cos(angle) * dist).toFloat()
                                val cy = origin.y + (sin(angle) * dist * 0.65f).toFloat() + (p * 18f)
                                val radius = (5.dp.toPx() * (1f - p * 0.7f)).coerceAtLeast(1.5f)
                                drawCircle(
                                    color = confettiColors[i % confettiColors.size].copy(alpha = (1f - p).coerceIn(0f, 1f)),
                                    radius = radius,
                                    center = Offset(cx, cy)
                                )
                            }
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (event.isMilestone) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(
                            1.5.dp,
                            if (event.isMilestone) extendedColors.streakAmber else MaterialTheme.colorScheme.primary
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reward_celebration_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (event.isMilestone) {
                                            extendedColors.streakAmber
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        }
                                    )
                            ) {
                                Icon(
                                    imageVector = if (event.isMilestone) Icons.Rounded.EmojiEvents else Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = if (event.isMilestone) {
                                        Color.White
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = if (event.isMilestone) {
                                            Color.White.copy(alpha = 0.22f)
                                        } else {
                                            extendedColors.streakAmber.copy(alpha = 0.16f)
                                        },
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "+${event.pointsDelta} PTS",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (event.isMilestone) Color.White else extendedColors.streakAmber,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = event.headline,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (event.isMilestone) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = event.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (event.isMilestone) {
                                        Color.White.copy(alpha = 0.9f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss celebration",
                                    tint = if (event.isMilestone) {
                                        Color.White.copy(alpha = 0.85f)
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
}

@Composable
fun FlowPointsPill(
    rewardSummary: RewardSummary,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalDayFlowColors.current
    val animatedPoints by animateIntAsState(
        targetValue = rewardSummary.totalPoints,
        animationSpec = tween(durationMillis = 550),
        label = "flowPointsCounter"
    )
    val shimmerTransition = rememberInfiniteTransition(label = "flowStarShimmer")
    val starScale by shimmerTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flowStarScale"
    )

    Surface(
        color = extendedColors.streakAmber.copy(alpha = 0.15f),
        shape = RoundedCornerShape(50.dp),
        border = BorderStroke(1.dp, extendedColors.streakAmber.copy(alpha = 0.35f)),
        modifier = modifier.testTag("flow_points_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Stars,
                contentDescription = null,
                tint = extendedColors.streakAmber,
                modifier = Modifier
                    .size(15.dp)
                    .graphicsLayer {
                        scaleX = starScale
                        scaleY = starScale
                    }
            )
            Spacer(Modifier.width(5.dp))
            AnimatedContent(
                targetState = animatedPoints,
                transitionSpec = {
                    (slideInVertically(tween(140)) { it / 3 } + fadeIn(tween(140))) togetherWith
                        (slideOutVertically(tween(100)) { -it / 3 } + fadeOut(tween(100)))
                },
                label = "flowPointsDigits"
            ) { pts ->
                Text(
                    text = "$pts pts · Lv.${rewardSummary.level}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = extendedColors.streakAmber
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RewardShowcaseCard(
    rewardSummary: RewardSummary,
    isDarkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalDayFlowColors.current
    val animatedPoints by animateIntAsState(
        targetValue = rewardSummary.totalPoints,
        animationSpec = tween(durationMillis = 600),
        label = "showcasePoints"
    )
    val animatedLevelProgress by animateFloatAsState(
        targetValue = rewardSummary.levelProgress,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "levelProgress"
    )

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkTheme) 0.80f else 0.88f).compositeOver(MaterialTheme.colorScheme.background)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = liquidLensBorder(isDarkTheme = isDarkTheme, accent = extendedColors.streakAmber.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("reward_showcase_card")
    ) {
        Column(
            modifier = Modifier
                .liquidOpticalSheen(isDarkTheme = isDarkTheme)
                .padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                extendedColors.streakAmber.copy(alpha = 0.14f)
                            )
                        )
                    )
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LEVEL ${rewardSummary.level} • ${rewardSummary.levelTitle.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "$animatedPoints Flow Points",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(extendedColors.streakAmber)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MilitaryTech,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    LinearProgressIndicator(
                        progress = { animatedLevelProgress },
                        color = extendedColors.streakAmber,
                        trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50.dp))
                    )

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${rewardSummary.pointsToNextLevel} pts to Level ${rewardSummary.level + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Bonuses: +${rewardSummary.bonusPoints} pts",
                            style = MaterialTheme.typography.labelSmall,
                            color = extendedColors.streakAmber,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Celebration Badges",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${rewardSummary.unlockedBadgeCount}/${rewardSummary.badges.size} unlocked",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "Earn bonus points by sweeping days, hitting streaks, and exceeding 3+ tasks.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))

            // Two even columns that fill the card width on any screen size.
            FlowRow(
                maxItemsInEachRow = 2,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                rewardSummary.badges.forEach { badge ->
                    BadgeTile(badge = badge, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BadgeTile(badge: RewardBadge, modifier: Modifier = Modifier) {
    val extendedColors = LocalDayFlowColors.current
    val tierColor = when (badge.tier) {
        BadgeTier.BRONZE -> extendedColors.badgeBronze
        BadgeTier.SILVER -> extendedColors.badgeSilver
        BadgeTier.GOLD -> extendedColors.streakAmber
        BadgeTier.EMERALD -> MaterialTheme.colorScheme.primary
    }

    Surface(
        color = if (badge.unlocked) {
            tierColor.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            1.dp,
            if (badge.unlocked) tierColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxHeight()
            .testTag("badge_${badge.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (badge.unlocked) Icons.Rounded.AutoAwesome else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (badge.unlocked) tierColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "+${badge.bonusPoints}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (badge.unlocked) tierColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = badge.title,
                style = MaterialTheme.typography.labelLarge,
                color = if (badge.unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = badge.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (badge.unlocked) "Unlocked" else badge.progressLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (badge.unlocked) tierColor else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (badge.unlocked) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}
