package com.barath.gceshostelserver.data.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.OffsetDateTime
import java.util.UUID

/**
 * A responsibility a staff member holds in another hostel application
 * (Kaveri Outpass or MessReduction). See V60__Create_Staff_App_Roles.sql.
 *
 * Active while [revokedAt] is null. Rows are revoked, never deleted, so the
 * change replicates through the additive cloud sync.
 */
@Entity
@Table(name = "staff_app_roles")
class StaffAppRoleEntity(
    @Id
    @Column(name = "id", length = 36)
    val id: String = UUID.randomUUID().toString(),

    @Column(name = "user_id", nullable = false)
    val userId: String,

    @Column(name = "app", nullable = false, length = 30)
    val app: String,

    @Column(name = "role", nullable = false, length = 40)
    val role: String,

    @Column(name = "gender", length = 10)
    val gender: String? = null,

    @Column(name = "year")
    val year: Int? = null,

    @Column(name = "department")
    val department: String? = null,

    @Column(name = "granted_by")
    var grantedBy: String? = null,

    @Column(name = "created_at", nullable = false)
    val createdAt: OffsetDateTime = OffsetDateTime.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: OffsetDateTime = OffsetDateTime.now(),

    @Column(name = "revoked_at")
    var revokedAt: OffsetDateTime? = null,

    @Column(name = "revoked_by")
    var revokedBy: String? = null
) {
    val isActive: Boolean get() = revokedAt == null

    /** Identity of the responsibility (person + app + role + scope), independent of the row id. */
    fun scopeKey(): String = listOf(userId, app, role, gender ?: "", year?.toString() ?: "", department ?: "")
        .joinToString("|")
}
