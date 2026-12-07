package com.chat.ketukprojectmap

import com.chat.ketukprojectmap.data.repository.FakeAuthRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit test untuk FakeAuthRepository (login, register, OTP, role, logout, Google demo)
 * serta aturan validasi form aplikasi Ketuk (email, nomor HP, password, umur lansia).
 */
class AuthAndValidationTest {

    @After
    fun tearDown() = runBlocking {
        FakeAuthRepository.signOut()
    }

    @Test
    fun fakeAuth_loginPresetAccountsAndLogout() = runBlocking {
        FakeAuthRepository.login("wali@ketuk.app", "Ketuk123")
        assertTrue(FakeAuthRepository.hasSession())
        assertEquals("wali", FakeAuthRepository.getRole())
        assertEquals("wali@ketuk.app", FakeAuthRepository.currentEmail)

        FakeAuthRepository.signOut()
        assertFalse(FakeAuthRepository.hasSession())
        assertNull(FakeAuthRepository.getRole())

        FakeAuthRepository.login("penjaga@ketuk.app", "Ketuk123")
        assertTrue(FakeAuthRepository.hasSession())
        assertEquals("penjaga", FakeAuthRepository.getRole())
    }

    @Test(expected = IllegalArgumentException::class)
    fun fakeAuth_invalidPasswordThrowsException() = runBlocking {
        FakeAuthRepository.login("wali@ketuk.app", "WrongPass")
    }

    @Test
    fun fakeAuth_registerVerifyOtpSetRoleAndRelogin() = runBlocking {
        val autoSignedIn = FakeAuthRepository.register(
            email = "baru.uas@ketuk.app",
            password = "Password123",
            fullName = "Budi Santoso",
            phone = "081234567899"
        )
        assertFalse(autoSignedIn)

        FakeAuthRepository.verifySignupCode("baru.uas@ketuk.app", "123456")
        assertTrue(FakeAuthRepository.hasSession())
        assertNull(FakeAuthRepository.getRole())

        FakeAuthRepository.updateRole("oma_opa")
        assertEquals("oma_opa", FakeAuthRepository.getRole())

        FakeAuthRepository.signOut()
        assertFalse(FakeAuthRepository.hasSession())

        FakeAuthRepository.login("baru.uas@ketuk.app", "Password123")
        assertTrue(FakeAuthRepository.hasSession())
        assertEquals("oma_opa", FakeAuthRepository.getRole())
        assertEquals("Budi Santoso", FakeAuthRepository.currentFullName)
    }

    @Test
    fun fakeAuth_googleDemoSetsSessionWithoutRole() = runBlocking {
        FakeAuthRepository.signInWithGoogle()
        assertTrue(FakeAuthRepository.hasSession())
        assertNull(FakeAuthRepository.getRole())
    }

    @Test
    fun formValidation_emailPhonePasswordAndElderAgeRules() {
        val emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$".toRegex()

        // Validasi Email
        assertTrue(emailRegex.matches("wali@ketuk.app"))
        assertTrue(emailRegex.matches("nanda.valeri+1@student.umn.ac.id"))
        assertFalse(emailRegex.matches("bukan-email"))
        assertFalse(emailRegex.matches("user@domain"))

        // Validasi Nomor HP (hanya digit, 9..13 digit)
        fun isValidPhone(input: String): Boolean {
            val digits = input.filter { it.isDigit() }
            return digits.length in 9..13
        }
        assertTrue(isValidPhone("081234567890"))
        assertTrue(isValidPhone("0812-3456-789"))
        assertFalse(isValidPhone("08123"))
        assertFalse(isValidPhone("0812345678901234"))

        // Validasi Umur Lansia (40..120)
        fun isValidElderAge(input: String): Boolean {
            val age = input.toIntOrNull() ?: return false
            return age in 40..120
        }
        assertTrue(isValidElderAge("67"))
        assertTrue(isValidElderAge("40"))
        assertTrue(isValidElderAge("120"))
        assertFalse(isValidElderAge("39"))
        assertFalse(isValidElderAge("121"))
        assertFalse(isValidElderAge("abc"))

        // Validasi Password Register (>= 8 karakter & cocok)
        fun isValidRegisterPassword(pass: String, confirm: String): Boolean =
            pass.length >= 8 && pass == confirm
        assertTrue(isValidRegisterPassword("Ketuk123", "Ketuk123"))
        assertFalse(isValidRegisterPassword("Ketuk1", "Ketuk1"))
        assertFalse(isValidRegisterPassword("Ketuk123", "Ketuk124"))
    }
}
