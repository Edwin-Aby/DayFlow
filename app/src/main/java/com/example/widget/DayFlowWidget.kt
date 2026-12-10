package com.example.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import com.example.MainActivity
import com.example.auth.LocalAuthManager
import com.example.data.local.DayFlowDatabase
import com.example.model.DailyHabit
import com.example.model.ScheduleTask
import com.example.notifications.TaskReminderScheduler
import com.example.util.DateUtils
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.util.Calendar

/** What the widget shows; loaded fresh from the database for the signed-in user. */
private data class WidgetSnapshot(
    val signedIn: Boolean,
    val todayKey: String,
    val tasks: List<ScheduleTask>,
    val habits: List<DailyHabit>
)

class DayFlowWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = loadSnapshot(context)
        val live = observeSnapshots(context.applicationContext)
        provideContent {
            // Glance keeps a session alive and recomposes it, so observe the database live here
            // instead of loading once: edits from the app or from the widget's own buttons show at once.
            val snapshot by live.collectAsState(initial)
            GlanceTheme {
                WidgetContent(snapshot)
            }
        }
    }

    companion object {
        /**
         * Ask the launcher to place the widget (Android 8+, launcher permitting). Returns false when
         * pinning isn't supported, so the caller can explain the manual way instead.
         */
        fun requestPin(context: Context): Boolean {
            val manager = android.appwidget.AppWidgetManager.getInstance(context)
            if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O ||
                !manager.isRequestPinAppWidgetSupported
            ) return false
            return manager.requestPinAppWidget(
                android.content.ComponentName(context, DayFlowWidgetReceiver::class.java), null, null
            )
        }

        /** Bumped on sign-in/out (and day rollover) so a live widget re-reads who is signed in. */
        private val sessionTick = MutableStateFlow(0L)

        /** Refresh every placed DayFlow widget (sign-in/out, or when no widget session is running). */
        suspend fun refresh(context: Context) {
            sessionTick.value = System.currentTimeMillis()
            runCatching { DayFlowWidget().updateAll(context.applicationContext) }
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        private fun observeSnapshots(context: Context): Flow<WidgetSnapshot> =
            sessionTick.flatMapLatest {
                val userId = LocalAuthManager.activeUserId(context)
                if (userId == null) {
                    flowOf(WidgetSnapshot(false, DateUtils.todayKey(), emptyList(), emptyList()))
                } else {
                    val db = DayFlowDatabase.getInstance(context)
                    combine(db.taskDao().observeByUser(userId), db.habitDao().observeByUser(userId)) { tasks, habits ->
                        val today = DateUtils.todayKey()
                        WidgetSnapshot(
                            signedIn = true,
                            todayKey = today,
                            tasks = tasks.map { it.toDomain() }.filter { it.dateKey == today }.sortedBy { it.startMinute },
                            habits = habits.map { it.toDomain() }.sortedBy { it.createdAtMillis }
                        )
                    }
                }
            }.flowOn(Dispatchers.IO)

        private suspend fun loadSnapshot(context: Context): WidgetSnapshot = withContext(Dispatchers.IO) {
            val today = DateUtils.todayKey()
            val userId = LocalAuthManager.activeUserId(context)
                ?: return@withContext WidgetSnapshot(false, today, emptyList(), emptyList())
            val db = DayFlowDatabase.getInstance(context)
            val tasks = db.taskDao().getAllByUser(userId)
                .map { it.toDomain() }
                .filter { it.dateKey == today }
                .sortedBy { it.startMinute }
            val habits = db.habitDao().getAllByUser(userId).map { it.toDomain() }.sortedBy { it.createdAtMillis }
            WidgetSnapshot(true, today, tasks, habits)
        }
    }
}

class DayFlowWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DayFlowWidget()
}

private val TaskIdKey = ActionParameters.Key<String>("taskId")
private val HabitIdKey = ActionParameters.Key<String>("habitId")

/** Mark a task done from the widget. Only touches the signed-in user's own task. */
class CompleteTaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val taskId = parameters[TaskIdKey] ?: return
        val userId = LocalAuthManager.activeUserId(context) ?: return
        withContext(Dispatchers.IO) {
            val dao = DayFlowDatabase.getInstance(context).taskDao()
            val task = dao.getById(taskId, userId) ?: return@withContext
            dao.updateCompletion(taskId, userId, !task.completed, System.currentTimeMillis())
            if (!task.completed) TaskReminderScheduler(context).cancelTask(taskId)
        }
        DayFlowWidget.refresh(context)
    }
}

