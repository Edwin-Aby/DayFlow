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
import com.example.model.TaskRecurrence
import com.example.util.DateUtils
import com.example.util.RecurrenceRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/** Serializes series top-ups across repository instances so two callers can't create duplicate occurrences. */
private val seriesExtensionLock = Mutex()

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
        tags: List<String> = emptyList(),
        recurrence: TaskRecurrence = TaskRecurrence.NONE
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
            val first = TaskEntity(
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
                updatedAtMillis = now,
                recurrence = recurrence.name,
                seriesId = if (recurrence != TaskRecurrence.NONE) UUID.randomUUID().toString() else null
            )
            taskDao.upsertAll(listOf(first) + futureOccurrences(first, anchorDateKey = dateKey))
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
            val series = existing?.seriesId
            if (series != null && existing.dateKey != dateKey &&
                taskDao.countSeriesOnDate(userId, series, dateKey, excludeId = taskId) > 0
            ) {
                // That day already has this repeating task: merge instead of creating a duplicate.
                taskDao.deleteById(taskId, userId)
                return Result.success(Unit)
            }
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
                    updatedAtMillis = now,
                    // Editing one occurrence must not detach it from its series.
                    recurrence = existing?.recurrence ?: TaskRecurrence.NONE.name,
                    seriesId = existing?.seriesId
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
                    updatedAtMillis = now,
                    recurrence = task.recurrenceEnum().name,
                    seriesId = task.seriesId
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
                val series = existing?.seriesId
                if (existing != null && series != null && existing.dateKey != targetDateKey &&
                    taskDao.countSeriesOnDate(userId, series, targetDateKey, excludeId = id) > 0
                ) {
                    taskDao.deleteById(id, userId) // merge into the occurrence already on that day
                    movedCount++
                } else if (existing != null && existing.dateKey != targetDateKey) {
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

    /**
     * Change how [taskId] repeats. Starting a rule makes this task the first of a new series;
     * stopping (or changing) a rule removes the series' later occurrences and keeps past ones.
     */
    suspend fun setTaskRecurrence(userId: String, taskId: String, recurrence: TaskRecurrence): Result<Unit> {
        return try {
            authorizeUser(userId)
            val task = taskDao.getById(taskId, userId) ?: return Result.failure(IllegalStateException("Task not found."))
            if (TaskRecurrence.fromRaw(task.recurrence) == recurrence && (recurrence == TaskRecurrence.NONE || task.seriesId != null)) {
                return Result.success(Unit)
            }
            task.seriesId?.let { oldSeries ->
                taskDao.deleteSeriesAfter(userId, oldSeries, task.dateKey)
                taskDao.endSeries(userId, oldSeries)
            }
            val now = System.currentTimeMillis()
            if (recurrence == TaskRecurrence.NONE) {
                taskDao.upsert(task.copy(recurrence = TaskRecurrence.NONE.name, updatedAtMillis = now))
            } else {
                val head = task.copy(recurrence = recurrence.name, seriesId = UUID.randomUUID().toString(), updatedAtMillis = now)
                taskDao.upsertAll(listOf(head) + futureOccurrences(head, anchorDateKey = head.dateKey))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Delete [task] and every later occurrence of its series, and stop it repeating. */
    suspend fun deleteTaskAndFutureOccurrences(userId: String, task: ScheduleTask): Result<Int> {
        return try {
            authorizeUser(userId)
            val series = task.seriesId ?: return deleteTask(userId, task.id).map { 1 }
            val removedLater = taskDao.deleteSeriesAfter(userId, series, task.dateKey)
            taskDao.deleteById(task.id, userId)
            taskDao.endSeries(userId, series)
            Result.success(removedLater + 1)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Keep every active series filled up to [RecurrenceRules.HORIZON_DAYS] ahead of today.
     * Cheap when nothing is missing; called when the task screen opens.
     */
    suspend fun extendRecurringSeries(userId: String, todayKey: String = DateUtils.todayKey()): Result<Int> {
        return try {
            authorizeUser(userId)
            val created = seriesExtensionLock.withLock {
                removeDuplicateOccurrences(userId)
                taskDao.getSeriesTasks(userId)
                .groupBy { it.seriesId }
                .values
                .flatMap { occurrences ->
                    val latest = occurrences.maxBy { it.dateKey }
                    if (TaskRecurrence.fromRaw(latest.recurrence) == TaskRecurrence.NONE) emptyList()
                    else futureOccurrences(
                        latest,
                        anchorDateKey = occurrences.minOf { it.dateKey },
                        // Fill to today + horizon, never "latest + horizon" (that would grow on every launch).
                        untilDateKey = DateUtils.offsetDateKey(todayKey, RecurrenceRules.HORIZON_DAYS)
                    )
                }
                .also { if (it.isNotEmpty()) taskDao.upsertAll(it) }
            }
            Result.success(created.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Heal data from before duplicate-merging existed: keep one occurrence per series per day
     * (a completed one if any, else the oldest).
     */
    private suspend fun removeDuplicateOccurrences(userId: String) {
        val extras = taskDao.getSeriesTasks(userId)
            .groupBy { it.seriesId to it.dateKey }
            .values
            .filter { it.size > 1 }
            .flatMap { dupes ->
                val keep = dupes.sortedWith(compareByDescending<TaskEntity> { it.completed }.thenBy { it.createdAtMillis }.thenBy { it.id }).first()
                dupes.filter { it.id != keep.id }.map { it.id }
            }
        if (extras.isNotEmpty()) taskDao.deleteByIds(userId, extras)
    }

    /**
     * Fresh, not-completed copies of [template] for its series dates after it, up to [untilDateKey].
     * For a new series the default fills [RecurrenceRules.HORIZON_DAYS] past today or the start date.
     */
    private fun futureOccurrences(
        template: TaskEntity,
        anchorDateKey: String,
        untilDateKey: String = DateUtils.offsetDateKey(maxOf(DateUtils.todayKey(), template.dateKey), RecurrenceRules.HORIZON_DAYS)
    ): List<TaskEntity> {
        val rule = TaskRecurrence.fromRaw(template.recurrence)
        if (rule == TaskRecurrence.NONE || template.seriesId == null) return emptyList()
        val until = untilDateKey
        val now = System.currentTimeMillis()
        return RecurrenceRules.occurrencesBetween(anchorDateKey, rule, afterDateKey = template.dateKey, untilDateKey = until)
            .map { date ->
                template.copy(
                    id = UUID.randomUUID().toString(),
                    dateKey = date,
                    completed = false,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }
    }

    suspend fun exportBackup(userId: String): Result<BackupData> {
        return try {
            authorizeUser(userId)
            Result.success(
                BackupData(
                    tasks = taskDao.getAllByUser(userId).map { it.toDomain() },
                    habits = habitDao.getAllByUser(userId).map { it.toDomain() }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Merge a backup into [userId]'s data: items with the same ID are updated, new ones added.
     * Nothing is deleted. IDs owned by another local account get fresh IDs so they are never overwritten.
     * Returns (tasks, habits) imported.
     */
    suspend fun importBackup(userId: String, data: BackupData): Result<Pair<Int, Int>> {
        return try {
            authorizeUser(userId)
            val now = System.currentTimeMillis()
            val foreignTaskIds = data.tasks.map { it.id }.chunked(500)
                .flatMap { taskDao.findForeignIds(it, userId) }.toSet()
            val foreignHabitIds = data.habits.map { it.id }.chunked(500)
                .flatMap { habitDao.findForeignIds(it, userId) }.toSet()
            val tasks = data.tasks.map { t ->
                TaskEntity(
                    id = if (t.id in foreignTaskIds) UUID.randomUUID().toString() else t.id,
                    userId = userId,
                    title = t.title.trim().take(120),
                    notes = t.notes.trim().take(500),
                    dateKey = t.dateKey,
                    startMinute = t.startMinute.coerceIn(0L, 1439L),
                    durationMinutes = t.durationMinutes.coerceIn(5L, 1440L),
                    category = t.categoryEnum().name,
                    priority = t.priorityEnum().name,
                    completed = t.completed,
                    reminderMinutesBefore = t.reminderEnum().minutesBefore,
                    tags = normalizeTags(t.tags),
                    createdAtMillis = t.createdAtMillis.takeIf { it > 0L } ?: now,
                    updatedAtMillis = now,
                    recurrence = t.recurrenceEnum().name,
                    seriesId = t.seriesId
                )
            }
            val habits = data.habits.map { h ->
                HabitEntity(
                    id = if (h.id in foreignHabitIds) UUID.randomUUID().toString() else h.id,
                    userId = userId,
                    title = h.title.trim().take(80),
                    category = h.categoryEnum().name,
                    preferredTime = h.preferredTimeEnum().name,
                    completedDates = h.completedDates.filter { DATE_KEY_REGEX.matches(it) }.distinct().sorted().takeLast(365),
                    createdAtMillis = h.createdAtMillis.takeIf { it > 0L } ?: now,
                    updatedAtMillis = now
                )
            }
            if (tasks.isNotEmpty()) taskDao.upsertAll(tasks)
            if (habits.isNotEmpty()) habitDao.upsertAll(habits)
            Result.success(tasks.size to habits.size)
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
