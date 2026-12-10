package com.example.util

import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.model.TaskRecurrence
import java.util.Calendar

/** What a quick-add line like "Gym tomorrow 6pm 45m #health !high" means. Null fields = not given. */
data class QuickAddResult(
    val title: String,
    val dateKey: String,
    val startMinute: Int?,
    val durationMinutes: Int?,
    val priority: TaskPriority?,
    val category: TaskCategory?,
    val tags: List<String>,
    val recurrence: TaskRecurrence
)

/**
 * Natural one-line task entry. Understands:
 * - dates: today, tomorrow/tmr, weekday names (mon, friday…), "next fri"
 * - times: 6pm, 6:30pm, 18:00, noon, "at 6" (1–7 read as pm)
 * - durations: 45m, 1h, 1.5h, 1h30m, "for 20min"
 * - #tags (a tag naming a category also sets it: #health), !high / !med / !low (or !1–!3)
 * - repeat: daily, every day, weekdays, weekly, every week, every monday
 * Everything else becomes the title. Pure Kotlin: no Android dependencies, fully unit-tested.
 */
object QuickAddParser {

    private val TIME_REGEX = Regex("""^(\d{1,2})(?::(\d{2}))?\s*(am|pm|a|p)?$""")
    private val MINUTES_REGEX = Regex("""^(\d{1,3})(m|min|mins|minute|minutes)$""")
    private val HOURS_REGEX = Regex("""^(\d{1,2}(?:\.\d+)?)(h|hr|hrs|hour|hours)$""")
    private val HOURS_MINUTES_REGEX = Regex("""^(\d{1,2})h(\d{1,2})m?$""")

    private val WEEKDAYS = mapOf(
        "sun" to Calendar.SUNDAY, "sunday" to Calendar.SUNDAY,
        "mon" to Calendar.MONDAY, "monday" to Calendar.MONDAY,
        "tue" to Calendar.TUESDAY, "tues" to Calendar.TUESDAY, "tuesday" to Calendar.TUESDAY,
        "wed" to Calendar.WEDNESDAY, "wednesday" to Calendar.WEDNESDAY,
        "thu" to Calendar.THURSDAY, "thur" to Calendar.THURSDAY, "thurs" to Calendar.THURSDAY, "thursday" to Calendar.THURSDAY,
        "fri" to Calendar.FRIDAY, "friday" to Calendar.FRIDAY,
        "sat" to Calendar.SATURDAY, "saturday" to Calendar.SATURDAY
    )

