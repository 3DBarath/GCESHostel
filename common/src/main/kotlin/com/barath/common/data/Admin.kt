package com.barath.common.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("admin")
data class Admin(
    override val id: String,
    override val name: String,
    override val dept: String,
    override val year: Int,
    override val attendance: Boolean,
    override val gender: Gender,
    val level: AdminLevel
) : BaseStudent() {
    override val permission: UserPermission
        get() = baseStudentPermission.copy(
            announcementCapabilities = AnnouncementCapabilities(
                canSend = true,
                sendAccessControl = AnnouncementLevel.FULL
            ), tokenCap = TokenCap(canView = true)
        )
}

@Serializable
enum class AdminLevel {
    HEAD,
    HEAD_LOWER,
    NORMAL
}
