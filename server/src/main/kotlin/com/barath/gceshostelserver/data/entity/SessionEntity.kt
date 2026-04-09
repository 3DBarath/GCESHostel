package com.barath.gceshostelserver.data.entity

import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(
    name = "user_sessions",
    indexes = [
        Index(name = "idx_session_user_active", columnList = "user_id, is_active"),
        Index(name = "idx_session_device", columnList = "device_id")
    ]
)
class SessionEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val sessionId: String? = null,

    @Column(name = "user_id", nullable = false)
    val userId: String = "",

    @Column(name = "device_id", nullable = false)
    val deviceId: String = "",

    @Column(name = "access_token", length = 1000)
    var accessToken: String = "",

    @Column(name = "is_active", nullable = false)
    var isActive: Boolean = true,

    @Column(name = "login_time", nullable = false)
    val loginTime: LocalDateTime = LocalDateTime.now(),

    @Column(name = "last_activity", nullable = false)
    var lastActivity: LocalDateTime = LocalDateTime.now()
)
