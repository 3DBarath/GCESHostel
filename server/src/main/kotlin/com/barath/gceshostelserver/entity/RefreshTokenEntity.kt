package com.barath.gceshostelserver.entity

import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "refresh_tokens")
data class RefreshTokenEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,
    
    @Column(nullable = false, unique = true)
    val token: String,
    
    @Column(nullable = false)
    val userId: String,
    
    @Column(nullable = false)
    val expiresAt: LocalDateTime,
    
    @Column(nullable = false)
    val createdAt: LocalDateTime = LocalDateTime.now(),
    
    @Column(nullable = false)
    val isRevoked: Boolean = false,

    /** When the token was revoked (set by revokeToken). Used for the rotation grace window. */
    val revokedAt: LocalDateTime? = null
)
