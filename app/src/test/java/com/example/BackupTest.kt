package com.example

import com.example.data.BackupCodec
import com.example.data.BackupData
import com.example.data.ScheduleRepository
import com.example.data.local.TaskEntity
import com.example.model.DailyHabit
import com.example.model.ScheduleTask
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// org.json is only a stub on the plain JVM, so these run under Robolectric.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupTest {

    private val sample = BackupData(
        tasks = listOf(
            ScheduleTask(
                id = "t1", title = "Gym", dateKey = "2026-12-10", startMinute = 1080, durationMinutes = 45,
                category = "HEALTH", tags = listOf("health"), recurrence = "DAILY", seriesId = "s1"
            )
        ),
        habits = listOf(DailyHabit(id = "h1", title = "Read", completedDates = listOf("2026-12-09", "2026-12-10")))
    )

    @Test
    fun roundTripKeepsEverything() {
        val decoded = BackupCodec.decode(BackupCodec.encode(sample))
        val t = decoded.tasks.single()
        assertEquals("Gym", t.title)
        assertEquals(1080L, t.startMinute)
        assertEquals("DAILY", t.recurrence)
        assertEquals("s1", t.seriesId)
        assertEquals(listOf("health"), t.tags)
        assertEquals(listOf("2026-12-09", "2026-12-10"), decoded.habits.single().completedDates)
    }

    @Test
    fun rejectsFilesThatAreNotDayFlowBackups() {
        val err = runCatching { BackupCodec.decode("""{"hello":"world"}""") }.exceptionOrNull()
        assertTrue(err is IllegalArgumentException)
        val newer = runCatching { BackupCodec.decode("""{"app":"DayFlow","format":99}""") }.exceptionOrNull()
        assertTrue(newer?.message.orEmpty().contains("newer version"))
        assertTrue(runCatching { BackupCodec.decode("not json") }.isFailure)
    }

    @Test
    fun importMergesWithoutDuplicatesAndNeverTouchesOtherAccounts() = runTest {
        val taskDao = FakeTaskDao()
        val habitDao = FakeHabitDao()
        // Another local account already owns a task with id "t1".
        taskDao.upsert(
            TaskEntity(
                id = "t1", userId = "other", title = "Their task", notes = "", dateKey = "2026-12-10",
                startMinute = 0, durationMinutes = 30, category = "WORK", priority = "MEDIUM", completed = false,
                reminderMinutesBefore = -1, tags = emptyList(), createdAtMillis = 1, updatedAtMillis = 1
            )
        )
        val repo = ScheduleRepository(taskDao, habitDao, authorizedUserIdProvider = { "me" })

        assertEquals(1 to 1, repo.importBackup("me", sample).getOrThrow())
        assertEquals("Their task", taskDao.store.value.first { it.userId == "other" }.title)
        val mine = taskDao.store.value.filter { it.userId == "me" }
        assertEquals(1, mine.size)
        assertNotEquals("t1", mine.single().id)

        // Re-importing my own export updates in place instead of duplicating.
        val myExport = repo.exportBackup("me").getOrThrow()
        repo.importBackup("me", myExport).getOrThrow()
        assertEquals(1, taskDao.store.value.count { it.userId == "me" })
        assertEquals(1, habitDao.store.value.count { it.userId == "me" })
    }
}
