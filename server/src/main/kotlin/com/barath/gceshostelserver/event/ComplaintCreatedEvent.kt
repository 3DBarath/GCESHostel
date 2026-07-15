package com.barath.gceshostelserver.event

import com.barath.common.data.ComplaintType

/**
 * Event published when a new complaint is created, allowing async processing
 * of side effects (FCM notifications, audit logs, etc.).
 */
data class ComplaintCreatedEvent(
    val studentId: String,
    val studentName: String,
    val studentYear: Int?,
    val complaintType: ComplaintType,
    val complaintDescription: String
)
