package com.barath.gceshostelserver.data.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDateTime
import java.util.Objects

@Entity
@Table(name = "departments")
class DepartmentEntity(
    @Id
    @Column(name = "code", length = 15)
    var code: String,

    @Column(name = "name", length = 100, nullable = false)
    var name: String,

    @Column(name = "created_by", length = 50)
    var createdBy: String? = null,

    @Column(name = "created_at", nullable = false)
    var createdAt: LocalDateTime = LocalDateTime.now()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DepartmentEntity) return false
        return code == other.code
    }

    override fun hashCode(): Int = Objects.hash(code)
}
