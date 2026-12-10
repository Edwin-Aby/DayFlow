package com.example.data

import com.example.model.DailyHabit
import com.example.model.ScheduleTask
import org.json.JSONArray
import org.json.JSONObject

/** Tasks and habits in a portable backup file. Contains no account credentials. */
data class BackupData(
    val tasks: List<ScheduleTask>,
    val habits: List<DailyHabit>,
    val exportedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Versioned JSON format for DayFlow backups. Decoding treats the file as untrusted input:
 * unknown versions are refused, sizes are capped and malformed entries are skipped.
 */
object BackupCodec {
    const val FORMAT_VERSION = 1
    private const val APP_ID = "DayFlow"
    private const val MAX_ITEMS = 20_000

    fun encode(data: BackupData): String {
        val tasks = JSONArray()
        data.tasks.forEach { t ->
            tasks.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("notes", t.notes)
                    .put("dateKey", t.dateKey)
                    .put("startMinute", t.startMinute)
                    .put("durationMinutes", t.durationMinutes)
                    .put("category", t.category)
                    .put("priority", t.priority)
                    .put("completed", t.completed)
                    .put("reminderMinutesBefore", t.reminderMinutesBefore)
                    .put("tags", JSONArray(t.tags))
                    .put("createdAtMillis", t.createdAtMillis)
                    .put("recurrence", t.recurrence)
                    .put("seriesId", t.seriesId ?: JSONObject.NULL)
            )
        }
        val habits = JSONArray()
        data.habits.forEach { h ->
            habits.put(
                JSONObject()
                    .put("id", h.id)
                    .put("title", h.title)
                    .put("category", h.category)
                    .put("preferredTime", h.preferredTime)
                    .put("completedDates", JSONArray(h.completedDates))
                    .put("createdAtMillis", h.createdAtMillis)
            )
        }
        return JSONObject()
            .put("app", APP_ID)
            .put("format", FORMAT_VERSION)
            .put("exportedAtMillis", data.exportedAtMillis)
            .put("tasks", tasks)
            .put("habits", habits)
            .toString(2)
    }

    /** Parse a backup file. Throws IllegalArgumentException with a user-readable reason if invalid. */
    fun decode(raw: String): BackupData {
        val root = runCatching { JSONObject(raw) }.getOrElse {
            throw IllegalArgumentException("This file isn't a DayFlow backup.")
        }
        require(root.optString("app") == APP_ID) { "This file isn't a DayFlow backup." }
        val version = root.optInt("format", -1)
        require(version in 1..FORMAT_VERSION) { "This backup was made by a newer version of DayFlow. Update the app first." }

        val tasksJson = root.optJSONArray("tasks") ?: JSONArray()
        val habitsJson = root.optJSONArray("habits") ?: JSONArray()
        require(tasksJson.length() + habitsJson.length() <= MAX_ITEMS) { "Backup is too large to import." }

        val tasks = (0 until tasksJson.length()).mapNotNull { i ->
            val o = tasksJson.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val title = o.optString("title").trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val dateKey = o.optString("dateKey").takeIf { DATE_KEY.matches(it) } ?: return@mapNotNull null
            ScheduleTask(
                id = id.take(64),
                title = title.take(120),
                notes = o.optString("notes").take(500),
                dateKey = dateKey,
                startMinute = o.optLong("startMinute", 540L).coerceIn(0L, 1439L),
                durationMinutes = o.optLong("durationMinutes", 30L).coerceIn(5L, 1440L),
                category = o.optString("category", "WORK"),
                priority = o.optString("priority", "MEDIUM"),
                completed = o.optBoolean("completed", false),
                reminderMinutesBefore = o.optLong("reminderMinutesBefore", 15L),
                tags = o.optJSONArray("tags").toStringList(),
                createdAtMillis = o.optLong("createdAtMillis", 0L),
                recurrence = o.optString("recurrence", "NONE"),
                seriesId = if (o.isNull("seriesId")) null else o.optString("seriesId").takeIf { it.isNotBlank() }?.take(64)
            )
        }
        val habits = (0 until habitsJson.length()).mapNotNull { i ->
            val o = habitsJson.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val title = o.optString("title").trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            DailyHabit(
                id = id.take(64),
                title = title.take(80),
                category = o.optString("category", "HEALTH"),
                preferredTime = o.optString("preferredTime", "ANYTIME"),
                completedDates = o.optJSONArray("completedDates").toStringList().filter { DATE_KEY.matches(it) }.takeLast(365),
                createdAtMillis = o.optLong("createdAtMillis", 0L)
            )
        }
        return BackupData(tasks = tasks, habits = habits, exportedAtMillis = root.optLong("exportedAtMillis", 0L))
    }

    private val DATE_KEY = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).trim().takeIf { s -> s.isNotEmpty() } }
    }
}
