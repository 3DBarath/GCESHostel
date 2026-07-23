package com.barath.gceshostelserver.data.entity

import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(
    name = "admin_audit_log",
    indexes = [
        Index(name = "idx_audit_target_timestamp", columnList = "target_id, timestamp DESC"),
        Index(name = "idx_audit_acknowledged", columnList = "acknowledged")
    ]
)
class AdminAuditLog(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "actor_id")
    val actorId: String,

    @Column(name = "target_id")
    val targetId: String?,

    @Column(name = "action_type")
    val actionType: String,

    @Column(name = "previous_value", columnDefinition = "TEXT")
    val previousValue: String? = null,

    @Column(name = "new_value", columnDefinition = "TEXT")
    val newValue: String? = null,

    @Column(name = "timestamp")
    val timestamp: LocalDateTime = LocalDateTime.now(),

    @Column(name = "ip_address")
    val ipAddress: String? = null,

    @Column(name = "acknowledged")
    var acknowledged: Boolean = false
)

