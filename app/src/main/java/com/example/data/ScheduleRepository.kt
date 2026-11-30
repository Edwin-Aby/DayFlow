package com.example.data

import android.content.Context
import com.example.R
import com.example.model.DailyHabit
import com.example.model.HabitTimeOfDay
import com.example.model.ReminderOption
import com.example.model.ScheduleTask
import com.example.model.TaskCategory
import com.example.model.TaskPriority
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ScheduleRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeTasks(userId: String): Flow<List<ScheduleTask>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/tasks"
        emitAll(
            db.collection("users").document(userId).collection("tasks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScheduleTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeHabits(userId: String): Flow<List<DailyHabit>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/habits"
        emitAll(
            db.collection("users").document(userId).collection("habits")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DailyHabit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTask(
        userId: String,
        title: String,
        notes: String,
        dateKey: String,
        startMinute: Long,
        durationMinutes: Long,
        category: TaskCategory,
        priority: TaskPriority,
        reminderOption: ReminderOption
    ): Result<String> {
        var docPath = "users/$userId/tasks"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val trimmedTitle = title.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 120) {
                "Task title must be between 1 and 120 characters."
            }
            val trimmedNotes = notes.trim().take(500)
            require(DATE_KEY_REGEX.matches(dateKey)) { "Invalid date format." }
            require(startMinute in 0L..1439L) { "Start time out of range." }
            require(durationMinutes in 5L..1440L) { "Duration must be between 5 and 1440 minutes." }

            val docRef = db.collection("users").document(uid).collection("tasks").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "title" to trimmedTitle,
                "dateKey" to dateKey,
                "startMinute" to startMinute,
                "durationMinutes" to durationMinutes,
                "category" to category.name,
                "priority" to priority.name,
                "completed" to false,
                "reminderMinutesBefore" to reminderOption.minutesBefore,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (trimmedNotes.isNotEmpty()) {
                payload["notes"] = trimmedNotes
            }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        userId: String,
        taskId: String,
        title: String,
        notes: String,
        dateKey: String,
        startMinute: Long,
        durationMinutes: Long,
        category: TaskCategory,
        priority: TaskPriority,
        completed: Boolean,
        reminderOption: ReminderOption
    ): Result<Unit> {
        var docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(taskId.isNotBlank()) { "Task ID must not be blank." }
            val trimmedTitle = title.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 120) {
                "Task title must be between 1 and 120 characters."
            }
            val trimmedNotes = notes.trim().take(500)
            require(DATE_KEY_REGEX.matches(dateKey)) { "Invalid date format." }
            require(startMinute in 0L..1439L) { "Start time out of range." }
            require(durationMinutes in 5L..1440L) { "Duration must be between 5 and 1440 minutes." }

            val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
            docPath = docRef.path

            val updates = mapOf(
                "title" to trimmedTitle,
                "notes" to trimmedNotes,
                "dateKey" to dateKey,
                "startMinute" to startMinute,
                "durationMinutes" to durationMinutes,
                "category" to category.name,
                "priority" to priority.name,
                "completed" to completed,
                "reminderMinutesBefore" to reminderOption.minutesBefore,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompletion(
        userId: String,
        taskId: String,
        completed: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(taskId.isNotBlank()) { "Task ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        var docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(taskId.isNotBlank()) { "Task ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addHabit(
        userId: String,
        title: String,
        category: TaskCategory,
        preferredTime: HabitTimeOfDay
    ): Result<String> {
        var docPath = "users/$userId/habits"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val trimmedTitle = title.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 80) {
                "Habit title must be between 1 and 80 characters."
            }

            val docRef = db.collection("users").document(uid).collection("habits").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to trimmedTitle,
                "category" to category.name,
                "preferredTime" to preferredTime.name,
                "completedDates" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateHabit(
        userId: String,
        habitId: String,
        title: String,
        category: TaskCategory,
        preferredTime: HabitTimeOfDay
    ): Result<Unit> {
        var docPath = "users/$userId/habits/$habitId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(habitId.isNotBlank()) { "Habit ID must not be blank." }
            val trimmedTitle = title.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 80) {
                "Habit title must be between 1 and 80 characters."
            }

            val docRef = db.collection("users").document(uid).collection("habits").document(habitId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to trimmedTitle,
                    "category" to category.name,
                    "preferredTime" to preferredTime.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleHabitDate(
        userId: String,
        habit: DailyHabit,
        dateKey: String
    ): Result<Unit> {
        var docPath = "users/$userId/habits/${habit.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(habit.id.isNotBlank()) { "Habit ID must not be blank." }
            require(DATE_KEY_REGEX.matches(dateKey)) { "Invalid date key." }

            val updatedDates = if (dateKey in habit.completedDates) {
                habit.completedDates.filter { it != dateKey }
            } else {
                (habit.completedDates + dateKey).distinct().sorted().takeLast(365)
            }

            val docRef = db.collection("users").document(uid).collection("habits").document(habit.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completedDates" to updatedDates,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteHabit(userId: String, habitId: String): Result<Unit> {
        var docPath = "users/$userId/habits/$habitId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(habitId.isNotBlank()) { "Habit ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("habits").document(habitId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private companion object {
        val DATE_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    }
}
