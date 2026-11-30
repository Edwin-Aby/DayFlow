package com.example.model

import com.example.util.DateUtils

enum class BadgeTier {
    BRONZE,
    SILVER,
    GOLD,
    EMERALD
}

data class RewardBadge(
    val id: String,
    val title: String,
    val description: String,
    val bonusPoints: Int,
    val tier: BadgeTier,
    val unlocked: Boolean,
    val progressLabel: String
)

data class RewardSummary(
    val totalPoints: Int = 0,
    val baseTaskPoints: Int = 0,
    val habitPoints: Int = 0,
    val bonusPoints: Int = 0,
    val level: Int = 1,
    val levelTitle: String = "Seedling",
    val currentLevelFloor: Int = 0,
    val nextLevelThreshold: Int = 150,
    val dailySweepDaysCount: Int = 0,
    val exceededGoalDaysCount: Int = 0,
    val badges: List<RewardBadge> = emptyList()
) {
    val levelProgress: Float
        get() {
            val span = (nextLevelThreshold - currentLevelFloor).coerceAtLeast(1)
            return ((totalPoints - currentLevelFloor).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }

    val pointsToNextLevel: Int
        get() = (nextLevelThreshold - totalPoints).coerceAtLeast(0)

    val unlockedBadgeCount: Int
        get() = badges.count { it.unlocked }
}

data class RewardCelebrationEvent(
    val pointsDelta: Int,
    val headline: String,
    val subtitle: String,
    val isMilestone: Boolean = false
)

object RewardEngine {

    private data class LevelTier(val level: Int, val minPoints: Int, val title: String)

    private val levelTiers = listOf(
        LevelTier(1, 0, "Seedling"),
        LevelTier(2, 150, "Flow Seeker"),
        LevelTier(3, 400, "Momentum Builder"),
        LevelTier(4, 850, "Rhythm Master"),
        LevelTier(5, 1500, "Zen Architect"),
        LevelTier(6, 2500, "DayFlow Legend")
    )

    fun pointsForTask(task: ScheduleTask): Int {
        val priorityPts = when (task.priorityEnum()) {
            TaskPriority.HIGH -> 55
            TaskPriority.MEDIUM -> 35
            TaskPriority.LOW -> 20
        }
        val focusBonus = (task.durationMinutes.toInt() / 15).coerceIn(0, 8) * 5
        return priorityPts + focusBonus
    }

    fun calculateRewards(
        tasks: List<ScheduleTask>,
        habits: List<DailyHabit>,
        todayKey: String = DateUtils.todayKey()
    ): RewardSummary {
        val completedTasks = tasks.filter { it.completed }
        val baseTaskPoints = completedTasks.sumOf { pointsForTask(it) }

        val totalHabitCheckIns = habits.sumOf { it.completedDates.distinct().size }
        val habitPoints = totalHabitCheckIns * 15

        // Group tasks by date to reward sweeping all tasks or exceeding 3+ tasks in a day
        val tasksByDay = tasks.groupBy { it.dateKey }
        var dailySweepDaysCount = 0
        var exceededGoalDaysCount = 0
        var dailyGoalBonusPoints = 0

        tasksByDay.values.forEach { dayList ->
            val doneCount = dayList.count { it.completed }
            if (dayList.size >= 2 && doneCount == dayList.size) {
                dailySweepDaysCount++
                dailyGoalBonusPoints += 50
            }
            if (doneCount > 3) {
                exceededGoalDaysCount++
                dailyGoalBonusPoints += (doneCount - 3) * 15
            }
        }

        val bestActiveStreak = habits.maxOfOrNull { it.currentStreak(todayKey) } ?: 0
        val bestEverStreak = habits.maxOfOrNull { it.bestStreak() } ?: 0
        val effectiveBestStreak = maxOf(bestActiveStreak, bestEverStreak)

        val allHabitsDoneToday = habits.isNotEmpty() && habits.all { it.isCompletedOn(todayKey) }
        val totalFocusMinutes = completedTasks.sumOf { it.durationMinutes.toInt() }
        val highPriorityCompleted = completedTasks.count { it.priorityEnum() == TaskPriority.HIGH }

        val badges = listOf(
            RewardBadge(
                id = "first_step",
                title = "First Step",
                description = "Complete your first scheduled task",
                bonusPoints = 25,
                tier = BadgeTier.BRONZE,
                unlocked = completedTasks.isNotEmpty(),
                progressLabel = "${completedTasks.size.coerceAtMost(1)}/1 task"
            ),
            RewardBadge(
                id = "daily_sweep",
                title = "Daily Sweep",
                description = "Finish every scheduled task in a day (2+ tasks)",
                bonusPoints = 75,
                tier = BadgeTier.SILVER,
                unlocked = dailySweepDaysCount >= 1,
                progressLabel = "${dailySweepDaysCount.coerceAtMost(1)}/1 day"
            ),
            RewardBadge(
                id = "overachiever",
                title = "Overachiever",
                description = "Exceed 3 completed tasks in a single day",
                bonusPoints = 100,
                tier = BadgeTier.GOLD,
                unlocked = exceededGoalDaysCount >= 1,
                progressLabel = "${exceededGoalDaysCount.coerceAtMost(1)}/1 surge"
            ),
            RewardBadge(
                id = "priority_crusher",
                title = "Priority Crusher",
                description = "Complete 3 high-priority tasks",
                bonusPoints = 90,
                tier = BadgeTier.SILVER,
                unlocked = highPriorityCompleted >= 3,
                progressLabel = "${highPriorityCompleted.coerceAtMost(3)}/3 high"
            ),
            RewardBadge(
                id = "spark_streak",
                title = "Spark Streak",
                description = "Reach a 3-day habit streak",
                bonusPoints = 40,
                tier = BadgeTier.BRONZE,
                unlocked = effectiveBestStreak >= 3,
                progressLabel = "${effectiveBestStreak.coerceAtMost(3)}/3 days"
            ),
            RewardBadge(
                id = "week_warrior",
                title = "Week Warrior",
                description = "Reach a 7-day habit streak",
                bonusPoints = 120,
                tier = BadgeTier.GOLD,
                unlocked = effectiveBestStreak >= 7,
                progressLabel = "${effectiveBestStreak.coerceAtMost(7)}/7 days"
            ),
            RewardBadge(
                id = "habit_perfection",
                title = "Ritual Sweep",
                description = "Check off every daily habit today",
                bonusPoints = 60,
                tier = BadgeTier.SILVER,
                unlocked = allHabitsDoneToday,
                progressLabel = if (habits.isEmpty()) "0 habits" else "${habits.count { it.isCompletedOn(todayKey) }}/${habits.size}"
            ),
            RewardBadge(
                id = "deep_focus",
                title = "Deep Focus",
                description = "Complete 120+ minutes of scheduled work",
                bonusPoints = 110,
                tier = BadgeTier.EMERALD,
                unlocked = totalFocusMinutes >= 120,
                progressLabel = "${totalFocusMinutes.coerceAtMost(120)}/120m"
            )
        )

        val badgeBonusPoints = badges.filter { it.unlocked }.sumOf { it.bonusPoints }
        val totalBonusPoints = dailyGoalBonusPoints + badgeBonusPoints
        val totalPoints = baseTaskPoints + habitPoints + totalBonusPoints

        val currentTierIndex = levelTiers.indexOfLast { totalPoints >= it.minPoints }.coerceAtLeast(0)
        val currentTier = levelTiers[currentTierIndex]
        val nextThreshold = levelTiers.getOrNull(currentTierIndex + 1)?.minPoints
            ?: (currentTier.minPoints + 1000)

        return RewardSummary(
            totalPoints = totalPoints,
            baseTaskPoints = baseTaskPoints,
            habitPoints = habitPoints,
            bonusPoints = totalBonusPoints,
            level = currentTier.level,
            levelTitle = currentTier.title,
            currentLevelFloor = currentTier.minPoints,
            nextLevelThreshold = nextThreshold,
            dailySweepDaysCount = dailySweepDaysCount,
            exceededGoalDaysCount = exceededGoalDaysCount,
            badges = badges
        )
    }
}
