package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.model.DailyHabit
import com.example.model.ScheduleTask
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

@Entity(
    tableName = "users",
    indices = [Index(value = ["usernameLower"], unique = true)]
)
data class UserAccountEntity(
    @PrimaryKey val id: String,
    val username: String,
    val usernameLower: String,
    val passwordHash: String,
    val passwordSalt: String,
    val createdAtMillis: Long
)

@Entity(
    tableName = "tasks",
    indices = [Index(value = ["userId", "dateKey"])]
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val notes: String,
    val dateKey: String,
    val startMinute: Long,
    val durationMinutes: Long,
    val category: String,
    val priority: String,
    val completed: Boolean,
    val reminderMinutesBefore: Long,
    val tags: List<String>,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): ScheduleTask = ScheduleTask(
        id = id,
        userId = userId,
        title = title,
        notes = notes,
        dateKey = dateKey,
        startMinute = startMinute,
        durationMinutes = durationMinutes,
        category = category,
        priority = priority,
        completed = completed,
        reminderMinutesBefore = reminderMinutesBefore,
        tags = tags,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(
    tableName = "habits",
    indices = [Index(value = ["userId"])]
)
data class HabitEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val category: String,
    val preferredTime: String,
    val completedDates: List<String>,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): DailyHabit = DailyHabit(
        id = id,
        userId = userId,
        title = title,
        category = category,
        preferredTime = preferredTime,
        completedDates = completedDates,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

class DayFlowTypeConverters {
    @TypeConverter
    fun fromStringList(value: List<String>): String {
        val json = JSONArray()
        value.forEach { json.put(it) }
        return json.toString()
    }

    @TypeConverter
    fun toStringList(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val item = array.optString(i, "").trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

@Dao
interface UserAccountDao {
    @Query("SELECT COUNT(*) FROM users")
    suspend fun countUsers(): Int

    @Query("SELECT * FROM users WHERE usernameLower = :usernameLower LIMIT 1")
    suspend fun findByUsernameLower(usernameLower: String): UserAccountEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun findById(userId: String): UserAccountEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserAccountEntity)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE userId = :userId ORDER BY dateKey ASC, startMinute ASC")
    fun observeByUser(userId: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :taskId AND userId = :userId LIMIT 1")
    suspend fun getById(taskId: String, userId: String): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)

    @Query("UPDATE tasks SET completed = :completed, updatedAtMillis = :updatedAtMillis WHERE id = :taskId AND userId = :userId")
    suspend fun updateCompletion(taskId: String, userId: String, completed: Boolean, updatedAtMillis: Long)

    @Query("DELETE FROM tasks WHERE id = :taskId AND userId = :userId")
    suspend fun deleteById(taskId: String, userId: String)
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE userId = :userId ORDER BY createdAtMillis ASC")
    fun observeByUser(userId: String): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE id = :habitId AND userId = :userId LIMIT 1")
    suspend fun getById(habitId: String, userId: String): HabitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(habit: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :habitId AND userId = :userId")
    suspend fun deleteById(habitId: String, userId: String)
}

@Database(
    entities = [UserAccountEntity::class, TaskEntity::class, HabitEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(DayFlowTypeConverters::class)
abstract class DayFlowDatabase : RoomDatabase() {
    abstract fun userAccountDao(): UserAccountDao
    abstract fun taskDao(): TaskDao
    abstract fun habitDao(): HabitDao

    companion object {
        @Volatile
        private var INSTANCE: DayFlowDatabase? = null

        fun getInstance(context: Context): DayFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DayFlowDatabase::class.java,
                    "dayflow.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
