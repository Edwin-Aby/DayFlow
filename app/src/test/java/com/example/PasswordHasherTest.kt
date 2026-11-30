package com.example

import com.example.auth.PasswordHasher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordHasherTest {

    @Test
    fun `hashPassword produces unique salted hashes and verifies correctly`() {
        val saltA = PasswordHasher.generateSalt()
        val saltB = PasswordHasher.generateSalt()
        assertNotEquals(saltA, saltB)

        val hashA = PasswordHasher.hashPassword("dayflow123", saltA)
        val hashB = PasswordHasher.hashPassword("dayflow123", saltB)
        assertNotEquals(hashA, hashB)

        assertTrue(PasswordHasher.verifyPassword("dayflow123", saltA, hashA))
        assertFalse(PasswordHasher.verifyPassword("wrongpass", saltA, hashA))
        assertFalse(PasswordHasher.verifyPassword("dayflow123", saltB, hashA))
    }

    @Test
    fun `sample credentials hash and verify cleanly`() {
        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hashPassword(com.example.auth.LocalAuthManager.SAMPLE_PASSWORD, salt)
        assertTrue(
            PasswordHasher.verifyPassword(
                com.example.auth.LocalAuthManager.SAMPLE_PASSWORD,
                salt,
                hash
            )
        )
    }
}
