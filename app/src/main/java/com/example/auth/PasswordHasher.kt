package com.example.auth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun generateSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(bytes)
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun hashPassword(password: String, saltBase64: String): String {
        val salt = Base64.getDecoder().decode(saltBase64)
        val chars = password.toCharArray()
        return try {
            val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            val encoded = factory.generateSecret(spec).encoded
            spec.clearPassword()
            Base64.getEncoder().encodeToString(encoded)
        } finally {
            chars.fill('\u0000')
        }
    }

    fun verifyPassword(password: String, saltBase64: String, expectedHashBase64: String): Boolean {
        return try {
            val actualHash = Base64.getDecoder().decode(hashPassword(password, saltBase64))
            val expectedHash = Base64.getDecoder().decode(expectedHashBase64)
            MessageDigest.isEqual(actualHash, expectedHash)
        } catch (_: Exception) {
            false
        }
    }

    fun generateRecoveryKey(): String {
        val random = SecureRandom()
        val groups = (0 until 3).map {
            buildString(4) {
                repeat(4) {
                    append(RECOVERY_ALPHABET[random.nextInt(RECOVERY_ALPHABET.length)])
                }
            }
        }
        return "DF-${groups.joinToString("-")}"
    }

    private const val RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
}
