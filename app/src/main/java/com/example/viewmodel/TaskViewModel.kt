package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ScheduleRepository
import com.example.model.ReminderOption
import com.example.model.ScheduleTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.notifications.ReminderScheduler
import com.example.util.DateUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class TaskFeedbackEvent(
    val message: String,
    val canUndoDelete: Boolean = false
)

class TaskViewModel(
    private val repository: ScheduleRepository,
    private val reminderScheduler: ReminderScheduler,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedDateKey = MutableStateFlow(DateUtils.todayKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow<TaskCategory?>(null)
    val selectedCategoryFilter: StateFlow<TaskCategory?> = _selectedCategoryFilter.asStateFlow()

    private val _selectedPriorityFilter = MutableStateFlow<TaskPriority?>(null)
    val selectedPriorityFilter: StateFlow<TaskPriority?> = _selectedPriorityFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchScopeAllDays = MutableStateFlow(true)
    val searchScopeAllDays: StateFlow<Boolean> = _searchScopeAllDays.asStateFlow()

    private val _lastDeletedTask = MutableStateFlow<ScheduleTask?>(null)
    val lastDeletedTask: StateFlow<ScheduleTask?> = _lastDeletedTask.asStateFlow()

    private val _feedbackEvents = MutableSharedFlow<TaskFeedbackEvent>(extraBufferCapacity = 8)
    val feedbackEvents: SharedFlow<TaskFeedbackEvent> = _feedbackEvents.asSharedFlow()

    val tasksState: StateFlow<UiState<List<ScheduleTask>>> =
        repository.observeTasks(currentUserId)
            .onEach { tasks -> reminderScheduler.syncTasks(tasks) }
            .map<List<ScheduleTask>, UiState<List<ScheduleTask>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing tasks", error)
                emit(UiState.Error(error.localizedMessage ?: "Failed to load tasks"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val currentTasksSnapshot: StateFlow<List<ScheduleTask>> = tasksState
        .map { (it as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    private val filterInputsFlow = combine(
        _selectedDateKey,
        _selectedCategoryFilter,
        _selectedPriorityFilter,
        _searchQuery,
        _searchScopeAllDays
    ) { dateKey, cat, pri, query, allDays ->
        FilterInputs(dateKey, cat, pri, query, allDays)
    }

    val dayScheduleState: StateFlow<DayScheduleUiState> = combine(
        tasksState,
        filterInputsFlow
    ) { state, filters ->
        val (dateKey, categoryFilter, priorityFilter, query, scopeAllDays) = filters
        when (state) {
            is UiState.Loading -> DayScheduleUiState(
                selectedDateKey = dateKey,
                selectedCategory = categoryFilter,
                selectedPriority = priorityFilter,
                searchQuery = query,
                searchScopeAllDays = scopeAllDays,
                isLoading = true
            )
            is UiState.Error -> DayScheduleUiState(
                selectedDateKey = dateKey,
                selectedCategory = categoryFilter,
                selectedPriority = priorityFilter,
                searchQuery = query,
                searchScopeAllDays = scopeAllDays,
                isLoading = false,
                errorMessage = state.message
            )
            is UiState.Success -> {
                val allTasks = state.data
                val todayKey = DateUtils.todayKey()
                val countsByDate = allTasks
                    .filter { !it.completed }
                    .groupingBy { it.dateKey }
                    .eachCount()

                val overduePendingCount = allTasks.count { !it.completed && it.dateKey < todayKey }

                val allTags = allTasks
                    .flatMap { it.tags }
                    .map { it.trim().lowercase() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .sorted()
                    .take(16)

                val tasksForDay = allTasks
                    .filter { it.dateKey == dateKey }
                    .sortedWith(
                        compareBy<ScheduleTask> { it.startMinute }
                            .thenBy { it.priorityEnum().sortOrder }
                    )

                val trimmedQuery = query.trim()
                val isGlobalSearch = trimmedQuery.isNotEmpty() && scopeAllDays
                val basePool = if (isGlobalSearch) {
                    allTasks.sortedWith(
                        compareBy<ScheduleTask> { it.dateKey }
                            .thenBy { it.startMinute }
                            .thenBy { it.priorityEnum().sortOrder }
                    )
                } else {
                    tasksForDay
                }

                val filteredTasks = basePool.filter { task ->
                    val matchesCat = categoryFilter == null || task.categoryEnum() == categoryFilter
                    val matchesPri = priorityFilter == null || task.priorityEnum() == priorityFilter
                    val matchesQuery = matchesTaskSearch(task, trimmedQuery)
                    matchesCat && matchesPri && matchesQuery
                }

                val now = System.currentTimeMillis()
                val nextReminder = allTasks
                    .filter { !it.completed && it.reminderMinutesBefore >= 0L }
                    .mapNotNull { task ->
                        val triggerAt = DateUtils.triggerEpochMillis(
                            task.dateKey,
                            task.startMinute.toInt(),
                            task.reminderMinutesBefore
                        )
                        if (triggerAt != null && triggerAt > now) task to triggerAt else null
                    }
                    .minByOrNull { it.second }
                    ?.first

                val searchStart = if (dateKey == todayKey) {
                    val cal = Calendar.getInstance()
                    val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                    ((nowMin / 15) + 1) * 15
                } else {
                    480
                }.coerceAtLeast(480)
                val nextFreeSlot = if (dateKey >= todayKey && searchStart < 1320) {
                    DateUtils.findNextFreeSlot(
                        occupiedIntervals = tasksForDay.map {
                            it.startMinute.toInt() to it.durationMinutes.toInt()
                        },
                        searchStartMinute = searchStart,
                        searchEndMinute = 1320,
                        minGapMinutes = 30
                    )
                } else {
                    null
                }

                val recentCompleted = allTasks
                    .filter { it.completed }
                    .sortedWith(
                        compareByDescending<ScheduleTask> { it.dateKey }
                            .thenByDescending { it.startMinute }
                    )
                    .take(8)

                DayScheduleUiState(
                    selectedDateKey = dateKey,
                    selectedCategory = categoryFilter,
                    selectedPriority = priorityFilter,
                    searchQuery = query,
                    searchScopeAllDays = scopeAllDays,
                    isGlobalSearchActive = isGlobalSearch,
                    availableTags = allTags,
                    dayTasks = filteredTasks,
                    allDayTaskCount = tasksForDay.size,
                    completedDayTaskCount = tasksForDay.count { it.completed },
                    overduePendingCount = overduePendingCount,
                    taskCountsByDate = countsByDate,
                    nextReminderTask = nextReminder,
                    nextFreeSlot = nextFreeSlot,
                    recentCompletedTasks = recentCompleted,
                    isLoading = false
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DayScheduleUiState()
    )

    fun selectDate(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun jumpToToday() {
        _selectedDateKey.value = DateUtils.todayKey()
    }

    fun selectCategoryFilter(category: TaskCategory?) {
        _selectedCategoryFilter.value = if (_selectedCategoryFilter.value == category) null else category
    }

    fun selectPriorityFilter(priority: TaskPriority?) {
        _selectedPriorityFilter.value = if (_selectedPriorityFilter.value == priority) null else priority
    }

    fun clearFilters() {
        _selectedCategoryFilter.value = null
        _selectedPriorityFilter.value = null
        _searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSearchScopeAllDays(allDays: Boolean) {
        _searchScopeAllDays.value = allDays
    }

    fun saveTask(
        existingTask: ScheduleTask?,
        title: String,
        notes: String,
        dateKey: String,
        startMinute: Int,
        durationMinutes: Int,
        category: TaskCategory,
        priority: TaskPriority,
        reminderOption: ReminderOption,
        tags: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            val result = if (existingTask == null) {
                repository.addTask(
                    userId = currentUserId,
                    title = title,
                    notes = notes,
                    dateKey = dateKey,
                    startMinute = startMinute.toLong(),
                    durationMinutes = durationMinutes.toLong(),
                    category = category,
                    priority = priority,
                    reminderOption = reminderOption,
                    tags = tags
                ).map { Unit }
            } else {
                repository.updateTask(
                    userId = currentUserId,
                    taskId = existingTask.id,
                    title = title,
                    notes = notes,
                    dateKey = dateKey,
                    startMinute = startMinute.toLong(),
                    durationMinutes = durationMinutes.toLong(),
                    category = category,
                    priority = priority,
                    completed = existingTask.completed,
                    reminderOption = reminderOption,
                    tags = tags
                )
            }
            result.onSuccess {
                _selectedDateKey.value = dateKey
                val msg = if (existingTask == null) "Task scheduled" else "Task updated"
                _feedbackEvents.tryEmit(TaskFeedbackEvent(msg))
            }.onFailure { err ->
                _feedbackEvents.tryEmit(TaskFeedbackEvent(err.localizedMessage ?: "Could not save task"))
            }
        }
    }

    fun toggleTaskCompletion(task: ScheduleTask) {
        viewModelScope.launch {
            repository.toggleTaskCompletion(
                userId = currentUserId,
                taskId = task.id,
                completed = !task.completed
            ).onFailure { err ->
                _feedbackEvents.tryEmit(TaskFeedbackEvent(err.localizedMessage ?: "Failed to update task"))
            }
        }
    }

    fun completeTaskById(taskId: String, title: String) {
        viewModelScope.launch {
            repository.toggleTaskCompletion(currentUserId, taskId, true)
                .onSuccess {
                    _feedbackEvents.tryEmit(TaskFeedbackEvent("Completed \"$title\""))
                }
                .onFailure { err ->
                    _feedbackEvents.tryEmit(TaskFeedbackEvent(err.localizedMessage ?: "Failed to complete task"))
                }
        }
    }

    fun deleteTask(task: ScheduleTask) {
        viewModelScope.launch {
            reminderScheduler.cancelTask(task.id)
            repository.deleteTask(currentUserId, task.id)
                .onSuccess {
                    _lastDeletedTask.value = task
                    _feedbackEvents.tryEmit(
                        TaskFeedbackEvent(
                            message = "Deleted \"${task.title}\"",
                            canUndoDelete = true
                        )
                    )
                }
                .onFailure { err ->
                    _feedbackEvents.tryEmit(TaskFeedbackEvent(err.localizedMessage ?: "Failed to delete task"))
                }
        }
    }

    fun undoDeleteTask() {
        val deleted = _lastDeletedTask.value ?: return
        _lastDeletedTask.value = null
        viewModelScope.launch {
            repository.restoreTask(currentUserId, deleted)
                .onSuccess {
                    _feedbackEvents.tryEmit(TaskFeedbackEvent("Restored \"${deleted.title}\""))
                }
                .onFailure { err ->
                    _feedbackEvents.tryEmit(TaskFeedbackEvent(err.localizedMessage ?: "Could not restore task"))
                }
        }
    }

    fun duplicateTask(task: ScheduleTask) {
        val nextStart = (task.startMinute + task.durationMinutes).coerceAtMost(1380L)
        viewModelScope.launch {
            repository.addTask(
                userId = currentUserId,
                title = "${task.title} (Copy)".take(120),
                notes = task.notes,
                dateKey = task.dateKey,
                startMinute = nextStart,
                durationMinutes = task.durationMinutes,
                category = task.categoryEnum(),
                priority = task.priorityEnum(),
                reminderOption = task.reminderEnum(),
                tags = task.tags
            ).onSuccess {
                _feedbackEvents.tryEmit(TaskFeedbackEvent("Duplicated \"${task.title}\""))
            }.onFailure { err ->
                _feedbackEvents.tryEmit(TaskFeedbackEvent(err.localizedMessage ?: "Could not duplicate task"))
            }
        }
    }

    fun rescheduleTaskToToday(task: ScheduleTask) {
        val today = DateUtils.todayKey()
        if (task.dateKey == today) return
        viewModelScope.launch {
            repository.updateTask(
                userId = currentUserId,
                taskId = task.id,
                title = task.title,
                notes = task.notes,
                dateKey = today,
                startMinute = task.startMinute,
                durationMinutes = task.durationMinutes,
                category = task.categoryEnum(),
                priority = task.priorityEnum(),
                completed = false,
                reminderOption = task.reminderEnum(),
                tags = task.tags
            ).onSuccess {
                _selectedDateKey.value = today
                _feedbackEvents.tryEmit(TaskFeedbackEvent("Moved \"${task.title}\" to Today"))
            }.onFailure { err ->
                _feedbackEvents.tryEmit(TaskFeedbackEvent(err.localizedMessage ?: "Could not reschedule task"))
            }
        }
    }

    fun rescheduleTaskToTomorrow(task: ScheduleTask) {
        val targetDate = DateUtils.offsetDateKey(DateUtils.todayKey(), 1)
        if (task.dateKey == targetDate) return
        viewModelScope.launch {
            repository.updateTask(
                userId = currentUserId,
                taskId = task.id,
                title = task.title,
                notes = task.notes,
                dateKey = targetDate,
                startMinute = task.startMinute,
                durationMinutes = task.durationMinutes,
                category = task.categoryEnum(),
                priority = task.priorityEnum(),
                completed = false,
                reminderOption = task.reminderEnum(),
                tags = task.tags
            ).onSuccess {
                _feedbackEvents.tryEmit(TaskFeedbackEvent("Deferred \"${task.title}\" to Tomorrow"))
            }.onFailure { err ->
                _feedbackEvents.tryEmit(TaskFeedbackEvent(err.localizedMessage ?: "Could not move task"))
            }
        }
    }

    fun rescheduleAllOverdueToToday() {
        val today = DateUtils.todayKey()
        val overdueIds = currentTasksSnapshot.value
            .filter { !it.completed && it.dateKey < today }
            .map { it.id }
        if (overdueIds.isEmpty()) return

        viewModelScope.launch {
            repository.rescheduleTasksToDate(currentUserId, overdueIds, today)
                .onSuccess { count ->
                    _selectedDateKey.value = today
                    _feedbackEvents.tryEmit(
                        TaskFeedbackEvent("Moved $count overdue ${if (count == 1) "task" else "tasks"} to Today")
                    )
                }
                .onFailure { err ->
                    _feedbackEvents.tryEmit(TaskFeedbackEvent(err.localizedMessage ?: "Could not reschedule overdue tasks"))
                }
        }
    }

    fun clearLocalReminders() {
        reminderScheduler.cancelAllTracked()
    }

    private data class FilterInputs(
        val dateKey: String,
        val category: TaskCategory?,
        val priority: TaskPriority?,
        val query: String,
        val scopeAllDays: Boolean
    )

    companion object {
        private const val TAG = "TaskVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L

        fun matchesTaskSearch(task: ScheduleTask, rawQuery: String): Boolean {
            val trimmed = rawQuery.trim()
            if (trimmed.isEmpty()) return true
            val tagNeedle = trimmed.removePrefix("#")
            if (tagNeedle.isEmpty()) return task.tags.isNotEmpty()
            return task.title.contains(trimmed, ignoreCase = true) ||
                task.notes.contains(trimmed, ignoreCase = true) ||
                task.tags.any { tag -> tag.contains(tagNeedle, ignoreCase = true) } ||
                task.categoryEnum().displayName.contains(tagNeedle, ignoreCase = true) ||
                task.priorityEnum().displayName.contains(tagNeedle, ignoreCase = true)
        }
    }
}
