package com.barath.common.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable


@com.fasterxml.jackson.annotation.JsonTypeName("staff")
@Serializable
@SerialName("staff")
data class Staff(
    override val id: String, 
    override val name: String,
    val role: StaffRole = StaffRole.STAFF_WARDEN,
    val gender: Gender? = null,
    val department: String? = null,
    val phoneNumber: String? = null
) : User() {
    override val permission: UserPermission
        get() = when (role) {
            StaffRole.STAFF_ADMIN -> UserPermission(
                announcementCapabilities = AnnouncementCapabilities(canSend = true, sendAccessControl = AnnouncementLevel.FULL),
                complaintCapabilities = ComplaintCapabilities(receiveLevel = listOf(ComplaintType.ALL)),
                reviewCap = ReviewCap(canPost = true, canView = true),
                attendanceCap = AttendanceCap(viewLevel = AttendanceLevel.FULL),
                userCapabilities = UserCapabilities(canView = true, canEdit = true),
                countPermission = CountCapabilities(canView = true, canEnter = false),
                menuPermission = MenuCap(canView = true, canEdit = false),
                tokenCap = TokenCap(canView = true, canPost = false)
            )
            StaffRole.STAFF_MESS -> UserPermission(
                announcementCapabilities = AnnouncementCapabilities(canSend = true, sendAccessControl = AnnouncementLevel.FULL),
                complaintCapabilities = ComplaintCapabilities(receiveLevel = listOf(ComplaintType.ALL)),
                reviewCap = ReviewCap(canPost = true, canView = true),
                attendanceCap = AttendanceCap(viewLevel = AttendanceLevel.FULL),
                userCapabilities = UserCapabilities(canView = true, canEdit = false),
                countPermission = CountCapabilities(canView = true, canEnter = false),
                menuPermission = MenuCap(canView = true, canEdit = false),
                tokenCap = TokenCap(canView = true, canPost = false)
            )
            StaffRole.STAFF_WARDEN -> UserPermission(
                announcementCapabilities = AnnouncementCapabilities(canSend = true, sendAccessControl = AnnouncementLevel.FULL),
                complaintCapabilities = ComplaintCapabilities(receiveLevel = listOf(ComplaintType.ALL)),
                reviewCap = ReviewCap(canPost = true, canView = true),
                attendanceCap = AttendanceCap(viewLevel = AttendanceLevel.FULL),
                userCapabilities = UserCapabilities(canView = false, canEdit = false),
                countPermission = CountCapabilities(canView = true, canEnter = false),
                menuPermission = MenuCap(canView = true, canEdit = false),
                tokenCap = TokenCap(canView = true, canPost = false)
            )
            StaffRole.STAFF_NORMAL -> UserPermission(
                announcementCapabilities = AnnouncementCapabilities(canSend = true, sendAccessControl = AnnouncementLevel.FULL),
                complaintCapabilities = ComplaintCapabilities(receiveLevel = listOf(ComplaintType.ALL)),
                reviewCap = ReviewCap(canPost = true, canView = true),
                attendanceCap = AttendanceCap(viewLevel = AttendanceLevel.NONE),
                userCapabilities = UserCapabilities(canView = false, canEdit = false),
                countPermission = CountCapabilities(canView = true, canEnter = false),
                menuPermission = MenuCap(canView = true, canEdit = false),
                tokenCap = TokenCap(canView = true, canPost = false)
            )
            StaffRole.STAFF_MAINTENANCE -> UserPermission(
                announcementCapabilities = AnnouncementCapabilities(canSend = false, sendAccessControl = AnnouncementLevel.NONE),
                complaintCapabilities = ComplaintCapabilities(sendLevel = ComplaintType.NONE, receiveLevel = listOf(ComplaintType.ALL)),
                reviewCap = ReviewCap(canPost = false, canView = false),
                attendanceCap = AttendanceCap(viewLevel = AttendanceLevel.NONE),
                userCapabilities = UserCapabilities(canView = false, canEdit = false),
                countPermission = CountCapabilities(canView = false, canEnter = false),
                menuPermission = MenuCap(canView = true, canEdit = false),
                tokenCap = TokenCap(canView = false, canPost = false)
            )
            StaffRole.STAFF_ELECTRICIAN -> UserPermission(
                announcementCapabilities = AnnouncementCapabilities(canSend = false, sendAccessControl = AnnouncementLevel.NONE),
                complaintCapabilities = ComplaintCapabilities(sendLevel = ComplaintType.NONE, receiveLevel = listOf(ComplaintType.ELECTRIC)),
                reviewCap = ReviewCap(canPost = false, canView = false),
                attendanceCap = AttendanceCap(viewLevel = AttendanceLevel.NONE),
                userCapabilities = UserCapabilities(canView = false, canEdit = false),
                countPermission = CountCapabilities(canView = false, canEnter = false),
                menuPermission = MenuCap(canView = true, canEdit = false),
                tokenCap = TokenCap(canView = false, canPost = false)
            )
        }
}