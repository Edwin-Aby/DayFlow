package com.example.data

import android.content.Context
import com.example.auth.LocalAuthManager
import com.example.data.local.DayFlowDatabase
import com.example.data.local.HabitDao
import com.example.data.local.HabitEntity
import com.example.data.local.TaskDao
import com.example.data.local.TaskEntity
import com.example.model.DailyHabit
import com.example.model.HabitTimeOfDay
import com.example.model.ReminderOption
import com.example.model.ScheduleTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.util.UUID

class ScheduleRepository(
    private val taskDao: TaskDao,
    private val habitDao: HabitDao,
    private val authorizedUserIdProvider: (() -> String?)? = null
) {
    constructor(context: Context) : this(
        taskDao = DayFlowDatabase.getInstance(context.applicationContext).taskDao(),
        habitDao = DayFlowDatabase.getInstance(context.applicationContext).habitDao(),
        authorizedUserIdProvider = {
            LocalAuthManager.getInstance(context.applicationContext).currentSession.value?.userId
        }
    )

    private fun authorizeUser(userId: String) {
        require(userId.isNotBlank()) { "User session required." }
        val activeUserId = authorizedUserIdProvider?.invoke()
        if (authorizedUserIdProvider != null && activeUserId != userId) {
            throw SecurityException("Unauthorized access: active session does not match workspace.")
        }
    }

    fun observeTasks(userId: String): Flow<List<ScheduleTask>> {
        if (userId.isBlank()) return flowOf(emptyList())
        if (authorizedUserIdProvider != null && authorizedUserIdProvider.invoke() != userId) {
            return flowOf(emptyList())
        }
        return taskDao.observeByUser(userId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun observeHabits(userId: String): Flow<List<DailyHabit>> {
        if (userId.isBlank()) return flowOf(emptyList())
        if (authorizedUserIdProvider != null && authorizedUserIdProvider.invoke() != userId) {
            return flowOf(emptyList())
        }
        return habitDao.observeByUser(userId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun addTask(
        userId: String,
        title: String,
        notes: String,
        dateKey: String,
        startMinute: Long,
        durationMinutes: Long,
        category: TaskCategory,
        priority: TaskPriority,
        reminderOption: ReminderOption,
        tags: List<String> = emptyList()
    ): Result<String> {
        return try {
            authorizeUser(userId)
            val trimmedTitle = title.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 120) {
                "Task title must be between 1 and 120 characters."
            }
            val trimmedNotes = notes.trim().take(500)
            val normalizedTags = normalizeTags(tags)
            require(DATE_KEY_REGEX.matches(dateKey)) { "Invalid date format." }
            require(startMinute in 0L..1439L) { "Start time out of range." }
            require(durationMinutes in 5L..1440L) { "Duration must be between 5 and 1440 minutes." }

            val now = System.currentTimeMillis()
            val id = UUID.randomUUID().toString()
            taskDao.upsert(
                TaskEntity(
                    id = id,
                    userId = userId,
                    title = trimmedTitle,
                    notes = trimmedNotes,
                    dateKey = dateKey,
                    startMinute = startMinute,
                    durationMinutes = durationMinutes,
                    category = category.name,
                    priority = priority.name,
                    completed = false,
                    reminderMinutesBefore = reminderOption.minutesBefore,
                    tags = normalizedTags,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        userId: String,
        taskId: String,
        title: String,
        notes: String,
        dateKey: String,
        startMinute: Long,
        durationMinutes: Long,
        category: TaskCategory,
        priority: TaskPriority,
        completed: Boolean,
        reminderOption: ReminderOption,
        tags: List<String> = emptyList()
    ): Result<Unit> {
        return try {
            authorizeUser(userId)
            require(taskId.isNotBlank()) { "Task ID must not be blank." }
            val trimmedTitle = title.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 120) {
                "Task title must be between 1 and 120 characters."
            }
            val trimmedNotes = notes.trim().take(500)
            val normalizedTags = normalizeTags(tags)
            require(DATE_KEY_REGEX.matches(dateKey)) { "Invalid date format." }
            require(startMinute in 0L..1439L) { "Start time out of range." }
            require(durationMinutes in 5L..1440L) { "Duration must be between 5 and 1440 minutes." }

            val existing = taskDao.getById(taskId, userId)
            val now = System.currentTimeMillis()
            taskDao.upsert(
                TaskEntity(
                    id = taskId,
                    userId = userId,
                    title = trimmedTitle,
                    notes = trimmedNotes,
                    dateKey = dateKey,
                    startMinute = startMinute,
                    durationMinutes = durationMinutes,
                    category = category.name,
                    priority = priority.name,
                    completed = completed,
                    reminderMinutesBefore = reminderOption.minutesBefore,
                    tags = normalizedTags,
                    createdAtMillis = existing?.createdAtMillis ?: now,
                    updatedAtMillis = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreTask(userId: String, task: ScheduleTask): Result<Unit> {
        return try {
            authorizeUser(userId)
            require(task.userId.isBlank() || task.userId == userId) {
                "Task belongs to another user."
            }
            val taskId = task.id.ifBlank { UUID.randomUUID().toString() }
            val now = System.currentTimeMillis()
            taskDao.upsert(
                TaskEntity(
                    id = taskId,
                    userId = userId,
                    title = task.title.trim().take(120),
                    notes = task.notes.trim().take(500),
                    dateKey = task.dateKey,
                    startMinute = task.startMinute.coerceIn(0L, 1439L),
                    durationMinutes = task.durationMinutes.coerceIn(5L, 1440L),
                    category = task.categoryEnum().name,
                    priority = task.priorityEnum().name,
                    completed = task.completed,
                    reminderMinutesBefore = task.reminderEnum().minutesBefore,
                    tags = normalizeTags(task.tags),
                    createdAtMillis = task.createdAtMillis.takeIf { it > 0L } ?: now,
                    updatedAtMillis = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun rescheduleTasksToDate(
        userId: String,
        taskIds: List<String>,
        targetDateKey: String
    ): Result<Int> {
        return try {
            authorizeUser(userId)
            require(DATE_KEY_REGEX.matches(targetDateKey)) { "Invalid date format." }
            var movedCount = 0
            val now = System.currentTimeMillis()
            taskIds.distinct().forEach { id ->
                val existing = taskDao.getById(id, userId)
                if (existing != null && existing.dateKey != targetDateKey) {
                    taskDao.upsert(
                        existing.copy(
                            dateKey = targetDateKey,
                            completed = false,
                            updatedAtMillis = now
                        )
                    )
                    movedCount++
                }
            }
            Result.success(movedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompletion(
        userId: String,
        taskId: String,
        completed: Boolean
    ): Result<Unit> {
        return try {
            authorizeUser(userId)
            require(taskId.isNotBlank()) { "Task ID must not be blank." }
            taskDao.updateCompletion(
                taskId = taskId,
                userId = userId,
                completed = completed,
                updatedAtMillis = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        return try {
            authorizeUser(userId)
            require(taskId.isNotBlank()) { "Task ID must not be blank." }
            taskDao.deleteById(taskId = taskId, userId = userId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addHabit(
        userId: String,
        title: String,
        category: TaskCategory,
        preferredTime: HabitTimeOfDay
    ): Result<String> {
        return try {
            authorizeUser(userId)
            val trimmedTitle = title.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 80) {
                "Habit title must be between 1 and 80 characters."
            }

            val now = System.currentTimeMillis()
            val id = UUID.randomUUID().toString()
            habitDao.upsert(
                HabitEntity(
                    id = id,
                    userId = userId,
                    title = trimmedTitle,
                    category = category.name,
                    preferredTime = preferredTime.name,
                    completedDates = emptyList(),
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateHabit(
        userId: String,
        habitId: String,
        title: String,
        category: TaskCategory,
        preferredTime: HabitTimeOfDay
    ): Result<Unit> {
        return try {
            authorizeUser(userId)
            require(habitId.isNotBlank()) { "Habit ID must not be blank." }
            val trimmedTitle = title.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 80) {
                "Habit title must be between 1 and 80 characters."
            }

            val existing = habitDao.getById(habitId, userId)
                ?: return Result.failure(IllegalStateException("Habit not found."))
            habitDao.upsert(
                existing.copy(
                    title = trimmedTitle,
                    category = category.name,
                    preferredTime = preferredTime.name,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleHabitDate(
        userId: String,
        habit: DailyHabit,
        dateKey: String
    ): Result<Unit> {
        return try {
            authorizeUser(userId)
            require(habit.id.isNotBlank()) { "Habit ID must not be blank." }
            require(DATE_KEY_REGEX.matches(dateKey)) { "Invalid date key." }

            val existing = habitDao.getById(habit.id, userId)
            val currentDates = existing?.completedDates ?: habit.completedDates
            val updatedDates = if (dateKey in currentDates) {
                currentDates.filter { it != dateKey }
            } else {
                (currentDates + dateKey).distinct().sorted().takeLast(365)
            }
            val now = System.currentTimeMillis()
            habitDao.upsert(
                HabitEntity(
                    id = habit.id,
                    userId = userId,
                    title = existing?.title ?: habit.title,
                    category = existing?.category ?: habit.category,
                    preferredTime = existing?.preferredTime ?: habit.preferredTime,
                    completedDates = updatedDates,
                    createdAtMillis = existing?.createdAtMillis ?: habit.createdAtMillis.takeIf { it > 0L } ?: now,
                    updatedAtMillis = now
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteHabit(userId: String, habitId: String): Result<Unit> {
        return try {
            authorizeUser(userId)
            require(habitId.isNotBlank()) { "Habit ID must not be blank." }
            habitDao.deleteById(habitId = habitId, userId = userId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private companion object {
        val DATE_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")

        fun normalizeTags(tags: List<String>): List<String> =
            tags.asSequence()
                .map { it.trim().removePrefix("#").lowercase() }
                .filter { it.isNotBlank() }
                .map { it.take(24) }
                .distinct()
                .take(10)
                .toList()
    }
}
