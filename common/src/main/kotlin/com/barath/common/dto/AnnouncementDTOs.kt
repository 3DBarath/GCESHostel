package com.barath.common.dto

import com.barath.common.data.AnnouncementLevel
import kotlinx.serialization.Serializable

@Serializable
data class AnnouncementRequest(
    val userId: String,
    val title: String,
    val message: String,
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
