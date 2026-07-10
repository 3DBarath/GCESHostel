package com.barath.gceshostel.ui.util

object InputValidator {

    // Standard:  23CS512   → YY + DEPT(2-4) + NUM(3)
    // Lateral:   23LCS512  → YY + L + DEPT(2-4) + NUM(3)
    // Transfer:  23TCS512  → YY + T + DEPT(2-4) + NUM(3)
    private val REGNO_PATTERN = Regex("^[0-9]{2}[LTlt]?[A-Z]{2,4}[0-9]{3}$")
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
        return if (REGNO_PATTERN.matches(content)) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Please enter a valid Username")
        }
    }

    fun validateLoginIdentifier(identifier: String): ValidationResult {
        if (identifier.isBlank()) return ValidationResult.Invalid("Roll or Reg number cannot be empty")
        val content = identifier.trim()
        val isRollNo = REGNO_PATTERN.matches(content)
        val isRegisterNo = content.matches(Regex("^[0-9]{12}$"))
        return if (isRollNo || isRegisterNo) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid("Please enter a valid Roll Number or 12-digit Register Number")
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