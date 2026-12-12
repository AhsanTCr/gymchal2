package com.example.utils

object ValidationUtils {
    fun isValidEmailOrPhone(input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return false
        val isEmail = android.util.Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
        val digitsOnly = trimmed.filter { it.isDigit() }
        val isPhone = digitsOnly.length in 7..15
        return isEmail || isPhone
    }

    fun isValidPassword(password: String): Boolean = password.length >= 6

    fun doPasswordsMatch(password: String, confirm: String): Boolean =
        password.isNotEmpty() && password == confirm

    private val HANDLE_REGEX = Regex("^[a-z0-9_]{2,30}$")

    fun normalizeAthleteHandle(raw: String): String =
        raw.trim().removePrefix("@").lowercase()

    fun isValidAthleteHandle(raw: String): Boolean {
        val normalized = normalizeAthleteHandle(raw)
        return normalized.isEmpty() || HANDLE_REGEX.matches(normalized)
    }

    fun isValidAthleteBio(raw: String): Boolean = raw.trim().length <= 90
}
