package com.example

import com.example.data.ScheduleRepository
import com.example.data.local.HabitDao
import com.example.data.local.HabitEntity
import com.example.data.local.TaskDao
import com.example.data.local.TaskEntity
import com.example.model.ReminderOption
import com.example.model.ScheduleTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.notifications.ReminderScheduler
import com.example.util.DateUtils
import com.example.viewmodel.TaskViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TaskViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `TaskViewModel manages save, toggle completion, delete, and undo restore`() = runTest {
        val fakeTaskDao = FakeTaskDao()
        val fakeHabitDao = FakeHabitDao()
        val userId = "user-1"
        val repo = ScheduleRepository(
            taskDao = fakeTaskDao,
            habitDao = fakeHabitDao,
            authorizedUserIdProvider = { userId }
        )
        val viewModel = TaskViewModel(
            repository = repo,
            reminderScheduler = NoOpReminderScheduler(),
            currentUserId = userId
        )

        val collectJob = launch { viewModel.dayScheduleState.collect {} }
        val today = DateUtils.todayKey()

        viewModel.saveTask(
            existingTask = null,
            title = "Write Release Checklist",
            notes = "Verify App Check and models",
            dateKey = today,
            startMinute = 600,
            durationMinutes = 45,
            category = TaskCategory.WORK,
            priority = TaskPriority.HIGH,
            reminderOption = ReminderOption.TEN_MIN,
            tags = listOf("release", "qa")
        )
        advanceUntilIdle()

        val afterCreate = viewModel.dayScheduleState.value
        assertEquals(1, afterCreate.dayTasks.size)
        val created = afterCreate.dayTasks.first()
        assertEquals("Write Release Checklist", created.title)
        assertFalse(created.completed)

        viewModel.toggleTaskCompletion(created)
        advanceUntilIdle()
        assertTrue(viewModel.dayScheduleState.value.dayTasks.first().completed)

        viewModel.deleteTask(viewModel.dayScheduleState.value.dayTasks.first())
        advanceUntilIdle()
        assertTrue(viewModel.dayScheduleState.value.dayTasks.isEmpty())
        assertNotNull(viewModel.lastDeletedTask.value)

        viewModel.undoDeleteTask()
        advanceUntilIdle()
        assertEquals(1, viewModel.dayScheduleState.value.dayTasks.size)
        assertEquals("Write Release Checklist", viewModel.dayScheduleState.value.dayTasks.first().title)

        collectJob.cancel()
    }

    @Test
    fun `rescheduleAllOverdueToToday moves past pending tasks forward`() = runTest {
        val fakeTaskDao = FakeTaskDao()
        val fakeHabitDao = FakeHabitDao()
        val userId = "user-2"
        val yesterday = DateUtils.offsetDateKey(DateUtils.todayKey(), -1)
        val today = DateUtils.todayKey()

        fakeTaskDao.upsert(
            TaskEntity(
                id = "old-1",
                userId = userId,
                title = "Overdue Task",
                notes = "",
                dateKey = yesterday,
                startMinute = 540L,
                durationMinutes = 30L,
                category = TaskCategory.WORK.name,
                priority = TaskPriority.HIGH.name,
                completed = false,
                reminderMinutesBefore = 15L,
                tags = emptyList(),
                createdAtMillis = 1L,
                updatedAtMillis = 1L
            )
        )

        val repo = ScheduleRepository(
            taskDao = fakeTaskDao,
            habitDao = fakeHabitDao,
            authorizedUserIdProvider = { userId }
        )
        val viewModel = TaskViewModel(
            repository = repo,
            reminderScheduler = NoOpReminderScheduler(),
            currentUserId = userId
        )

        val collectJob = launch { viewModel.dayScheduleState.collect {} }
        val snapJob = launch { viewModel.currentTasksSnapshot.collect {} }
        advanceUntilIdle()

        assertEquals(1, viewModel.dayScheduleState.value.overduePendingCount)

        viewModel.rescheduleAllOverdueToToday()
        advanceUntilIdle()

        val state = viewModel.dayScheduleState.value
        assertEquals(0, state.overduePendingCount)
        assertEquals(today, state.selectedDateKey)
        assertEquals(1, state.dayTasks.size)
        assertEquals("Overdue Task", state.dayTasks.first().title)

        collectJob.cancel()
        snapJob.cancel()
    }

    @Test
    fun `repository authorization blocks mismatched user access`() = runTest {
        val fakeTaskDao = FakeTaskDao()
        val fakeHabitDao = FakeHabitDao()
        val repo = ScheduleRepository(
            taskDao = fakeTaskDao,
            habitDao = fakeHabitDao,
            authorizedUserIdProvider = { "user-active" }
        )

        val result = repo.addTask(
            userId = "user-other",
            title = "Unauthorized task",
            notes = "",
            dateKey = DateUtils.todayKey(),
            startMinute = 540L,
            durationMinutes = 30L,
            category = TaskCategory.PERSONAL,
            priority = TaskPriority.LOW,
            reminderOption = ReminderOption.NONE
        )

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is SecurityException)
        assertTrue(repo.observeTasks("user-other").first().isEmpty())
    }
}

