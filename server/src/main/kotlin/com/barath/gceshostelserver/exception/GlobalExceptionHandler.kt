package com.barath.gceshostelserver.exception

import com.barath.common.dto.ApiResponse
import com.barath.common.exception.*
import org.slf4j.LoggerFactory
import org.springframework.orm.ObjectOptimisticLockingFailureException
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


@ControllerAdvice
class GlobalExceptionHandler {

    private val log = LoggerFactory.getLogger(GlobalExceptionHandler::class.java)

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

    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException::class)
    fun handleMethodArgumentNotValid(ex: org.springframework.web.bind.MethodArgumentNotValidException): ResponseEntity<ApiResponse<Nothing>> {
        val errorMessage = ex.bindingResult.fieldErrors.firstOrNull()?.defaultMessage
            ?: "Invalid request payload"
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse(success = false, message = errorMessage))
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException::class)
    fun handleHttpMessageNotReadable(ex: org.springframework.http.converter.HttpMessageNotReadableException): ResponseEntity<ApiResponse<Nothing>> {
        log.warn("Malformed JSON payload or missing field: {}", ex.message)
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(ApiResponse(success = false, message = "Invalid request format or missing required fields"))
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


    @ExceptionHandler(BadCredentialsException::class)
    fun handleBadCredentials(ex: BadCredentialsException): ResponseEntity<ApiResponse<Nothing>> {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(ApiResponse(success = false, message = "Invalid ID or password. Please try again."))
    }


    @ExceptionHandler(ObjectOptimisticLockingFailureException::class)
    fun handleOptimisticLockingFailure(ex: ObjectOptimisticLockingFailureException): ResponseEntity<ApiResponse<Nothing>> {
        log.warn("Optimistic locking failure: {}", ex.message)
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(
                ApiResponse(
                    success = false,
                    message = "The record was updated by another request. Please refresh and try again."
                )
            )
    }

    @ExceptionHandler(DataIntegrityViolationException::class)
    fun handleDataIntegrityViolation(ex: DataIntegrityViolationException): ResponseEntity<ApiResponse<Nothing>> {
        val message = when {
            ex.message?.contains("Duplicate entry", ignoreCase = true) == true ||
                ex.message?.contains("duplicate key", ignoreCase = true) == true ||
                ex.message?.contains("unique constraint", ignoreCase = true) == true ->
                "This record already exists. Please use a different ID."

            ex.message?.contains("foreign key", ignoreCase = true) == true ->
                "Cannot delete this record because it's being used elsewhere."

            else -> "Unable to save. Please check your input and try again."
        }


        log.warn("Data integrity violation: {}", ex.message)

        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse(success = false, message = message))
    }


    /** A handled exception that surfaced as rollback-only during commit (e.g. a
     *  duplicate-key insert inside a @Transactional method) reaches here as
     *  UnexpectedRollbackException instead of a clean response. Report it
     *  gracefully at WARN (no error-level Telegram alarm) so it doesn't look
     *  like an unhandled crash on top of an already-handled business error. */
    @ExceptionHandler(org.springframework.transaction.UnexpectedRollbackException::class)
    fun handleUnexpectedRollback(ex: org.springframework.transaction.UnexpectedRollbackException): ResponseEntity<ApiResponse<Nothing>> {
        log.warn("Transaction rolled back after a handled error: {}", ex.message)
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(ApiResponse(success = false, message = "The request conflicted with an update made concurrently. Please try again."))
    }


    @ExceptionHandler(SQLException::class, DataAccessException::class)
    fun handleDatabaseError(ex: Exception): ResponseEntity<ApiResponse<Nothing>> {

        log.error("Database error: {} — {}", ex.javaClass.simpleName, ex.message)

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(
                ApiResponse(
                    success = false,
                    message = "We're experiencing technical difficulties. Please try again in a few moments."
                )
            )
    }


    @ExceptionHandler(SocketTimeoutException::class)
    fun handleSocketTimeout(ex: SocketTimeoutException): ResponseEntity<ApiResponse<Nothing>> {
        return ResponseEntity.status(HttpStatus.REQUEST_TIMEOUT)
            .body(
                ApiResponse(
                    success = false,
                    message = "The request took too long. Please check your connection and try again."
                )
            )
    }

    @ExceptionHandler(NullPointerException::class)
    fun handleNullPointer(ex: NullPointerException): ResponseEntity<ApiResponse<Nothing>> {

        log.error("NullPointerException: {}", ex.message, ex)

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(
                ApiResponse(
                    success = false,
                    message = "Something went wrong on our end. Our team has been notified."
                )
            )
    }

    @ExceptionHandler(Exception::class)
    fun handleGlobalException(ex: Exception): ResponseEntity<ApiResponse<Nothing>> {

        log.error("Unhandled exception: {} — {}", ex.javaClass.simpleName, ex.message, ex)


        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse(success = false, message = "An unexpected error occurred. Please try again."))
    }
}
