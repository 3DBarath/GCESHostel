package com.barath.common.dto

import com.barath.common.data.AnnouncementLevel
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import kotlinx.serialization.Serializable

@Serializable
data class AnnouncementRequest(
    @field:NotBlank(message = "User ID is required")
    val userId: String,
    @field:NotBlank(message = "Title cannot be empty")
    val title: String,
    @field:NotBlank(message = "Message cannot be empty")
    val message: String,
    @field:NotNull(message = "Announcement level is required")
    val level: AnnouncementLevel,
    val targetFilters: TargetFilters = TargetFilters()
)

@Serializable
data class TargetFilters(
    val dept: String? = null,
    val year: String? = null,
    val gender: String? = null,
    val studentClass: String? = null
)

@Serializable
data class AnnouncementResponse(
    val id: Long,
    val title: String,
    val message: String,
    val date: String,
    val senderName: String,
    val level: AnnouncementLevel
)

@Serializable
data class AnnouncementPagedResponse(
    val announcements: List<AnnouncementResponse>,
    val page: Int,
    val size: Int,
    val totalItems: Long,
    val totalPages: Int,
    val hasNext: Boolean
)
