package com.example.util

import com.example.model.TaskRecurrence
import java.util.Calendar

/** Pure date math for recurring tasks (no Android or database dependencies, so it is unit-tested). */
object RecurrenceRules {
    /** How far ahead occurrences are created. Topped up each time the app opens. */
    const val HORIZON_DAYS = 14

    /**
     * Occurrence dates for [recurrence] anchored on [anchorDateKey], strictly after [afterDateKey]
     * and up to and including [untilDateKey].
     */
    fun occurrencesBetween(
        anchorDateKey: String,
        recurrence: TaskRecurrence,
        afterDateKey: String,
        untilDateKey: String
    ): List<String> {
        if (recurrence == TaskRecurrence.NONE || untilDateKey <= afterDateKey) return emptyList()
        val anchorDow = dayOfWeek(anchorDateKey) ?: return emptyList()
        val result = mutableListOf<String>()
        var cursor = DateUtils.offsetDateKey(afterDateKey, 1)
        var guard = 0
        while (cursor <= untilDateKey && guard++ < 400) {
            val dow = dayOfWeek(cursor)
            val matches = when (recurrence) {
                TaskRecurrence.DAILY -> true
                TaskRecurrence.WEEKDAYS -> dow != Calendar.SATURDAY && dow != Calendar.SUNDAY
                TaskRecurrence.WEEKLY -> dow == anchorDow
                TaskRecurrence.NONE -> false
            }
            if (matches && cursor >= anchorDateKey) result += cursor
            cursor = DateUtils.offsetDateKey(cursor, 1)
        }
        return result
    }

    fun dayOfWeek(dateKey: String): Int? {
        val millis = DateUtils.dateKeyToEpochMillis(dateKey) ?: return null
        return Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.DAY_OF_WEEK)
    }
}
