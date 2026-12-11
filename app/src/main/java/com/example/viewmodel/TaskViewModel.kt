package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ScheduleRepository
import com.example.model.ReminderOption
import com.example.model.ScheduleTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.model.TaskRecurrence
import com.example.notifications.ReminderScheduler
import com.example.util.DateUtils
import com.example.util.QuickAddParser
import com.example.data.BackupCodec
import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    val canUndoDelete: Boolean = false,
    /** Optional undo for non-delete actions (complete, snooze, defer). */
    val undo: (() -> Unit)? = null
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

                val overduePendingCount = allTasks.count { !it.completed && it.dateKey < todayKey && !it.isRecurring }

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

    init {
        // Create upcoming occurrences of recurring tasks (no-op when already filled).
        viewModelScope.launch { repository.extendRecurringSeries(currentUserId) }
    }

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
        tags: List<String> = emptyList(),
        recurrence: TaskRecurrence = existingTask?.recurrenceEnum() ?: TaskRecurrence.NONE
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
                    tags = tags,
                    recurrence = recurrence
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
                ).mapCatching {
                    if (recurrence != existingTask.recurrenceEnum() || (recurrence != TaskRecurrence.NONE && !existingTask.isRecurring)) {
                        repository.setTaskRecurrence(currentUserId, existingTask.id, recurrence).getOrThrow()
                    }
                }
            }
            result.onSuccess {
                _selectedDateKey.value = dateKey
                val repeatNote = if (existingTask == null && recurrence != TaskRecurrence.NONE) " · repeats ${recurrence.displayName.lowercase()}" else ""
                val msg = if (existingTask == null) "Task scheduled$repeatNote" else "Task updated"
                _feedbackEvents.tryEmit(TaskFeedbackEvent(msg))
            }.onFailure { err ->
                _feedbackEvents.tryEmit(TaskFeedbackEvent(err.localizedMessage ?: "Could not save task"))
            }
        }
    }

    /**
     * Add a task from one line of text (see [QuickAddParser]). Without a time it goes into the next
     * free slot long enough for it. Returns false (and says why) when the text has no title.
     */
    fun quickAdd(text: String): Boolean {
        val today = DateUtils.todayKey()
        val parsed = QuickAddParser.parse(text, today)
        if (parsed == null) {
            _feedbackEvents.tryEmit(TaskFeedbackEvent("Type what the task is, e.g. \"Gym 6pm 45m\""))
            return false
        }
        val duration = parsed.durationMinutes ?: 30
        val start = parsed.startMinute ?: run {
            val searchStart = if (parsed.dateKey == today) {
                val cal = Calendar.getInstance()
                (((cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)) / 15) + 1) * 15
            } else {
                9 * 60
            }
            val occupied = currentTasksSnapshot.value
                .filter { it.dateKey == parsed.dateKey && !it.completed }
                .map { it.startMinute.toInt() to it.durationMinutes.toInt() }
            DateUtils.findNextFreeSlot(occupied, searchStart.coerceAtMost(1380), 1440, duration)?.first
                ?: searchStart.coerceAtMost(1439 - duration.coerceAtMost(1439))
        }
        viewModelScope.launch {
            repository.addTask(
                userId = currentUserId,
                title = parsed.title,
                notes = "",
                dateKey = parsed.dateKey,
                startMinute = start.toLong().coerceIn(0L, 1439L),
                durationMinutes = duration.toLong(),
                category = parsed.category ?: TaskCategory.WORK,
                priority = parsed.priority ?: TaskPriority.MEDIUM,
                reminderOption = ReminderOption.FIFTEEN_MIN,
                tags = parsed.tags,
                recurrence = parsed.recurrence
            ).onSuccess {
                val whenText = "${DateUtils.formatHeaderDate(parsed.dateKey, today).substringBefore(",")} ${DateUtils.formatMinutes(start)}"
                _feedbackEvents.tryEmit(TaskFeedbackEvent("Added \"${parsed.title}\" · $whenText"))
            }.onFailure { err ->
                _feedbackEvents.tryEmit(TaskFeedbackEvent(err.localizedMessage ?: "Could not add task"))
            }
        }
        return true
    }

    /** Complete/reopen with an Undo snackbar (used from Today, swipes and the Up next card). */
    fun toggleTaskWithUndo(task: ScheduleTask) {
        viewModelScope.launch {
            repository.toggleTaskCompletion(currentUserId, task.id, !task.completed)
                .onSuccess {
                    _feedbackEvents.tryEmit(
                        TaskFeedbackEvent(
                            message = if (task.completed) "Reopened \"${task.title}\"" else "Done: ${task.title}",
                            undo = { viewModelScope.launch { repository.toggleTaskCompletion(currentUserId, task.id, task.completed) } }
                        )
                    )
                }
                .onFailure { err -> _feedbackEvents.tryEmit(TaskFeedbackEvent(err.localizedMessage ?: "Failed to update task")) }
        }
    }

    /** Push a task later today by [minutes] (keeps duration; clamps to the end of the day). */
    fun snoozeTask(task: ScheduleTask, minutes: Int = 15) {
        val duration = task.durationMinutes.coerceIn(5L, 1440L)
        val newStart = (task.startMinute + minutes).coerceAtMost(1440L - duration).coerceAtLeast(0L)
        if (newStart == task.startMinute) {
            _feedbackEvents.tryEmit(TaskFeedbackEvent("No room later today. Try moving it to tomorrow."))
            return
        }
        viewModelScope.launch {
            repository.updateTask(
                userId = currentUserId, taskId = task.id, title = task.title, notes = task.notes,
                dateKey = task.dateKey, startMinute = newStart, durationMinutes = duration,
                category = task.categoryEnum(), priority = task.priorityEnum(), completed = task.completed,
                reminderOption = task.reminderEnum(), tags = task.tags
            ).onSuccess {
                _feedbackEvents.tryEmit(
                    TaskFeedbackEvent(
                        message = "Snoozed to ${DateUtils.formatMinutes(newStart.toInt())}",
                        undo = {
                            viewModelScope.launch {
                                repository.updateTask(
                                    userId = currentUserId, taskId = task.id, title = task.title, notes = task.notes,
                                    dateKey = task.dateKey, startMinute = task.startMinute, durationMinutes = duration,
                                    category = task.categoryEnum(), priority = task.priorityEnum(), completed = task.completed,
                                    reminderOption = task.reminderEnum(), tags = task.tags
                                )
                            }
                        }
                    )
                )
            }.onFailure { err -> _feedbackEvents.tryEmit(TaskFeedbackEvent(err.localizedMessage ?: "Could not snooze")) }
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

    /** Delete a recurring task's occurrence and all later ones, and stop the series. */
    fun deleteTaskAndFuture(task: ScheduleTask) {
        viewModelScope.launch {
            repository.deleteTaskAndFutureOccurrences(currentUserId, task)
                .onSuccess { count ->
                    _feedbackEvents.tryEmit(TaskFeedbackEvent("Deleted $count ${if (count == 1) "occurrence" else "occurrences"} of \"${task.title}\""))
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
            .filter { !it.completed && it.dateKey < today && !it.isRecurring } // missed repeats stay as history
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

    /** Write all of this account's tasks and habits to [uri] (from the system file picker). */
    fun exportBackup(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val result = repository.exportBackup(currentUserId).mapCatching { data ->
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(uri, "wt")?.use { it.write(BackupCodec.encode(data).toByteArray()) }
                        ?: error("Couldn't open the file for writing.")
                }
                data
            }
            result.onSuccess { data ->
                _feedbackEvents.tryEmit(TaskFeedbackEvent("Backed up ${data.tasks.size} tasks and ${data.habits.size} habits"))
            }.onFailure { err ->
                _feedbackEvents.tryEmit(TaskFeedbackEvent("Backup failed: ${err.localizedMessage ?: "unknown error"}"))
            }
        }
    }

    /** Read a DayFlow backup from [uri] and merge it into this account. */
    fun importBackup(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val raw = resolver.openInputStream(uri)?.use { stream ->
                        // Backups are small; cap reads so a wrong (huge) file can't exhaust memory.
                        val bytes = stream.readNBytesCompat(MAX_BACKUP_BYTES + 1)
                        require(bytes.size <= MAX_BACKUP_BYTES) { "File is too large to be a DayFlow backup." }
                        String(bytes)
                    } ?: error("Couldn't open the file.")
                    BackupCodec.decode(raw)
                }
            }.mapCatching { data -> repository.importBackup(currentUserId, data).getOrThrow() }
            result.onSuccess { (tasks, habits) ->
                repository.extendRecurringSeries(currentUserId)
                _feedbackEvents.tryEmit(TaskFeedbackEvent("Restored $tasks tasks and $habits habits"))
            }.onFailure { err ->
                _feedbackEvents.tryEmit(TaskFeedbackEvent(err.localizedMessage ?: "Restore failed"))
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
        private const val MAX_BACKUP_BYTES = 8 * 1024 * 1024

        private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            while (out.size() < limit) {
                val n = read(buffer, 0, minOf(buffer.size, limit - out.size()))
                if (n < 0) break
                out.write(buffer, 0, n)
            }
            return out.toByteArray()
        }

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
