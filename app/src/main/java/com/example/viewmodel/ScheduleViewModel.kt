package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ScheduleRepository
import com.example.model.DailyHabit
import com.example.model.HabitTimeOfDay
import com.example.model.ReminderOption
import com.example.model.ScheduleTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.notifications.ReminderScheduler
import com.example.util.DateUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DayScheduleUiState(
    val selectedDateKey: String = DateUtils.todayKey(),
    val selectedCategory: TaskCategory? = null,
    val selectedPriority: TaskPriority? = null,
    val searchQuery: String = "",
    val dayTasks: List<ScheduleTask> = emptyList(),
    val allDayTaskCount: Int = 0,
    val completedDayTaskCount: Int = 0,
    val taskCountsByDate: Map<String, Int> = emptyMap(),
    val nextReminderTask: ScheduleTask? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

data class FocusTimerState(
    val taskId: String,
    val taskTitle: String,
    val category: TaskCategory,
    val remainingSeconds: Int,
    val totalSeconds: Int,
    val isRunning: Boolean
)

data class HabitsDashboardUiState(
    val habits: List<DailyHabit> = emptyList(),
    val selectedTimeFilter: HabitTimeOfDay? = null,
    val todayKey: String = DateUtils.todayKey(),
    val last7DaysKeys: List<String> = DateUtils.lastNDaysKeys(7),
    val completedTodayCount: Int = 0,
    val totalHabitsCount: Int = 0,
    val bestActiveStreak: Int = 0,
    val weeklyCheckInsCount: Int = 0,
    val dailyCompletionCounts: List<Int> = List(7) { 0 },
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

data class DailyProductivityPoint(
    val dateKey: String,
    val shortLabel: String,
    val displayDate: String,
    val completedTasks: Int,
    val totalTasks: Int,
    val completedHabits: Int,
    val totalHabits: Int,
    val completedMinutes: Int
) {
    val totalCompleted: Int get() = completedTasks + completedHabits
}

data class CategoryBreakdownItem(
    val category: TaskCategory,
    val completedCount: Int,
    val fraction: Float
)

data class PriorityCompletionStat(
    val priority: TaskPriority,
    val completedCount: Int,
    val totalCount: Int
)

data class ProductivitySummaryUiState(
    val dailyPoints: List<DailyProductivityPoint> = emptyList(),
    val totalCompletedTasks: Int = 0,
    val totalScheduledTasks: Int = 0,
    val totalCompletedHabits: Int = 0,
    val totalPossibleHabits: Int = 0,
    val totalFocusMinutes: Int = 0,
    val bestActiveStreak: Int = 0,
    val mostProductiveDayLabel: String = "—",
    val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val priorityStats: List<PriorityCompletionStat> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

class ScheduleViewModel(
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

    private val _selectedHabitTimeFilter = MutableStateFlow<HabitTimeOfDay?>(null)
    val selectedHabitTimeFilter: StateFlow<HabitTimeOfDay?> = _selectedHabitTimeFilter.asStateFlow()

    private val _focusTimerState = MutableStateFlow<FocusTimerState?>(null)
    val focusTimerState: StateFlow<FocusTimerState?> = _focusTimerState.asStateFlow()

    private var focusTickerJob: Job? = null

    private val _feedbackEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val feedbackEvents: SharedFlow<String> = _feedbackEvents.asSharedFlow()

    private val tasksState: StateFlow<UiState<List<ScheduleTask>>> =
        repository.observeTasks(currentUserId)
            .onEach { tasks -> reminderScheduler.syncTasks(tasks) }
            .map<List<ScheduleTask>, UiState<List<ScheduleTask>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing tasks", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load schedule"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val habitsState: StateFlow<UiState<List<DailyHabit>>> =
        repository.observeHabits(currentUserId)
            .map<List<DailyHabit>, UiState<List<DailyHabit>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing habits", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load habits"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val dayScheduleState: StateFlow<DayScheduleUiState> = combine(
        tasksState,
        _selectedDateKey,
        _selectedCategoryFilter,
        _selectedPriorityFilter,
        _searchQuery
    ) { state, dateKey, categoryFilter, priorityFilter, query ->
        when (state) {
            is UiState.Loading -> DayScheduleUiState(
                selectedDateKey = dateKey,
                selectedCategory = categoryFilter,
                selectedPriority = priorityFilter,
                searchQuery = query,
                isLoading = true
            )
            is UiState.Error -> DayScheduleUiState(
                selectedDateKey = dateKey,
                selectedCategory = categoryFilter,
                selectedPriority = priorityFilter,
                searchQuery = query,
                isLoading = false,
                errorMessage = state.message
            )
            is UiState.Success -> {
                val allTasks = state.data
                val countsByDate = allTasks
                    .filter { !it.completed }
                    .groupingBy { it.dateKey }
                    .eachCount()

                val tasksForDay = allTasks
                    .filter { it.dateKey == dateKey }
                    .sortedWith(
                        compareBy<ScheduleTask> { it.startMinute }
                            .thenBy { it.priorityEnum().sortOrder }
                    )

                val trimmedQuery = query.trim()
                val filteredTasks = tasksForDay.filter { task ->
                    val matchesCat = categoryFilter == null || task.categoryEnum() == categoryFilter
                    val matchesPri = priorityFilter == null || task.priorityEnum() == priorityFilter
                    val matchesQuery = trimmedQuery.isEmpty() ||
                        task.title.contains(trimmedQuery, ignoreCase = true) ||
                        task.notes.contains(trimmedQuery, ignoreCase = true)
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

                DayScheduleUiState(
                    selectedDateKey = dateKey,
                    selectedCategory = categoryFilter,
                    selectedPriority = priorityFilter,
                    searchQuery = query,
                    dayTasks = filteredTasks,
                    allDayTaskCount = tasksForDay.size,
                    completedDayTaskCount = tasksForDay.count { it.completed },
                    taskCountsByDate = countsByDate,
                    nextReminderTask = nextReminder,
                    isLoading = false
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DayScheduleUiState()
    )

    val habitsDashboardState: StateFlow<HabitsDashboardUiState> = combine(
        habitsState,
        _selectedHabitTimeFilter
    ) { state, timeFilter ->
        val today = DateUtils.todayKey()
        val last7Days = DateUtils.lastNDaysKeys(7, today)
        when (state) {
            is UiState.Loading -> HabitsDashboardUiState(
                selectedTimeFilter = timeFilter,
                todayKey = today,
                last7DaysKeys = last7Days,
                isLoading = true
            )
            is UiState.Error -> HabitsDashboardUiState(
                selectedTimeFilter = timeFilter,
                todayKey = today,
                last7DaysKeys = last7Days,
                isLoading = false,
                errorMessage = state.message
            )
            is UiState.Success -> {
                val allHabits = state.data.sortedWith(
                    compareBy<DailyHabit> { it.isCompletedOn(today) }
                        .thenBy { it.preferredTimeEnum().ordinal }
                        .thenBy { it.title.lowercase() }
                )
                val visibleHabits = if (timeFilter == null) {
                    allHabits
                } else {
                    allHabits.filter { it.preferredTimeEnum() == timeFilter }
                }
                val completedToday = allHabits.count { it.isCompletedOn(today) }
                val bestStreak = allHabits.maxOfOrNull { it.currentStreak(today) } ?: 0
                val dailyCounts = last7Days.map { dayKey ->
                    allHabits.count { habit -> dayKey in habit.completedDates }
                }
                HabitsDashboardUiState(
                    habits = visibleHabits,
                    selectedTimeFilter = timeFilter,
                    todayKey = today,
                    last7DaysKeys = last7Days,
                    completedTodayCount = completedToday,
                    totalHabitsCount = allHabits.size,
                    bestActiveStreak = bestStreak,
                    weeklyCheckInsCount = dailyCounts.sum(),
                    dailyCompletionCounts = dailyCounts,
                    isLoading = false
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = HabitsDashboardUiState()
    )

    val summaryState: StateFlow<ProductivitySummaryUiState> = combine(
        tasksState,
        habitsState
    ) { tasksUi, habitsUi ->
        when {
            tasksUi is UiState.Loading || habitsUi is UiState.Loading ->
                ProductivitySummaryUiState(isLoading = true)
            tasksUi is UiState.Error ->
                ProductivitySummaryUiState(isLoading = false, errorMessage = tasksUi.message)
            habitsUi is UiState.Error ->
                ProductivitySummaryUiState(isLoading = false, errorMessage = habitsUi.message)
            tasksUi is UiState.Success && habitsUi is UiState.Success ->
                buildProductivitySummary(
                    tasks = tasksUi.data,
                    habits = habitsUi.data,
                    todayKey = DateUtils.todayKey()
                )
            else -> ProductivitySummaryUiState(isLoading = false)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = ProductivitySummaryUiState()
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

    fun selectHabitTimeFilter(slot: HabitTimeOfDay?) {
        _selectedHabitTimeFilter.value = if (_selectedHabitTimeFilter.value == slot) null else slot
    }

    fun startFocusTimer(task: ScheduleTask) {
        val totalSecs = (task.durationMinutes.toInt().coerceIn(5, 180)) * 60
        _focusTimerState.value = FocusTimerState(
            taskId = task.id,
            taskTitle = task.title,
            category = task.categoryEnum(),
            remainingSeconds = totalSecs,
            totalSeconds = totalSecs,
            isRunning = true
        )
        launchFocusTicker()
    }

    fun toggleFocusPause() {
        val current = _focusTimerState.value ?: return
        val nextRunning = !current.isRunning
        _focusTimerState.value = current.copy(isRunning = nextRunning)
        if (nextRunning) {
            launchFocusTicker()
        } else {
            focusTickerJob?.cancel()
        }
    }

    fun addFiveMinutesToFocus() {
        val current = _focusTimerState.value ?: return
        _focusTimerState.value = current.copy(
            remainingSeconds = current.remainingSeconds + 300,
            totalSeconds = current.totalSeconds + 300
        )
    }

    fun stopFocusTimer() {
        focusTickerJob?.cancel()
        _focusTimerState.value = null
    }

    fun completeFocusedTask() {
        val current = _focusTimerState.value ?: return
        stopFocusTimer()
        viewModelScope.launch {
            repository.toggleTaskCompletion(currentUserId, current.taskId, true)
                .onSuccess { _feedbackEvents.tryEmit("Completed \"${current.taskTitle}\"") }
                .onFailure { err ->
                    _feedbackEvents.tryEmit(err.localizedMessage ?: "Failed to complete task")
                }
        }
    }

    private fun launchFocusTicker() {
        focusTickerJob?.cancel()
        focusTickerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val current = _focusTimerState.value ?: break
                if (!current.isRunning) break
                if (current.remainingSeconds <= 1) {
                    _focusTimerState.value = current.copy(remainingSeconds = 0, isRunning = false)
                    _feedbackEvents.tryEmit("Focus block complete for \"${current.taskTitle}\"!")
                    break
                } else {
                    _focusTimerState.value = current.copy(remainingSeconds = current.remainingSeconds - 1)
                }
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
                reminderOption = task.reminderEnum()
            ).onSuccess {
                _selectedDateKey.value = today
                _feedbackEvents.tryEmit("Moved \"${task.title}\" to Today")
            }.onFailure { err ->
                _feedbackEvents.tryEmit(err.localizedMessage ?: "Could not reschedule task")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        focusTickerJob?.cancel()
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
        reminderOption: ReminderOption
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
                    reminderOption = reminderOption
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
                    reminderOption = reminderOption
                )
            }
            result.onSuccess {
                _selectedDateKey.value = dateKey
                val msg = if (existingTask == null) "Task scheduled" else "Task updated"
                _feedbackEvents.tryEmit(msg)
            }.onFailure { err ->
                _feedbackEvents.tryEmit(err.localizedMessage ?: "Could not save task")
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
                _feedbackEvents.tryEmit(err.localizedMessage ?: "Failed to update task")
            }
        }
    }

    fun deleteTask(task: ScheduleTask) {
        viewModelScope.launch {
            reminderScheduler.cancelTask(task.id)
            repository.deleteTask(currentUserId, task.id)
                .onSuccess { _feedbackEvents.tryEmit("Task deleted") }
                .onFailure { err ->
                    _feedbackEvents.tryEmit(err.localizedMessage ?: "Failed to delete task")
                }
        }
    }

    fun saveHabit(
        existingHabit: DailyHabit?,
        title: String,
        category: TaskCategory,
        preferredTime: HabitTimeOfDay
    ) {
        viewModelScope.launch {
            val result = if (existingHabit == null) {
                repository.addHabit(
                    userId = currentUserId,
                    title = title,
                    category = category,
                    preferredTime = preferredTime
                ).map { Unit }
            } else {
                repository.updateHabit(
                    userId = currentUserId,
                    habitId = existingHabit.id,
                    title = title,
                    category = category,
                    preferredTime = preferredTime
                )
            }
            result.onSuccess {
                val msg = if (existingHabit == null) "Habit created" else "Habit updated"
                _feedbackEvents.tryEmit(msg)
            }.onFailure { err ->
                _feedbackEvents.tryEmit(err.localizedMessage ?: "Could not save habit")
            }
        }
    }

    fun toggleHabitOnDate(habit: DailyHabit, dateKey: String = DateUtils.todayKey()) {
        viewModelScope.launch {
            repository.toggleHabitDate(
                userId = currentUserId,
                habit = habit,
                dateKey = dateKey
            ).onFailure { err ->
                _feedbackEvents.tryEmit(err.localizedMessage ?: "Failed to update habit")
            }
        }
    }

    fun deleteHabit(habit: DailyHabit) {
        viewModelScope.launch {
            repository.deleteHabit(currentUserId, habit.id)
                .onSuccess { _feedbackEvents.tryEmit("Habit deleted") }
                .onFailure { err ->
                    _feedbackEvents.tryEmit(err.localizedMessage ?: "Failed to delete habit")
                }
        }
    }

    fun clearLocalReminders() {
        reminderScheduler.cancelAllTracked()
    }

    companion object {
        private const val TAG = "ScheduleVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L

        fun buildProductivitySummary(
            tasks: List<ScheduleTask>,
            habits: List<DailyHabit>,
            todayKey: String = DateUtils.todayKey()
        ): ProductivitySummaryUiState {
            val last7Days = DateUtils.lastNDaysKeys(7, todayKey)
            val weekSet = last7Days.toHashSet()

            val dailyPoints = last7Days.map { dayKey ->
                val dayTasks = tasks.filter { it.dateKey == dayKey }
                val completedTasks = dayTasks.count { it.completed }
                val completedMinutes = dayTasks.filter { it.completed }.sumOf { it.durationMinutes.toInt() }
                val completedHabits = habits.count { dayKey in it.completedDates }
                val shortLabel = if (dayKey == todayKey) "Today" else DateUtils.formatShortDayLabel(dayKey)
                val displayDate = if (dayKey == todayKey) "Today" else DateUtils.formatShortMonthDay(dayKey)

                DailyProductivityPoint(
                    dateKey = dayKey,
                    shortLabel = shortLabel,
                    displayDate = displayDate,
                    completedTasks = completedTasks,
                    totalTasks = dayTasks.size,
                    completedHabits = completedHabits,
                    totalHabits = habits.size,
                    completedMinutes = completedMinutes
                )
            }

            val weekTasks = tasks.filter { it.dateKey in weekSet }
            val completedWeekTasks = weekTasks.filter { it.completed }
            val totalCompletedTasks = completedWeekTasks.size
            val totalScheduledTasks = weekTasks.size
            val totalCompletedHabits = dailyPoints.sumOf { it.completedHabits }
            val totalPossibleHabits = habits.size * 7
            val totalFocusMinutes = dailyPoints.sumOf { it.completedMinutes }
            val bestActiveStreak = habits.maxOfOrNull { it.currentStreak(todayKey) } ?: 0

            val bestDay = dailyPoints.maxByOrNull { it.totalCompleted }
            val mostProductiveDayLabel = if (bestDay != null && bestDay.totalCompleted > 0) {
                "${bestDay.displayDate} (${bestDay.totalCompleted})"
            } else {
                "—"
            }

            // Category breakdown combining completed tasks + completed habit check-ins in the last 7 days
            val categoryCounts = mutableMapOf<TaskCategory, Int>()
            completedWeekTasks.forEach { task ->
                val cat = task.categoryEnum()
                categoryCounts[cat] = (categoryCounts[cat] ?: 0) + 1
            }
            habits.forEach { habit ->
                val checkInsInWeek = habit.completedDates.count { it in weekSet }
                if (checkInsInWeek > 0) {
                    val cat = habit.categoryEnum()
                    categoryCounts[cat] = (categoryCounts[cat] ?: 0) + checkInsInWeek
                }
            }
            val totalCategoryHits = categoryCounts.values.sum().coerceAtLeast(1)
            val categoryBreakdown = TaskCategory.entries
                .map { cat ->
                    val count = categoryCounts[cat] ?: 0
                    CategoryBreakdownItem(
                        category = cat,
                        completedCount = count,
                        fraction = count.toFloat() / totalCategoryHits.toFloat()
                    )
                }
                .filter { it.completedCount > 0 }
                .sortedByDescending { it.completedCount }

            val priorityStats = TaskPriority.entries.map { priority ->
                val matching = weekTasks.filter { it.priorityEnum() == priority }
                PriorityCompletionStat(
                    priority = priority,
                    completedCount = matching.count { it.completed },
                    totalCount = matching.size
                )
            }

            return ProductivitySummaryUiState(
                dailyPoints = dailyPoints,
                totalCompletedTasks = totalCompletedTasks,
                totalScheduledTasks = totalScheduledTasks,
                totalCompletedHabits = totalCompletedHabits,
                totalPossibleHabits = totalPossibleHabits,
                totalFocusMinutes = totalFocusMinutes,
                bestActiveStreak = bestActiveStreak,
                mostProductiveDayLabel = mostProductiveDayLabel,
                categoryBreakdown = categoryBreakdown,
                priorityStats = priorityStats,
                isLoading = false
            )
        }
    }
}