/** Check / uncheck a habit for today from the widget. */
class ToggleHabitAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val habitId = parameters[HabitIdKey] ?: return
        val userId = LocalAuthManager.activeUserId(context) ?: return
        val today = DateUtils.todayKey()
        withContext(Dispatchers.IO) {
            val dao = DayFlowDatabase.getInstance(context).habitDao()
            val habit = dao.getById(habitId, userId) ?: return@withContext
            val dates = if (today in habit.completedDates) {
                habit.completedDates - today
            } else {
                (habit.completedDates + today).distinct().sorted().takeLast(365)
            }
            dao.upsert(habit.copy(completedDates = dates, updatedAtMillis = System.currentTimeMillis()))
        }
        DayFlowWidget.refresh(context)
    }
}

@Composable
private fun WidgetContent(s: WidgetSnapshot) {
    val colors = GlanceTheme.colors
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(colors.widgetBackground)
            .cornerRadius(20.dp)
            .padding(14.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "Today",
                    style = TextStyle(color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                )
                val done = s.tasks.count { it.completed }
                Text(
                    text = if (!s.signedIn) "Sign in to see your day" else if (s.tasks.isEmpty()) "No tasks planned" else "$done of ${s.tasks.size} done",
                    style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp)
                )
            }
            Box(
                modifier = GlanceModifier.size(32.dp).background(colors.primaryContainer).cornerRadius(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "+", style = TextStyle(color = colors.onPrimaryContainer, fontSize = 18.sp, fontWeight = FontWeight.Bold))
            }
        }

        if (!s.signedIn) return@Column
        Spacer(GlanceModifier.height(8.dp))

        val now = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }
        val pending = s.tasks.filter { !it.completed }
        // Show what's current/next first, then anything still pending from earlier today.
        val ordered = pending.filter { now < it.startMinute + it.durationMinutes } + pending.filter { now >= it.startMinute + it.durationMinutes }
        ordered.take(3).forEach { task -> TaskLine(task) }
        if (ordered.isEmpty() && s.tasks.isNotEmpty()) {
            Text(text = "All done for today 🎉", style = TextStyle(color = colors.onSurface, fontSize = 13.sp))
        }

        if (s.habits.isNotEmpty()) {
            Spacer(GlanceModifier.height(8.dp))
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                s.habits.take(3).forEach { habit ->
                    HabitChip(habit, done = habit.isCompletedOn(s.todayKey))
                    Spacer(GlanceModifier.width(6.dp))
                }
            }
        }
    }
}

@Composable
private fun TaskLine(task: ScheduleTask) {
    val colors = GlanceTheme.colors
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .size(22.dp)
                .cornerRadius(11.dp)
                .background(if (task.completed) colors.primary else colors.surfaceVariant)
                .clickable(actionRunCallback<CompleteTaskAction>(actionParametersOf(TaskIdKey to task.id))),
            contentAlignment = Alignment.Center
        ) {
            if (task.completed) Text("✓", style = TextStyle(color = colors.onPrimary, fontSize = 12.sp))
        }
        Spacer(GlanceModifier.width(10.dp))
        Text(
            text = DateUtils.formatMinutes(task.startMinute.toInt()),
            style = TextStyle(color = colors.onSurfaceVariant, fontSize = 12.sp)
        )
        Spacer(GlanceModifier.width(8.dp))
        Text(
            text = task.title,
            maxLines = 1,
            style = TextStyle(
                color = colors.onSurface,
                fontSize = 14.sp,
                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
            ),
            modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity<MainActivity>())
        )
    }
}

@Composable
private fun HabitChip(habit: DailyHabit, done: Boolean) {
    val colors = GlanceTheme.colors
    Box(
        modifier = GlanceModifier
            .background(if (done) colors.secondaryContainer else colors.surfaceVariant)
            .cornerRadius(12.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clickable(actionRunCallback<ToggleHabitAction>(actionParametersOf(HabitIdKey to habit.id)))
    ) {
        Text(
            text = (if (done) "✓ " else "○ ") + habit.title.take(14),
            maxLines = 1,
            style = TextStyle(
                color = if (done) colors.onSecondaryContainer else colors.onSurfaceVariant,
                fontSize = 12.sp
            )
        )
    }
}
