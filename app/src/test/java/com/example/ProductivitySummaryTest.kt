package com.example

import com.example.model.DailyHabit
import com.example.model.ScheduleTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.viewmodel.ScheduleViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

class ProductivitySummaryTest {

    @Test
    fun `buildProductivitySummary aggregates past week tasks, habits, categories, and priorities`() {
        val today = "2026-11-29"
        val yesterday = "2026-11-28"
        val older = "2026-11-10" // outside 7-day window

        val tasks = listOf(
            ScheduleTask(
                id = "t1",
                title = "Deep Work",
                dateKey = today,
                durationMinutes = 60L,
                category = TaskCategory.WORK.name,
                priority = TaskPriority.HIGH.name,
                completed = true
            ),
            ScheduleTask(
                id = "t2",
                title = "Groceries",
                dateKey = yesterday,
                durationMinutes = 30L,
                category = TaskCategory.ERRANDS.name,
                priority = TaskPriority.LOW.name,
                completed = true
            ),
            ScheduleTask(
                id = "t3",
                title = "Pending Task",
                dateKey = today,
                durationMinutes = 45L,
                category = TaskCategory.WORK.name,
                priority = TaskPriority.HIGH.name,
                completed = false
            ),
            ScheduleTask(
                id = "t4",
                title = "Old Completed Task",
                dateKey = older,
                durationMinutes = 90L,
                category = TaskCategory.LEARNING.name,
                priority = TaskPriority.MEDIUM.name,
                completed = true
            )
        )

        val habits = listOf(
            DailyHabit(
                id = "h1",
                title = "Run",
                category = TaskCategory.HEALTH.name,
                completedDates = listOf(older, yesterday, today)
            )
        )

        val summary = ScheduleViewModel.buildProductivitySummary(tasks, habits, today)

        assertEquals(7, summary.dailyPoints.size)
        assertEquals(2, summary.totalCompletedTasks)
        assertEquals(3, summary.totalScheduledTasks)
        assertEquals(2, summary.totalCompletedHabits)
        assertEquals(7, summary.totalPossibleHabits)
        assertEquals(90, summary.totalFocusMinutes)
        assertEquals(2, summary.bestActiveStreak)

        // Category breakdown should include HEALTH (2), WORK (1), ERRANDS (1)
        assertEquals(TaskCategory.HEALTH, summary.categoryBreakdown.first().category)
        assertEquals(2, summary.categoryBreakdown.first().completedCount)

        // Priority stats: HIGH has 1/2 completed
        val highStat = summary.priorityStats.first { it.priority == TaskPriority.HIGH }
        assertEquals(1, highStat.completedCount)
        assertEquals(2, highStat.totalCount)
    }
}
