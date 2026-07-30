package com.barath.gceshostel.ui.util

object InputValidator {

    private val REGISTER_NO_PATTERN = Regex("^[0-9]{12}$")
    private val DEPT_PATTERN = Regex("^[A-Z]{2,5}$")
    private val YEAR_PATTERN = Regex("^[1-4]$")


    private val EMAIL_PATTERN = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\$")

    sealed class ValidationResult {

        object Valid : ValidationResult()
        data class Invalid(val reason: String) : ValidationResult()
    }

    fun validateRegNo(regNo: String): ValidationResult {
        if (regNo.isBlank()) return ValidationResult.Invalid("Register number cannot be empty")
        val content = regNo.trim()
        return if (REGISTER_NO_PATTERN.matches(content)) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Please enter a valid 12-digit Register Number")
        }
    }

    fun validateLoginIdentifier(identifier: String): ValidationResult {
        if (identifier.isBlank()) return ValidationResult.Invalid("Register number cannot be empty")
        val content = identifier.trim()
        return if (REGISTER_NO_PATTERN.matches(content)) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Please enter a valid 12-digit Register Number")
        }
    }

    fun validateDept(dept: String): ValidationResult {
        if (dept.isBlank()) return ValidationResult.Invalid("Department cannot be empty")
        return if (DEPT_PATTERN.matches(dept.trim())) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Invalid format")
        }
    }

    fun validateYear(year: String): ValidationResult {
        if (year.isBlank()) return ValidationResult.Invalid("Year cannot be empty")
        return if (YEAR_PATTERN.matches(year.trim())) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Invalid year")
        }
    }

    fun validateYear(year: Int): ValidationResult {
        return if (year in 1..4) {
            ValidationResult.Valid
        } else {

            ValidationResult.Invalid("Invalid year")
        }
    }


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