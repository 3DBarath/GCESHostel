package com.barath.gceshostelserver.service

import com.barath.common.exception.PermissionDeniedException
import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** A responsibility no one holds, so requests for it would wait with nobody to act. */
data class ResponsibilityGap(
    val app: String,
    val appLabel: String,
    val role: String,
    val roleLabel: String,
    /** Who is left without a reviewer, in words, for example "Boys hostel, Year 3". */
    val scope: String,
    val gender: String? = null,
    val year: Int? = null,
    val department: String? = null,
    /** Students affected; null for roles that do not depend on students (office, controller). */
    val students: Int? = null,
    /** What happens while the gap stays open. */
    val effect: String
)

/** A staff member with a Mess Reduction or Outpass responsibility who gets no staff notices. */
data class StaffWithoutApp(
    val userId: String,
    val name: String,
    /** Their responsibilities, for example "Mess Reduction Deputy Warden (Boys hostel, Year 2)". */
    val responsibilities: List<String>,
    /** Staff notices that could not reach them in the last 30 days (no device signed in). */
    val missedLast30Days: Int
)

data class ResponsibilityGapsView(
    val gaps: List<ResponsibilityGap>,
    /** Holders not signed in to the GCES Hostel app: staff notices reach staff only there. */
    val staffWithoutApp: List<StaffWithoutApp>
)

/**
 * Finds the Mess Reduction and Outpass responsibilities nobody holds, using the same
 * matching rules as those apps: a responsibility counts only when its holder's account is
 * enabled and not temporarily disabled. Only scopes that have students are listed.
 */
