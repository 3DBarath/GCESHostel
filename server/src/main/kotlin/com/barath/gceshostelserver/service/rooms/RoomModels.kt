package com.barath.gceshostelserver.service.rooms

import java.time.LocalDate
import java.time.OffsetDateTime

/**
 * Where a student stands for the open academic period of their hostel.
 * The first four need the student to act before the hostel app opens again.
 */
enum class RoomState(val needsStudent: Boolean) {
    MISSING(true),                 // never gave a room
    PENDING_AFTER_PROMOTION(true), // gave one in an earlier period or before a promotion
    CORRECTION_REQUESTED(true),    // the office asked for a correction
    NOT_ALLOTTED_EXPIRED(true),    // declared "no room yet" and the grace period ran out
    NOT_ALLOTTED(false),           // declared "no room yet", still within the grace period
    PROVIDED(false),               // has a room for this period
    NO_PERIOD(false),              // the hostel is not collecting room details
    NO_HOSTEL(false);              // the profile has no gender, so the hostel is unknown
}

data class PeriodView(
    val id: Long,
    val hostel: String,
    val label: String,
    val openedReason: String,
    val openedBy: String,
    val openedByName: String?,
    val openedAt: OffsetDateTime,
    val closedAt: OffsetDateTime?,
    val notAllottedGraceDays: Int
)

data class RoomRecordView(
    val id: Long,
    val periodId: Long,
    val periodLabel: String?,
    val status: String,
    val roomNumber: String?,
    val effectiveFrom: LocalDate,
    val source: String,
    val recordedBy: String,
    val recordedByName: String?,
    val recordedAt: OffsetDateTime,
    val note: String?,
    val endedAt: OffsetDateTime?,
    val endReason: String?,
    val correctionRequestedAt: OffsetDateTime?,
    val correctionReason: String?
)

/** What the student app needs to show the room screen. */
data class RoomStatusView(
    val required: Boolean,
    val state: RoomState,
    val hostel: String?,
    val period: PeriodView?,
    val current: RoomRecordView?,
    val previousRoom: String?,
    val notAllottedUntil: OffsetDateTime?,
    val correctionReason: String?,
    val changesLeft: Int
)

/**
 * A student's room submission.
 * [change] is needed only when a room is already on record and is being changed:
 * CORRECTION (the recorded room was wrong) or MOVED (the student changed rooms on [movedOn]).
 */
data class StudentRoomRequest(
    val roomNumber: String? = null,
    val notAllotted: Boolean = false,
    val change: String? = null,
    val movedOn: LocalDate? = null
)

data class OfficeRoomRequest(
    val roomNumber: String? = null,
    val notAllotted: Boolean = false,
    val change: String? = null,
    val effectiveFrom: LocalDate? = null,
    val note: String? = null
)

data class CorrectionRequest(val reason: String? = null)

data class OpenPeriodRequest(
    val hostel: String? = null,
    val label: String? = null,
    val notAllottedGraceDays: Int? = null,
    /** Must be true to replace a period that is already open. */
    val replaceOpen: Boolean = false,
    val notifyStudents: Boolean = true
)

data class UpdatePeriodRequest(val label: String? = null, val notAllottedGraceDays: Int? = null)

/** One student in the office room list. */
data class RoomRow(
    val studentId: String,
    val registerNo: String?,
    val name: String,
    val dept: String?,
    val year: Int?,
    val state: RoomState,
    val roomNumber: String?,
    val effectiveFrom: LocalDate?,
    val source: String?,
    val recordedAt: OffsetDateTime?,
    val previousRoom: String?,
    val recentlyChanged: Boolean,
    val notAllottedUntil: OffsetDateTime?,
    val correctionReason: String?,
    val accountEnabled: Boolean,
    val deviceRegistered: Boolean,
    /** False for a closed period's row whose student has since left (graduated or removed). */
    val currentStudent: Boolean
)

data class RoomSummary(
    val total: Int,
    val provided: Int,
    val notAllotted: Int,
    val notAllottedExpired: Int,
    val missing: Int,
    val pendingAfterPromotion: Int,
    val correctionRequested: Int,
    val recentlyChanged: Int
)

data class RoomListView(
    val hostel: String,
    val period: PeriodView?,
    val periods: List<PeriodView>,
    val summary: RoomSummary?,
    val rows: List<RoomRow>,
    val recentDays: Int
)

/** The room a student had on a day, as billing reads it. */
data class RoomOnDate(val roomNumber: String?, val notAllotted: Boolean)

/** A student's room for a billing month: the room at month end, and an earlier room if they moved during the month. */
data class MonthRoom(val roomNumber: String?, val movedFrom: String?, val movedOn: LocalDate?)

/** Who should get the automatic room-update notice after an action. */
data class RoomNotice(val dedupeKey: String, val studentIds: List<String>, val title: String, val body: String, val summary: String)
