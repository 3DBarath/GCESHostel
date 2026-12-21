package com.barath.gceshostelserver.service

import com.barath.common.exception.ResourceNotFoundException
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.security.AccessPolicy
import com.barath.gceshostelserver.service.rooms.RoomRecordService
import com.barath.gceshostelserver.service.rooms.RoomStatusView
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.OffsetDateTime

/** One student as the hostel office sees it in GCES Office (Students, View). */
data class OfficeStudentProfile(
    val id: String,
    val registerNo: String?,
    val name: String,
    val email: String?,
    val phoneNumber: String?,
    val gender: String?,
    val dept: String?,
    val year: Int?,
    val studentType: String?,
    val scheme75: Boolean,
    val role: String,
    val enabled: Boolean,
    val disableReason: String?,
    val profileComplete: Boolean,
    val lastLogin: OffsetDateTime?,
    val joinedOn: LocalDate?,
    val lastDay: LocalDate?,
    val plannedLastDay: LocalDate?,
    val room: RoomStatusView?
)

/** The room and mobile number of each student, for the Students table. */
data class OfficeStudentContact(
    val studentId: String,
    val phoneNumber: String?,
    val roomNumber: String?,
    val roomState: String?
)

@Service
class OfficeStudentService(
    private val jdbc: NamedParameterJdbcTemplate,
    private val userRepository: UserRepository,
    private val rooms: RoomRecordService
) {

    @Transactional(readOnly = true)
    fun profile(actorId: String, studentId: String): OfficeStudentProfile {
        requireOffice(actorId)
        val p = MapSqlParameterSource("id", studentId)
        val row = jdbc.query(
            """SELECT u.id, COALESCE(u.student_number, u.register_number::text) AS register_number, u.name, u.email, u.role, u.is_enabled, u.disable_reason,
                      u.is_profile_complete, u.last_login, s.dept, s.year, s.gender, s.phone_number, s.student_type, s.scheme_75
               FROM users u JOIN students s ON s.user_id = u.id WHERE u.id = :id""", p
        ) { rs, _ ->
            OfficeStudentProfile(
                id = rs.getString("id"),
                registerNo = rs.getString("register_number"),
                name = rs.getString("name"),
                email = rs.getString("email"),
                phoneNumber = rs.getString("phone_number"),
                gender = rs.getString("gender"),
                dept = rs.getString("dept"),
                year = (rs.getObject("year") as? Number)?.toInt(),
                studentType = rs.getString("student_type"),
                scheme75 = rs.getBoolean("scheme_75"),
                role = rs.getString("role") ?: "NONE",
                enabled = rs.getBoolean("is_enabled"),
                disableReason = rs.getString("disable_reason"),
                profileComplete = rs.getBoolean("is_profile_complete"),
                lastLogin = rs.getTimestamp("last_login")?.toInstant()?.atOffset(java.time.ZoneOffset.UTC),
                joinedOn = null, lastDay = null, plannedLastDay = null, room = null
            )
        }.firstOrNull() ?: throw ResourceNotFoundException("Student", studentId)

        // The latest hostel stay: when the student joined and, if set, when they leave.
        val stay = jdbc.query(
            """SELECT joined_on, last_day, planned_last_day FROM student_hostel_stays
               WHERE student_id = :id ORDER BY id DESC LIMIT 1""", p
        ) { rs, _ ->
            Triple(rs.getObject("joined_on", LocalDate::class.java), rs.getObject("last_day", LocalDate::class.java),
                rs.getObject("planned_last_day", LocalDate::class.java))
        }.firstOrNull()

        val room = runCatching { rooms.status(studentId) }.getOrNull()
        return row.copy(joinedOn = stay?.first, lastDay = stay?.second, plannedLastDay = stay?.third, room = room)
    }

    /** Room and mobile number of every student, keyed by student id. */
    @Transactional(readOnly = true)
    fun contacts(actorId: String): List<OfficeStudentContact> {
        requireOffice(actorId)
        val roomsNow = rooms.currentRooms()
        return jdbc.query("SELECT user_id, phone_number FROM students", MapSqlParameterSource()) { rs, _ ->
            val id = rs.getString(1)
            val room = roomsNow[id]
            OfficeStudentContact(id, rs.getString(2), room?.first, room?.second?.name)
        }
    }

    private fun requireOffice(actorId: String) {
        val actor = userRepository.findById(actorId).orElseThrow { ResourceNotFoundException("User", actorId) }
        AccessPolicy.requireOffice(actor, "see student details")
    }
}
