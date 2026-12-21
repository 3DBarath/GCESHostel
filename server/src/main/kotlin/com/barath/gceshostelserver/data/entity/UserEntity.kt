package com.barath.gceshostelserver.data.entity

import com.barath.common.dto.MealTime
import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import jakarta.persistence.*
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID
import kotlin.jvm.JvmStatic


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
@Table(
    name = "users",
    indexes = [
        Index(name = "idx_user_role", columnList = "role"),
        Index(name = "idx_user_email", columnList = "email")
    ]
)
@Inheritance(strategy = InheritanceType.JOINED)
abstract class UserEntity(
    @Id val id: String,
    var name: String,

    @Column(name = "register_number", unique = true, nullable = true)
    var rollNumber: Long? = null,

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
    var tokenVersion: Long = 0,
    @Column(name = "last_login")
    var lastLogin: LocalDateTime? = null,

    @Column(name = "is_enabled")
    var isEnabled: Boolean = true,

    @Column(name = "disabled_until")
    var disabledUntil: LocalDateTime? = null,

    @Column(name = "disable_reason", length = 500)
    var disableReason: String? = null
) {
    // Preserve the digits supplied by the office without changing the shared legacy bigint.
    @Column(name = "student_number", length = 20)
    var studentNumber: String? = null

    @get:jakarta.persistence.Transient
    val displayNumber: String? get() = studentNumber ?: rollNumber?.toString()
}

@Entity
@Table(
    name = "students",
    indexes = [
        Index(name = "idx_student_dept", columnList = "dept"),
        Index(name = "idx_student_year", columnList = "year"),
        Index(name = "idx_student_gender", columnList = "gender")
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

    @Column(name = "student_type", nullable = false)
    var studentType: String = "STANDARD",

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "student_active_tokens",
        joinColumns = [JoinColumn(name = "student_id")],
        inverseJoinColumns = [JoinColumn(name = "token_id")],
        uniqueConstraints = [UniqueConstraint(columnNames = ["student_id", "token_id"])]
    )
    var activeTokens: MutableSet<MenuTokenEntity> = mutableSetOf(),

    @ElementCollection
    @CollectionTable(
        name = "student_permanent_subscriptions",
        joinColumns = [JoinColumn(name = "student_id")],
        uniqueConstraints = [UniqueConstraint(columnNames = ["student_id", "token_key"])]
    )
    @Column(name = "token_key")
    var permanentTokens: MutableSet<String> = mutableSetOf()
) : UserEntity(id, name) {

    @Column(name = "scheme_75", nullable = false)
    var scheme75: Boolean = false

    init {
        this.password = password
        this.role = admin_level
        this.isProfileComplete = isProfileComplete
    }

    var admin_level: String
        get() = role ?: "NONE"
        set(value) { role = value }

    /** The student's mobile number (10 digits), given in the hostel app. See V70. */
    @Column(name = "phone_number", length = 15)
    var phoneNumber: String? = null


    @com.fasterxml.jackson.annotation.JsonManagedReference
    @OneToOne(mappedBy = "student", cascade = [CascadeType.ALL], orphanRemoval = true, fetch = FetchType.LAZY)
    var weeklyDietPlan: WeeklyDietPlanEntity? = null

    @com.fasterxml.jackson.annotation.JsonManagedReference
    @OneToOne(mappedBy = "student", cascade = [CascadeType.ALL], orphanRemoval = true, fetch = FetchType.LAZY)
    var studentDailyStatus: StudentDailyStatusEntity? = null

    companion object {
        /** Derives student type from the register number's sequence digits (last 3 digits):
         *  001-299  → STANDARD
         *  300-699  → LATERAL
         *  700-999  → TRANSFER
         */
        @JvmStatic
        fun detectStudentType(rollNumber: Long): String {
            val seq = (rollNumber % 1000).toInt()
            return when {
                seq in 300..699 -> "LATERAL"
                seq in 700..999 -> "TRANSFER"
                else -> "STANDARD"
            }
        }
    }

}

enum class OutpassRole {
    FACULTY_ADVISOR,
    WARDEN,
    CONTROLLER,
    ADMIN
}

@Entity
@Table(name = "staffs")
@PrimaryKeyJoinColumn(name = "user_id")
open class StaffEntity @JvmOverloads constructor(
    id: String,
    name: String,
    password: String,
    role: String,
    @Column(name = "gender")
    var gender: String? = null,
    @Column(name = "department")
    var department: String? = null,
    @Column(name = "phone_number")
    var phoneNumber: String? = null,
    isProfileComplete: Boolean = true,
    @Enumerated(EnumType.STRING)
    @Column(name = "outpass_role", length = 30)
    var outpassRole: OutpassRole? = null,
    @Column(name = "outpass_year")
    var outpassYear: Int? = null
) : UserEntity(id, name) {
    init {
        this.password = password
        this.role = role
        this.isProfileComplete = isProfileComplete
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

    @Column(name = "meal_time")
    @Enumerated(EnumType.STRING)
    val mealTime: MealTime,

    @Column(name = "is_halted", nullable = false)
    var isHalted: Boolean = false,

    @Column(name = "closing_day")
    var closingDay: String? = null,

    @Column(name = "closing_time")
    var closingTime: LocalTime? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MenuTokenEntity) return false
        // Transient (unsaved) entities are never equal to ensure HashSet safety
        // Persisted entities compare by their database identity
        return id != 0L && id == other.id
    }

    override fun hashCode(): Int {
        return id.hashCode()
    }
}
