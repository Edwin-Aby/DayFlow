package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class TaskReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Scheduled Task"
        val timeLabel = intent.getStringExtra(EXTRA_TIME_LABEL) ?: "Soon"
        val categoryLabel = intent.getStringExtra(EXTRA_CATEGORY) ?: "Schedule"
        val notes = intent.getStringExtra(EXTRA_NOTES) ?: ""

        DayFlowNotificationManager.showTaskReminder(
            context = context,
            taskId = taskId,
            title = title,
            timeLabel = timeLabel,
            categoryLabel = categoryLabel,
            notes = notes
        )
    }

    companion object {
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TIME_LABEL = "extra_time_label"
        const val EXTRA_CATEGORY = "extra_category"
        const val EXTRA_NOTES = "extra_notes"
    }
}
