package com.barath.gceshostel.data.model.room

import kotlinx.serialization.Serializable

/** Server: GET/PUT /api/student/room. Dates are ISO strings. */
@Serializable
data class RoomPeriodDto(
    val id: Long,
    val hostel: String,
    val label: String,
    val openedReason: String,
    val openedAt: String? = null,
    val closedAt: String? = null,
    val notAllottedGraceDays: Int = 7
)

@Serializable
data class RoomRecordDto(
    val id: Long,
    val status: String,
    val roomNumber: String? = null,
    val effectiveFrom: String,
    val source: String,
    val recordedAt: String? = null,
    val correctionReason: String? = null
)

@Serializable
data class RoomStatusDto(
    val required: Boolean,
    val state: String,
    val hostel: String? = null,
    val period: RoomPeriodDto? = null,
    val current: RoomRecordDto? = null,
    val previousRoom: String? = null,
    val notAllottedUntil: String? = null,
    val correctionReason: String? = null,
    val changesLeft: Int = 0
)

/** [change] is CORRECTION or MOVED, needed only when a room is already on record. [movedOn] is yyyy-MM-dd. */
@Serializable
data class RoomSubmitDto(
    val roomNumber: String? = null,
    val notAllotted: Boolean = false,
    val change: String? = null,
    val movedOn: String? = null
)

/** Server: /api/me/notifications. Only the signed-in account's own messages. */
@Serializable
data class InboxItemDto(
    val id: Long,
    val category: String,
    val title: String,
    val body: String,
    val deepLink: String? = null,
    val createdAt: String,
    val readAt: String? = null
)

@Serializable
data class InboxPageDto(val items: List<InboxItemDto> = emptyList(), val unread: Int = 0, val page: Int = 0, val hasNext: Boolean = false)

@Serializable
data class UnreadCountDto(val unread: Int = 0)
