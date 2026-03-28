package com.barath.common.exception


sealed class AppException(message: String) : RuntimeException(message)


class UserNotFoundException(userId: String) : AppException("User not found: $userId")


class PermissionDeniedException(message: String) : AppException(message)


class InvalidDateFormatException(date: String) : AppException("Invalid date format: $date. Expected format: yyyy-MM-dd")


class ResourceNotFoundException(resourceName: String, resourceId: String) :
    AppException("$resourceName not found: $resourceId")


class NotAStudentException(userId: String) : AppException("User $userId is not a student")


class ValidationException(message: String) : AppException(message)