    fun parse(input: String, todayKey: String = DateUtils.todayKey()): QuickAddResult? {
        val tokens = input.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return null

        var dateKey = todayKey
        var startMinute: Int? = null
        var duration: Int? = null
        var priority: TaskPriority? = null
        var category: TaskCategory? = null
        var recurrence = TaskRecurrence.NONE
        val tags = mutableListOf<String>()
        val titleWords = mutableListOf<String>()

        var i = 0
        while (i < tokens.size) {
            val raw = tokens[i]
            val word = raw.lowercase().trimEnd(',', '.')
            val next = tokens.getOrNull(i + 1)?.lowercase()?.trimEnd(',', '.')

            when {
                word.startsWith("#") && word.length > 1 -> {
                    val tag = word.removePrefix("#").take(24)
                    TaskCategory.entries.firstOrNull { it.name.equals(tag, true) || it.displayName.equals(tag, true) }
                        ?.let { category = it }
                    tags += tag
                }
                word.startsWith("!") -> {
                    priority = when (word.removePrefix("!")) {
                        "high", "h", "1", "!!", "urgent" -> TaskPriority.HIGH
                        "med", "medium", "m", "2" -> TaskPriority.MEDIUM
                        "low", "l", "3" -> TaskPriority.LOW
                        else -> priority.also { titleWords += raw }
                    }
                }
                word == "today" || word == "tod" -> dateKey = todayKey
                word == "tomorrow" || word == "tmr" || word == "tmrw" -> dateKey = DateUtils.offsetDateKey(todayKey, 1)
                word == "daily" || word == "everyday" -> recurrence = TaskRecurrence.DAILY
                word == "weekdays" -> recurrence = TaskRecurrence.WEEKDAYS
                word == "weekly" -> recurrence = TaskRecurrence.WEEKLY
                word == "every" && next == "day" -> { recurrence = TaskRecurrence.DAILY; i++ }
                word == "every" && next == "weekday" -> { recurrence = TaskRecurrence.WEEKDAYS; i++ }
                word == "every" && next == "week" -> { recurrence = TaskRecurrence.WEEKLY; i++ }
                word == "every" && next != null && next in WEEKDAYS -> {
                    recurrence = TaskRecurrence.WEEKLY
                    dateKey = nextWeekday(todayKey, WEEKDAYS.getValue(next), skipWeek = false)
                    i++
                }
                word == "next" && next != null && next in WEEKDAYS -> {
                    dateKey = nextWeekday(todayKey, WEEKDAYS.getValue(next), skipWeek = true)
                    i++
                }
                word in WEEKDAYS -> dateKey = nextWeekday(todayKey, WEEKDAYS.getValue(word), skipWeek = false)
                word == "noon" -> startMinute = 12 * 60
                word == "at" && next != null && parseTime(next, bareHourAllowed = true) != null -> {
                    startMinute = parseTime(next, bareHourAllowed = true); i++
                }
                word == "for" && next != null && parseDuration(next) != null -> { duration = parseDuration(next); i++ }
                parseDuration(word) != null -> duration = parseDuration(word)
                parseTime(word, bareHourAllowed = false) != null -> startMinute = parseTime(word, bareHourAllowed = false)
                else -> titleWords += raw
            }
            i++
        }

        val title = titleWords.joinToString(" ").trim()
        if (title.isEmpty()) return null
        return QuickAddResult(
            title = title.take(120),
            dateKey = dateKey,
            startMinute = startMinute,
            durationMinutes = duration,
            priority = priority,
            category = category,
            tags = tags.distinct(),
            recurrence = recurrence
        )
    }

    /** "6pm", "6:30", "18:00"; a bare "6" only when [bareHourAllowed] (after "at"), where 1–7 means pm. */
    fun parseTime(token: String, bareHourAllowed: Boolean): Int? {
        val m = TIME_REGEX.matchEntire(token.lowercase()) ?: return null
        var hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].takeIf { it.isNotEmpty() }?.toInt() ?: 0
        val meridiem = m.groupValues[3]
        val hasColon = m.groupValues[2].isNotEmpty()
        if (meridiem.isEmpty() && !hasColon && !bareHourAllowed) return null
        if (minute > 59) return null
        when {
            meridiem.startsWith("p") -> { if (hour !in 1..12) return null; if (hour != 12) hour += 12 }
            meridiem.startsWith("a") -> { if (hour !in 1..12) return null; if (hour == 12) hour = 0 }
            !hasColon && hour in 1..7 -> hour += 12
        }
        if (hour !in 0..23) return null
        return hour * 60 + minute
    }

    fun parseDuration(token: String): Int? {
        val t = token.lowercase()
        MINUTES_REGEX.matchEntire(t)?.let { return it.groupValues[1].toInt().takeIf { m -> m in 5..1440 } }
        HOURS_MINUTES_REGEX.matchEntire(t)?.let {
            return (it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt()).takeIf { m -> m in 5..1440 }
        }
        HOURS_REGEX.matchEntire(t)?.let {
            return (it.groupValues[1].toDouble() * 60).toInt().takeIf { m -> m in 5..1440 }
        }
        return null
    }

    private fun nextWeekday(todayKey: String, targetDow: Int, skipWeek: Boolean): String {
        val todayDow = RecurrenceRules.dayOfWeek(todayKey) ?: return todayKey
        var delta = (targetDow - todayDow + 7) % 7
        if (skipWeek) delta += 7 // "next fri" = Friday of next week
        return DateUtils.offsetDateKey(todayKey, delta)
    }
}
