package com.barath.gceshostel.domain.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Immutable
@Serializable
@SerialName("staff")
data class Staff(override val id: String, override val name: String) : User() {
    override val permission: UserPermission
        get() = UserPermission(
            announcementCapabilities = AnnouncementCapabilities(
                canSend = true,
                sendAccessControl = AnnouncementLevel.ALL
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