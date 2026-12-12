package com.barath.gceshostelserver.service.appsettings

import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.repository.StaffAppRoleRepository
import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Extra Mess Reduction requests (a student asking to submit more requests today
 * than the daily limit), decided from GCES Office.
 *
 * The decision belongs to whoever holds the Mess Reduction administrator
 * responsibility (an active MESS_REDUCTION / ADMIN assignment in staff_app_roles,
 * managed in GCES Office). Mess Reduction itself no longer decides these; it
 * still takes the student's request and applies the granted extra request when
 * the student submits. Every decision records the person who made it.
 */
@Service
class MessReductionExtraRequestService(
    private val jdbc: NamedParameterJdbcTemplate,
    private val userRepository: UserRepository,
    private val staffAppRoles: StaffAppRoleRepository
) {

    data class ExtraRequestView(
        val id: Long,
        val studentId: Long,
        val registerNo: String?,
        val name: String?,
        val department: String?,
        val year: Int?,
        val gender: String?,
        val reason: String,
        val status: String,
        val createdAt: LocalDateTime?,
        val decidedBy: String?,
        val decidedAt: LocalDateTime?,
        /** Requests decided today still count; a pending request from an earlier day has expired. */
        val expired: Boolean
    )

    data class DecisionRequest(val ids: List<Long>?, val decision: String?)

    data class DecisionResult(val decided: List<Long>, val skipped: List<Skipped>)
    data class Skipped(val id: Long, val reason: String)

    fun canDecide(actorId: String): Boolean {
        val user = userRepository.findById(actorId).orElse(null) ?: return false
        if (!user.isEnabled) return false
        return staffAppRoles.findByUserIdAndRevokedAtIsNull(actorId).any { it.app == APP && it.role == ROLE }
    }

    @Transactional(readOnly = true)
    fun list(actorId: String, status: String?): List<ExtraRequestView> {
        requireAdmin(actorId)
        if (!tableExists()) return emptyList()
        val pendingOnly = status.isNullOrBlank() || status.equals("PENDING", ignoreCase = true)
        val today = today()
        return jdbc.query(
            """SELECT r.id, r.student_id, r.reason, r.status, r.created_at, r.approved_by, r.approved_at,
                      s.register_no, s.name, s.department, s.current_year, s.gender
               FROM mr_extra_submission_request r JOIN mr_student_details s ON s.student_id = r.student_id
               ${if (pendingOnly) "WHERE r.status = 'PENDING'" else ""}
               ORDER BY r.created_at DESC, r.id DESC LIMIT 500""",
            MapSqlParameterSource()
        ) { rs, _ ->
            val created = rs.getObject("created_at", LocalDateTime::class.java)
            val st = rs.getString("status")
            ExtraRequestView(
                id = rs.getLong("id"), studentId = rs.getLong("student_id"),
                registerNo = rs.getString("register_no"), name = rs.getString("name"),
                department = rs.getString("department"), year = rs.getObject("current_year") as Int?,
                gender = rs.getString("gender"), reason = rs.getString("reason"), status = st,
                createdAt = created, decidedBy = rs.getString("approved_by"),
                decidedAt = rs.getObject("approved_at", LocalDateTime::class.java),
                expired = st == "PENDING" && created != null && created.toLocalDate().isBefore(today)
            )
        }
    }

    /**
     * Approves or rejects pending requests. A request that is no longer pending,
     * or that was made on an earlier day (the grant is for the day it was asked
     * for), is skipped and reported, never changed.
     */
    @Transactional
    fun decide(actorId: String, req: DecisionRequest): DecisionResult {
        requireAdmin(actorId)
        if (!tableExists()) throw ValidationException("Mess Reduction has not created its tables yet.")
        val approve = when (req.decision?.trim()?.uppercase()) {
            "APPROVE" -> true
            "REJECT" -> false
            else -> throw ValidationException("Choose APPROVE or REJECT.")
        }
        val ids = req.ids.orEmpty().distinct()
        if (ids.isEmpty()) throw ValidationException("Choose at least one request.")
        if (ids.size > 500) throw ValidationException("Decide at most 500 requests at a time.")

        val actor = userRepository.findById(actorId).orElseThrow { PermissionDeniedException("Unknown user") }
        val decidedBy = "${actor.name} (${actor.id})"
        val now = LocalDateTime.now(ZONE)
        val today = now.toLocalDate()

        val rows = jdbc.queryForList(
            """SELECT r.id, r.status, r.created_at, r.student_id, s.register_no, s.name
               FROM mr_extra_submission_request r JOIN mr_student_details s ON s.student_id = r.student_id
               WHERE r.id IN (:ids) FOR UPDATE OF r""",
            MapSqlParameterSource("ids", ids)
        ).associateBy { (it["id"] as Number).toLong() }

        val decided = mutableListOf<Long>()
        val skipped = mutableListOf<Skipped>()
        for (id in ids) {
            val row = rows[id]
            if (row == null) { skipped += Skipped(id, "Not found"); continue }
            if (row["status"] != "PENDING") { skipped += Skipped(id, "Already ${row["status"].toString().lowercase()}"); continue }
            val created = (row["created_at"] as? java.sql.Timestamp)?.toLocalDateTime()
            if (approve && created != null && created.toLocalDate().isBefore(today)) {
                skipped += Skipped(id, "Asked for on ${created.toLocalDate()}; an extra request is granted only for the day it was asked for")
                continue
            }
            val studentId = (row["student_id"] as Number).toLong()
            val registerNo = row["register_no"] as String?
            jdbc.update(
                "UPDATE mr_extra_submission_request SET status = :s, approved_by = :by, approved_at = :at WHERE id = :id",
                MapSqlParameterSource().addValue("s", if (approve) "APPROVED" else "REJECTED")
                    .addValue("by", decidedBy).addValue("at", now).addValue("id", id)
            )
            if (approve) {
                // Same rule as Mess Reduction: the day's counters restart on a new day, then one extra is granted.
                jdbc.update(
                    """UPDATE mr_student_details SET
                         daily_submission_count = CASE WHEN last_submission_date IS DISTINCT FROM :d THEN 0 ELSE COALESCE(daily_submission_count, 0) END,
                         extra_submission_used = CASE WHEN last_submission_date IS DISTINCT FROM :d THEN 0 ELSE COALESCE(extra_submission_used, 0) END,
                         extra_submission_granted = CASE WHEN last_submission_date IS DISTINCT FROM :d THEN 0 ELSE COALESCE(extra_submission_granted, 0) END + 1,
                         last_submission_date = :d
                       WHERE student_id = :sid""",
                    MapSqlParameterSource().addValue("d", today).addValue("sid", studentId)
                )
            }
            if (registerNo != null) {
                // Students read their notifications by register number.
                jdbc.update(
                    """INSERT INTO mr_app_notification (recipient_username, message, type, is_read, related_form_id, created_at, whatsapp_status, retry_count)
                       VALUES (:r, :m, :t, false, :id, :at, 'PENDING', 0)""",
                    MapSqlParameterSource().addValue("r", registerNo)
                        .addValue("m", if (approve) "Your extra submission request was approved. You can submit one more request today." else "Your extra submission request was rejected.")
                        .addValue("t", if (approve) "EXTRA_APPROVED" else "EXTRA_REJECTED").addValue("id", id).addValue("at", now)
                )
            }
            if (auditTableExists()) {
                jdbc.update(
                    """INSERT INTO mr_audit_log (event_type, form_id, message, performed_by, performed_by_role, "timestamp")
                       VALUES (:e, NULL, :m, :by, 'ADMIN', :at)""",
                    MapSqlParameterSource().addValue("e", if (approve) "EXTRA_REQUEST_APPROVED" else "EXTRA_REQUEST_REJECTED")
                        .addValue("m", "Extra request $id of ${row["name"]} (${registerNo ?: "no register number"}) ${if (approve) "approved" else "rejected"} in GCES Office")
                        .addValue("by", decidedBy).addValue("at", now)
                )
            }
            decided += id
        }
        return DecisionResult(decided, skipped)
    }

    private fun requireAdmin(actorId: String) {
        if (!canDecide(actorId)) {
            throw PermissionDeniedException("Only the Mess Reduction administrator (assigned in Application access) can decide extra requests.")
        }
    }

    private fun tableExists(): Boolean =
        jdbc.queryForObject("SELECT to_regclass('public.mr_extra_submission_request') IS NOT NULL", MapSqlParameterSource(), Boolean::class.java) == true

    private fun auditTableExists(): Boolean =
        jdbc.queryForObject("SELECT to_regclass('public.mr_audit_log') IS NOT NULL", MapSqlParameterSource(), Boolean::class.java) == true

    private fun today(): LocalDate = LocalDate.now(ZONE)

    companion object {
        private val ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
        const val APP = "MESS_REDUCTION"
        const val ROLE = "ADMIN"
    }
}
