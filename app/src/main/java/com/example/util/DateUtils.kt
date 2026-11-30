package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object DateUtils {

    private fun dateFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }

    private fun headerFormat(): SimpleDateFormat =
        SimpleDateFormat("EEEE, MMM d", Locale.getDefault())

    private fun shortMonthDayFormat(): SimpleDateFormat =
        SimpleDateFormat("MMM d", Locale.getDefault())

    private fun dayOfWeekShortFormat(): SimpleDateFormat =
        SimpleDateFormat("EEE", Locale.getDefault())

    fun todayKey(): String = dateFormat().format(Calendar.getInstance().time)

    fun epochMillisToDateKey(epochMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        return dateFormat().format(cal.time)
    }

    fun dateKeyToEpochMillis(dateKey: String): Long? {
        val date = try {
            dateFormat().parse(dateKey)
        } catch (_: Exception) {
            null
        } ?: return null
        val cal = Calendar.getInstance().apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun offsetDateKey(baseKey: String, deltaDays: Int): String {
        val cal = parseCalendar(baseKey) ?: Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, deltaDays)
        return dateFormat().format(cal.time)
    }

    fun weekDayKeys(centerOrAnchorKey: String): List<String> {
        // Show 7 days starting 2 days before today or centered around selected date
        return (-2..4).map { offset -> offsetDateKey(centerOrAnchorKey, offset) }
    }

    fun lastNDaysKeys(n: Int, endKey: String = todayKey()): List<String> {
        return ((n - 1) downTo 0).map { offset -> offsetDateKey(endKey, -offset) }
    }

    fun formatHeaderDate(dateKey: String, today: String = todayKey()): String {
        val cal = parseCalendar(dateKey) ?: return dateKey
        return when (dateKey) {
            today -> "Today, ${shortMonthDayFormat().format(cal.time)}"
            offsetDateKey(today, 1) -> "Tomorrow, ${shortMonthDayFormat().format(cal.time)}"
            offsetDateKey(today, -1) -> "Yesterday, ${shortMonthDayFormat().format(cal.time)}"
            else -> headerFormat().format(cal.time)
        }
    }

    fun formatDayPill(dateKey: String): Pair<String, String> {
        val cal = parseCalendar(dateKey) ?: return "" to dateKey
        val dow = dayOfWeekShortFormat().format(cal.time).uppercase(Locale.getDefault())
        val dom = cal.get(Calendar.DAY_OF_MONTH).toString()
        return dow to dom
    }

    fun formatShortDayLabel(dateKey: String): String {
        val cal = parseCalendar(dateKey) ?: return dateKey
        return dayOfWeekShortFormat().format(cal.time).take(1)
    }

    fun formatShortMonthDay(dateKey: String): String {
        val cal = parseCalendar(dateKey) ?: return dateKey
        return shortMonthDayFormat().format(cal.time)
    }

    fun formatMinutes(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, 1439)
        val hour24 = clamped / 60
        val minute = clamped % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", hour12, minute, amPm)
    }

    fun formatMinutesShort24(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, 1439)
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
    }

    fun formatDuration(minutes: Int): String {
        val hrs = minutes / 60
        val mins = minutes % 60
        return when {
            hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
            hrs > 0 -> "${hrs}h"
            else -> "${mins}m"
        }
    }

    fun triggerEpochMillis(
        dateKey: String,
        startMinute: Int,
        reminderMinutesBefore: Long
    ): Long? {
        if (reminderMinutesBefore < 0L) return null
        val cal = parseCalendar(dateKey) ?: return null
        val clampedMinute = startMinute.coerceIn(0, 1439)
        cal.set(Calendar.HOUR_OF_DAY, clampedMinute / 60)
        cal.set(Calendar.MINUTE, clampedMinute % 60)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.MINUTE, -reminderMinutesBefore.toInt())
        return cal.timeInMillis
    }

    fun computeCurrentStreak(completedDates: List<String>, todayKey: String = todayKey()): Int {
        if (completedDates.isEmpty()) return 0
        val dateSet = completedDates.toHashSet()
        var cursor = if (todayKey in dateSet) {
            todayKey
        } else {
            val yesterday = offsetDateKey(todayKey, -1)
            if (yesterday in dateSet) yesterday else return 0
        }
        var streak = 0
        while (cursor in dateSet && streak < 366) {
            streak++
            cursor = offsetDateKey(cursor, -1)
        }
        return streak
    }

    fun computeBestStreak(completedDates: List<String>): Int {
        if (completedDates.isEmpty()) return 0
        val sortedUnique = completedDates.distinct().sorted()
        var best = 0
        var current = 0
        var prevKey: String? = null
        for (key in sortedUnique) {
            current = if (prevKey != null && offsetDateKey(prevKey, 1) == key) {
                current + 1
            } else {
                1
            }
            if (current > best) best = current
            prevKey = key
        }
        return best
    }

    fun findNextFreeSlot(
        occupiedIntervals: List<Pair<Int, Int>>,
        searchStartMinute: Int = 480,
        searchEndMinute: Int = 1320,
        minGapMinutes: Int = 30
    ): Pair<Int, Int>? {
        val startBound = searchStartMinute.coerceIn(0, 1439)
        val endBound = searchEndMinute.coerceIn(startBound + 1, 1440)
        val intervals = occupiedIntervals
            .map { (start, duration) ->
                val s = start.coerceIn(0, 1439)
                val e = (start + duration.coerceAtLeast(5)).coerceIn(s, 1440)
                s to e
            }
            .filter { it.second > startBound && it.first < endBound }
            .sortedBy { it.first }

        var cursor = startBound
        for ((s, e) in intervals) {
            if (s - cursor >= minGapMinutes) {
                return cursor to (s - cursor)
            }
            if (e > cursor) {
                cursor = e
            }
        }
        return if (endBound - cursor >= minGapMinutes) {
            cursor to (endBound - cursor)
        } else {
            null
        }
    }

    private fun parseCalendar(dateKey: String): Calendar? {
        val parsed = try {
            dateFormat().parse(dateKey)
        } catch (_: Exception) {
            null
        } ?: return null
        return Calendar.getInstance().apply { time = parsed }
    }
}
