package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.DailyHabit
import com.example.model.ScheduleTask
import com.example.util.DateUtils
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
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
    val modelName: String,
    val modelBadge: String,
    val description: String,
    val systemInstructionText: String
) {
    SCHEDULE_COACH(
        displayName = "Schedule Coach",
        modelName = "gemini-3.8-flash",
        modelBadge = "3.8-Flash",
        description = "Balanced daily planning & time-blocking advice",
        systemInstructionText = "You are DayFlow's Schedule Coach. Help the user organize their daily tasks, prioritize high-impact work, add realistic buffer time, and prevent burnout. Keep suggestions concise, warm, and actionable."
    ),
    QUICK_SPRINT(
        displayName = "Quick Sprint",
        modelName = "gemini-3.5-flash-lite",
        modelBadge = "3.5-Flash-Lite",
        description = "Fast, punchy micro-plans & rapid answers",
        systemInstructionText = "You are DayFlow's Quick Sprint assistant. Give ultra-fast, crisp 2-4 bullet action steps so the user can start moving immediately."
    ),
    DEEP_STRATEGIST(
        displayName = "Deep Strategist",
        modelName = "gemini-3.8-flash",
        modelBadge = "3.8-Flash",
        description = "Deep reasoning for complex goals & tradeoffs",
        systemInstructionText = "You are DayFlow's Deep Strategist. Analyze complex goals, resolve competing deadlines, sequence deep-work blocks, and explain prioritization tradeoffs clearly."
    ),
    WORKFLOW_ARCHITECT(
        displayName = "Workflow Architect",
        modelName = "gemini-3.8-flash",
        modelBadge = "3.8-Flash",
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

    private val modelCache = mutableMapOf<CoachRole, GenerativeModel>()
    private var activeChat: Chat? = null
    private var activeChatRole: CoachRole? = null

    private fun getOrCreateModel(role: CoachRole): GenerativeModel {
        return modelCache.getOrPut(role) {
            Firebase.ai.generativeModel(
                modelName = role.modelName,
                systemInstruction = content {
                    text(role.systemInstructionText)
                }
            )
        }
    }

    private fun getOrStartChat(role: CoachRole): Chat {
        val current = activeChat
        if (current != null && activeChatRole == role) {
            return current
        }
        val history: List<Content> = _uiState.value.messages
            .filter { !it.isStreaming && it.text.isNotBlank() }
            .map { msg ->
                val contentRole = if (msg.author == ChatAuthor.USER) "user" else "model"
                content(contentRole) { text(msg.text) }
            }
        val newChat = getOrCreateModel(role).startChat(history = history)
        activeChat = newChat
        activeChatRole = role
        return newChat
    }

    fun selectRole(role: CoachRole) {
        if (_uiState.value.selectedRole == role) return
        if (_uiState.value.status is CoachChatUiState.Loading ||
            _uiState.value.status is CoachChatUiState.Streaming
        ) {
            return
        }
        activeChat = null
        activeChatRole = null
        _uiState.update { it.copy(selectedRole = role, status = CoachChatUiState.Idle, lastFailedPrompt = null) }
    }

    fun clearConversation() {
        activeChat = null
        activeChatRole = null
        _uiState.update {
            it.copy(
                messages = emptyList(),
                status = CoachChatUiState.Idle,
                lastFailedPrompt = null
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

        val role = _uiState.value.selectedRole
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
        val promptWithContext = if (_uiState.value.messages.count { it.author == ChatAuthor.USER } <= 1) {
            "Current DayFlow context ($selectedDateKey):\n$contextBlock\n\nUser request: $trimmed"
        } else {
            "Latest DayFlow snapshot ($selectedDateKey): $contextBlock\n\nUser message: $trimmed"
        }

        viewModelScope.launch {
            val accumulated = StringBuilder()
            try {
                val chat = getOrStartChat(role)
                withTimeout(60_000L) {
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
                }

                val finalText = accumulated.toString().trim()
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
                Log.e(TAG, "Gemini coach request timed out", e)
                handleFailure(
                    streamingId = streamingId,
                    failedPrompt = trimmed,
                    message = "Request timed out after 60 seconds. Check your connection and retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini coach request failed", e)
                handleFailure(
                    streamingId = streamingId,
                    failedPrompt = trimmed,
                    message = e.localizedMessage ?: "Failed to reach Gemini Coach."
                )
            }
        }
    }

    private fun handleFailure(streamingId: String, failedPrompt: String, message: String) {
        activeChat = null
        activeChatRole = null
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

    private companion object {
        const val TAG = "AiCoachVM"
    }
}
