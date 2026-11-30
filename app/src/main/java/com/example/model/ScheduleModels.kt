package com.example.model

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.util.DateUtils
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TaskCategory(val displayName: String, val icon: ImageVector) {
    WORK("Work", Icons.Rounded.WorkOutline),
    PERSONAL("Personal", Icons.Rounded.PersonOutline),
    HEALTH("Health", Icons.Rounded.FavoriteBorder),
    LEARNING("Learning", Icons.Rounded.AutoStories),
    ERRANDS("Errands", Icons.Rounded.ShoppingBag);

    companion object {
        fun fromRaw(raw: String): TaskCategory =
            entries.firstOrNull { it.name == raw } ?: PERSONAL
    }
}

enum class TaskPriority(val displayName: String, val sortOrder: Int) {
    HIGH("High", 0),
    MEDIUM("Medium", 1),
    LOW("Low", 2);

    companion object {
        fun fromRaw(raw: String): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class ReminderOption(val minutesBefore: Long, val label: String) {
    NONE(-1L, "No reminder"),
    AT_TIME(0L, "At start time"),
    FIVE_MIN(5L, "5m before"),
    TEN_MIN(10L, "10m before"),
    FIFTEEN_MIN(15L, "15m before"),
    THIRTY_MIN(30L, "30m before"),
    ONE_HOUR(60L, "1h before");

    companion object {
        fun fromMinutes(minutes: Long): ReminderOption =
            entries.firstOrNull { it.minutesBefore == minutes } ?: FIFTEEN_MIN
    }
}

enum class HabitTimeOfDay(val displayName: String) {
    MORNING("Morning"),
    AFTERNOON("Afternoon"),
    EVENING("Evening"),
    ANYTIME("Anytime");

    companion object {
        fun fromRaw(raw: String): HabitTimeOfDay =
            entries.firstOrNull { it.name == raw } ?: ANYTIME
    }
}

@Keep
@IgnoreExtraProperties
data class ScheduleTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String = "",
    val dateKey: String = "",
    val startMinute: Long = 540L,
    val durationMinutes: Long = 30L,
    val category: String = TaskCategory.WORK.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val completed: Boolean = false,
    val reminderMinutesBefore: Long = ReminderOption.FIFTEEN_MIN.minutesBefore,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): TaskCategory = TaskCategory.fromRaw(category)
    fun priorityEnum(): TaskPriority = TaskPriority.fromRaw(priority)
    fun reminderEnum(): ReminderOption = ReminderOption.fromMinutes(reminderMinutesBefore)
}

@Keep
@IgnoreExtraProperties
data class DailyHabit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = TaskCategory.HEALTH.name,
    val preferredTime: String = HabitTimeOfDay.MORNING.name,
    val completedDates: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): TaskCategory = TaskCategory.fromRaw(category)
    fun preferredTimeEnum(): HabitTimeOfDay = HabitTimeOfDay.fromRaw(preferredTime)

    fun isCompletedOn(dateKey: String): Boolean = dateKey in completedDates

    fun currentStreak(todayKey: String = DateUtils.todayKey()): Int =
        DateUtils.computeCurrentStreak(completedDates, todayKey)

    fun bestStreak(): Int = DateUtils.computeBestStreak(completedDates)
}
