package com.example.auth

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import com.example.data.local.DayFlowDatabase
import com.example.data.local.UserAccountDao
import com.example.data.local.UserAccountEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.UUID

data class LocalUserSession(
    val userId: String,
    val username: String,
    val role: String = "STANDARD",
    val hasQuickPin: Boolean = false,
    val deviceUnlockEnabled: Boolean = false
)

data class RegistrationResult(
    val session: LocalUserSession,
    val recoveryKey: String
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
                        _currentSession.value = user.toSession()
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

    suspend fun hasDeviceUnlockAccount(): Boolean {
        return withContext(Dispatchers.IO) {
            runCatching { userDao.findFirstDeviceUnlockUser() != null }.getOrDefault(false)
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
                checkLockout(user)?.let { msg ->
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val matches = PasswordHasher.verifyPassword(
                    password = rawPassword,
                    saltBase64 = user.passwordSalt,
                    expectedHashBase64 = user.passwordHash
                )
                if (!matches) {
                    val lockoutMsg = recordFailedAttempt(user)
                    return@withContext Result.failure(IllegalArgumentException(lockoutMsg))
                }

                activateSession(user)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Unable to sign in."))
            }
        }
    }

    suspend fun signInWithPin(rawUsername: String, rawPin: String): Result<LocalUserSession> {
        val username = rawUsername.trim()
        val pin = rawPin.trim()
        if (username.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your username."))
        }
        if (!PIN_REGEX.matches(pin)) {
            return Result.failure(IllegalArgumentException("Enter a valid 4 to 8 digit PIN."))
        }

        return withContext(Dispatchers.IO) {
            try {
                val user = userDao.findByUsernameLower(username.lowercase())
                    ?: return@withContext Result.failure(IllegalArgumentException("Invalid username or Quick PIN."))
                checkLockout(user)?.let { msg ->
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val hash = user.pinHash
                val salt = user.pinSalt
                if (hash.isNullOrEmpty() || salt.isNullOrEmpty()) {
                    return@withContext Result.failure(
                        IllegalStateException("Quick PIN is not set for @$username. Sign in with password first and set a PIN in Preferences.")
                    )
                }
                val matches = PasswordHasher.verifyPassword(
                    password = pin,
                    saltBase64 = salt,
                    expectedHashBase64 = hash
                )
                if (!matches) {
                    val lockoutMsg = recordFailedAttempt(user, label = "Quick PIN")
                    return@withContext Result.failure(IllegalArgumentException(lockoutMsg))
                }

                activateSession(user)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Unable to sign in with Quick PIN."))
            }
        }
    }

    suspend fun signInWithRecoveryKey(
        rawUsername: String,
        rawRecoveryKey: String,
        rawNewPassword: String = ""
    ): Result<LocalUserSession> {
        val username = rawUsername.trim()
        val recoveryKey = rawRecoveryKey.trim().uppercase()
        val newPassword = rawNewPassword

        if (username.isEmpty() || recoveryKey.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter both your username and recovery key."))
        }
        if (newPassword.isNotEmpty() && newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }
        if (newPassword.length > 128) {
            return Result.failure(IllegalArgumentException("New password must be 128 characters or fewer."))
        }

        return withContext(Dispatchers.IO) {
            try {
                val user = userDao.findByUsernameLower(username.lowercase())
                    ?: return@withContext Result.failure(IllegalArgumentException("Invalid username or recovery key."))
                checkLockout(user)?.let { msg ->
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val hash = user.recoveryCodeHash
                val salt = user.recoveryCodeSalt
                if (hash.isNullOrEmpty() || salt.isNullOrEmpty()) {
                    return@withContext Result.failure(IllegalStateException("No recovery key registered for @$username."))
                }
                val matches = PasswordHasher.verifyPassword(
                    password = recoveryKey,
                    saltBase64 = salt,
                    expectedHashBase64 = hash
                )
                if (!matches) {
                    val lockoutMsg = recordFailedAttempt(user, label = "recovery key")
                    return@withContext Result.failure(IllegalArgumentException(lockoutMsg))
                }

                if (newPassword.isNotEmpty()) {
                    val newSalt = PasswordHasher.generateSalt()
                    val newHash = PasswordHasher.hashPassword(newPassword, newSalt)
                    userDao.updatePassword(user.id, newHash, newSalt)
                }

                val refreshed = userDao.findById(user.id) ?: user
                activateSession(refreshed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Recovery sign-in failed."))
            }
        }
    }

    suspend fun signInWithDeviceUnlock(rawUsername: String): Result<LocalUserSession> {
        val username = rawUsername.trim()
        return withContext(Dispatchers.IO) {
            try {
                val user = if (username.isNotEmpty()) {
                    userDao.findByUsernameLower(username.lowercase())
                        ?: return@withContext Result.failure(IllegalArgumentException("Account @$username not found."))
                } else {
                    userDao.findFirstDeviceUnlockUser()
                        ?: return@withContext Result.failure(
                            IllegalStateException("Device Lock sign-in is not enabled yet. Sign in with Password or Quick PIN and enable it in Preferences.")
                        )
                }
                if (!user.deviceUnlockEnabled) {
                    return@withContext Result.failure(
                        IllegalStateException("Device Lock sign-in is disabled for @${user.username}. Enable it in Preferences first.")
                    )
                }
                checkLockout(user)?.let { msg ->
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                activateSession(user)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Device unlock sign-in failed."))
            }
        }
    }

    suspend fun register(
        rawUsername: String,
        rawPassword: String,
        confirmPassword: String,
        rawQuickPin: String = ""
    ): Result<RegistrationResult> {
        val username = rawUsername.trim()
        val pin = rawQuickPin.trim()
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
        if (pin.isNotEmpty() && !PIN_REGEX.matches(pin)) {
            return Result.failure(IllegalArgumentException("Optional Quick PIN must be 4 to 8 digits."))
        }

        return withContext(Dispatchers.IO) {
            try {
                val lower = username.lowercase()
                if (userDao.findByUsernameLower(lower) != null) {
                    return@withContext Result.failure(IllegalArgumentException("That username is already taken."))
                }

                val salt = PasswordHasher.generateSalt()
                val hash = PasswordHasher.hashPassword(rawPassword, salt)

                val pinSalt = if (pin.isNotEmpty()) PasswordHasher.generateSalt() else null
                val pinHash = if (pin.isNotEmpty() && pinSalt != null) {
                    PasswordHasher.hashPassword(pin, pinSalt)
                } else null

                val recoveryKey = PasswordHasher.generateRecoveryKey()
                val recoverySalt = PasswordHasher.generateSalt()
                val recoveryHash = PasswordHasher.hashPassword(recoveryKey, recoverySalt)

                val user = UserAccountEntity(
                    id = UUID.randomUUID().toString(),
                    username = username,
                    usernameLower = lower,
                    passwordHash = hash,
                    passwordSalt = salt,
                    createdAtMillis = System.currentTimeMillis(),
                    role = "STANDARD",
                    pinHash = pinHash,
                    pinSalt = pinSalt,
                    recoveryCodeHash = recoveryHash,
                    recoveryCodeSalt = recoverySalt,
                    deviceUnlockEnabled = false
                )
                userDao.insert(user)

                val session = user.toSession()
                prefs.edit().putString(KEY_ACTIVE_USER_ID, session.userId).apply()
                _currentSession.value = session
                Result.success(RegistrationResult(session = session, recoveryKey = recoveryKey))
            } catch (e: CancellationException) {
                throw e
            } catch (_: SQLiteConstraintException) {
                Result.failure(IllegalArgumentException("That username is already taken."))
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Could not create account."))
            }
        }
    }

    suspend fun updateQuickPin(rawPin: String): Result<Unit> {
        val active = _currentSession.value
            ?: return Result.failure(SecurityException("Sign in required."))
        val pin = rawPin.trim()
        if (!PIN_REGEX.matches(pin)) {
            return Result.failure(IllegalArgumentException("Quick PIN must be 4 to 8 digits."))
        }
        return withContext(Dispatchers.IO) {
            try {
                val salt = PasswordHasher.generateSalt()
                val hash = PasswordHasher.hashPassword(pin, salt)
                userDao.updatePin(active.userId, hash, salt)
                val updated = userDao.findById(active.userId)?.toSession() ?: active.copy(hasQuickPin = true)
                _currentSession.value = updated
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Could not save Quick PIN."))
            }
        }
    }

    suspend fun clearQuickPin(): Result<Unit> {
        val active = _currentSession.value
            ?: return Result.failure(SecurityException("Sign in required."))
        return withContext(Dispatchers.IO) {
            try {
                userDao.updatePin(active.userId, null, null)
                val updated = userDao.findById(active.userId)?.toSession() ?: active.copy(hasQuickPin = false)
                _currentSession.value = updated
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Could not remove Quick PIN."))
            }
        }
    }

    suspend fun setDeviceUnlockEnabled(enabled: Boolean): Result<Unit> {
        val active = _currentSession.value
            ?: return Result.failure(SecurityException("Sign in required."))
        return withContext(Dispatchers.IO) {
            try {
                userDao.updateDeviceUnlock(active.userId, enabled)
                val updated = userDao.findById(active.userId)?.toSession()
                    ?: active.copy(deviceUnlockEnabled = enabled)
                _currentSession.value = updated
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Could not update Device Lock setting."))
            }
        }
    }

    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): Result<Unit> {
        val active = _currentSession.value
            ?: return Result.failure(SecurityException("Sign in required."))
        if (currentPassword.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your current password."))
        }
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }
        if (newPassword.length > 128) {
            return Result.failure(IllegalArgumentException("New password must be 128 characters or fewer."))
        }
        if (newPassword != confirmPassword) {
            return Result.failure(IllegalArgumentException("New passwords do not match."))
        }

        return withContext(Dispatchers.IO) {
            try {
                val user = userDao.findById(active.userId)
                    ?: return@withContext Result.failure(SecurityException("Account not found."))
                val matches = PasswordHasher.verifyPassword(
                    password = currentPassword,
                    saltBase64 = user.passwordSalt,
                    expectedHashBase64 = user.passwordHash
                )
                if (!matches) {
                    return@withContext Result.failure(IllegalArgumentException("Current password is incorrect."))
                }
                val newSalt = PasswordHasher.generateSalt()
                val newHash = PasswordHasher.hashPassword(newPassword, newSalt)
                userDao.updatePassword(user.id, newHash, newSalt)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Could not update password."))
            }
        }
    }

    suspend fun regenerateRecoveryKey(): Result<String> {
        val active = _currentSession.value
            ?: return Result.failure(SecurityException("Sign in required."))
        return withContext(Dispatchers.IO) {
            try {
                val key = PasswordHasher.generateRecoveryKey()
                val salt = PasswordHasher.generateSalt()
                val hash = PasswordHasher.hashPassword(key, salt)
                userDao.updateRecoveryCode(active.userId, hash, salt)
                Result.success(key)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Could not regenerate recovery key."))
            }
        }
    }

    fun signOut() {
        prefs.edit().remove(KEY_ACTIVE_USER_ID).apply()
        _currentSession.value = null
    }

    private fun checkLockout(user: UserAccountEntity): String? {
        val now = System.currentTimeMillis()
        if (user.lockoutUntilMillis > now) {
            val remainingSecs = ((user.lockoutUntilMillis - now) / 1000L).coerceAtLeast(1L)
            return "Too many failed attempts. Try again in ${remainingSecs}s."
        }
        return null
    }

    private suspend fun recordFailedAttempt(user: UserAccountEntity, label: String = "username or password"): String {
        val nextAttempts = user.failedLoginAttempts + 1
        return if (nextAttempts >= MAX_FAILED_ATTEMPTS) {
            val until = System.currentTimeMillis() + LOCKOUT_DURATION_MS
            userDao.updateAuthLockout(user.id, 0, until)
            "Too many failed attempts. Account locked for 30 seconds."
        } else {
            userDao.updateAuthLockout(user.id, nextAttempts, 0L)
            val remaining = MAX_FAILED_ATTEMPTS - nextAttempts
            "Invalid $label ($remaining attempts remaining before 30s cooldown)."
        }
    }

    private suspend fun activateSession(user: UserAccountEntity): Result<LocalUserSession> {
        if (user.failedLoginAttempts > 0 || user.lockoutUntilMillis > 0L) {
            userDao.updateAuthLockout(user.id, 0, 0L)
        }
        val session = user.toSession()
        prefs.edit().putString(KEY_ACTIVE_USER_ID, session.userId).apply()
        _currentSession.value = session
        return Result.success(session)
    }

    private suspend fun ensureSampleAccountIfNeeded() {
        if (userDao.countUsers() == 0) {
            val salt = PasswordHasher.generateSalt()
            val pinSalt = PasswordHasher.generateSalt()
            val recSalt = PasswordHasher.generateSalt()
            // Three independent 120k-iteration PBKDF2 hashes: run them on separate cores
            // so the very first launch isn't blocked ~3x longer than necessary.
            val (hash, pinHash, recHash) = coroutineScope {
                listOf(
                    async(Dispatchers.Default) { PasswordHasher.hashPassword(SAMPLE_PASSWORD, salt) },
                    async(Dispatchers.Default) { PasswordHasher.hashPassword(SAMPLE_PIN, pinSalt) },
                    async(Dispatchers.Default) { PasswordHasher.hashPassword(SAMPLE_RECOVERY_KEY, recSalt) }
                ).awaitAll()
            }
            runCatching {
                userDao.insert(
                    UserAccountEntity(
                        id = UUID.randomUUID().toString(),
                        username = SAMPLE_USERNAME,
                        usernameLower = SAMPLE_USERNAME.lowercase(),
                        passwordHash = hash,
                        passwordSalt = salt,
                        createdAtMillis = System.currentTimeMillis(),
                        role = "STANDARD",
                        pinHash = pinHash,
                        pinSalt = pinSalt,
                        recoveryCodeHash = recHash,
                        recoveryCodeSalt = recSalt,
                        deviceUnlockEnabled = false
                    )
                )
            }
        } else {
            val existingDemo = userDao.findByUsernameLower(SAMPLE_USERNAME.lowercase())
            if (existingDemo != null && existingDemo.pinHash == null && existingDemo.recoveryCodeHash == null) {
                val pinSalt = PasswordHasher.generateSalt()
                val pinHash = PasswordHasher.hashPassword(SAMPLE_PIN, pinSalt)
                val recSalt = PasswordHasher.generateSalt()
                val recHash = PasswordHasher.hashPassword(SAMPLE_RECOVERY_KEY, recSalt)
                runCatching {
                    userDao.updatePin(existingDemo.id, pinHash, pinSalt)
                    userDao.updateRecoveryCode(existingDemo.id, recHash, recSalt)
                }
            }
        }
    }

    private fun UserAccountEntity.toSession(): LocalUserSession = LocalUserSession(
        userId = id,
        username = username,
        role = role,
        hasQuickPin = !pinHash.isNullOrEmpty() && !pinSalt.isNullOrEmpty(),
        deviceUnlockEnabled = deviceUnlockEnabled
    )

    companion object {
        const val SAMPLE_USERNAME = "demo"
        const val SAMPLE_PASSWORD = "Focus2026!"
        const val SAMPLE_PIN = "2026"
        const val SAMPLE_RECOVERY_KEY = "DF-DEMO-2026-FLOW"

        private const val MAX_FAILED_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MS = 30_000L
        /** The signed-in user's id, for code outside the UI (e.g. the home-screen widget). */
        fun activeUserId(context: Context): String? =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ACTIVE_USER_ID, null)?.takeIf { it.isNotBlank() }

        private const val PREFS_NAME = "dayflow_auth_session"
        private const val KEY_ACTIVE_USER_ID = "active_user_id"
        private val USERNAME_REGEX = Regex("^[a-zA-Z0-9._-]+$")
        private val PIN_REGEX = Regex("^[0-9]{4,8}$")

        @Volatile
        private var INSTANCE: LocalAuthManager? = null

        fun getInstance(context: Context): LocalAuthManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocalAuthManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
