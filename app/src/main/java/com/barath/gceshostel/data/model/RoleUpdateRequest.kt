package com.barath.gceshostel.data.model

import com.barath.common.data.AdminLevel
import kotlinx.serialization.Serializable

@Serializable
data class RoleUpdateRequest(
    val targetUserId: String,
    val newRole: AdminLevel
)
