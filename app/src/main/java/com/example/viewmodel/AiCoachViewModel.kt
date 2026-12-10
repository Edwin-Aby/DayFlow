package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ChatTurn
import com.example.ai.CoachApiException
import com.example.ai.CoachConnectionMode
import com.example.ai.ProxyHealth
import com.example.ai.CoachConfigStore
import com.example.ai.CoachConnectionConfig
import com.example.ai.CoachProviderPreset
import com.example.ai.QwenStreamClient
import com.example.model.DailyHabit
import com.example.model.ScheduleTask
import com.example.util.DateUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

enum class CoachRole(
    val displayName: String,
    val modelBadge: String,
    val tier: CoachModelTier,
    val description: String,
    val systemInstructionText: String
) {
    SCHEDULE_COACH(
        displayName = "Schedule Coach",
        modelBadge = "Balanced",
        tier = CoachModelTier.BALANCED,
        description = "Balanced daily planning & time-blocking advice",
        systemInstructionText = "You are DayFlow's Schedule Coach. Help the user organize daily tasks, prioritize high-impact work, add realistic buffer time, and prevent burnout. Keep replies concise, warm, and actionable. Whenever you propose tasks the user could schedule today, include 1-3 lines formatted like `- [25m] Task title`."
    ),
    QUICK_SPRINT(
        displayName = "Quick Sprint",
        modelBadge = "Fast",
        tier = CoachModelTier.FAST,
        description = "Ultra-fast micro-plans & rapid answers",
        systemInstructionText = "You are DayFlow's Quick Sprint assistant. Give crisp 2-4 bullet action steps so the user can start immediately. When proposing actionable blocks, include lines formatted like `- [15m] Task title`."
    ),
    DEEP_STRATEGIST(
        displayName = "Deep Strategist",
        modelBadge = "Deep",
        tier = CoachModelTier.DEEP,
        description = "Deep reasoning for complex goals & tradeoffs",
        systemInstructionText = "You are DayFlow's Deep Strategist. Analyze complex goals, resolve competing deadlines, sequence deep-work blocks, and explain prioritization tradeoffs clearly. When proposing tasks, format 1-3 lines like `- [45m] Task title`."
    ),
    WORKFLOW_ARCHITECT(
        displayName = "Workflow Architect",
        modelBadge = "Balanced",
        tier = CoachModelTier.BALANCED,
        description = "Structured routines & habit systems",
        systemInstructionText = "You are DayFlow's Workflow Architect. Design structured routines combining scheduled tasks, daily habits, and recovery breaks. Include actionable lines formatted like `- [30m] Task title` when suggesting schedule blocks."
    )
}

enum class CoachModelTier {
    FAST,
    BALANCED,
    DEEP
}

enum class ChatAuthor {
    USER,
    MODEL
}

data class CoachSuggestedTask(
    val title: String,
    val durationMinutes: Int,
    val applied: Boolean = false
)

data class CoachChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val author: ChatAuthor,
    val text: String,
    val roleLabel: String = "",
    val isStreaming: Boolean = false,
    val suggestedTasks: List<CoachSuggestedTask> = emptyList()
)

sealed interface CoachChatUiState {
    data object Idle : CoachChatUiState
    data object Loading : CoachChatUiState
    data class Streaming(val partialText: String) : CoachChatUiState
    data class Success(val lastResponse: String) : CoachChatUiState
    data class Error(val message: String, val isConfigurationIssue: Boolean = false) : CoachChatUiState
}

data class AiCoachScreenState(
    val selectedRole: CoachRole = CoachRole.SCHEDULE_COACH,
    val messages: List<CoachChatMessage> = emptyList(),
    val status: CoachChatUiState = CoachChatUiState.Idle,
    val lastFailedPrompt: String? = null,
    val connectionConfig: CoachConnectionConfig = CoachConnectionConfig(),
    val proxyHealth: ProxyHealth = ProxyHealth.Unknown
)

class AiCoachViewModel(application: Application) : AndroidViewModel(application) {

    private val configStore = CoachConfigStore.getInstance(application.applicationContext)

    private val _uiState = MutableStateFlow(
        AiCoachScreenState(connectionConfig = configStore.config.value)
    )
    val uiState: StateFlow<AiCoachScreenState> = _uiState.asStateFlow()

