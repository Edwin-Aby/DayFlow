package com.example

import com.example.model.DailyHabit
import com.example.model.RewardEngine
import com.example.model.ScheduleTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.viewmodel.ScheduleViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RewardAndSearchTest {

    @Test
    fun `matchesTaskSearch matches title, notes, and #tag queries`() {
        val task = ScheduleTask(
            id = "t1",
            title = "Architecture Review",
            notes = "Prepare roadmap slides",
            category = TaskCategory.WORK.name,
            priority = TaskPriority.HIGH.name,
            tags = listOf("deepwork", "q4")
        )

        assertTrue(ScheduleViewModel.matchesTaskSearch(task, "architecture"))
        assertTrue(ScheduleViewModel.matchesTaskSearch(task, "#deepwork"))
        assertTrue(ScheduleViewModel.matchesTaskSearch(task, "q4"))
        assertTrue(ScheduleViewModel.matchesTaskSearch(task, "roadmap"))
        assertFalse(ScheduleViewModel.matchesTaskSearch(task, "#errand"))
    }

    @Test
    fun `calculateRewards awards base points, overachievement surge, and unlocks badges`() {
        val today = "2026-11-29"
        val tasks = listOf(
            ScheduleTask(
                id = "1",
                title = "Task 1",
                dateKey = today,
                durationMinutes = 30L,
                priority = TaskPriority.HIGH.name,
                completed = true
            ),
            ScheduleTask(
                id = "2",
                title = "Task 2",
                dateKey = today,
                durationMinutes = 30L,
                priority = TaskPriority.MEDIUM.name,
                completed = true
            ),
            ScheduleTask(
                id = "3",
                title = "Task 3",
                dateKey = today,
                durationMinutes = 30L,
                priority = TaskPriority.MEDIUM.name,
                completed = true
            ),
            ScheduleTask(
                id = "4",
                title = "Task 4",
                dateKey = today,
                durationMinutes = 30L,
                priority = TaskPriority.LOW.name,
                completed = true
            )
        )
        val habits = listOf(
            DailyHabit(
                id = "h1",
                title = "Morning Walk",
                completedDates = listOf("2026-11-27", "2026-11-28", today)
            )
        )

        val rewards = RewardEngine.calculateRewards(tasks, habits, today)

        assertEquals(1, rewards.dailySweepDaysCount)
        assertEquals(1, rewards.exceededGoalDaysCount)
        assertTrue(rewards.totalPoints > 400)
        assertTrue(rewards.level >= 3)

        val unlockedIds = rewards.badges.filter { it.unlocked }.map { it.id }.toSet()
        assertTrue("first_step" in unlockedIds)
        assertTrue("daily_sweep" in unlockedIds)
        assertTrue("overachiever" in unlockedIds)
        assertTrue("spark_streak" in unlockedIds)
        assertTrue("habit_perfection" in unlockedIds)
        assertTrue("deep_focus" in unlockedIds)
    }
}
