package com.barath.gceshostel.domain

sealed class User {
    abstract val id: String
    abstract val name: String
    abstract val announcementCapabilities: AnnouncementCapabilities
    abstract val complaintCapabilities: ComplaintCapabilities

}

interface AnnouncementCapabilities {
    val canSend: Boolean
    val canReceive: Boolean
}

interface ComplaintCapabilities {
    val canSend: Boolean
    val canReceive: Boolean
}
