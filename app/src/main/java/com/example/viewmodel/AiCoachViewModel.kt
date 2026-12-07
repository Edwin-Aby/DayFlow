package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.DailyHabit
import com.example.model.ScheduleTask
import com.example.util.DateUtils
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

enum class CoachRole(
    val displayName: String,
    val modelName: String,
    val modelBadge: String,
    val thinkingLevel: ThinkingLevel,
    val hasFallback: Boolean,
    val description: String,
    val systemInstructionText: String
) {
    SCHEDULE_COACH(
        displayName = "Schedule Coach",
        modelName = "gemini-4-hydrogen",
        modelBadge = "4-Hydrogen",
        thinkingLevel = ThinkingLevel.LOW,
        hasFallback = true,
        description = "Balanced daily planning & time-blocking advice",
        systemInstructionText = "You are DayFlow's Schedule Coach. Help the user organize their daily tasks, prioritize high-impact work, add realistic buffer time, and prevent burnout. Keep suggestions concise, warm, and actionable."
    ),
    QUICK_SPRINT(
        displayName = "Quick Sprint",
        modelName = "gemini-3.5-flash-lite",
        modelBadge = "3.5-Flash-Lite",
        thinkingLevel = ThinkingLevel.MINIMAL,
        hasFallback = false,
        description = "Ultra-fast micro-plans & rapid answers",
        systemInstructionText = "You are DayFlow's Quick Sprint assistant. Give ultra-fast, crisp 2-4 bullet action steps so the user can start moving immediately."
    ),
    DEEP_STRATEGIST(
        displayName = "Deep Strategist",
        modelName = "gemini-3.8-flash",
        modelBadge = "3.8-Flash",
        thinkingLevel = ThinkingLevel.LOW,
        hasFallback = true,
        description = "Deep reasoning for complex goals & tradeoffs",
        systemInstructionText = "You are DayFlow's Deep Strategist. Analyze complex goals, resolve competing deadlines, sequence deep-work blocks, and explain prioritization tradeoffs clearly."
    ),
    WORKFLOW_ARCHITECT(
        displayName = "Workflow Architect",
        modelName = "gemini-4-hydrogen",
        modelBadge = "4-Hydrogen",
        thinkingLevel = ThinkingLevel.LOW,
        hasFallback = true,
        description = "Multi-step interactive routines & habit systems",
        systemInstructionText = "You are DayFlow's Workflow Architect. Design structured multi-step routines combining scheduled tasks, daily habits, and recovery breaks tailored to the user's energy."
    )
}

enum class ChatAuthor {
    USER,
    MODEL
}

data class CoachChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val author: ChatAuthor,
    val text: String,
    val roleLabel: String = "",
    val isStreaming: Boolean = false
)

sealed interface CoachChatUiState {
    data object Idle : CoachChatUiState
    data object Loading : CoachChatUiState
    data class Streaming(val partialText: String) : CoachChatUiState
    data class Success(val lastResponse: String) : CoachChatUiState
    data class Error(val message: String) : CoachChatUiState
}

data class AiCoachScreenState(
    val selectedRole: CoachRole = CoachRole.SCHEDULE_COACH,
    val messages: List<CoachChatMessage> = emptyList(),
    val status: CoachChatUiState = CoachChatUiState.Idle,
    val lastFailedPrompt: String? = null
)

class AiCoachViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(AiCoachScreenState())
    val uiState: StateFlow<AiCoachScreenState> = _uiState.asStateFlow()

    private val scheduleCoachPrimary by lazy { buildModel(CoachRole.SCHEDULE_COACH) }
    private val quickSprintModel by lazy { buildModel(CoachRole.QUICK_SPRINT) }
    private val deepStrategistPrimary by lazy { buildModel(CoachRole.DEEP_STRATEGIST) }
    private val workflowArchitectPrimary by lazy { buildModel(CoachRole.WORKFLOW_ARCHITECT) }

    private val fallbackModels = mutableMapOf<CoachRole, GenerativeModel>()

    private fun buildModel(role: CoachRole): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = role.modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = role.thinkingLevel
                }
            },
            systemInstruction = content {
                text(role.systemInstructionText)
            }
        )

    private fun getPrimaryModel(role: CoachRole): GenerativeModel = when (role) {
        CoachRole.SCHEDULE_COACH -> scheduleCoachPrimary
        CoachRole.QUICK_SPRINT -> quickSprintModel
        CoachRole.DEEP_STRATEGIST -> deepStrategistPrimary
        CoachRole.WORKFLOW_ARCHITECT -> workflowArchitectPrimary
    }

    private fun getFallbackModel(role: CoachRole): GenerativeModel =
        fallbackModels.getOrPut(role) {
            Firebase.ai.generativeModel(
                modelName = FALLBACK_MODEL_NAME,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = ThinkingLevel.MINIMAL
                    }
                },
                systemInstruction = content {
                    text(role.systemInstructionText)
                }
            )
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

    private suspend fun <T> runWithFallback(
        role: CoachRole,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = getPrimaryModel(role)
        if (!role.hasFallback) {
            return withTimeout(FALLBACK_TIMEOUT_MS) { block(primary) }
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ${role.modelName} timed out; falling back to $FALLBACK_MODEL_NAME", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ${role.modelName} hit transient error; falling back to $FALLBACK_MODEL_NAME", e)
        }
        val fallback = getFallbackModel(role)
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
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

        val role = _uiState.value.selectedRole
        val priorHistory: List<Content> = _uiState.value.messages
            .filter { !it.isStreaming && it.text.isNotBlank() }
            .map { msg ->
                val contentRole = if (msg.author == ChatAuthor.USER) "user" else "model"
                content(contentRole) { text(msg.text) }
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
                messages = it.messages + userMessage + placeholderModelMessage,
                status = CoachChatUiState.Loading,
                lastFailedPrompt = null
            )
        }

        val contextBlock = buildScheduleContext(tasks, habits, selectedDateKey)
        val promptWithContext = if (priorHistory.none { it.role == "user" }) {
            "Current DayFlow context ($selectedDateKey):\n$contextBlock\n\nUser request: $trimmed"
        } else {
            "Latest DayFlow snapshot ($selectedDateKey): $contextBlock\n\nUser message: $trimmed"
        }

        viewModelScope.launch {
            try {
                val finalText = runWithFallback(role) { model ->
                    val chat = model.startChat(history = priorHistory)
                    val accumulated = StringBuilder()
                    chat.sendMessageStream(promptWithContext).collect { chunk ->
                        val chunkText = chunk.text.orEmpty()
                        if (chunkText.isNotEmpty()) {
                            accumulated.append(chunkText)
                            val partial = accumulated.toString()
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
                    accumulated.toString().trim()
                }

                if (finalText.isNotEmpty()) {
                    _uiState.update { state ->
                        state.copy(
                            status = CoachChatUiState.Success(finalText),
                            messages = state.messages.map { msg ->
                                if (msg.id == streamingId) {
                                    msg.copy(text = finalText, isStreaming = false)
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
                        message = "The assistant returned an empty response. Please try again."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini coach request timed out after fallback", e)
                handleFailure(
                    streamingId = streamingId,
                    failedPrompt = trimmed,
                    message = "Request timed out. Check your internet connection and retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini coach request failed", e)
                handleFailure(
                    streamingId = streamingId,
                    failedPrompt = trimmed,
                    message = formatCoachError(e)
                )
            }
        }
    }

    private fun handleFailure(streamingId: String, failedPrompt: String, message: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.filterNot { it.id == streamingId && it.text.isBlank() }
                    .map { if (it.id == streamingId) it.copy(isStreaming = false) else it },
                status = CoachChatUiState.Error(message),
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
        private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )

        fun isTransientAiFailure(e: Exception): Boolean {
            if (e is RequestTimeoutException || e is QuotaExceededException) {
                return true
            }
            if (e is ServerException) {
                return isTransientServerMessage(e.message.orEmpty())
            }
            return false
        }

        fun isTransientServerMessage(rawMessage: String): Boolean {
            val message = rawMessage.lowercase()
            if ("app check" in message ||
                "free tier" in message ||
                "billing" in message ||
                NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)
            ) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }

        fun formatCoachError(e: Exception): String =
            formatCoachErrorMessage(e.localizedMessage.orEmpty())

        fun formatCoachErrorMessage(raw: String): String {
            val lower = raw.lowercase()
            return when {
                "free tier" in lower || "billing" in lower ->
                    "Gemini free tier is currently unavailable on the linked Google Cloud project. Enable a free-eligible/billed project in AI Studio to use live AI Coach. All Schedule, Focus, Habits, Rewards, and Summary features continue working locally."
                "app check" in lower || "403" in lower ->
                    "App attestation check failed (HTTP 403). Please ensure you are running an official build with network access."
                else -> raw.ifBlank { "Failed to reach Gemini Coach." }
            }
        }
    }
}
