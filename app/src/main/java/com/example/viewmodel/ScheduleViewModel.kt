package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ScheduleRepository
import com.example.model.DailyHabit
import com.example.model.HabitTimeOfDay
import com.example.model.ReminderOption
import com.example.model.RewardCelebrationEvent
import com.example.model.RewardEngine
import com.example.model.RewardSummary
import com.example.model.ScheduleTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.notifications.ReminderScheduler
import com.example.util.DateUtils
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
    val searchScopeAllDays: Boolean = true,
    val isGlobalSearchActive: Boolean = false,
    val availableTags: List<String> = emptyList(),
    val dayTasks: List<ScheduleTask> = emptyList(),
    val allDayTaskCount: Int = 0,
    val completedDayTaskCount: Int = 0,
    val overduePendingCount: Int = 0,
    val taskCountsByDate: Map<String, Int> = emptyMap(),
    val nextReminderTask: ScheduleTask? = null,
    val nextFreeSlot: Pair<Int, Int>? = null,
    val recentCompletedTasks: List<ScheduleTask> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

data class FocusTimerState(
    val taskId: String?,
    val taskTitle: String,
    val category: TaskCategory,
    val modeLabel: String = "Deep Focus",
    val intention: String = "",
    val remainingSeconds: Int,
    val totalSeconds: Int,
    val isRunning: Boolean,
    val isBreak: Boolean = false
)

