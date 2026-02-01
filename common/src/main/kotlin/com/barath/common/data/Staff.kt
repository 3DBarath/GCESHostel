package com.barath.common.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable


@Serializable
@SerialName("staff")
data class Staff(override val id: String, override val name: String) : User() {
    override val permission: UserPermission
        get() = UserPermission(
            announcementCapabilities = AnnouncementCapabilities(
                canSend = true,
                sendAccessControl = AnnouncementLevel.FULL
            ),
            complaintCapabilities = ComplaintCapabilities(
                sendLevel = ComplaintType.NONE, receiveLevel = listOf(
                    ComplaintType.ALL
                )
            ),
            reviewCap = ReviewCap(canPost = true, canView = true),
            attendanceCap = AttendanceCap(viewLevel = AttendanceLevel.FULL)
        )
}