package com.barath.gceshostelserver.data.entity

import com.barath.common.data.ComplaintType
import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "complaints", indexes = [
    Index(name = "idx_complaint_status", columnList = "status"),
    Index(name = "idx_complaint_type", columnList = "type"),
    Index(name = "idx_complaint_student", columnList = "student_id")
])
class ComplaintEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    val type: ComplaintType,

    @Column(nullable = false, length = 1000)
    val description: String,

    @Column(nullable = true, length = 255)
    val location: String? = null,

    @Column(nullable = false)
    var status: String = "PENDING",

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    val student: StudentEntity,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_staff_id", nullable = true)
    var assignedStaff: StaffEntity? = null,

    @Column(name = "created_at", nullable = false)
    val createdAt: LocalDateTime = LocalDateTime.now(),

    @Column(name = "resolved_at", nullable = true)
    var resolvedAt: LocalDateTime? = null,

    @Column(name = "admin_remarks", nullable = true, length = 1000)
    var adminRemarks: String? = null
)