data class FocusModeDashboardState(
    val selectedDurationMinutes: Int = 25,
    val selectedModeLabel: String = "Pomodoro",
    val isBreakMode: Boolean = false,
    val sessionIntention: String = "",
    val linkedTaskId: String? = null,
    val soundChimeEnabled: Boolean = true,
    val dailyGoalMinutes: Int = 90,
    val completedSessionsToday: Int = 0,
    val focusedMinutesToday: Int = 0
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

    private val _searchScopeAllDays = MutableStateFlow(true)
    val searchScopeAllDays: StateFlow<Boolean> = _searchScopeAllDays.asStateFlow()

    private val _selectedHabitTimeFilter = MutableStateFlow<HabitTimeOfDay?>(null)
    val selectedHabitTimeFilter: StateFlow<HabitTimeOfDay?> = _selectedHabitTimeFilter.asStateFlow()

    private val _focusTimerState = MutableStateFlow<FocusTimerState?>(null)
    val focusTimerState: StateFlow<FocusTimerState?> = _focusTimerState.asStateFlow()

    private val _focusDashboardState = MutableStateFlow(FocusModeDashboardState())
    val focusDashboardState: StateFlow<FocusModeDashboardState> = _focusDashboardState.asStateFlow()

    private var focusTickerJob: Job? = null
    private var celebrationDismissJob: Job? = null
    private var lastKnownRewards: RewardSummary? = null

    private val _activeCelebration = MutableStateFlow<RewardCelebrationEvent?>(null)
    val activeCelebration: StateFlow<RewardCelebrationEvent?> = _activeCelebration.asStateFlow()

    private val _feedbackEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val feedbackEvents: SharedFlow<String> = _feedbackEvents.asSharedFlow()

    private val _focusCompletionChimes = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val focusCompletionChimes: SharedFlow<Unit> = _focusCompletionChimes.asSharedFlow()

    private val tasksState: StateFlow<UiState<List<ScheduleTask>>> =
        repository.observeTasks(currentUserId)
            .onEach { tasks -> reminderScheduler.syncTasks(tasks) }
            .map<List<ScheduleTask>, UiState<List<ScheduleTask>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing tasks", error)
                emit(UiState.Error(error.localizedMessage ?: "Failed to load schedule"))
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
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing habits", error)
                emit(UiState.Error(error.localizedMessage ?: "Failed to load habits"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val currentTasksSnapshot: StateFlow<List<ScheduleTask>> = tasksState
        .map { (it as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val currentHabitsSnapshot: StateFlow<List<DailyHabit>> = habitsState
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
                val countsByDate = allTasks
                    .filter { !it.completed }
                    .groupingBy { it.dateKey }
                    .eachCount()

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

                val todayKey = DateUtils.todayKey()
                val searchStart = if (dateKey == todayKey) {
                    val cal = java.util.Calendar.getInstance()
                    val nowMin = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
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

    val rewardSummary: StateFlow<RewardSummary> = combine(
        tasksState,
        habitsState
    ) { tasksUi, habitsUi ->
        val tasks = (tasksUi as? UiState.Success)?.data
        val habits = (habitsUi as? UiState.Success)?.data
        if (tasks != null && habits != null) {
            RewardEngine.calculateRewards(tasks, habits, DateUtils.todayKey())
        } else {
            null
        }
    }
        .onEach { next ->
            if (next != null) {
                val prev = lastKnownRewards
                lastKnownRewards = next
                if (prev != null && next.totalPoints > prev.totalPoints) {
                    val delta = next.totalPoints - prev.totalPoints
                    val newlyUnlockedBadge = next.badges.firstOrNull { badge ->
                        badge.unlocked && prev.badges.none { it.id == badge.id && it.unlocked }
                    }
                    val event = when {
                        next.level > prev.level -> RewardCelebrationEvent(
                            pointsDelta = delta,
                            headline = "Level Up! Lv.${next.level} ${next.levelTitle}",
                            subtitle = newlyUnlockedBadge?.let {
                                "Unlocked ${it.title} & reached ${next.totalPoints} pts!"
                            } ?: "You hit ${next.totalPoints} Flow Points!",
                            isMilestone = true
                        )
                        newlyUnlockedBadge != null -> RewardCelebrationEvent(
                            pointsDelta = delta,
                            headline = "Badge: ${newlyUnlockedBadge.title}!",
                            subtitle = newlyUnlockedBadge.description,
                            isMilestone = true
                        )
                        next.exceededGoalDaysCount > prev.exceededGoalDaysCount -> RewardCelebrationEvent(
                            pointsDelta = delta,
                            headline = "Goal Exceeded!",
                            subtitle = "Momentum surge bonus awarded for 4+ tasks in a day!",
                            isMilestone = true
                        )
                        next.dailySweepDaysCount > prev.dailySweepDaysCount -> RewardCelebrationEvent(
                            pointsDelta = delta,
                            headline = "Daily Sweep Bonus!",
                            subtitle = "Every task finished today (+50 bonus pts)!",
                            isMilestone = true
                        )
                        else -> RewardCelebrationEvent(
                            pointsDelta = delta,
                            headline = "Great Momentum!",
                            subtitle = "${next.pointsToNextLevel} pts away from Level ${next.level + 1}",
                            isMilestone = false
                        )
                    }
                    triggerCelebration(event)
                }
            }
        }
        .map { it ?: RewardSummary() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = RewardSummary()
        )

    private fun triggerCelebration(event: RewardCelebrationEvent) {
        celebrationDismissJob?.cancel()
        _activeCelebration.value = event
        celebrationDismissJob = viewModelScope.launch {
            delay(3800L)
            _activeCelebration.value = null
        }
    }

    fun dismissCelebration() {
        celebrationDismissJob?.cancel()
        _activeCelebration.value = null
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

    fun selectHabitTimeFilter(slot: HabitTimeOfDay?) {
        _selectedHabitTimeFilter.value = if (_selectedHabitTimeFilter.value == slot) null else slot
    }

    fun selectFocusPreset(minutes: Int, label: String, isBreak: Boolean = false) {
        _focusDashboardState.value = _focusDashboardState.value.copy(
            selectedDurationMinutes = minutes.coerceIn(5, 120),
            selectedModeLabel = label,
            isBreakMode = isBreak
        )
    }

    fun updateFocusIntention(intention: String) {
        _focusDashboardState.value = _focusDashboardState.value.copy(
            sessionIntention = intention.take(100)
        )
    }

    fun selectFocusLinkedTask(task: ScheduleTask?) {
        _focusDashboardState.value = _focusDashboardState.value.copy(
            linkedTaskId = task?.id,
            selectedDurationMinutes = task?.durationMinutes?.toInt()?.coerceIn(5, 120)
                ?: _focusDashboardState.value.selectedDurationMinutes
        )
    }

    fun toggleFocusSoundChime() {
        val current = _focusDashboardState.value
        _focusDashboardState.value = current.copy(soundChimeEnabled = !current.soundChimeEnabled)
    }

    fun updateDailyFocusGoalMinutes(minutes: Int) {
        _focusDashboardState.value = _focusDashboardState.value.copy(
            dailyGoalMinutes = minutes.coerceIn(30, 240)
        )
    }

    fun startFocusSession(task: ScheduleTask? = null) {
        val dash = _focusDashboardState.value
        val resolvedTask = task ?: dash.linkedTaskId?.let { id ->
            currentTasksSnapshot.value.firstOrNull { it.id == id }
        }
        val durationMins = when {
            task != null -> task.durationMinutes.toInt().coerceIn(5, 180)
            else -> dash.selectedDurationMinutes.coerceIn(5, 120)
        }
        val totalSecs = durationMins * 60
        _focusTimerState.value = FocusTimerState(
            taskId = resolvedTask?.id,
            taskTitle = resolvedTask?.title ?: dash.selectedModeLabel,
            category = resolvedTask?.categoryEnum() ?: TaskCategory.WORK,
            modeLabel = if (resolvedTask != null) "Task Focus" else dash.selectedModeLabel,
            intention = dash.sessionIntention.trim(),
            remainingSeconds = totalSecs,
            totalSeconds = totalSecs,
            isRunning = true,
            isBreak = resolvedTask == null && dash.isBreakMode
        )
        launchFocusTicker()
    }

    fun startFocusTimer(task: ScheduleTask) {
        startFocusSession(task)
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

    fun completeFocusSession(markTaskDone: Boolean = true) {
        val current = _focusTimerState.value ?: return
        val elapsedMinutes = ((current.totalSeconds - current.remainingSeconds) / 60)
            .coerceAtLeast(if (current.remainingSeconds == 0) current.totalSeconds / 60 else 1)
        stopFocusTimer()

        if (!current.isBreak) {
            val dash = _focusDashboardState.value
            _focusDashboardState.value = dash.copy(
                completedSessionsToday = dash.completedSessionsToday + 1,
                focusedMinutesToday = dash.focusedMinutesToday + elapsedMinutes
            )
        }

        val taskId = current.taskId
        if (markTaskDone && taskId != null) {
            viewModelScope.launch {
                repository.toggleTaskCompletion(currentUserId, taskId, true)
                    .onSuccess { _feedbackEvents.tryEmit("Completed \"${current.taskTitle}\" (+${elapsedMinutes}m focus)") }
                    .onFailure { err ->
                        _feedbackEvents.tryEmit(err.localizedMessage ?: "Failed to complete task")
                    }
            }
        } else {
            _feedbackEvents.tryEmit("Focus session logged (+${elapsedMinutes}m)")
        }
    }

    fun completeFocusedTask() {
        completeFocusSession(markTaskDone = true)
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
                    val completedMins = (current.totalSeconds / 60).coerceAtLeast(1)
                    if (!current.isBreak) {
                        val dash = _focusDashboardState.value
                        _focusDashboardState.value = dash.copy(
                            completedSessionsToday = dash.completedSessionsToday + 1,
                            focusedMinutesToday = dash.focusedMinutesToday + completedMins
                        )
                    }
                    if (_focusDashboardState.value.soundChimeEnabled) {
                        _focusCompletionChimes.tryEmit(Unit)
                    }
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
                reminderOption = task.reminderEnum(),
                tags = task.tags
            ).onSuccess {
                _selectedDateKey.value = today
                _feedbackEvents.tryEmit("Moved \"${task.title}\" to Today")
            }.onFailure { err ->
                _feedbackEvents.tryEmit(err.localizedMessage ?: "Could not reschedule task")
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
                _feedbackEvents.tryEmit("Deferred \"${task.title}\" to Tomorrow")
            }.onFailure { err ->
                _feedbackEvents.tryEmit(err.localizedMessage ?: "Could not move task")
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
                _feedbackEvents.tryEmit("Duplicated \"${task.title}\"")
            }.onFailure { err ->
                _feedbackEvents.tryEmit(err.localizedMessage ?: "Could not duplicate task")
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

    private data class FilterInputs(
        val dateKey: String,
        val category: TaskCategory?,
        val priority: TaskPriority?,
        val query: String,
        val scopeAllDays: Boolean
    )

    companion object {
        private const val TAG = "ScheduleVM"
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
