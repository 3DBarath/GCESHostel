package com.barath.gceshostelserver.service.lifecycle

import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.StudentEntity
import com.barath.gceshostelserver.repository.UserRepository
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.sql.ResultSet
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId

/** Why a student was admitted to the hostel. */
enum class AdmissionCategory(val label: String) {
    NEW("New admission"),
    LATERAL("Lateral entry"),
    TRANSFER("Transfer admission"),
    REJOIN("Hostel rejoining"),
    /** Living in the hostel before the app was used; no joining date is asked. */
    EXISTING("Already in the hostel"),
    OTHER("Other");

    companion object {
        fun parse(value: String?): AdmissionCategory? = value?.trim()?.takeIf { it.isNotEmpty() }?.let { v ->
            entries.firstOrNull { it.name.equals(v, ignoreCase = true) }
                ?: throw ValidationException("Unknown admission category \"$v\".")
        }
    }
}

/** Why a student left the hostel. */
enum class ExitReason(val label: String) {
    VACATED("Vacated the hostel"),
    TRANSFERRED("Transferred to another institution"),
    DISCONTINUED("Discontinued the course"),
    GRADUATED("Completed the course"),
    OTHER("Other");

    companion object {
        fun parse(value: String?): ExitReason? = value?.trim()?.takeIf { it.isNotEmpty() }?.let { v ->
            entries.firstOrNull { it.name.equals(v, ignoreCase = true) }
                ?: throw ValidationException("Unknown exit reason \"$v\".")
        }
    }
}

/** How an exit was processed. */
enum class ExitVia { OFFICE, APP, BULK_DELETE, FINAL_YEAR_DELETE, CASCADE_PROMOTION }

/** Admission details sent with a new student. All optional for older clients; a missing date is never guessed. */
data class AdmissionDetails(
    val admissionCategory: String? = null,
    val joinedOn: String? = null,
    val note: String? = null
)

/** Exit details sent when a student is removed. Optional for older clients; a missing date is never guessed. */
data class ExitDetails(
    val exitReason: String? = null,
    val lastDay: String? = null,
    val note: String? = null
)

/** A departure known in advance: the student stays until [lastDay] (inclusive). */
data class PlannedDepartureRequest(
    val exitReason: String? = null,
    val lastDay: String? = null,
    val note: String? = null
)

/** An office correction of a stay. Null fields stay as they are; the reason is required. */
data class StayCorrectionRequest(
    val admissionCategory: String? = null,
    /** Null: unchanged. Blank: clear the recorded date. Otherwise YYYY-MM-DD. */
    val joinedOn: String? = null,
    val exitReason: String? = null,
    /** Null: unchanged. Blank: clear the recorded date. Otherwise YYYY-MM-DD. */
    val lastDay: String? = null,
    val reason: String? = null,
    val version: Long? = null
)

/** One stay: a continuous period in the hostel. */
data class Stay(
    val id: Long,
    val studentId: String,
    val registerNo: String?,
    val name: String,
    val dept: String?,
    val year: Int?,
    val gender: String?,
    val category: AdmissionCategory,
    /** First day in the hostel (charged); null when not recorded. */
    val joinedOn: LocalDate?,
    val residentBeforeTracking: Boolean,
    val accountCreatedOn: LocalDate?,
    val exitReason: ExitReason?,
    /** Last day in the hostel (charged); null while open, or when an exit date was not recorded. */
    val lastDay: LocalDate?,
    val exitProcessedAt: OffsetDateTime?,
    val exitProcessedBy: String?,
    val exitVia: String?,
    val notes: String?,
    val version: Long,
    val createdAt: OffsetDateTime?,
    /** Planned last day (inclusive) of an open stay, recorded in advance. */
    val plannedLastDay: LocalDate? = null,
    val plannedExitReason: ExitReason? = null,
    val plannedNote: String? = null,
    val plannedBy: String? = null,
    val plannedAt: OffsetDateTime? = null
) {
    val open: Boolean get() = exitProcessedAt == null
    /** The last charged day: the recorded last day, or the planned one while the student is still here. */
    val endsOn: LocalDate? get() = lastDay ?: if (open) plannedLastDay else null
    /** No joining date, and the student was not a resident before tracking began. */
    val joinMissing: Boolean get() = joinedOn == null && !residentBeforeTracking
    /** Removed from the hostel without a recorded last day. */
    val lastDayMissing: Boolean get() = !open && lastDay == null
}

