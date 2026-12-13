package com.barath.gceshostel.data.model.messreduction

import kotlinx.serialization.Serializable

// Server: /api/mess-reduction/* on the GCESHostel server, which answers with Mess Reduction's
// own data. Dates are ISO strings (yyyy-MM-dd), times HH:mm:ss, date-times yyyy-MM-ddTHH:mm:ss.

/** One mess reduction request. Status values: PendingDeputyWarden, PendingWarden, PendingOffice, Approved, Rejected*. */
@Serializable
data class MrFormDto(
    val formId: Long,
    val year: Int? = null,
    val roomNo: String? = null,
    val leaveDate: String? = null,
    val leaveTime: String? = null,
    val arrivalDate: String? = null,
    val arrivalTime: String? = null,
    val presentDate: String? = null,
    val reason: String? = null,
    val additionalRemarks: String? = null,
    val totalHolidays: Long? = null,
    val monthWiseHolidays: String? = null,
    val currentStatus: String = "",
    val rejectReason: String? = null,
    val rejectedStage: String? = null,
    val resubmissionCount: Int = 0,
    val submittedAt: String? = null,
    val active: Boolean = true,
    val officeVisitConfirmed: Boolean = false,
    val duesCleared: Boolean = false,
    val receiptVerified: Boolean = false,
    val officeVerified: Boolean = false
)

@Serializable
data class MrStudentDto(
    val studentId: Long? = null,
    val name: String? = null,
    val registerNo: String? = null,
    val rollNo: String? = null,
    val department: String? = null,
    val gender: String? = null,
    val phoneNo: String? = null,
    val serverDate: String? = null,
    val serverDateTime: String? = null,
    val reductionForms: List<MrFormDto> = emptyList(),
    val hostel: MrHostelDto? = null
)

/**
 * The student's department, year and current room from the hostel records. A request
 * always uses these; [blockedReason] says why a request cannot be sent (no room or year on record).
 */
@Serializable
data class MrHostelDto(
    val department: String? = null,
    val year: Int? = null,
    val roomNo: String? = null,
    val blockedReason: String? = null
)

@Serializable
data class MrLimitsDto(
    val dailyCount: Int = 0,
    val extraRemaining: Int = 0,
    val dailySubmissionLimit: Int = 0,
    val totalAllowed: Int = 0,
    val limitReached: Boolean = false
)

@Serializable
data class MrExtraRequestDto(
    val id: Long,
    val reason: String? = null,
    val status: String = "PENDING",
    val approvedBy: String? = null,
    val approvedAt: String? = null,
    val createdAt: String? = null,
    val used: Boolean = false
)

@Serializable
data class MrOverviewDto(
    val student: MrStudentDto = MrStudentDto(),
    val limits: MrLimitsDto = MrLimitsDto(),
    val extraRequests: List<MrExtraRequestDto> = emptyList(),
    val onboardingRequired: Boolean = false,
    val holidayDeductionDays: Int = 3
)

@Serializable
data class MrTrackingDto(
    val currentStage: String? = null,
    val currentStatus: String? = null,
    val submittedTime: String? = null,
    val deputyWardenName: String? = null,
    val deputyApprovalTime: String? = null,
    val wardenName: String? = null,
    val wardenApprovalTime: String? = null,
    val officeName: String? = null,
    val officeApprovalTime: String? = null,
    val rejectionReason: String? = null,
    val rejectedBy: String? = null,
    val rejectedTime: String? = null,
    val autoAccepted: Boolean = false
)

@Serializable
data class MrHistoryDto(
    val id: Long? = null,
    val fromStatus: String? = null,
    val toStatus: String? = null,
    val eventType: String? = null,
    val performedBy: String? = null,
    val comment: String? = null,
    val eventTimestamp: String? = null
)

@Serializable
data class MrDetailDto(
    val tracking: MrTrackingDto? = null,
    val history: List<MrHistoryDto> = emptyList()
)

/** A new or resubmitted request. Times are HH:mm. Year and room come from the hostel records on the server. */
@Serializable
data class MrRequestDto(
    val leaveDate: String,
    val leaveTime: String,
    val arrivalDate: String,
    val arrivalTime: String,
    val reason: String,
    val additionalRemarks: String? = null
)

@Serializable
data class MrProfileDto(val phoneNo: String, val rollNo: String? = null)

@Serializable
data class MrExtraDto(val reason: String)
