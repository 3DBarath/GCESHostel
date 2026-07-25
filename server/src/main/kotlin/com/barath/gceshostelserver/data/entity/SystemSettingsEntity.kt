package com.barath.gceshostelserver.data.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.util.Objects

@Entity
@Table(name = "system_settings")
class SystemSettingsEntity(
    @Id
    val id: String = "GLOBAL",

    @Column(nullable = false)
    var isAppLocked: Boolean = false,

    @Column(columnDefinition = "TEXT")
    var appLockMessage: String? = null,

    @Column(name = "app_min_version", nullable = false)
    var appMinVersion: String = "1.0.0",

    @Column(name = "token_lock_day", nullable = false)
    var tokenLockDay: Int = 3,

    @Column(name = "menu_version", nullable = false)
    var menuVersion: Int = 0,

    @Column(name = "token_version", nullable = false)
    var tokenVersion: Int = 0
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SystemSettingsEntity) return false
        return id == other.id
    }

    override fun hashCode(): Int = Objects.hash(id)
}