data class StayView(
    val id: Long,
    val studentId: String,
    val registerNo: String?,
    val name: String,
    val dept: String?,
    val year: Int?,
    val gender: String?,
    val admissionCategory: String,
    val admissionCategoryLabel: String,
    val joinedOn: LocalDate?,
    val residentBeforeTracking: Boolean,
    val accountCreatedOn: LocalDate?,
    val status: String,
    val exitReason: String?,
    val exitReasonLabel: String?,
    val lastDay: LocalDate?,
    val exitProcessedAt: OffsetDateTime?,
    val exitProcessedBy: String?,
    val exitVia: String?,
    val notes: String?,
    val needs: List<String>,
    val version: Long,
    val plannedLastDay: LocalDate? = null,
    val plannedExitReason: String? = null,
    val plannedExitReasonLabel: String? = null,
    val plannedNote: String? = null,
    val plannedBy: String? = null,
    val plannedAt: OffsetDateTime? = null
)

data class StayAuditView(
    val actorId: String,
    val actorName: String?,
    val action: String,
    val reason: String?,
    val before: Map<String, Any?>?,
    val after: Map<String, Any?>?,
    val at: OffsetDateTime?
)

data class StayListView(
    val stays: List<StayView>,
    val categories: List<Map<String, String>>,
    val exitReasons: List<Map<String, String>>
)

/**
 * Hostel membership ("stays"): when each student joined the hostel and when
 * they left, kept apart from when their account was created or removed.
 *
 * The existing add and remove paths call [admit] and [recordExits] in their own
 * transaction, so a student is never added or removed without the stay being
 * written, and a refused stay (for example an overlapping rejoin) refuses the
 * whole action. The office corrects stays with [correct]; every change is
 * audited. Billing reads stays through [staysTouching].
 */
