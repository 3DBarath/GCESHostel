package com.barath.gceshostelserver.data.entity

import com.barath.common.dto.MealTime
import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import jakarta.persistence.*
import java.time.LocalDateTime


@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.PROPERTY,
    property = "type"
)
@JsonSubTypes(
    JsonSubTypes.Type(value = StudentEntity::class, name = "student"),
    JsonSubTypes.Type(value = StaffEntity::class, name = "staff")
)
@Entity
@Table(name = "users")
@Inheritance(strategy = InheritanceType.JOINED)
abstract class UserEntity(
    @Id val id: String,
    var name: String,

    @Column(name = "email", unique = true)
    var email: String? = null,

    @Column(name = "reset_password_token")
    var resetPasswordToken: String? = null,

    @Column(name = "reset_password_token_expiry")
    var resetPasswordTokenExpiry: LocalDateTime? = null,

    @Column(name = "password")
    var password: String? = null,

    @Column(name = "role")
    var role: String? = null,

    @Column(name = "fcm_token", length = 512)
    var fcmToken: String? = null,

    @Version
    @Column(name = "version")
    var version: Long? = null,

    @Column(name = "is_profile_complete")
    var isProfileComplete: Boolean = true,
    @Column(name = "token_version")
    var tokenVersion: Int = 0,
    @Column(name = "last_login")
    var lastLogin: LocalDateTime? = null,

    @Column(name = "is_enabled")
    var isEnabled: Boolean = true,

    @Column(name = "disabled_until")
    var disabledUntil: LocalDateTime? = null,

    @Column(name = "disable_reason", length = 500)
    var disableReason: String? = null
)

@Entity
@Table(
    name = "students",
    indexes = [
        Index(name = "idx_student_dept", columnList = "dept"),
        Index(name = "idx_student_year", columnList = "year"),
        Index(name = "idx_student_gender", columnList = "gender"),
        Index(name = "idx_student_admin_level", columnList = "admin_level")
    ]
)
@PrimaryKeyJoinColumn(name = "user_id")
open class StudentEntity(
    id: String,
    name: String,
    password: String,
    var dept: String,
    var year: Int,
    var gender: String,
    var attendance: Boolean = false,
    admin_level: String,
    isProfileComplete: Boolean = true,
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "student_active_tokens",
        joinColumns = [JoinColumn(name = "student_id")],
        inverseJoinColumns = [JoinColumn(name = "token_id")]
    )
    var activeTokens: MutableSet<MenuTokenEntity> = mutableSetOf(),

    @ElementCollection
    @CollectionTable(name = "student_permanent_subscriptions", joinColumns = [JoinColumn(name = "student_id")])
    @Column(name = "token_key")
    var permanentTokens: MutableSet<String> = mutableSetOf()
) : UserEntity(id, name) {

    init {
        this.password = password
        this.role = admin_level
        this.isProfileComplete = isProfileComplete
    }

    var admin_level: String
        get() = role ?: "NONE"
        set(value) { role = value }


    @com.fasterxml.jackson.annotation.JsonManagedReference
    @OneToOne(mappedBy = "student", cascade = [CascadeType.ALL], orphanRemoval = true)
    var weeklyDietPlan: WeeklyDietPlanEntity? = null

    @com.fasterxml.jackson.annotation.JsonManagedReference
    @OneToOne(mappedBy = "student", cascade = [CascadeType.ALL], orphanRemoval = true, fetch = FetchType.LAZY)
    var studentDailyStatus: StudentDailyStatusEntity? = null

}

@Entity
@Table(name = "staffs")
@PrimaryKeyJoinColumn(name = "user_id")
open class StaffEntity(
    id: String,
    name: String,
    password: String,
    role: String,
    @Column(name = "gender")
    var gender: String? = null,
    @Column(name = "department")
    var department: String? = null,
    @Column(name = "phone_number")
    var phoneNumber: String? = null
) : UserEntity(id, name) {
    init {
        this.password = password
        this.role = role
    }
}


@Entity
@Table(
    name = "menu_tokens",
    uniqueConstraints = [
        UniqueConstraint(columnNames = ["day", "meal_time", "token_name"])
    ]
)
class MenuTokenEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @Column(name = "token_name")
    val tokenName: String,

    @Column(name = "day")
    val day: String,

    @Enumerated(EnumType.STRING)
    @Column(name = "meal_time")
    val mealTime: MealTime
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MenuTokenEntity) return false
        if (id == 0L) return false
        return id == other.id
    }

    override fun hashCode(): Int {
        return id.hashCode()
    }
}
