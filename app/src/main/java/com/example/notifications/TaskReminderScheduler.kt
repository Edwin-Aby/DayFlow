package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.model.ScheduleTask
import com.example.util.DateUtils

interface ReminderScheduler {
    fun syncTasks(tasks: List<ScheduleTask>)
    fun cancelTask(taskId: String)
    fun cancelAllTracked()
}

class TaskReminderScheduler(context: Context) : ReminderScheduler {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)
    private val trackedTaskIds = mutableSetOf<String>()

    override fun syncTasks(tasks: List<ScheduleTask>) {
        DayFlowNotificationManager.ensureChannel(appContext)
        val now = System.currentTimeMillis()
        val activeIds = mutableSetOf<String>()

        for (task in tasks) {
            if (task.id.isBlank()) continue
            val triggerAt = DateUtils.triggerEpochMillis(
                dateKey = task.dateKey,
                startMinute = task.startMinute.toInt(),
                reminderMinutesBefore = task.reminderMinutesBefore
            )
            if (!task.completed && triggerAt != null && triggerAt > now) {
                activeIds.add(task.id)
                scheduleAlarm(task, triggerAt)
            } else {
                cancelTask(task.id)
            }
        }

        // Cancel alarms for tasks that were deleted or removed from the snapshot
        val staleIds = trackedTaskIds - activeIds
        staleIds.forEach { cancelTask(it) }
        trackedTaskIds.clear()
        trackedTaskIds.addAll(activeIds)
    }

    private fun scheduleAlarm(task: ScheduleTask, triggerAtMillis: Long) {
        val manager = alarmManager ?: return
        val pendingIntent = buildPendingIntent(task, PendingIntent.FLAG_UPDATE_CURRENT)
        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                manager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm denied; falling back to inexact alarm", e)
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    override fun cancelTask(taskId: String) {
        if (taskId.isBlank()) return
        val manager = alarmManager ?: return
        val intent = Intent(appContext, TaskReminderReceiver::class.java)
        val existing = PendingIntent.getBroadcast(
            appContext,
            taskId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing != null) {
            manager.cancel(existing)
            existing.cancel()
        }
        trackedTaskIds.remove(taskId)
    }

    override fun cancelAllTracked() {
        val ids = trackedTaskIds.toList()
        ids.forEach { cancelTask(it) }
        trackedTaskIds.clear()
    }

    private fun buildPendingIntent(task: ScheduleTask, flags: Int): PendingIntent {
        val intent = Intent(appContext, TaskReminderReceiver::class.java).apply {
            putExtra(TaskReminderReceiver.EXTRA_TASK_ID, task.id)
            putExtra(TaskReminderReceiver.EXTRA_TITLE, task.title)
            putExtra(
                TaskReminderReceiver.EXTRA_TIME_LABEL,
                DateUtils.formatMinutes(task.startMinute.toInt())
            )
            putExtra(TaskReminderReceiver.EXTRA_CATEGORY, task.categoryEnum().displayName)
            putExtra(TaskReminderReceiver.EXTRA_NOTES, task.notes)
        }
        return PendingIntent.getBroadcast(
            appContext,
            task.id.hashCode(),
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private companion object {
        const val TAG = "TaskReminderScheduler"
    }
}
