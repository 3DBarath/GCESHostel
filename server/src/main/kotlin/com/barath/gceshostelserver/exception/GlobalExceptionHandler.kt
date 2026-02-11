package com.barath.gceshostelserver.exception

import com.barath.common.dto.ApiResponse
import com.barath.common.exception.*
import org.springframework.dao.DataAccessException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.servlet.resource.NoResourceFoundException
import java.net.SocketTimeoutException
import java.sql.SQLException
import java.time.format.DateTimeParseException

/**
 * Global exception handler that catches all exceptions and converts them to ApiResponse format.
 * This eliminates the need for try-catch blocks in controllers.
 */
@ControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(UserNotFoundException::class)
    fun handleUserNotFound(ex: UserNotFoundException): ResponseEntity<ApiResponse<Nothing>> {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse(success = false, message = ex.message))
    }

    @ExceptionHandler(ResourceNotFoundException::class)
    fun handleResourceNotFound(ex: ResourceNotFoundException): ResponseEntity<ApiResponse<Nothing>> {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse(success = false, message = ex.message))
    }

    @ExceptionHandler(PermissionDeniedException::class)
    fun handlePermissionDenied(ex: PermissionDeniedException): ResponseEntity<ApiResponse<Nothing>> {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(ApiResponse(success = false, message = ex.message))
    }

    @ExceptionHandler(NotAStudentException::class)
    fun handleNotAStudent(ex: NotAStudentException): ResponseEntity<ApiResponse<Nothing>> {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse(success = false, message = ex.message))
    }

    @ExceptionHandler(InvalidDateFormatException::class, DateTimeParseException::class)
    fun handleInvalidDateFormat(ex: Exception): ResponseEntity<ApiResponse<Nothing>> {
        val message = when (ex) {
            is InvalidDateFormatException -> ex.message
            is DateTimeParseException -> "Invalid date format. Expected format: yyyy-MM-dd"
            else -> "Invalid date format"
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse(success = false, message = message))
    }

    @ExceptionHandler(ValidationException::class)
    fun handleValidation(ex: ValidationException): ResponseEntity<ApiResponse<Nothing>> {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse(success = false, message = ex.message))
    }

    @ExceptionHandler(IllegalArgumentException::class)
    fun handleIllegalArgument(ex: IllegalArgumentException): ResponseEntity<ApiResponse<Nothing>> {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse(success = false, message = ex.message ?: "Invalid Argument"))
    }

    @ExceptionHandler(NoResourceFoundException::class)
    fun handleNoResourceFound(ex: NoResourceFoundException): ResponseEntity<ApiResponse<Nothing>> {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(ApiResponse(success = false, message = "The page you're looking for doesn't exist."))
    }

    /**
     * Handle authentication failures (wrong password, invalid credentials)
     */
    @ExceptionHandler(BadCredentialsException::class)
    fun handleBadCredentials(ex: BadCredentialsException): ResponseEntity<ApiResponse<Nothing>> {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(ApiResponse(success = false, message = "Invalid ID or password. Please try again."))
    }

    /**
     * Handle database integrity violations (duplicate entries, foreign key violations)
     */
    @ExceptionHandler(DataIntegrityViolationException::class)
    fun handleDataIntegrityViolation(ex: DataIntegrityViolationException): ResponseEntity<ApiResponse<Nothing>> {
        val message = when {
            ex.message?.contains("Duplicate entry", ignoreCase = true) == true -> 
                "This record already exists. Please use a different ID."
            ex.message?.contains("foreign key", ignoreCase = true) == true -> 
                "Cannot delete this record because it's being used elsewhere."
            else -> "Unable to save. Please check your input and try again."
        }
        
        // Log the actual error for debugging (server-side only)
        println("Data integrity violation: ${ex.message}")
        
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse(success = false, message = message))
    }

    /**
     * Handle database connection issues and SQL errors
     */
    @ExceptionHandler(SQLException::class, DataAccessException::class)
    fun handleDatabaseError(ex: Exception): ResponseEntity<ApiResponse<Nothing>> {
        // Log the actual error for debugging (server-side only)
        println("Database error: ${ex.javaClass.simpleName} - ${ex.message}")
        ex.printStackTrace()
        
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(ApiResponse(success = false, message = "We're experiencing technical difficulties. Please try again in a few moments."))
    }

    /**
     * Handle network timeouts (client-side or external API calls)
     */
    @ExceptionHandler(SocketTimeoutException::class)
    fun handleSocketTimeout(ex: SocketTimeoutException): ResponseEntity<ApiResponse<Nothing>> {
        return ResponseEntity.status(HttpStatus.REQUEST_TIMEOUT)
            .body(ApiResponse(success = false, message = "The request took too long. Please check your connection and try again."))
    }

    /**
     * Handle null pointer exceptions (unexpected bugs)
     */
    @ExceptionHandler(NullPointerException::class)
    fun handleNullPointer(ex: NullPointerException): ResponseEntity<ApiResponse<Nothing>> {
        // Log the actual error for debugging (server-side only)
        println("NullPointerException: ${ex.message}")
        ex.printStackTrace()
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse(success = false, message = "Something went wrong on our end. Our team has been notified."))
    }

    @ExceptionHandler(Exception::class)
    fun handleGlobalException(ex: Exception): ResponseEntity<ApiResponse<Nothing>> {
        // Log the exception for debugging
        println("Unhandled exception: ${ex.javaClass.simpleName} - ${ex.message}")
        ex.printStackTrace()
        
        // Return a generic safe message to the user
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse(success = false, message = "An unexpected error occurred. Please try again."))
    }
}
