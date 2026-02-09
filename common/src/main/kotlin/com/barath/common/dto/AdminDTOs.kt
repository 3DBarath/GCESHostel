package com.barath.common.dto

import kotlinx.serialization.Serializable

/**
 * DTOs for Admin/Class Representative user management operations
 */

/**
 * Request to add a skeleton user (only regno provided, rest inherited from HEAD)
 */
@Serializable
data class AddSkeletonUserRequest(
    val regno: String
)

/**
 * Student information for class management
 */
@Serializable
data class ManagedStudentDTO(
    val id: String,           // Regno
    val name: String,
    val isProfileComplete: Boolean,
    val year: Int,
    val dept: String,
    val gender: String,
    val adminLevel: String? = "NONE"
)

/**
 * Response containing list of students managed by a HEAD
 */
@Serializable
data class ManagedStudentsResponse(
    val students: List<ManagedStudentDTO>,
    val classInfo: String    // e.g., "CSE - 3rd Year - Male"
)

/**
 * Request to complete user profile (first login name entry)
 */
@Serializable
data class CompleteProfileRequest(
    val userId: String,
    val name: String
)

/**
 * Request to promote students to next academic year
 * Security: Only HEAD can use this
 */
@Serializable
data class PromoteYearRequest(
    val headId: String,
    val fromYear: Int,
    val toYear: Int,
    val dept: String? = null  // null = all departments the HEAD can manage
)

/**
 * Request for bulk delete operations
 * Security: Only HEAD can use this
 */
@Serializable
data class BulkDeleteRequest(
    val headId: String,
    val year: Int? = null,
    val dept: String? = null,
    val regnos: List<String>? = null  // For deleting specific students
)
