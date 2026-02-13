package com.barath.gceshostel.ui.util

object InputValidator {
    // Regex Patterns
    private val REGNO_PATTERN = Regex("^[0-9]{2}[A-Z]{2,4}[0-9]{3}$")
    private val DEPT_PATTERN = Regex("^[A-Z]{2,5}$")
    private val YEAR_PATTERN = Regex("^[1-5]$")

    // Added standard Email Regex
    private val EMAIL_PATTERN = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\$")

    sealed class ValidationResult {
        // Removed 'data' to prevent Kotlin version conflicts
        object Valid : ValidationResult()
        data class Invalid(val reason: String) : ValidationResult()
    }

    fun validateRegNo(regNo: String): ValidationResult {
        if (regNo.isBlank()) return ValidationResult.Invalid("Register number cannot be empty")
        val content = regNo.trim()
        return if (REGNO_PATTERN.matches(content)) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Invalid format. Expected: 23CS501 (2 Digits + 2-4 Letters + 3 Digits)")
        }
    }

    fun validateDept(dept: String): ValidationResult {
        if (dept.isBlank()) return ValidationResult.Invalid("Department cannot be empty")
        return if (DEPT_PATTERN.matches(dept.trim())) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Invalid format. Expected 2-5 Uppercase Letters (e.g., CS, IT)")
        }
    }

    fun validateYear(year: String): ValidationResult {
        if (year.isBlank()) return ValidationResult.Invalid("Year cannot be empty")
        return if (YEAR_PATTERN.matches(year.trim())) {
            ValidationResult.Valid
        } else {
            // Fixed the error message to match the regex (1-5)
            ValidationResult.Invalid("Invalid year. Expected 1-5")
        }
    }

    fun validateYear(year: Int): ValidationResult {
        return if (year in 1..5) {
            ValidationResult.Valid
        } else {
            // Fixed the error message to match the range
            ValidationResult.Invalid("Invalid year. Expected 1-5")
        }
    }

    // Added the required Email Validation
    fun validateEmail(email: String): ValidationResult {
        if (email.isBlank()) return ValidationResult.Invalid("Email cannot be empty")
        return if (EMAIL_PATTERN.matches(email.trim())) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Please enter a valid email address")
        }
    }

    fun validatePassword(password: String): ValidationResult {
        if (password.isBlank()) return ValidationResult.Invalid("Password cannot be empty")
        if (password.length < 6) return ValidationResult.Invalid("Password must be at least 6 characters")
        return ValidationResult.Valid
    }
}