private class NoOpReminderScheduler : ReminderScheduler {
    override fun syncTasks(tasks: List<ScheduleTask>) = Unit
    override fun cancelTask(taskId: String) = Unit
    override fun cancelAllTracked() = Unit
}

internal class FakeTaskDao : TaskDao {
    val store = MutableStateFlow<List<TaskEntity>>(emptyList())

    override fun observeByUser(userId: String): Flow<List<TaskEntity>> =
        store.map { list ->
            list.filter { it.userId == userId }
                .sortedWith(compareBy<TaskEntity> { it.dateKey }.thenBy { it.startMinute })
        }

    override suspend fun getById(taskId: String, userId: String): TaskEntity? =
        store.value.firstOrNull { it.id == taskId && it.userId == userId }

    override suspend fun upsert(task: TaskEntity) {
        store.value = store.value.filterNot { it.id == task.id } + task
    }

    override suspend fun updateCompletion(
        taskId: String,
        userId: String,
        completed: Boolean,
        updatedAtMillis: Long
    ) {
        store.value = store.value.map { item ->
            if (item.id == taskId && item.userId == userId) {
                item.copy(completed = completed, updatedAtMillis = updatedAtMillis)
            } else {
                item
            }
        }
    }

    override suspend fun deleteById(taskId: String, userId: String) {
        store.value = store.value.filterNot { it.id == taskId && it.userId == userId }
    }

    override suspend fun getAllByUser(userId: String): List<TaskEntity> =
        store.value.filter { it.userId == userId }

    override suspend fun getSeriesTasks(userId: String): List<TaskEntity> =
        store.value.filter { it.userId == userId && it.seriesId != null }

    override suspend fun upsertAll(tasks: List<TaskEntity>) {
        val ids = tasks.map { it.id }.toSet()
        store.value = store.value.filterNot { it.id in ids } + tasks
    }

    override suspend fun deleteSeriesAfter(userId: String, seriesId: String, afterDateKey: String): Int {
        val before = store.value.size
        store.value = store.value.filterNot { it.userId == userId && it.seriesId == seriesId && it.dateKey > afterDateKey }
        return before - store.value.size
    }

    override suspend fun findForeignIds(ids: List<String>, userId: String): List<String> =
        store.value.filter { it.id in ids && it.userId != userId }.map { it.id }

    override suspend fun countSeriesOnDate(userId: String, seriesId: String, dateKey: String, excludeId: String): Int =
        store.value.count { it.userId == userId && it.seriesId == seriesId && it.dateKey == dateKey && it.id != excludeId }

    override suspend fun deleteByIds(userId: String, ids: List<String>) {
        store.value = store.value.filterNot { it.userId == userId && it.id in ids }
    }

    override suspend fun endSeries(userId: String, seriesId: String) {
        store.value = store.value.map { if (it.userId == userId && it.seriesId == seriesId) it.copy(recurrence = "NONE") else it }
    }
}

internal class FakeHabitDao : HabitDao {
    val store = MutableStateFlow<List<HabitEntity>>(emptyList())

    override fun observeByUser(userId: String): Flow<List<HabitEntity>> =
        store.map { list -> list.filter { it.userId == userId } }

    override suspend fun getById(habitId: String, userId: String): HabitEntity? =
        store.value.firstOrNull { it.id == habitId && it.userId == userId }

    override suspend fun upsert(habit: HabitEntity) {
        store.value = store.value.filterNot { it.id == habit.id } + habit
    }

    override suspend fun deleteById(habitId: String, userId: String) {
        store.value = store.value.filterNot { it.id == habitId && it.userId == userId }
    }

    override suspend fun getAllByUser(userId: String): List<HabitEntity> =
        store.value.filter { it.userId == userId }

    override suspend fun findForeignIds(ids: List<String>, userId: String): List<String> =
        store.value.filter { it.id in ids && it.userId != userId }.map { it.id }

    override suspend fun upsertAll(habits: List<HabitEntity>) {
        val ids = habits.map { it.id }.toSet()
        store.value = store.value.filterNot { it.id in ids } + habits
    }
}
