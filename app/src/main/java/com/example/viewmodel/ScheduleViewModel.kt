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

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DayScheduleUiState(
    val selectedDateKey: String = DateUtils.todayKey(),
    val selectedCategory: TaskCategory? = null,
    val selectedPriority: TaskPriority? = null,
    val dayTasks: List<ScheduleTask> = emptyList(),
    val allDayTaskCount: Int = 0,
    val completedDayTaskCount: Int = 0,
    val taskCountsByDate: Map<String, Int> = emptyMap(),
    val nextReminderTask: ScheduleTask? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

data class HabitsDashboardUiState(
    val habits: List<DailyHabit> = emptyList(),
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
        _selectedPriorityFilter
    ) { state, dateKey, categoryFilter, priorityFilter ->
        when (state) {
            is UiState.Loading -> DayScheduleUiState(
                selectedDateKey = dateKey,
                selectedCategory = categoryFilter,
                selectedPriority = priorityFilter,
                isLoading = true
            )
            is UiState.Error -> DayScheduleUiState(
                selectedDateKey = dateKey,
                selectedCategory = categoryFilter,
                selectedPriority = priorityFilter,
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

                val filteredTasks = tasksForDay.filter { task ->
                    val matchesCat = categoryFilter == null || task.categoryEnum() == categoryFilter
                    val matchesPri = priorityFilter == null || task.priorityEnum() == priorityFilter
                    matchesCat && matchesPri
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

    val habitsDashboardState: StateFlow<HabitsDashboardUiState> = habitsState
        .map { state ->
            val today = DateUtils.todayKey()
            val last7Days = DateUtils.lastNDaysKeys(7, today)
            when (state) {
                is UiState.Loading -> HabitsDashboardUiState(
                    todayKey = today,
                    last7DaysKeys = last7Days,
                    isLoading = true
                )
                is UiState.Error -> HabitsDashboardUiState(
                    todayKey = today,
                    last7DaysKeys = last7Days,
                    isLoading = false,
                    errorMessage = state.message
                )
                is UiState.Success -> {
                    val habits = state.data.sortedWith(
                        compareBy<DailyHabit> { it.isCompletedOn(today) }
                            .thenBy { it.preferredTimeEnum().ordinal }
                            .thenBy { it.title.lowercase() }
                    )
                    val completedToday = habits.count { it.isCompletedOn(today) }
                    val bestStreak = habits.maxOfOrNull { it.currentStreak(today) } ?: 0
                    val dailyCounts = last7Days.map { dayKey ->
                        habits.count { habit -> dayKey in habit.completedDates }
                    }
                    HabitsDashboardUiState(
                        habits = habits,
                        todayKey = today,
                        last7DaysKeys = last7Days,
                        completedTodayCount = completedToday,
                        totalHabitsCount = habits.size,
                        bestActiveStreak = bestStreak,
                        weeklyCheckInsCount = dailyCounts.sum(),
                        dailyCompletionCounts = dailyCounts,
                        isLoading = false
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = HabitsDashboardUiState()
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

    private companion object {
        const val TAG = "ScheduleVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