@Service
class StudentLifecycleService(
    private val jdbc: NamedParameterJdbcTemplate,
    private val userRepository: UserRepository,
    private val objectMapper: ObjectMapper
) {

    // ── Admission ────────────────────────────────────────────────────────

    /**
     * Opens a stay for each newly saved student. A joining date that is not
     * given stays unrecorded (billing asks for it); the category defaults to a
     * rejoin when the register number has an earlier stay, otherwise to the
     * register-number rule the app already uses (lateral, transfer or new).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    fun admit(actorId: String, students: List<StudentEntity>, details: AdmissionDetails?) {
        if (students.isEmpty()) return
        val today = today()
        val category = AdmissionCategory.parse(details?.admissionCategory)
        // A student already living in the hostel is billed for the whole month they are added in,
        // so their stay starts on the first day of this month unless the office gives a date.
        val joined = details?.joinedOn?.let { parseDate(it, "Joining date") }
            ?: if (category == AdmissionCategory.EXISTING) today.withDayOfMonth(1) else null
        val note = cleanNote(details?.note)
        joined?.let {
            if (it.isAfter(today.plusDays(MAX_DAYS_AHEAD))) throw ValidationException("The joining date $it is more than $MAX_DAYS_AHEAD days ahead.")
            if (it.isBefore(today.minusYears(MAX_YEARS_BACK))) throw ValidationException("The joining date $it is more than $MAX_YEARS_BACK years ago.")
        }
        for (s in students) {
            val reg = s.displayNumber
            val earlier = reg?.let { staysOfRegister(it) }.orEmpty()
            earlier.firstOrNull { it.open }?.let {
                throw ValidationException("Register number $reg already has an open hostel stay (account ${it.studentId}).")
            }
            val previous = earlier.maxByOrNull { it.id }
            if (previous != null) {
                if (previous.lastDay == null) {
                    throw ValidationException(
                        "$reg left the hostel earlier, but their last day there is not recorded. " +
                            "Record it in Mess billing (Hostel stay) before admitting them again."
                    )
                }
                if (joined != null && !joined.isAfter(previous.lastDay)) {
                    throw ValidationException("$reg was in the hostel until ${previous.lastDay}. A new stay must start after that day.")
                }
            }
            val cat = category ?: when {
                previous != null -> AdmissionCategory.REJOIN
                s.studentType.equals("LATERAL", true) -> AdmissionCategory.LATERAL
                s.studentType.equals("TRANSFER", true) -> AdmissionCategory.TRANSFER
                else -> AdmissionCategory.NEW
            }
            val id = jdbc.queryForObject(
                """INSERT INTO student_hostel_stays (student_id, register_no, student_name, dept, study_year, gender,
                     admission_category, joined_on, account_created_at, notes, created_by, updated_by)
                   VALUES (:sid, :reg, :name, :dept, :yr, :gender, :cat, :joined, now(), :note, :a, :a) RETURNING id""",
                MapSqlParameterSource().addValue("sid", s.id).addValue("reg", reg).addValue("name", s.name)
                    .addValue("dept", s.dept).addValue("yr", s.year).addValue("gender", s.gender)
                    .addValue("cat", cat.name).addValue("joined", joined).addValue("note", note).addValue("a", actorId),
                Long::class.java
            )!!
            audit(id, actorId, "ADMITTED", note, null, snapshot(loadStay(id)!!))
        }
    }

    // ── Exit ─────────────────────────────────────────────────────────────

    /**
     * Closes the open stay of each student before their account is removed,
     * keeping who they were. A last day that is not given stays unrecorded and
     * billing asks for it; it is never taken from the removal date.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    fun recordExits(actorId: String, studentIds: Collection<String>, details: ExitDetails?, via: ExitVia) {
        if (studentIds.isEmpty()) return
        val reason = ExitReason.parse(details?.exitReason)
        val lastDay = details?.lastDay?.let { parseDate(it, "Last day in the hostel") }
        val note = cleanNote(details?.note)
        val today = today()
        lastDay?.let {
            if (it.isAfter(today)) throw ValidationException("The last day in the hostel cannot be in the future. Remove the student on or after $it.")
            if (it.isBefore(today.minusYears(MAX_YEARS_BACK))) throw ValidationException("The last day in the hostel $it is more than $MAX_YEARS_BACK years ago.")
        }
        val accounts = loadAccounts(studentIds)
        for (id in studentIds.distinct()) {
            val acct = accounts[id] ?: continue
            val stay = openStayOf(id) ?: run {
                // An account created outside the add paths (for example by a data sync) has no stay yet.
                // Its joining date is unknown, so it is recorded as missing, not guessed.
                val newId = jdbc.queryForObject(
                    """INSERT INTO student_hostel_stays (student_id, register_no, student_name, dept, study_year, gender,
                         admission_category, account_created_at, created_by, updated_by)
                       VALUES (:sid, :reg, :name, :dept, :yr, :gender, 'OTHER', :created, :a, :a) RETURNING id""",
                    MapSqlParameterSource().addValue("sid", id).addValue("reg", acct.registerNo).addValue("name", acct.name)
                        .addValue("dept", acct.dept).addValue("yr", acct.year).addValue("gender", acct.gender)
                        .addValue("created", acct.createdAt).addValue("a", actorId),
                    Long::class.java
                )!!
                audit(newId, actorId, "RECORDED", "Account had no hostel stay when it was removed", null, null)
                loadStay(newId)!!
            }
            // A departure planned in advance supplies the last day and reason once that day has come.
            val planDue = stay.plannedLastDay != null && !stay.plannedLastDay.isAfter(today)
            val exitDay = lastDay ?: if (planDue) stay.plannedLastDay else null
            val exitReason = reason ?: if (planDue) stay.plannedExitReason else null
            val exitNote = note ?: if (planDue) stay.plannedNote else null
            if (exitDay != null && stay.joinedOn != null && exitDay.isBefore(stay.joinedOn)) {
                throw ValidationException("${acct.registerNo ?: acct.name} joined on ${stay.joinedOn}; the last day cannot be before that.")
            }
            jdbc.update(
                """UPDATE student_hostel_stays SET register_no = :reg, student_name = :name, dept = :dept, study_year = :yr, gender = :gender,
                     exit_reason = :reason, last_day = :last, exit_processed_at = now(), exit_processed_by = :a, exit_via = :via,
                     notes = CASE WHEN CAST(:note AS text) IS NULL THEN notes WHEN notes IS NULL OR notes = '' THEN 'Exit: ' || CAST(:note AS text)
                                  ELSE notes || E'\n' || 'Exit: ' || CAST(:note AS text) END,
                     planned_last_day = NULL, planned_exit_reason = NULL, planned_note = NULL,
                     planned_by = NULL, planned_at = NULL, updated_by = :a, updated_at = now(), version = version + 1
                   WHERE id = :id""",
                MapSqlParameterSource().addValue("reg", acct.registerNo).addValue("name", acct.name).addValue("dept", acct.dept)
                    .addValue("yr", acct.year).addValue("gender", acct.gender).addValue("reason", exitReason?.name)
                    .addValue("last", exitDay).addValue("a", actorId).addValue("via", via.name).addValue("note", exitNote)
                    .addValue("id", stay.id)
            )
            audit(stay.id, actorId, "EXITED", exitNote, snapshot(stay), snapshot(loadStay(stay.id)!!))
        }
    }

    // ── Planned departure ────────────────────────────────────────────────

    /**
     * Records a departure known in advance on the student's open stay. The account
     * stays until the office removes it; billing ends the stay on [PlannedDepartureRequest.lastDay].
     * Allowed to the same roles that remove students.
     */
    @Transactional
    fun planDeparture(actorId: String, regno: String, req: PlannedDepartureRequest): StayView {
        requireOffice(actorId, "Only the hostel office can record a planned departure.")
        val stay = openStayOfRegister(regno)
        val reason = ExitReason.parse(req.exitReason) ?: throw ValidationException("Choose why the student is leaving.")
        val day = req.lastDay?.takeIf { it.isNotBlank() }?.let { parseDate(it, "Last day in the hostel") }
            ?: throw ValidationException("Enter the last day the student will stay in the hostel.")
        val note = cleanNote(req.note)
        val today = today()
        if (day.isBefore(today)) throw ValidationException("The last day $day has already passed. Remove the student with that last day instead.")
        if (day.isAfter(today.plusYears(1))) throw ValidationException("The last day $day is more than a year ahead.")
        if (stay.joinedOn != null && day.isBefore(stay.joinedOn)) throw ValidationException("The student joined on ${stay.joinedOn}; the last day cannot be before that.")
        jdbc.update(
            """UPDATE student_hostel_stays SET planned_last_day = :d, planned_exit_reason = :r, planned_note = :n,
                 planned_by = :a, planned_at = now(), updated_by = :a, updated_at = now(), version = version + 1 WHERE id = :id""",
            MapSqlParameterSource().addValue("d", day).addValue("r", reason.name).addValue("n", note)
                .addValue("a", actorId).addValue("id", stay.id)
        )
        val after = loadStay(stay.id)!!
        audit(stay.id, actorId, if (stay.plannedLastDay == null) "DEPARTURE_PLANNED" else "DEPARTURE_REPLANNED", note, snapshot(stay), snapshot(after))
        return view(after, activeAccountIds())
    }

    /** Cancels a planned departure (the student is staying). A reason is required. */
    @Transactional
    fun cancelPlannedDeparture(actorId: String, regno: String, reason: String?): StayView {
        requireOffice(actorId, "Only the hostel office can cancel a planned departure.")
        val text = reason?.trim().orEmpty()
        if (text.length < 10) throw ValidationException("Give a reason of at least 10 characters for cancelling the planned departure.")
        val stay = openStayOfRegister(regno)
        if (stay.plannedLastDay == null) throw ValidationException("No departure is planned for $regno.")
        jdbc.update(
            """UPDATE student_hostel_stays SET planned_last_day = NULL, planned_exit_reason = NULL, planned_note = NULL,
                 planned_by = NULL, planned_at = NULL, updated_by = :a, updated_at = now(), version = version + 1 WHERE id = :id""",
            MapSqlParameterSource().addValue("a", actorId).addValue("id", stay.id)
        )
        val after = loadStay(stay.id)!!
        audit(stay.id, actorId, "DEPARTURE_CANCELLED", text, snapshot(stay), snapshot(after))
        return view(after, activeAccountIds())
    }

    private fun openStayOfRegister(regno: String): Stay {
        val reg = regno.trim()
        val account = jdbc.queryForList(
            "SELECT u.id FROM users u JOIN students s ON s.user_id = u.id WHERE COALESCE(u.student_number, CAST(u.register_number AS text)) = :r OR u.id = :r",
            MapSqlParameterSource("r", reg), String::class.java
        ).firstOrNull() ?: throw ResourceNotFoundException("Student", reg)
        return openStayOf(account) ?: throw ValidationException("$reg has no open hostel stay. Record their joining date first.")
    }

    // ── Office ───────────────────────────────────────────────────────────

    data class ArchivedStudent(
        val name: String, val registerNo: String?, val dept: String?, val year: Int?,
        val gender: String?, val joinedOn: LocalDate?, val lastDay: LocalDate?,
        val reason: String, val batch: String?
    )

    // Use the snapshot at departure. Register numbers can later belong to another account.
    @Transactional(readOnly = true)
    fun archive(actorId: String): List<ArchivedStudent> {
        requireOffice(actorId)
        return jdbc.query(
            """SELECT student_name, register_no, dept, study_year, gender, joined_on, last_day, exit_reason
               FROM student_hostel_stays
               WHERE exit_processed_at IS NOT NULL AND exit_reason IN ('VACATED', 'GRADUATED')
               ORDER BY last_day DESC NULLS LAST, id DESC""", MapSqlParameterSource()
        ) { rs, _ ->
            val number = rs.getString("register_no")
            val batch = number?.takeIf { it.matches(Regex("8301[0-9]{8}")) }?.let { "20" + it.substring(4, 6) }
            ArchivedStudent(
                rs.getString("student_name").orEmpty(), number, rs.getString("dept"),
                rs.getInt("study_year").takeUnless { rs.wasNull() }, rs.getString("gender"),
                rs.getDate("joined_on")?.toLocalDate(), rs.getDate("last_day")?.toLocalDate(),
                rs.getString("exit_reason"), batch
            )
        }
    }

    @Transactional(readOnly = true)
    fun list(actorId: String, filter: String?, month: String?, query: String?): StayListView {
        requireOffice(actorId)
        val ym = month?.takeIf { it.isNotBlank() }?.let {
            try { YearMonth.parse(it.trim()) } catch (e: Exception) { throw ValidationException("Month \"$it\" is not valid (YYYY-MM).") }
        }
        val active = activeAccountIds()
        val all = jdbc.query(
            """SELECT st.*, COALESCE(u.student_number, u.register_number::text) AS current_number
               FROM student_hostel_stays st LEFT JOIN users u
                 ON u.id=st.student_id AND st.exit_processed_at IS NULL
               ORDER BY st.id DESC""", MapSqlParameterSource()
        ) { rs, row ->
            val stay = mapStay(rs, row)
            stay.copy(registerNo = rs.getString("current_number") ?: stay.registerNo)
        }
        val q = query?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val stays = all.filter { s ->
            when (filter?.uppercase()) {
                "ATTENTION" -> needs(s, active).isNotEmpty()
                "OPEN" -> s.open
                "PLANNED" -> s.open && s.plannedLastDay != null
                "LEFT" -> !s.open
                else -> true
            }
        }.filter { s -> ym == null || touches(s, ym) }
            .filter { s -> q == null || s.studentId.equals(q, ignoreCase = true) || s.name.lowercase().contains(q) || (s.registerNo ?: "").contains(q) }
            .take(MAX_LIST)
        return StayListView(
            stays = stays.map { view(it, active) },
            categories = AdmissionCategory.entries.map { mapOf("value" to it.name, "label" to it.label) },
            exitReasons = ExitReason.entries.map { mapOf("value" to it.name, "label" to it.label) }
        )
    }

    @Transactional(readOnly = true)
    fun history(actorId: String, stayId: Long): List<StayAuditView> {
        requireOffice(actorId)
        loadStay(stayId) ?: throw ResourceNotFoundException("Hostel stay", stayId.toString())
        val rows = jdbc.query(
            "SELECT actor_id, action, reason, before::text b, after::text a, created_at FROM student_stay_audit WHERE stay_id = :id ORDER BY created_at DESC, id DESC",
            MapSqlParameterSource("id", stayId)
        ) { rs, _ ->
            StayAuditView(
                rs.getString("actor_id"), null, rs.getString("action"), rs.getString("reason"),
                rs.getString("b")?.let { objectMapper.readValue(it, MAP_TYPE) },
                rs.getString("a")?.let { objectMapper.readValue(it, MAP_TYPE) },
                rs.getObject("created_at", OffsetDateTime::class.java)
            )
        }
        val names = rows.map { it.actorId }.distinct().associateWith { id -> userRepository.findById(id).map { it.name }.orElse(null) }
        return rows.map { it.copy(actorName = names[it.actorId]) }
    }

    /**
     * Corrects a stay's dates, category or exit reason. A reason is required and
     * the change is audited. Finalized bills are not changed: a month whose
     * figures move shows the difference until the office reopens it.
     */
    @Transactional
    fun correct(actorId: String, stayId: Long, req: StayCorrectionRequest): StayView {
        requireOffice(actorId)
        val reasonText = req.reason?.trim().orEmpty()
        if (reasonText.length < 10) throw ValidationException("Give a reason of at least 10 characters for the correction.")
        if (reasonText.length > 500) throw ValidationException("The reason can be at most 500 characters.")
        val stay = jdbc.query("SELECT * FROM student_hostel_stays WHERE id = :id FOR UPDATE", MapSqlParameterSource("id", stayId), ::mapStay)
            .firstOrNull() ?: throw ResourceNotFoundException("Hostel stay", stayId.toString())
        if (req.version != null && req.version != stay.version) {
            throw ObjectOptimisticLockingFailureException("Hostel stay changed by another request", null)
        }
        val today = today()
        val category = AdmissionCategory.parse(req.admissionCategory) ?: stay.category
        // Null: unchanged. Blank: clear a wrongly recorded date (billing then reports it as missing).
        val joined = when {
            req.joinedOn == null -> stay.joinedOn
            req.joinedOn.isBlank() -> null
            else -> parseDate(req.joinedOn, "Joining date")
        }
        if (req.joinedOn != null && joined != null) {
            if (joined.isAfter(today.plusDays(MAX_DAYS_AHEAD))) throw ValidationException("The joining date $joined is more than $MAX_DAYS_AHEAD days ahead.")
            if (joined.isBefore(today.minusYears(MAX_YEARS_BACK))) throw ValidationException("The joining date $joined is more than $MAX_YEARS_BACK years ago.")
        }
        val exitReason = if (req.exitReason != null) ExitReason.parse(req.exitReason) else stay.exitReason
        val lastDay = when {
            req.lastDay == null -> stay.lastDay
            req.lastDay.isBlank() -> null
            else -> parseDate(req.lastDay, "Last day in the hostel")
        }
        if (stay.open && (!req.lastDay.isNullOrBlank() || req.exitReason != null)) {
            throw ValidationException("This student is still in the hostel. Record a departure by removing the student on the Students page.")
        }
        if (lastDay != null && lastDay.isAfter(today)) throw ValidationException("The last day in the hostel cannot be in the future.")
        if (req.lastDay != null && lastDay != null && lastDay.isBefore(today.minusYears(MAX_YEARS_BACK))) {
            throw ValidationException("The last day in the hostel $lastDay is more than $MAX_YEARS_BACK years ago.")
        }
        if (joined != null && lastDay != null && joined.isAfter(lastDay)) throw ValidationException("The joining date is after the last day in the hostel.")
        if (joined != null && stay.plannedLastDay != null && joined.isAfter(stay.plannedLastDay)) {
            throw ValidationException("The joining date is after the planned last day ${stay.plannedLastDay}. Change or cancel the planned departure first.")
        }
        if (!stay.open && stay.exitProcessedAt != null && lastDay != null &&
            lastDay.isAfter(stay.exitProcessedAt.atZoneSameInstant(ZONE).toLocalDate())
        ) {
            throw ValidationException("The student was removed on ${stay.exitProcessedAt.atZoneSameInstant(ZONE).toLocalDate()}; the last day cannot be after that.")
        }
        // Stays of one register number must not overlap.
        stay.registerNo?.let { reg ->
            for (other in staysOfRegister(reg).filter { it.id != stay.id }) {
                val earlier = other.id < stay.id
                if (earlier && joined != null && other.lastDay != null && !joined.isAfter(other.lastDay)) {
                    throw ValidationException("This stay would overlap an earlier stay of $reg that ended on ${other.lastDay}.")
                }
                if (!earlier && lastDay != null && other.joinedOn != null && !lastDay.isBefore(other.joinedOn)) {
                    throw ValidationException("This stay would overlap a later stay of $reg that starts on ${other.joinedOn}.")
                }
            }
        }
        if (category == stay.category && joined == stay.joinedOn && exitReason == stay.exitReason && lastDay == stay.lastDay) {
            return view(stay, activeAccountIds())
        }
        jdbc.update(
            """UPDATE student_hostel_stays SET admission_category = :cat, joined_on = :j, exit_reason = :r, last_day = :l,
                 updated_by = :a, updated_at = now(), version = version + 1 WHERE id = :id""",
            MapSqlParameterSource().addValue("cat", category.name).addValue("j", joined).addValue("r", exitReason?.name)
                .addValue("l", lastDay).addValue("a", actorId).addValue("id", stayId)
        )
        val after = loadStay(stayId)!!
        audit(stayId, actorId, "CORRECTED", reasonText, snapshot(stay), snapshot(after))
        return view(after, activeAccountIds())
    }

    // ── Billing ──────────────────────────────────────────────────────────

    /**
     * Stays that may touch [month], plus a stand-in for every current account
     * that has no stay (created outside the add paths): its joining date is
     * unknown, so it is reported, not guessed.
     */
    @Transactional(readOnly = true)
    fun staysTouching(month: YearMonth): List<Stay> {
        val first = month.atDay(1)
        val last = month.atEndOfMonth()
        val stays = jdbc.query(
            """SELECT * FROM student_hostel_stays
               WHERE (joined_on IS NULL OR joined_on <= :l)
                 AND ((exit_processed_at IS NULL AND (planned_last_day IS NULL OR planned_last_day >= :f))
                      OR (last_day IS NOT NULL AND last_day >= :f)
                      OR (last_day IS NULL AND (exit_processed_at AT TIME ZONE 'Asia/Kolkata')::date >= :f))""",
            MapSqlParameterSource().addValue("f", first).addValue("l", last), ::mapStay
        )
        val missing = jdbc.query(
            """SELECT u.id, COALESCE(u.student_number, CAST(u.register_number AS text)) AS reg, u.name, s.dept, s.year, s.gender, s.created_at
               FROM students s JOIN users u ON u.id = s.user_id
               WHERE s.year > 0 AND NOT EXISTS (SELECT 1 FROM student_hostel_stays st WHERE st.student_id = u.id AND st.exit_processed_at IS NULL)""",
            MapSqlParameterSource()
        ) { rs, _ ->
            Stay(
                id = 0, studentId = rs.getString("id"), registerNo = rs.getString("reg"), name = rs.getString("name") ?: "",
                dept = rs.getString("dept"), year = rs.getInt("year").takeIf { !rs.wasNull() }, gender = rs.getString("gender"),
                category = AdmissionCategory.OTHER, joinedOn = null, residentBeforeTracking = false,
                accountCreatedOn = rs.getObject("created_at", OffsetDateTime::class.java)?.atZoneSameInstant(ZONE)?.toLocalDate(),
                exitReason = null, lastDay = null, exitProcessedAt = null, exitProcessedBy = null, exitVia = null,
                notes = null, version = 0, createdAt = null
            )
        }
        return stays + missing
    }

    // ── Internals ────────────────────────────────────────────────────────

    private fun touches(s: Stay, ym: YearMonth): Boolean {
        val first = ym.atDay(1)
        val last = ym.atEndOfMonth()
        if (s.joinedOn != null && s.joinedOn.isAfter(last)) return false
        if (s.open) return s.plannedLastDay == null || !s.plannedLastDay.isBefore(first)
        if (s.lastDay != null) return !s.lastDay.isBefore(first)
        return s.exitProcessedAt?.atZoneSameInstant(ZONE)?.toLocalDate()?.let { !it.isBefore(first) } ?: true
    }

    private fun needs(s: Stay, active: Set<String>): List<String> = listOfNotNull(
        if (s.joinMissing) "JOINING_DATE" else null,
        if (s.lastDayMissing) "LAST_DAY" else null,
        if (!s.open && s.exitReason == null) "EXIT_REASON" else null,
        if (s.open && s.studentId !in active) "ACCOUNT_MISSING" else null,
        if (s.open && s.plannedLastDay != null && s.plannedLastDay.isBefore(today())) "DEPARTURE_DUE" else null
    )

    private fun view(s: Stay, active: Set<String>) = StayView(
        id = s.id, studentId = s.studentId, registerNo = s.registerNo, name = s.name, dept = s.dept, year = s.year, gender = s.gender,
        admissionCategory = s.category.name, admissionCategoryLabel = s.category.label,
        joinedOn = s.joinedOn, residentBeforeTracking = s.residentBeforeTracking, accountCreatedOn = s.accountCreatedOn,
        status = if (s.open) "IN_HOSTEL" else "LEFT",
        exitReason = s.exitReason?.name, exitReasonLabel = s.exitReason?.label, lastDay = s.lastDay,
        exitProcessedAt = s.exitProcessedAt, exitProcessedBy = s.exitProcessedBy, exitVia = s.exitVia, notes = s.notes,
        needs = needs(s, active), version = s.version,
        plannedLastDay = s.plannedLastDay, plannedExitReason = s.plannedExitReason?.name,
        plannedExitReasonLabel = s.plannedExitReason?.label, plannedNote = s.plannedNote,
        plannedBy = s.plannedBy, plannedAt = s.plannedAt
    )

    private fun activeAccountIds(): Set<String> =
        jdbc.queryForList("SELECT user_id FROM students", MapSqlParameterSource(), String::class.java).toSet()

    private fun staysOfRegister(reg: String): List<Stay> =
        jdbc.query("SELECT * FROM student_hostel_stays WHERE register_no = :r ORDER BY id", MapSqlParameterSource("r", reg), ::mapStay)

    private fun openStayOf(studentId: String): Stay? =
        jdbc.query(
            "SELECT * FROM student_hostel_stays WHERE student_id = :s AND exit_processed_at IS NULL FOR UPDATE",
            MapSqlParameterSource("s", studentId), ::mapStay
        ).firstOrNull()

    private fun loadStay(id: Long): Stay? =
        jdbc.query("SELECT * FROM student_hostel_stays WHERE id = :id", MapSqlParameterSource("id", id), ::mapStay).firstOrNull()

    private data class Account(val registerNo: String?, val name: String, val dept: String?, val year: Int?, val gender: String?, val createdAt: OffsetDateTime?)

    private fun loadAccounts(ids: Collection<String>): Map<String, Account> =
        jdbc.query(
            """SELECT u.id, COALESCE(u.student_number, CAST(u.register_number AS text)) AS reg, u.name, s.dept, s.year, s.gender, s.created_at
               FROM students s JOIN users u ON u.id = s.user_id WHERE u.id IN (:ids)""",
            MapSqlParameterSource("ids", ids.toList())
        ) { rs, _ ->
            rs.getString("id") to Account(
                rs.getString("reg"), rs.getString("name") ?: "", rs.getString("dept"),
                rs.getInt("year").takeIf { !rs.wasNull() }, rs.getString("gender"),
                rs.getObject("created_at", OffsetDateTime::class.java)
            )
        }.toMap()

    @Suppress("UNUSED_PARAMETER")
    private fun mapStay(rs: ResultSet, row: Int): Stay = Stay(
        id = rs.getLong("id"), studentId = rs.getString("student_id"), registerNo = rs.getString("register_no"),
        name = rs.getString("student_name") ?: "", dept = rs.getString("dept"),
        year = rs.getInt("study_year").takeIf { !rs.wasNull() }, gender = rs.getString("gender"),
        category = AdmissionCategory.valueOf(rs.getString("admission_category")),
        joinedOn = rs.getObject("joined_on", LocalDate::class.java),
        residentBeforeTracking = rs.getBoolean("resident_before_tracking"),
        accountCreatedOn = rs.getObject("account_created_at", OffsetDateTime::class.java)?.atZoneSameInstant(ZONE)?.toLocalDate(),
        exitReason = rs.getString("exit_reason")?.let { ExitReason.valueOf(it) },
        lastDay = rs.getObject("last_day", LocalDate::class.java),
        exitProcessedAt = rs.getObject("exit_processed_at", OffsetDateTime::class.java),
        exitProcessedBy = rs.getString("exit_processed_by"), exitVia = rs.getString("exit_via"),
        notes = rs.getString("notes"), version = rs.getLong("version"),
        createdAt = rs.getObject("created_at", OffsetDateTime::class.java),
        plannedLastDay = rs.getObject("planned_last_day", LocalDate::class.java),
        plannedExitReason = rs.getString("planned_exit_reason")?.let { ExitReason.valueOf(it) },
        plannedNote = rs.getString("planned_note"), plannedBy = rs.getString("planned_by"),
        plannedAt = rs.getObject("planned_at", OffsetDateTime::class.java)
    )

    private fun snapshot(s: Stay): Map<String, Any?> = mapOf(
        "admissionCategory" to s.category.name, "joinedOn" to s.joinedOn?.toString(),
        "exitReason" to s.exitReason?.name, "lastDay" to s.lastDay?.toString(),
        "status" to if (s.open) "IN_HOSTEL" else "LEFT",
        "plannedLastDay" to s.plannedLastDay?.toString(), "plannedExitReason" to s.plannedExitReason?.name
    )

    private fun audit(stayId: Long, actorId: String, action: String, reason: String?, before: Map<String, Any?>?, after: Map<String, Any?>?) {
        jdbc.update(
            "INSERT INTO student_stay_audit (stay_id, actor_id, action, reason, before, after) VALUES (:s, :a, :act, :r, CAST(:b AS jsonb), CAST(:af AS jsonb))",
            MapSqlParameterSource().addValue("s", stayId).addValue("a", actorId).addValue("act", action).addValue("r", reason)
                .addValue("b", before?.let { objectMapper.writeValueAsString(it) })
                .addValue("af", after?.let { objectMapper.writeValueAsString(it) })
        )
    }

    private fun requireOffice(actorId: String, message: String = "Only the hostel office can manage hostel stays.") {
        val user = userRepository.findById(actorId).orElseThrow { PermissionDeniedException("Unknown user") }
        if (user.role !in OFFICE_ROLES || !user.isEnabled) throw PermissionDeniedException(message)
    }

    private fun cleanNote(note: String?): String? {
        val n = note?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (n.length > 500) throw ValidationException("The note can be at most 500 characters.")
        return n
    }

    private fun parseDate(s: String, label: String): LocalDate =
        try { LocalDate.parse(s.trim()) } catch (e: Exception) { throw ValidationException("$label \"$s\" is not a valid date (YYYY-MM-DD).") }

    private fun today(): LocalDate = LocalDate.now(ZONE)

    companion object {
        private val ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
        private val OFFICE_ROLES = setOf("STAFF_ADMIN", "DEV_ADMIN")
        private const val MAX_DAYS_AHEAD = 31L
        // How far back a joining date or last day can be entered: one stay lasts at most the
        // four study years, so a final-year student's joining date is still accepted.
        private const val MAX_YEARS_BACK = 4L
        private const val MAX_LIST = 2000
        private val MAP_TYPE = object : com.fasterxml.jackson.core.type.TypeReference<Map<String, Any?>>() {}
    }
}