@Service
class ResponsibilityGapService(
    private val jdbc: NamedParameterJdbcTemplate,
    private val userRepository: UserRepository
) {
    private data class Holder(val app: String, val role: String, val gender: String?, val year: Int?, val department: String?)
    private data class Group(val gender: String?, val year: Int, val department: String?, val count: Int)

    @Transactional(readOnly = true)
    fun view(actorId: String): ResponsibilityGapsView = ResponsibilityGapsView(gaps(actorId), staffWithoutApp())

    /**
     * Enabled staff holding a Mess Reduction or Outpass responsibility with no device signed in
     * to the GCES Hostel app, so its staff notices cannot reach them.
     */
    private fun staffWithoutApp(): List<StaffWithoutApp> {
        data class Row(val id: String, val name: String, val app: String, val role: String, val gender: String?, val year: Int?, val dept: String?, val missed: Int)
        val rows = jdbc.query(
            """SELECT u.id, u.name, r.app, r.role, UPPER(r.gender) AS gender, r.year, r.department,
                      (SELECT COUNT(*)::int FROM notification_recipients nr JOIN notification_messages m ON m.id = nr.message_id
                        WHERE nr.user_id = u.id AND nr.push_status = 'NO_DEVICE' AND m.created_at > now() - INTERVAL '30 days') AS missed
               FROM staff_app_roles r JOIN users u ON u.id = r.user_id
               WHERE r.revoked_at IS NULL AND u.is_enabled = true AND (u.disabled_until IS NULL OR u.disabled_until < now())
                 AND (u.fcm_token IS NULL OR u.fcm_token = '')
               ORDER BY u.name, u.id""",
            MapSqlParameterSource()
        ) { rs, _ -> Row(rs.getString("id"), rs.getString("name") ?: "", rs.getString("app"), rs.getString("role"),
            rs.getString("gender"), rs.getObject("year") as Int?, rs.getString("department"), rs.getInt("missed")) }
        return rows.groupBy { it.id }.map { (id, rs) ->
            StaffWithoutApp(id, rs.first().name, rs.map { describe(it.app, it.role, it.gender, it.year, it.dept) }.distinct(), rs.first().missed)
        }
    }

    @Transactional(readOnly = true)
    fun gaps(actorId: String): List<ResponsibilityGap> {
        val actor = userRepository.findById(actorId).orElseThrow { PermissionDeniedException("Unknown user") }
        if (actor.role != "STAFF_ADMIN" && actor.role != "DEV_ADMIN") {
            throw PermissionDeniedException("Only the hostel office administrator can see responsibility gaps.")
        }
        val holders = jdbc.query(
            """SELECT r.app, r.role, UPPER(r.gender) AS gender, r.year, UPPER(r.department) AS department
               FROM staff_app_roles r JOIN users u ON u.id = r.user_id
               WHERE r.revoked_at IS NULL AND u.is_enabled = true AND (u.disabled_until IS NULL OR u.disabled_until < now())""",
            MapSqlParameterSource()
        ) { rs, _ -> Holder(rs.getString("app"), rs.getString("role"), rs.getString("gender"), rs.getObject("year") as Int?, rs.getString("department")) }
        val groups = jdbc.query(
            """SELECT UPPER(s.gender) AS gender, s.year, UPPER(s.dept) AS dept, COUNT(*) AS n
               FROM students s JOIN users u ON u.id = s.user_id
               WHERE s.year BETWEEN 1 AND 4 AND u.is_enabled = true
               GROUP BY UPPER(s.gender), s.year, UPPER(s.dept)""",
            MapSqlParameterSource()
        ) { rs, _ -> Group(rs.getString("gender"), rs.getInt("year"), rs.getString("dept"), rs.getInt("n")) }
        return compute(holders.map { listOf(it.app, it.role, it.gender, it.year, it.department) }, groups.map { listOf(it.gender, it.year, it.department, it.count) })
    }

    companion object {
        private const val MR = "MESS_REDUCTION"
        private const val OP = "OUTPASS"
        private fun hostel(g: String?) = if (g == "FEMALE") "Girls hostel" else "Boys hostel"

        /** A responsibility in words, for example "Mess Reduction Deputy Warden (Boys hostel, Year 2)". */
        fun describe(app: String, role: String, gender: String?, year: Int?, dept: String?): String {
            val appLabel = if (app == OP) "Outpass" else "Mess Reduction"
            val roleLabel = when (role) {
                "DEPUTY_WARDEN" -> "Deputy Warden"; "WARDEN" -> "Warden"; "OFFICE" -> "Hostel Office"
                "FACULTY_ADVISOR" -> "Faculty Advisor"; "CONTROLLER" -> "Parent Call Controller"
                "ADMIN" -> "Administrator"; else -> role
            }
            val scope = listOfNotNull(
                gender?.let { hostel(it) }, dept,
                year?.let { if (it == 0) "All years" else "Year $it" }
            ).joinToString(", ")
            return "$appLabel $roleLabel" + if (scope.isNotEmpty()) " ($scope)" else ""
        }

        /**
         * The rules, kept free of the database so they can be tested.
         * holders: [app, role, gender, year, department]; groups: [gender, year, department, students].
         */
        fun compute(holderRows: List<List<Any?>>, groupRows: List<List<Any?>>): List<ResponsibilityGap> {
            data class H(val app: String, val role: String, val gender: String?, val year: Int?, val dept: String?)
            data class G(val gender: String?, val year: Int, val dept: String?, val n: Int)
            val holders = holderRows.map { H(it[0] as String, it[1] as String, it[2] as String?, it[3] as Int?, it[4] as String?) }
            val groups = groupRows.map { G(it[0] as String?, it[1] as Int, it[2] as String?, it[3] as Int) }
            fun held(app: String, role: String, test: (H) -> Boolean = { true }) = holders.any { it.app == app && it.role == role && test(it) }
            val out = mutableListOf<ResponsibilityGap>()

            // Mess Reduction: a deputy warden for each hostel and year with students.
            groups.filter { it.gender == "MALE" || it.gender == "FEMALE" }.groupBy { it.gender to it.year }.toSortedMap(compareBy({ it.first }, { it.second }))
                .forEach { (key, gs) ->
                    val (g, y) = key
                    if (!held(MR, "DEPUTY_WARDEN") { it.gender == g && it.year == y }) out += ResponsibilityGap(
                        MR, "Mess Reduction", "DEPUTY_WARDEN", "Deputy Warden", "${hostel(g)}, Year $y", g, y, null, gs.sumOf { it.n },
                        "These students cannot send mess reduction requests until a deputy warden is assigned."
                    )
                }
            // Mess Reduction: a warden for each year with students (a warden for all years covers every year).
            groups.groupBy { it.year }.toSortedMap().forEach { (y, gs) ->
                if (!held(MR, "WARDEN") { it.year == null || it.year == 0 || it.year == y }) out += ResponsibilityGap(
                    MR, "Mess Reduction", "WARDEN", "Warden", "Year $y", null, y, null, gs.sumOf { it.n },
                    "Requests approved by the deputy warden wait with no warden to review them, and expire."
                )
            }
            if (!held(MR, "OFFICE")) out += ResponsibilityGap(
                MR, "Mess Reduction", "OFFICE", "Hostel Office", "All requests", effect = "Requests approved by the warden cannot get final approval, and expire."
            )
            // Outpass: a faculty advisor for each department and year with students.
            groups.filter { !it.dept.isNullOrBlank() }.groupBy { it.dept!! to it.year }.toSortedMap(compareBy({ it.first }, { it.second }))
                .forEach { (key, gs) ->
                    val (d, y) = key
                    if (!held(OP, "FACULTY_ADVISOR") { it.dept == d && (it.year == y || it.year == 0 || it.year == null) }) out += ResponsibilityGap(
                        OP, "Outpass", "FACULTY_ADVISOR", "Faculty Advisor", "$d, Year $y", null, y, d, gs.sumOf { it.n },
                        "Emergency and weekday outpass requests from these students have no faculty advisor to approve them."
                    )
                }
            if (groups.isNotEmpty() && !held(OP, "WARDEN")) out += ResponsibilityGap(
                OP, "Outpass", "WARDEN", "Warden", "All years", students = groups.sumOf { it.n },
                effect = "No outpass can be approved by a warden."
            )
            if (!held(OP, "CONTROLLER")) out += ResponsibilityGap(
                OP, "Outpass", "CONTROLLER", "Parent Call Controller", "All requests",
                effect = "Approved outpasses cannot be confirmed with parents, so no gate pass is issued."
            )
            return out
        }
    }
}
