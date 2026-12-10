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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    val createdAtMillis: Long,
    val role: String = "STANDARD",
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val recoveryCodeHash: String? = null,
    val recoveryCodeSalt: String? = null,
    val deviceUnlockEnabled: Boolean = false,
    val failedLoginAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L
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
    val updatedAtMillis: Long,
    val recurrence: String = "NONE",
    val seriesId: String? = null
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
        updatedAtMillis = updatedAtMillis,
        recurrence = recurrence,
        seriesId = seriesId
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

    @Query("SELECT * FROM users WHERE deviceUnlockEnabled = 1 ORDER BY createdAtMillis ASC LIMIT 1")
    suspend fun findFirstDeviceUnlockUser(): UserAccountEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserAccountEntity)

    @Query("UPDATE users SET failedLoginAttempts = :attempts, lockoutUntilMillis = :lockoutUntilMillis WHERE id = :userId")
    suspend fun updateAuthLockout(userId: String, attempts: Int, lockoutUntilMillis: Long)

    @Query("UPDATE users SET pinHash = :pinHash, pinSalt = :pinSalt WHERE id = :userId")
    suspend fun updatePin(userId: String, pinHash: String?, pinSalt: String?)

    @Query("UPDATE users SET passwordHash = :passwordHash, passwordSalt = :passwordSalt, failedLoginAttempts = 0, lockoutUntilMillis = 0 WHERE id = :userId")
    suspend fun updatePassword(userId: String, passwordHash: String, passwordSalt: String)

    @Query("UPDATE users SET deviceUnlockEnabled = :enabled WHERE id = :userId")
    suspend fun updateDeviceUnlock(userId: String, enabled: Boolean)

    @Query("UPDATE users SET recoveryCodeHash = :hash, recoveryCodeSalt = :salt WHERE id = :userId")
    suspend fun updateRecoveryCode(userId: String, hash: String, salt: String)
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

    @Query("SELECT * FROM tasks WHERE userId = :userId")
    suspend fun getAllByUser(userId: String): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE userId = :userId AND seriesId IS NOT NULL")
    suspend fun getSeriesTasks(userId: String): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE userId = :userId AND seriesId = :seriesId AND dateKey > :afterDateKey")
    suspend fun deleteSeriesAfter(userId: String, seriesId: String, afterDateKey: String): Int

    @Query("UPDATE tasks SET recurrence = 'NONE' WHERE userId = :userId AND seriesId = :seriesId")
    suspend fun endSeries(userId: String, seriesId: String)

    @Query("SELECT COUNT(*) FROM tasks WHERE userId = :userId AND seriesId = :seriesId AND dateKey = :dateKey AND id != :excludeId")
    suspend fun countSeriesOnDate(userId: String, seriesId: String, dateKey: String, excludeId: String): Int

    @Query("DELETE FROM tasks WHERE userId = :userId AND id IN (:ids)")
    suspend fun deleteByIds(userId: String, ids: List<String>)

    /** IDs from [ids] that already belong to a different account (so an import must not reuse them). */
    @Query("SELECT id FROM tasks WHERE id IN (:ids) AND userId != :userId")
    suspend fun findForeignIds(ids: List<String>, userId: String): List<String>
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

    @Query("SELECT * FROM habits WHERE userId = :userId")
    suspend fun getAllByUser(userId: String): List<HabitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(habits: List<HabitEntity>)

    @Query("SELECT id FROM habits WHERE id IN (:ids) AND userId != :userId")
    suspend fun findForeignIds(ids: List<String>, userId: String): List<String>
}

@Database(
    entities = [UserAccountEntity::class, TaskEntity::class, HabitEntity::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(DayFlowTypeConverters::class)
abstract class DayFlowDatabase : RoomDatabase() {
    abstract fun userAccountDao(): UserAccountDao
    abstract fun taskDao(): TaskDao
    abstract fun habitDao(): HabitDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE users ADD COLUMN role TEXT NOT NULL DEFAULT 'STANDARD'")
                db.execSQL("ALTER TABLE users ADD COLUMN pinHash TEXT")
                db.execSQL("ALTER TABLE users ADD COLUMN pinSalt TEXT")
                db.execSQL("ALTER TABLE users ADD COLUMN recoveryCodeHash TEXT")
                db.execSQL("ALTER TABLE users ADD COLUMN recoveryCodeSalt TEXT")
                db.execSQL("ALTER TABLE users ADD COLUMN deviceUnlockEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE users ADD COLUMN failedLoginAttempts INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE users ADD COLUMN lockoutUntilMillis INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v3: recurring tasks (recurrence rule + series link). Additive, so existing data is kept. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN recurrence TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE tasks ADD COLUMN seriesId TEXT")
            }
        }

        @Volatile
        private var INSTANCE: DayFlowDatabase? = null

        fun getInstance(context: Context): DayFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DayFlowDatabase::class.java,
                    "dayflow.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