    private var lastHealthTarget: String? = null

    init {
        viewModelScope.launch {
            configStore.config.collect { cfg ->
                val healthTarget = if (cfg.activeMode == CoachConnectionMode.PROXY) cfg.proxyUrl.trim() else null
                if (healthTarget != lastHealthTarget) {
                    lastHealthTarget = healthTarget
                    refreshProxyHealth()
                }
                _uiState.update { state ->
                    val clearedError = if (cfg.isReady &&
                        state.status is CoachChatUiState.Error &&
                        state.status.isConfigurationIssue
                    ) {
                        CoachChatUiState.Idle
                    } else {
                        state.status
                    }
                    state.copy(connectionConfig = cfg, status = clearedError)
                }
            }
        }
    }

    /** Ask the proxy whether it has a provider key, so setup problems show before the first message. */
    fun refreshProxyHealth() {
        val cfg = configStore.config.value
        if (cfg.activeMode != CoachConnectionMode.PROXY) {
            _uiState.update { it.copy(proxyHealth = ProxyHealth.Unknown) }
            return
        }
        _uiState.update { it.copy(proxyHealth = ProxyHealth.Checking) }
        viewModelScope.launch {
            val health = QwenStreamClient.checkProxyHealth(cfg.proxyUrl)
            _uiState.update { it.copy(proxyHealth = health) }
        }
    }

    fun selectRole(role: CoachRole) {
        if (_uiState.value.selectedRole == role) return
        if (_uiState.value.status is CoachChatUiState.Loading ||
            _uiState.value.status is CoachChatUiState.Streaming
        ) {
            return
        }
        _uiState.update {
            it.copy(
                selectedRole = role,
                status = CoachChatUiState.Idle,
                lastFailedPrompt = null
            )
        }
    }

    fun clearConversation() {
        _uiState.update {
            it.copy(
                messages = emptyList(),
                status = CoachChatUiState.Idle,
                lastFailedPrompt = null
            )
        }
    }

