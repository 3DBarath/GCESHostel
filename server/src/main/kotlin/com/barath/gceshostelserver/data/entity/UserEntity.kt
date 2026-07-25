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

    @Column(name = "roll_number", unique = true, nullable = false)
    var rollNumber: String = id,

    @Column(name = "register_number", unique = true, nullable = true)
    var registerNumber: String? = null,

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

    @Column(name = "student_type", nullable = false)
    var studentType: String = detectStudentType(id),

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

    init {
        this.password = password
        this.role = admin_level
        this.isProfileComplete = isProfileComplete
        this.rollNumber = id
    }

    var admin_level: String
        get() = role ?: "NONE"
        set(value) { role = value }


    @com.fasterxml.jackson.annotation.JsonManagedReference
    @OneToOne(mappedBy = "student", cascade = [CascadeType.ALL], orphanRemoval = true, fetch = FetchType.LAZY)
    var weeklyDietPlan: WeeklyDietPlanEntity? = null

    @com.fasterxml.jackson.annotation.JsonManagedReference
    @OneToOne(mappedBy = "student", cascade = [CascadeType.ALL], orphanRemoval = true, fetch = FetchType.LAZY)
    var studentDailyStatus: StudentDailyStatusEntity? = null

    companion object {
        /** Derives student type from roll number format:
         *  23CS512  → STANDARD
         *  23LCS512 → LATERAL
         *  23TCS512 → TRANSFER
         */
        fun detectStudentType(rollNo: String): String = when {
            rollNo.matches(Regex("""^\d{2}[Ll][A-Za-z].*""")) -> "LATERAL"
            rollNo.matches(Regex("""^\d{2}[Tt][A-Za-z].*""")) -> "TRANSFER"
            else -> "STANDARD"
        }
    }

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

    @Column(name = "meal_time")
    @Enumerated(EnumType.STRING)
    val mealTime: MealTime,

    @Column(name = "is_halted", nullable = false)
    var isHalted: Boolean = false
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
