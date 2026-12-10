package com.example

import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.example.model.TaskRecurrence
import com.example.util.QuickAddParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickAddParserTest {
    private val thursday = "2026-12-10"

    @Test
    fun fullSentenceIsParsed() {
        val r = QuickAddParser.parse("Gym tomorrow 6pm 45m #health !high", thursday)!!
        assertEquals("Gym", r.title)
        assertEquals("2026-12-11", r.dateKey)
        assertEquals(18 * 60, r.startMinute)
        assertEquals(45, r.durationMinutes)
        assertEquals(TaskCategory.HEALTH, r.category)
        assertEquals(TaskPriority.HIGH, r.priority)
        assertEquals(listOf("health"), r.tags)
        assertEquals(TaskRecurrence.NONE, r.recurrence)
    }

    @Test
    fun plainTitleKeepsDefaults() {
        val r = QuickAddParser.parse("Call mom", thursday)!!
        assertEquals("Call mom", r.title)
        assertEquals(thursday, r.dateKey)
        assertNull(r.startMinute)
        assertNull(r.durationMinutes)
        assertNull(r.priority)
    }

    @Test
    fun timesAndDurations() {
        assertEquals(9 * 60 + 30, QuickAddParser.parse("Standup 9:30am", thursday)!!.startMinute)
        assertEquals(18 * 60, QuickAddParser.parse("Review 18:00", thursday)!!.startMinute)
        assertEquals(12 * 60, QuickAddParser.parse("Lunch noon", thursday)!!.startMinute)
        assertEquals(0, QuickAddParser.parse("Backup 12am", thursday)!!.startMinute)
        assertEquals(18 * 60, QuickAddParser.parse("Dinner at 6", thursday)!!.startMinute)
        assertEquals(10 * 60, QuickAddParser.parse("Meet at 10", thursday)!!.startMinute)
        assertEquals(90, QuickAddParser.parse("Study 1h30m", thursday)!!.durationMinutes)
        assertEquals(90, QuickAddParser.parse("Study 1.5h", thursday)!!.durationMinutes)
        assertEquals(20, QuickAddParser.parse("Walk for 20min", thursday)!!.durationMinutes)
        // A bare number is part of the title, not a time.
        assertEquals("Read 5 pages", QuickAddParser.parse("Read 5 pages", thursday)!!.title)
    }

    @Test
    fun weekdaysAndRepeats() {
        assertEquals("2026-12-11", QuickAddParser.parse("Demo fri", thursday)!!.dateKey)
        assertEquals(thursday, QuickAddParser.parse("Demo thursday", thursday)!!.dateKey)
        assertEquals("2026-12-14", QuickAddParser.parse("Plan monday", thursday)!!.dateKey)
        assertEquals("2026-12-18", QuickAddParser.parse("Retro next fri", thursday)!!.dateKey)

        assertEquals(TaskRecurrence.DAILY, QuickAddParser.parse("Meditate daily 7am", thursday)!!.recurrence)
        assertEquals(TaskRecurrence.DAILY, QuickAddParser.parse("Meditate every day", thursday)!!.recurrence)
        assertEquals(TaskRecurrence.WEEKDAYS, QuickAddParser.parse("Standup weekdays 9am", thursday)!!.recurrence)
        val everyMon = QuickAddParser.parse("Team sync every monday 10am", thursday)!!
        assertEquals(TaskRecurrence.WEEKLY, everyMon.recurrence)
        assertEquals("2026-12-14", everyMon.dateKey)
        assertEquals("Team sync", everyMon.title)
    }

    @Test
    fun emptyOrOnlyModifiersIsRejected() {
        assertNull(QuickAddParser.parse("   ", thursday))
        assertNull(QuickAddParser.parse("tomorrow 6pm #work", thursday))
    }
}
