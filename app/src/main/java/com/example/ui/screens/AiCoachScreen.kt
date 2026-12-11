package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VoiceChat
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.CoachConnectionMode
import com.example.ai.ProxyHealth
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.bounceScale
import com.example.ui.components.liquidLensBorder
import com.example.ui.components.liquidOpticalSheen
import com.example.viewmodel.AiCoachScreenState
import com.example.viewmodel.ChatAuthor
import com.example.viewmodel.CoachChatMessage
import com.example.viewmodel.CoachChatUiState
import com.example.viewmodel.CoachRole
import com.example.viewmodel.CoachSuggestedTask

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiCoachScreen(
    uiState: AiCoachScreenState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSelectRole: (CoachRole) -> Unit,
    onSendMessage: (String) -> Unit,
    onApplySuggestedTask: (messageId: String, suggestionIndex: Int, suggestion: CoachSuggestedTask) -> Unit,
    onClearChat: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
    onCheckConnection: () -> Unit = {}
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isBusy = uiState.status is CoachChatUiState.Loading ||
        uiState.status is CoachChatUiState.Streaming

    LaunchedEffect(uiState.messages.size, uiState.messages.lastOrNull()?.text?.length) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp)
        ) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI PRODUCTIVITY COACH",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "DayFlow Coach",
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
                    if (uiState.messages.isNotEmpty() && !isBusy) {
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear chat history",
                            isDarkTheme = isDarkTheme,
                            onClick = onClearChat,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("coach_clear_button")
                        )
                    }
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.AccountCircle,
                        contentDescription = "Coach connection and account",
                        isDarkTheme = isDarkTheme,
                        onClick = onOpenProfile,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("coach_settings_button")
                    )
                }
            }

            // Connection Mode Status Pill — reflects the proxy's real health, not just "a URL is set".
            val cfg = uiState.connectionConfig
            val health = uiState.proxyHealth
            val isProxy = cfg.activeMode == CoachConnectionMode.PROXY
            val serverProblem = isProxy && (health is ProxyHealth.NeedsServerKey || health is ProxyHealth.Unreachable)
            val statusText = when {
                !isProxy -> cfg.activeEndpointSummary
                health is ProxyHealth.Checking -> "Checking AI server…"
                health is ProxyHealth.NeedsServerKey -> "AI server needs setup"
                health is ProxyHealth.Unreachable -> "Can't reach AI server"
                else -> "Free AI coach ready"
            }
            Surface(
                color = if (cfg.isReady && !serverProblem) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDarkTheme) 0.42f else 0.48f)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isDarkTheme) 0.44f else 0.56f)
                },
                shape = RoundedCornerShape(16.dp),
                border = liquidLensBorder(
                    isDarkTheme = isDarkTheme,
                    accent = if (cfg.isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = when (cfg.activeMode) {
                                CoachConnectionMode.PROXY -> if (serverProblem) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone
                                CoachConnectionMode.BYOK -> Icons.Rounded.Key
                                CoachConnectionMode.UNCONFIGURED -> Icons.Rounded.CloudOff
                            },
                            contentDescription = null,
                            tint = if (cfg.isReady) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    TextButton(
                        onClick = onOpenProfile,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("coach_configure_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (cfg.isReady && !serverProblem) "Configure" else "Set up")
                    }
                }
            }

            // Role & Model Selector Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CoachRole.entries.forEach { role ->
                    val selected = uiState.selectedRole == role
                    FilterChip(
                        selected = selected,
                        enabled = !isBusy,
                        onClick = { onSelectRole(role) },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        label = { Text("${role.displayName} · ${role.modelBadge}") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("coach_role_${role.name}")
                    )
                }
            }

            Text(
                text = uiState.selectedRole.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
            )

            // Server not set up: explain once, up front, with a way forward.
            AnimatedVisibility(visible = isProxy && health is ProxyHealth.NeedsServerKey) {
                CoachServerSetupCard(onUseOwnKey = onOpenProfile, onCheckAgain = onCheckConnection)
            }

            // Error banner if last request failed (the setup card already covers a missing server key)
            AnimatedVisibility(
                visible = uiState.status is CoachChatUiState.Error &&
                    !(isProxy && health is ProxyHealth.NeedsServerKey)
            ) {
                val errState = uiState.status as? CoachChatUiState.Error
                val errMsg = errState?.message ?: ""
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = errMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        if (errState?.isConfigurationIssue == true) {
                            TextButton(onClick = onOpenProfile) {
                                Text("Setup")
                            }
                        } else if (!uiState.lastFailedPrompt.isNullOrBlank()) {
                            TextButton(
                                onClick = { onSendMessage(uiState.lastFailedPrompt) }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            // Scrollable Conversation Thread
            if (uiState.messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CoachWelcomeCard(
                        role = uiState.selectedRole,
                        isReady = cfg.isReady,
                        isDarkTheme = isDarkTheme,
                        onSetupClick = onOpenProfile,
                        onPromptClick = { prompt ->
                            onSendMessage(prompt)
                        }
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.messages, key = { it.id }) { message ->
                        AnimatedChatBubble(
                            message = message,
                            isDarkTheme = isDarkTheme,
                            onApplySuggestion = { idx, suggestion ->
                                onApplySuggestedTask(message.id, idx, suggestion)
                            }
                        )
                    }
                }
            }

            // Liquid Lens Composer Bar
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkTheme) 0.82f else 0.90f).compositeOver(MaterialTheme.colorScheme.background),
                shape = RoundedCornerShape(26.dp),
                border = liquidLensBorder(isDarkTheme = isDarkTheme),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text("Ask ${uiState.selectedRole.displayName}...")
                        },
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                            unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                            focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                            unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("coach_input")
                    )

                    Spacer(Modifier.width(6.dp))

                    val sendInteraction = remember { MutableInteractionSource() }
                    FilledIconButton(
                        onClick = {
                            val toSend = inputText.trim()
                            if (toSend.isNotEmpty() && !isBusy) {
                                inputText = ""
                                onSendMessage(toSend)
                            }
                        },
                        enabled = inputText.isNotBlank() && !isBusy,
                        interactionSource = sendInteraction,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .bounceScale(sendInteraction, pressedScale = 0.88f)
                            .testTag("coach_send_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send message"
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoachWelcomeCard(
    role: CoachRole,
    isReady: Boolean,
    isDarkTheme: Boolean,
    onSetupClick: () -> Unit,
    onPromptClick: (String) -> Unit
) {
    val starterPrompts = listOf(
        "Optimize today's schedule",
        "Build a 25m focus plan",
        "Find a deep work block",
        "Protect my habit streaks",
        "Break down my high-priority tasks"
    )

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDarkTheme) 0.80f else 0.88f).compositeOver(MaterialTheme.colorScheme.background)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = liquidLensBorder(isDarkTheme = isDarkTheme),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.84f)
                        )
                    )
                )
                .liquidOpticalSheen(isDarkTheme = isDarkTheme)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VoiceChat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (isReady) "${role.displayName} Ready" else "Connect Free Qwen Coach",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isReady) {
                        "${role.modelBadge} mode · knows today's tasks and habits, and can add its suggestions to your schedule in one tap."
                    } else {
                        "Paste your free Cloudflare Proxy URL (zero key on device) or add your own Gemini / Groq / OpenRouter key in Preferences."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))

                if (!isReady) {
                    Button(
                        onClick = onSetupClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("coach_welcome_setup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Connect Proxy or API Key")
                    }
                    Spacer(Modifier.height(12.dp))
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    starterPrompts.forEach { prompt ->
                        AssistChip(
                            onClick = { onPromptClick(prompt) },
                            label = { Text(prompt) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnimatedChatBubble(
    message: CoachChatMessage,
    isDarkTheme: Boolean,
    onApplySuggestion: (Int, CoachSuggestedTask) -> Unit
) {
    var visible by remember(message.id) { mutableStateOf(false) }
    LaunchedEffect(message.id) {
        visible = true
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { it / 3 },
            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy)
        ) + scaleIn(initialScale = 0.96f) + fadeIn(animationSpec = tween(200))
    ) {
        val isUser = message.author == ChatAuthor.USER
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
        ) {
            Surface(
                color = if (isUser) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = if (isDarkTheme) 0.80f else 0.90f).compositeOver(MaterialTheme.colorScheme.background)
                },
                contentColor = if (isUser) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = if (isUser) 20.dp else 6.dp,
                    bottomEnd = if (isUser) 6.dp else 20.dp
                ),
                shadowElevation = if (isUser) 3.dp else 2.dp,
                border = if (!isUser) {
                    liquidLensBorder(isDarkTheme = isDarkTheme)
                } else {
                    BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                },
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .padding(
                        start = if (isUser) 40.dp else 0.dp,
                        end = if (isUser) 0.dp else 32.dp
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (!isUser && message.roleLabel.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = message.roleLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (message.text.isBlank() && message.isStreaming) {
                        PulsingThinkingDots()
                    } else {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            if (!isUser && !message.isStreaming && message.suggestedTasks.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(end = 24.dp)
                ) {
                    message.suggestedTasks.forEachIndexed { idx, suggestion ->
                        AssistChip(
                            onClick = {
                                if (!suggestion.applied) {
                                    onApplySuggestion(idx, suggestion)
                                }
                            },
                            enabled = !suggestion.applied,
                            leadingIcon = {
                                Icon(
                                    imageVector = if (suggestion.applied) {
                                        Icons.Rounded.Check
                                    } else {
                                        Icons.Rounded.AddTask
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (suggestion.applied) {
                                        "Added: ${suggestion.title}"
                                    } else {
                                        "Apply (${suggestion.durationMinutes}m): ${suggestion.title}"
                                    },
                                    maxLines = 1
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (suggestion.applied) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                }
                            ),
                            modifier = Modifier.testTag("coach_apply_suggestion_$idx")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PulsingThinkingDots() {
    val infiniteTransition = rememberInfiniteTransition(label = "coachThinking")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        listOf(0, 140, 280).forEach { delayMs ->
            val alpha by infiniteTransition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 550, delayMillis = delayMs),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "thinkingDot$delayMs"
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = "Thinking…",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}


@Composable
private fun CoachServerSetupCard(onUseOwnKey: () -> Unit, onCheckAgain: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .testTag("coach_server_setup_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "The free AI server isn't set up yet",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                text = "It's missing its AI provider key. You can chat right now with your own free Gemini key " +
                    "(aistudio.google.com/apikey, no card needed), or wait for the server to be set up.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.Button(onClick = onUseOwnKey) { Text("Use my own key") }
                androidx.compose.material3.OutlinedButton(onClick = onCheckAgain) { Text("Check again") }
            }
        }
    }
}
