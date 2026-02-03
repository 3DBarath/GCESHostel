package com.barath.common.exception

/**
 * Base exception class for application-specific exceptions.
 * Provides consistent error handling across :app and :server modules.
 */
sealed class AppException(message: String) : RuntimeException(message)

/**
 * Thrown when a requested user is not found in the database.
 * @param userId The ID of the user that was not found
 */
class UserNotFoundException(userId: String) : AppException("User not found: $userId")

/**
 * Thrown when a user attempts an action they don't have permission to perform.
 * @param message Detailed permission denial reason
 */
class PermissionDeniedException(message: String) : AppException(message)

/**
 * Thrown when a date string cannot be parsed or is in an invalid format.
 * @param date The invalid date string
 */
class InvalidDateFormatException(date: String) : AppException("Invalid date format: $date. Expected format: yyyy-MM-dd")

/**
 * Thrown when a requested resource (token, menu, etc.) is not found.
 * @param resourceName The name/type of the resource
 * @param resourceId The ID of the resource
 */
class ResourceNotFoundException(resourceName: String, resourceId: String) : AppException("$resourceName not found: $resourceId")

/**
 * Thrown when a student entity is expected but a different user type is found.
 * @param userId The ID of the user
 */
class NotAStudentException(userId: String) : AppException("User $userId is not a student")

/**
 * Thrown when invalid input data is provided.
 * @param message Description of the validation error
 */
class ValidationException(message: String) : AppException(message)
