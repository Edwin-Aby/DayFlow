package com.example

import com.example.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DateUtilsTest {

    @Test
    fun `computeCurrentStreak counts consecutive days ending today`() {
        val today = "2026-11-29"
        val dates = listOf("2026-11-25", "2026-11-27", "2026-11-28", "2026-11-29")
        assertEquals(3, DateUtils.computeCurrentStreak(dates, today))
    }

    @Test
    fun `computeCurrentStreak preserves streak if yesterday completed and today pending`() {
        val today = "2026-11-29"
        val dates = listOf("2026-11-27", "2026-11-28")
        assertEquals(2, DateUtils.computeCurrentStreak(dates, today))
    }

    @Test
    fun `computeCurrentStreak resets to zero when missed yesterday and today`() {
        val today = "2026-11-29"
        val dates = listOf("2026-11-26", "2026-11-27")
        assertEquals(0, DateUtils.computeCurrentStreak(dates, today))
    }

    @Test
    fun `computeBestStreak finds longest historical run`() {
        val dates = listOf(
            "2026-11-01", "2026-11-02", "2026-11-03", "2026-11-04",
            "2026-11-10", "2026-11-11"
        )
        assertEquals(4, DateUtils.computeBestStreak(dates))
    }

    @Test
    fun `triggerEpochMillis subtracts reminder lead time and returns null when disabled`() {
        assertNull(DateUtils.triggerEpochMillis("2026-11-29", 540, -1L))
        val atStart = DateUtils.triggerEpochMillis("2026-11-29", 540, 0L)
        val fifteenBefore = DateUtils.triggerEpochMillis("2026-11-29", 540, 15L)
        assertNotNull(atStart)
        assertNotNull(fifteenBefore)
        assertEquals(15L * 60L * 1000L, atStart!! - fifteenBefore!!)
    }

    @Test
    fun `findNextFreeSlot returns open gap between scheduled blocks`() {
        val occupied = listOf(
            480 to 60,  // 8:00 - 9:00
            540 to 45,  // 9:00 - 9:45
            660 to 60   // 11:00 - 12:00
        )
        val slot = DateUtils.findNextFreeSlot(
            occupiedIntervals = occupied,
            searchStartMinute = 480,
            searchEndMinute = 1320,
            minGapMinutes = 30
        )
        assertNotNull(slot)
        assertEquals(585, slot!!.first) // 9:45 AM
        assertEquals(75, slot.second)  // 75m open until 11:00 AM
    }
}
