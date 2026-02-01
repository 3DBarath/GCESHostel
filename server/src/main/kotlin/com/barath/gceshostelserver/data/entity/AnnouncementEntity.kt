package com.barath.gceshostelserver.data.entity

import com.barath.common.data.AnnouncementLevel
import jakarta.persistence.*

@Entity
@Table(
    name = "announcements"
)
class AnnouncementEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "user_id", nullable = false)
    val userId: String,

    @Column(nullable = false)
    val title: String,

    @Column(columnDefinition = "TEXT", nullable = false)
    val message: String,

    @Enumerated(EnumType.STRING)
    @Column(name = "level", nullable = false)
    val level: AnnouncementLevel,

    // Targeting Filters (for FULL level)
    val targetDept: String? = null,
    val targetYear: String? = null,
    val targetGender: String? = null,
    val targetClass: String? = null,

    val timestamp: Long = System.currentTimeMillis()
)
