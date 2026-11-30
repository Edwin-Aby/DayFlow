package com.example.auth

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import com.example.data.local.DayFlowDatabase
import com.example.data.local.UserAccountDao
import com.example.data.local.UserAccountEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.UUID

data class LocalUserSession(
    val userId: String,
    val username: String
)

class LocalAuthManager(
    context: Context,
    private val userDao: UserAccountDao = DayFlowDatabase.getInstance(context).userAccountDao()
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _currentSession = MutableStateFlow<LocalUserSession?>(null)
    val currentSession: StateFlow<LocalUserSession?> = _currentSession.asStateFlow()

    private val _isInitializing = MutableStateFlow(true)
    val isInitializing: StateFlow<Boolean> = _isInitializing.asStateFlow()

    suspend fun restoreSession() {
        withContext(Dispatchers.IO) {
            try {
                ensureSampleAccountIfNeeded()
                val savedUserId = prefs.getString(KEY_ACTIVE_USER_ID, null)?.trim()
                if (!savedUserId.isNullOrEmpty()) {
                    val user = userDao.findById(savedUserId)
                    if (user != null) {
                        _currentSession.value = LocalUserSession(userId = user.id, username = user.username)
                    } else {
                        prefs.edit().remove(KEY_ACTIVE_USER_ID).apply()
                        _currentSession.value = null
                    }
                } else {
                    _currentSession.value = null
                }
            } finally {
                _isInitializing.value = false
            }
        }
    }

    suspend fun signIn(rawUsername: String, rawPassword: String): Result<LocalUserSession> {
        val username = rawUsername.trim()
        if (username.isEmpty() || rawPassword.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter both your username and password."))
        }

        return withContext(Dispatchers.IO) {
            try {
                val user = userDao.findByUsernameLower(username.lowercase())
                    ?: return@withContext Result.failure(IllegalArgumentException("Invalid username or password."))
                val matches = PasswordHasher.verifyPassword(
                    password = rawPassword,
                    saltBase64 = user.passwordSalt,
                    expectedHashBase64 = user.passwordHash
                )
                if (!matches) {
                    return@withContext Result.failure(IllegalArgumentException("Invalid username or password."))
                }

                val session = LocalUserSession(userId = user.id, username = user.username)
                prefs.edit().putString(KEY_ACTIVE_USER_ID, session.userId).apply()
                _currentSession.value = session
                Result.success(session)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Unable to sign in."))
            }
        }
    }

    suspend fun register(rawUsername: String, rawPassword: String, confirmPassword: String): Result<LocalUserSession> {
        val username = rawUsername.trim()
        if (username.length !in 3..24) {
            return Result.failure(IllegalArgumentException("Username must be 3 to 24 characters."))
        }
        if (!USERNAME_REGEX.matches(username)) {
            return Result.failure(IllegalArgumentException("Username may only use letters, numbers, '.', '-', or '_'."))
        }
        if (rawPassword.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }
        if (rawPassword.length > 128) {
            return Result.failure(IllegalArgumentException("Password must be 128 characters or fewer."))
        }
        if (rawPassword != confirmPassword) {
            return Result.failure(IllegalArgumentException("Passwords do not match."))
        }

        return withContext(Dispatchers.IO) {
            try {
                val lower = username.lowercase()
                if (userDao.findByUsernameLower(lower) != null) {
                    return@withContext Result.failure(IllegalArgumentException("That username is already taken."))
                }

                val salt = PasswordHasher.generateSalt()
                val hash = PasswordHasher.hashPassword(rawPassword, salt)
                val user = UserAccountEntity(
                    id = UUID.randomUUID().toString(),
                    username = username,
                    usernameLower = lower,
                    passwordHash = hash,
                    passwordSalt = salt,
                    createdAtMillis = System.currentTimeMillis()
                )
                userDao.insert(user)

                val session = LocalUserSession(userId = user.id, username = user.username)
                prefs.edit().putString(KEY_ACTIVE_USER_ID, session.userId).apply()
                _currentSession.value = session
                Result.success(session)
            } catch (e: CancellationException) {
                throw e
            } catch (_: SQLiteConstraintException) {
                Result.failure(IllegalArgumentException("That username is already taken."))
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Could not create account."))
            }
        }
    }

    fun signOut() {
        prefs.edit().remove(KEY_ACTIVE_USER_ID).apply()
        _currentSession.value = null
    }

    private suspend fun ensureSampleAccountIfNeeded() {
        if (userDao.countUsers() == 0) {
            val salt = PasswordHasher.generateSalt()
            val hash = PasswordHasher.hashPassword(SAMPLE_PASSWORD, salt)
            runCatching {
                userDao.insert(
                    UserAccountEntity(
                        id = UUID.randomUUID().toString(),
                        username = SAMPLE_USERNAME,
                        usernameLower = SAMPLE_USERNAME.lowercase(),
                        passwordHash = hash,
                        passwordSalt = salt,
                        createdAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    companion object {
        const val SAMPLE_USERNAME = "demo"
        const val SAMPLE_PASSWORD = "Focus2026!"
        private const val PREFS_NAME = "dayflow_auth_session"
        private const val KEY_ACTIVE_USER_ID = "active_user_id"
        private val USERNAME_REGEX = Regex("^[a-zA-Z0-9._-]+$")

        @Volatile
        private var INSTANCE: LocalAuthManager? = null

        fun getInstance(context: Context): LocalAuthManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocalAuthManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
