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
    val gender: String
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
