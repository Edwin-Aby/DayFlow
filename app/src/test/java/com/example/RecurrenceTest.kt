package com.example

import com.example.data.ScheduleRepository
import com.example.model.ReminderOption
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.model.TaskRecurrence
import com.example.util.DateUtils
import com.example.util.RecurrenceRules
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class RecurrenceTest {

    // 2026-12-07 is a Monday.
    @Test
    fun dailyWeekdaysAndWeeklyRules() {
        val daily = RecurrenceRules.occurrencesBetween("2026-12-07", TaskRecurrence.DAILY, "2026-12-07", "2026-12-10")
        assertEquals(listOf("2026-12-08", "2026-12-09", "2026-12-10"), daily)

        val weekdays = RecurrenceRules.occurrencesBetween("2026-12-07", TaskRecurrence.WEEKDAYS, "2026-12-10", "2026-12-15")
        // Fri 11, (skip Sat 12, Sun 13), Mon 14, Tue 15
        assertEquals(listOf("2026-12-11", "2026-12-14", "2026-12-15"), weekdays)

        val weekly = RecurrenceRules.occurrencesBetween("2026-12-07", TaskRecurrence.WEEKLY, "2026-12-07", "2026-12-28")
        assertEquals(listOf("2026-12-14", "2026-12-21", "2026-12-28"), weekly)
        weekly.forEach { assertEquals(Calendar.MONDAY, RecurrenceRules.dayOfWeek(it)) }

        assertTrue(RecurrenceRules.occurrencesBetween("2026-12-07", TaskRecurrence.NONE, "2026-12-07", "2026-12-28").isEmpty())
    }

    @Test
    fun repositoryCreatesTopsUpEditsAndStopsSeries() = runTest {
        val taskDao = FakeTaskDao()
        val user = "u1"
        val repo = ScheduleRepository(taskDao = taskDao, habitDao = FakeHabitDao(), authorizedUserIdProvider = { user })
        val today = DateUtils.todayKey()

        val headId = repo.addTask(
            userId = user, title = "Standup", notes = "", dateKey = today, startMinute = 540, durationMinutes = 15,
            category = TaskCategory.WORK, priority = TaskPriority.MEDIUM, reminderOption = ReminderOption.NONE,
            recurrence = TaskRecurrence.DAILY
        ).getOrThrow()

        // Head + 14 days ahead, all in one series.
        val created = taskDao.store.value
        assertEquals(1 + RecurrenceRules.HORIZON_DAYS, created.size)
        assertEquals(1, created.map { it.seriesId }.distinct().size)
        assertEquals(DateUtils.offsetDateKey(today, RecurrenceRules.HORIZON_DAYS), created.maxOf { it.dateKey })

        // Topping up when nothing is missing adds nothing; a later "today" extends the series.
        assertEquals(0, repo.extendRecurringSeries(user, today).getOrThrow())
        assertEquals(3, repo.extendRecurringSeries(user, DateUtils.offsetDateKey(today, 3)).getOrThrow())

        // Editing one occurrence keeps it in the series.
        val head = taskDao.store.value.first { it.id == headId }
        repo.updateTask(
            userId = user, taskId = headId, title = "Standup (moved)", notes = "", dateKey = head.dateKey,
            startMinute = 600, durationMinutes = 15, category = TaskCategory.WORK, priority = TaskPriority.MEDIUM,
            completed = false, reminderOption = ReminderOption.NONE
        ).getOrThrow()
        assertEquals(head.seriesId, taskDao.store.value.first { it.id == headId }.seriesId)

        // Stopping repetition from the head removes later occurrences and ends the series for good.
        repo.setTaskRecurrence(user, headId, TaskRecurrence.NONE).getOrThrow()
        assertEquals(listOf(headId), taskDao.store.value.map { it.id })
        assertEquals(0, repo.extendRecurringSeries(user, DateUtils.offsetDateKey(today, 5)).getOrThrow())
    }

    @Test
    fun movingAnOccurrenceOntoItsSeriesDayMergesInsteadOfDuplicating() = runTest {
        val taskDao = FakeTaskDao()
        val user = "u1"
        val repo = ScheduleRepository(taskDao = taskDao, habitDao = FakeHabitDao(), authorizedUserIdProvider = { user })
        val today = DateUtils.todayKey()
        val tomorrow = DateUtils.offsetDateKey(today, 1)
        val headId = repo.addTask(
            userId = user, title = "Stretch", notes = "", dateKey = today, startMinute = 420, durationMinutes = 15,
            category = TaskCategory.HEALTH, priority = TaskPriority.MEDIUM, reminderOption = ReminderOption.NONE,
            recurrence = TaskRecurrence.DAILY
        ).getOrThrow()

        // "Move to tomorrow" (bulk path) and "+1d" (single path) must not create a 2nd copy on that day.
        repo.rescheduleTasksToDate(user, listOf(headId), tomorrow).getOrThrow()
        assertEquals(1, taskDao.store.value.count { it.dateKey == tomorrow })

        val tomorrowCopy = taskDao.store.value.first { it.dateKey == tomorrow }
        val dayAfter = DateUtils.offsetDateKey(today, 2)
        repo.updateTask(
            userId = user, taskId = tomorrowCopy.id, title = "Stretch", notes = "", dateKey = dayAfter, startMinute = 420,
            durationMinutes = 15, category = TaskCategory.HEALTH, priority = TaskPriority.MEDIUM, completed = false,
            reminderOption = ReminderOption.NONE
        ).getOrThrow()
        assertEquals(1, taskDao.store.value.count { it.dateKey == dayAfter })
    }

    @Test
    fun topUpRemovesExistingDuplicatesKeepingTheCompletedOne() = runTest {
        val taskDao = FakeTaskDao()
        val user = "u1"
        val repo = ScheduleRepository(taskDao = taskDao, habitDao = FakeHabitDao(), authorizedUserIdProvider = { user })
        val today = DateUtils.todayKey()
        repo.addTask(
            userId = user, title = "Stretch", notes = "", dateKey = today, startMinute = 420, durationMinutes = 15,
            category = TaskCategory.HEALTH, priority = TaskPriority.MEDIUM, reminderOption = ReminderOption.NONE,
            recurrence = TaskRecurrence.DAILY
        ).getOrThrow()
        val original = taskDao.store.value.first { it.dateKey == today }
        taskDao.upsert(original.copy(id = "dupe", completed = true)) // simulate old duplicated data

        repo.extendRecurringSeries(user, today).getOrThrow()
        val onToday = taskDao.store.value.filter { it.dateKey == today }
        assertEquals(1, onToday.size)
        assertTrue(onToday.single().completed)
    }

    @Test
    fun deleteFutureOccurrencesKeepsEarlierOnes() = runTest {
        val taskDao = FakeTaskDao()
        val user = "u1"
        val repo = ScheduleRepository(taskDao = taskDao, habitDao = FakeHabitDao(), authorizedUserIdProvider = { user })
        val today = DateUtils.todayKey()
        repo.addTask(
            userId = user, title = "Gym", notes = "", dateKey = today, startMinute = 1080, durationMinutes = 45,
            category = TaskCategory.HEALTH, priority = TaskPriority.MEDIUM, reminderOption = ReminderOption.NONE,
            recurrence = TaskRecurrence.DAILY
        ).getOrThrow()

        val third = taskDao.store.value.sortedBy { it.dateKey }[2].toDomain()
        repo.deleteTaskAndFutureOccurrences(user, third).getOrThrow()

        val remaining = taskDao.store.value.map { it.dateKey }.sorted()
        assertEquals(listOf(today, DateUtils.offsetDateKey(today, 1)), remaining)
        assertEquals(0, repo.extendRecurringSeries(user, DateUtils.offsetDateKey(today, 7)).getOrThrow())
    }
}