    fun markSuggestedTaskApplied(messageId: String, suggestionIndex: Int) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.id == messageId) {
                        msg.copy(
                            suggestedTasks = msg.suggestedTasks.mapIndexed { idx, item ->
                                if (idx == suggestionIndex) item.copy(applied = true) else item
                            }
                        )
                    } else {
                        msg
                    }
                }
            )
        }
    }

    fun sendMessage(
        rawPrompt: String,
        tasks: List<ScheduleTask>,
        habits: List<DailyHabit>,
        selectedDateKey: String
    ) {
        val trimmed = rawPrompt.trim()
        if (trimmed.isEmpty()) return
        if (_uiState.value.status is CoachChatUiState.Loading ||
            _uiState.value.status is CoachChatUiState.Streaming
        ) {
            return
        }

        val currentConfig = configStore.config.value
        if (!currentConfig.isReady) {
            _uiState.update {
                it.copy(
                    status = CoachChatUiState.Error(
                        message = "Connect your free Qwen Proxy URL or add a personal API key in Preferences to start chatting.",
                        isConfigurationIssue = true
                    ),
                    lastFailedPrompt = trimmed
                )
            }
            return
        }

        val role = _uiState.value.selectedRole
        val modelId = modelFor(role, currentConfig)
        // Retrying a failed prompt: drop the earlier copy so the chat doesn't show it twice.
        val baseMessages = _uiState.value.messages.let { msgs ->
            val last = msgs.lastOrNull()
            if (trimmed == _uiState.value.lastFailedPrompt && last?.author == ChatAuthor.USER && last.text == trimmed) {
                msgs.dropLast(1)
            } else {
                msgs
            }
        }
        val priorHistory = baseMessages
            .filter { !it.isStreaming && it.text.isNotBlank() }
            .takeLast(10)
            .map { msg ->
                ChatTurn(
                    role = if (msg.author == ChatAuthor.USER) "user" else "assistant",
                    content = msg.text
                )
            }

        val userMessage = CoachChatMessage(
            author = ChatAuthor.USER,
            text = trimmed
        )
        val streamingId = UUID.randomUUID().toString()
        val placeholderModelMessage = CoachChatMessage(
            id = streamingId,
            author = ChatAuthor.MODEL,
            text = "",
            roleLabel = "${role.displayName} • ${role.modelBadge}",
            isStreaming = true
        )

        _uiState.update {
            it.copy(
                messages = baseMessages + userMessage + placeholderModelMessage,
                status = CoachChatUiState.Loading,
                lastFailedPrompt = null
            )
        }

        val contextBlock = buildScheduleContext(tasks, habits, selectedDateKey)
        val contextualUserTurn = if (priorHistory.none { it.role == "user" }) {
            "Current DayFlow context ($selectedDateKey):\n$contextBlock\n\nUser request: $trimmed"
        } else {
            "Latest DayFlow snapshot ($selectedDateKey): $contextBlock\n\nUser message: $trimmed"
        }

        val requestTurns = buildList {
            add(ChatTurn(role = "system", content = role.systemInstructionText))
            addAll(priorHistory)
            add(ChatTurn(role = "user", content = contextualUserTurn))
        }

        viewModelScope.launch {
            try {
                val fullText = withTimeout(REQUEST_TIMEOUT_MS) {
                    val accumulated = StringBuilder()
                    QwenStreamClient.streamChat(
                        config = currentConfig,
                        model = modelId,
                        messages = requestTurns
                    ).collect { chunk ->
                        if (chunk.isNotEmpty()) {
                            accumulated.append(chunk)
                            val partial = stripReasoning(accumulated.toString())
                            _uiState.update { state ->
                                state.copy(
                                    status = CoachChatUiState.Streaming(partial),
                                    messages = state.messages.map { msg ->
                                        if (msg.id == streamingId) msg.copy(text = partial) else msg
                                    }
                                )
                            }
                        }
                    }
                    stripReasoning(accumulated.toString()).trim()
                }

                if (fullText.isNotEmpty()) {
                    val suggestions = extractSuggestedTasks(fullText)
                    _uiState.update { state ->
                        state.copy(
                            status = CoachChatUiState.Success(fullText),
                            messages = state.messages.map { msg ->
                                if (msg.id == streamingId) {
                                    msg.copy(
                                        text = fullText,
                                        isStreaming = false,
                                        suggestedTasks = suggestions
                                    )
                                } else {
                                    msg
                                }
                            }
                        )
                    }
                } else {
                    handleFailure(
                        streamingId = streamingId,
                        failedPrompt = trimmed,
                        message = "The assistant returned an empty response. Please try again.",
                        isConfigurationIssue = false
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Qwen coach request timed out", e)
                handleFailure(
                    streamingId = streamingId,
                    failedPrompt = trimmed,
                    message = "Request timed out. Check your connection or Proxy URL and retry.",
                    isConfigurationIssue = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: CoachApiException) {
                Log.e(TAG, "Coach request rejected (HTTP ${e.httpStatus})", e)
                if (e.message == QwenStreamClient.MISSING_SERVER_KEY_MESSAGE) {
                    _uiState.update { it.copy(proxyHealth = ProxyHealth.NeedsServerKey) }
                }
                handleFailure(
                    streamingId = streamingId,
                    failedPrompt = trimmed,
                    message = e.message ?: "Request failed.",
                    isConfigurationIssue = e.isConfigurationIssue
                )
            } catch (e: Exception) {
                Log.e(TAG, "Qwen coach request failed", e)
                val msg = formatCoachErrorMessage(e.localizedMessage.orEmpty())
                val isConfig = "proxy" in msg.lowercase() || "api key" in msg.lowercase() || "401" in msg || "403" in msg
                handleFailure(
                    streamingId = streamingId,
                    failedPrompt = trimmed,
                    message = msg,
                    isConfigurationIssue = isConfig
                )
            }
        }
    }

    private fun handleFailure(
        streamingId: String,
        failedPrompt: String,
        message: String,
        isConfigurationIssue: Boolean
    ) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.filterNot { it.id == streamingId && it.text.isBlank() }
                    .map { if (it.id == streamingId) it.copy(isStreaming = false) else it },
                status = CoachChatUiState.Error(message, isConfigurationIssue = isConfigurationIssue),
                lastFailedPrompt = failedPrompt
            )
        }
    }

    private fun buildScheduleContext(
        tasks: List<ScheduleTask>,
        habits: List<DailyHabit>,
        selectedDateKey: String
    ): String {
        val dayTasks = tasks.filter { it.dateKey == selectedDateKey }
            .sortedBy { it.startMinute }
        val todayKey = DateUtils.todayKey()
        val tasksSummary = if (dayTasks.isEmpty()) {
            "No tasks scheduled for $selectedDateKey."
        } else {
            dayTasks.take(12).joinToString("; ") { t ->
                val status = if (t.completed) "Done" else "Pending"
                val tagSuffix = if (t.tags.isNotEmpty()) " [${t.tags.joinToString(",") { "#$it" }}]" else ""
                "${DateUtils.formatMinutes(t.startMinute.toInt())} ${t.title} (${t.durationMinutes}m, ${t.priorityEnum().displayName}, $status)$tagSuffix"
            }
        }
        val habitsSummary = if (habits.isEmpty()) {
            "No daily habits configured."
        } else {
            habits.take(10).joinToString("; ") { h ->
                val done = if (h.isCompletedOn(todayKey)) "Checked today" else "Unchecked today"
                "${h.title} (${h.currentStreak(todayKey)}d streak, $done)"
            }
        }
        return "Tasks: $tasksSummary | Habits: $habitsSummary"
    }

    companion object {
        private const val TAG = "AiCoachVM"
        private const val REQUEST_TIMEOUT_MS = 55_000L

        private val ACTION_LINE_REGEX = Regex(
            """^\s*(?:[-*•]|\d+[.)])\s*\[(\d{1,3})\s*(?:m|min|mins|minutes)?\]\s*(.+)$""",
            RegexOption.IGNORE_CASE
        )

        /**
         * In proxy mode send tier aliases and let the server pick the model (it can be changed there
         * without an app update). With a personal key, use the preset's concrete model IDs.
         */
        fun modelFor(role: CoachRole, config: CoachConnectionConfig): String =
            if (config.activeMode == CoachConnectionMode.PROXY) {
                when (role.tier) {
                    CoachModelTier.FAST -> "qwen-turbo"
                    CoachModelTier.BALANCED -> "qwen-plus"
                    CoachModelTier.DEEP -> "qwen-max"
                }
            } else {
                resolveModel(role, config.providerPreset)
            }

        private val THINK_BLOCK_REGEX = Regex("(?s)<think>.*?</think>")

        /** Remove reasoning-model "<think>" output, including a still-open block while streaming. */
        fun stripReasoning(text: String): String {
            val closedRemoved = THINK_BLOCK_REGEX.replace(text, "")
            val openIdx = closedRemoved.indexOf("<think>")
            return (if (openIdx >= 0) closedRemoved.substring(0, openIdx) else closedRemoved).trimStart()
        }

        fun resolveModel(role: CoachRole, preset: CoachProviderPreset): String = when (role.tier) {
            CoachModelTier.FAST -> preset.fastModel
            CoachModelTier.BALANCED -> preset.defaultModel
            CoachModelTier.DEEP -> preset.deepModel
        }

        fun extractSuggestedTasks(replyText: String): List<CoachSuggestedTask> {
            return replyText.lineSequence()
                .mapNotNull { line ->
                    val match = ACTION_LINE_REGEX.matchEntire(line.trim()) ?: return@mapNotNull null
                    val rawDuration = match.groupValues[1].toIntOrNull()?.coerceIn(10, 180) ?: 25
                    val cleanTitle = match.groupValues[2]
                        .replace("**", "")
                        .replace("__", "")
                        .trim()
                        .take(90)
                    if (cleanTitle.length < 3) return@mapNotNull null
                    CoachSuggestedTask(title = cleanTitle, durationMinutes = rawDuration)
                }
                .distinctBy { it.title.lowercase() }
                .take(4)
                .toList()
        }

        fun formatCoachErrorMessage(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) {
                return "Unable to reach AI Coach right now. Check your internet or connection settings."
            }
            val lower = trimmed.lowercase()
            return when {
                "unable to resolve host" in lower || "failed to connect" in lower || "network" in lower ->
                    "Offline or unreachable endpoint. Check your internet connection or Proxy URL."
                else -> trimmed
            }
        }
    }
}
