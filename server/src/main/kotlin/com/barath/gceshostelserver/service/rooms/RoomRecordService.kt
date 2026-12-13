package com.barath.gceshostelserver.service.rooms

import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.service.billing.Hostel
import com.github.benmanes.caffeine.cache.Caffeine
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.sql.ResultSet
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/** The hostel office. HEAD (a student role) changes periods only through promotion. */
private val OFFICE_ROLES = setOf("STAFF_ADMIN", "DEV_ADMIN")
private val ROOM_PATTERN = Regex("^[A-Z0-9][A-Z0-9/-]{0,15}$")
private val ZONE: ZoneId = ZoneId.of("Asia/Kolkata")

/** How many times a student may change their own record in one period; the office has no limit. */
const val STUDENT_CHANGES_PER_PERIOD = 6

/** Days a "no room allotted yet" answer is accepted, unless the office sets another value. */
const val DEFAULT_GRACE_DAYS = 7

/**
 * A hostel-wide promotion within this many days of the last one is refused, whatever the new
 * period is called, so a repeated submission cannot promote students twice. The same window
 * defines "recently promoted" for the office notification groups.
 */
const val RECENT_PROMOTION_DAYS = 30L

/**
 * Room numbers per academic period.
 *
 * A record is never updated in place except to end it. See V62 for the model.
 */
@Service
class RoomRecordService(
    private val jdbc: NamedParameterJdbcTemplate,
    private val userRepository: UserRepository,
    private val auditLogRepository: AdminAuditLogRepository,
    transactionManager: org.springframework.transaction.PlatformTransactionManager
) {

    /** Its own read-write transaction, so the first period can be opened from a read-only path. */
    private val newTransaction = org.springframework.transaction.support.TransactionTemplate(transactionManager).apply {
        propagationBehavior = org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW
    }

    /** Whether a user must update their room before using the app. Read on every gated request, so cached briefly. */
    private val gateCache = Caffeine.newBuilder()
        .maximumSize(5000)
        .expireAfterWrite(30, TimeUnit.SECONDS)
        .build<String, Boolean>()

    fun isRoomUpdateRequired(userId: String): Boolean =
        gateCache.get(userId) { statusOrNull(it)?.required ?: false } ?: false

    fun evictGate(userId: String) = gateCache.invalidate(userId)
    fun evictAllGates() = gateCache.invalidateAll()

    // ── Student side ─────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    fun status(studentId: String): RoomStatusView =
        statusOrNull(studentId) ?: throw PermissionDeniedException("Room details are kept for students only.")

    private fun statusOrNull(studentId: String): RoomStatusView? {
        val st = loadStudent(studentId) ?: return null
        val hostel = Hostel.ofGender(st.gender)
            ?: return RoomStatusView(false, RoomState.NO_HOSTEL, null, null, null, null, null, null, 0)
        val period = openPeriod(hostel) ?: autoOpenPeriod(hostel)
            ?: return RoomStatusView(false, RoomState.NO_PERIOD, hostel.name, null, null, previousRoom(studentId, null), null, null, 0)
        val current = currentRecord(studentId, period.id)
        val state = stateOf(current, period, hadEarlierRecord(studentId, period.id))
        return RoomStatusView(
            required = state.needsStudent,
            state = state,
            hostel = hostel.name,
            period = period,
            current = current,
            previousRoom = previousRoom(studentId, current?.id),
            notAllottedUntil = current?.takeIf { it.status == "NOT_ALLOTTED" }?.let { notAllottedUntil(it, period) },
            correctionReason = current?.takeIf { it.correctionRequestedAt != null }?.correctionReason,
            changesLeft = (STUDENT_CHANGES_PER_PERIOD - studentSubmissions(studentId, period.id)).coerceAtLeast(0)
        )
    }

    @Transactional
    fun studentSubmit(studentId: String, request: StudentRoomRequest): RoomStatusView {
        val st = lockStudent(studentId) ?: throw PermissionDeniedException("Room details are kept for students only.")
        val hostel = Hostel.ofGender(st.gender)
            ?: throw ValidationException("Your hostel cannot be worked out because your profile has no gender. Contact the hostel office.")
        val period = openPeriod(hostel)
            ?: throw ValidationException("Room details are not being collected for your hostel right now.")
        val room = parseRoom(request.roomNumber, request.notAllotted)
        val current = currentRecord(studentId, period.id)
        val today = LocalDate.now(ZONE)

        if (current != null && sameAs(current, room) && current.correctionRequestedAt == null && !expired(current, period)) {
            return status(studentId) // a repeated submission: nothing changes
        }
        if (studentSubmissions(studentId, period.id) >= STUDENT_CHANGES_PER_PERIOD) {
            throw ValidationException("You have changed your room details $STUDENT_CHANGES_PER_PERIOD times this period. Ask the hostel office to make further changes.")
        }

        if (current == null) {
            insertRecord(period, st, room, today, "STUDENT", studentId, null, null)
        } else {
            if (room == null && current.status == "ROOM" && current.correctionRequestedAt == null) {
                throw ValidationException("Room ${current.roomNumber} is on record for you. If it was taken back, ask the hostel office to update it.")
            }
            val endReason = when {
                current.correctionRequestedAt != null -> "CORRECTED"
                current.status == "NOT_ALLOTTED" -> "MOVED"
                request.change == "CORRECTION" -> "CORRECTED"
                request.change == "MOVED" -> "MOVED"
                else -> throw ValidationException("Say whether you moved to another room or are correcting a mistake.")
            }
            val from = when (endReason) {
                "CORRECTED" -> current.effectiveFrom
                else -> {
                    val moved = request.movedOn ?: today
                    if (moved.isAfter(today)) throw ValidationException("The move date cannot be in the future.")
                    if (moved.isBefore(current.effectiveFrom)) {
                        throw ValidationException("The move date cannot be before ${current.effectiveFrom}, when the current record starts.")
                    }
                    moved
                }
            }
            replace(current, endReason, period, st, room, from, "STUDENT", studentId, null)
        }
        evictGate(studentId)
        return status(studentId)
    }

    // ── Office side ──────────────────────────────────────────────────────

    @Transactional
    fun officeRecord(actorId: String, studentId: String, request: OfficeRoomRequest): RoomStatusView {
        requireOffice(actorId)
        val st = lockStudent(studentId) ?: throw ResourceNotFoundException("Student", studentId)
        val hostel = Hostel.ofGender(st.gender)
            ?: throw ValidationException("This student has no gender on record, so their hostel is unknown. Fix the student record first.")
        val period = openPeriod(hostel)
            ?: throw ValidationException("No academic period is open for ${hostel.name}. Start room collection first.")
        val room = parseRoom(request.roomNumber, request.notAllotted)
        val note = request.note?.trim()?.take(200)?.ifEmpty { null }
        val today = LocalDate.now(ZONE)
        val current = currentRecord(studentId, period.id)

        if (current == null) {
            val from = request.effectiveFrom ?: today
            if (from.isAfter(today)) throw ValidationException("The start date cannot be in the future.")
            insertRecord(period, st, room, from, "OFFICE", actorId, note, null)
        } else {
            if (sameAs(current, room) && current.correctionRequestedAt == null && request.change != "MOVED") {
                return status(studentId)
            }
            val endReason = when (request.change) {
                "CORRECTION" -> "CORRECTED"
                "MOVED" -> "MOVED"
                else -> throw ValidationException("Choose whether this corrects the recorded room or records a move.")
            }
            val from = if (endReason == "CORRECTED") current.effectiveFrom else {
                val moved = request.effectiveFrom ?: today
                if (moved.isAfter(today)) throw ValidationException("The move date cannot be in the future.")
                if (moved.isBefore(current.effectiveFrom)) {
                    throw ValidationException("The move date cannot be before ${current.effectiveFrom}, when the current record starts.")
                }
                moved
            }
            replace(current, endReason, period, st, room, from, "OFFICE", actorId, note)
        }
        audit(actorId, studentId, "ROOM_RECORDED", current?.let(::describe), room?.let { "Room $it" } ?: "Not allotted yet")
        evictGate(studentId)
        return status(studentId)
    }

    /** Asks the student to check their room again. Returns the notice to send. */
    @Transactional
    fun requestCorrection(actorId: String, studentId: String, request: CorrectionRequest): RoomNotice {
        requireOffice(actorId)
        val reason = request.reason?.trim()?.take(200)?.ifEmpty { null }
            ?: throw ValidationException("Say what needs correcting, so the student knows what to check.")
        val st = lockStudent(studentId) ?: throw ResourceNotFoundException("Student", studentId)
        val hostel = Hostel.ofGender(st.gender) ?: throw ValidationException("This student's hostel is unknown.")
        val period = openPeriod(hostel) ?: throw ValidationException("No academic period is open for ${hostel.name}.")
        val current = currentRecord(studentId, period.id)
            ?: throw ValidationException("This student has not given a room for this period yet, so there is nothing to correct. Send a reminder instead.")
        jdbc.update(
            """UPDATE student_room_records SET correction_requested_at = now(), correction_requested_by = :a, correction_reason = :r
               WHERE id = :id AND ended_at IS NULL""",
            MapSqlParameterSource().addValue("a", actorId).addValue("r", reason).addValue("id", current.id)
        )
        audit(actorId, studentId, "ROOM_CORRECTION_REQUESTED", describe(current), reason)
        evictGate(studentId)
        return RoomNotice(
            dedupeKey = "ROOM_CORRECTION:${current.id}",
            studentIds = listOf(studentId),
            title = "Please check your room number",
            body = "The hostel office asked you to check your room details: $reason",
            summary = "Correction request to ${st.name}"
        )
    }

    @Transactional
    fun openPeriodByOffice(actorId: String, request: OpenPeriodRequest): Pair<PeriodView, RoomNotice?> {
        requireOffice(actorId)
        val hostel = request.hostel?.let { h -> Hostel.entries.firstOrNull { it.name == h } }
            ?: throw ValidationException("Choose a hostel.")
        val label = validLabel(request.label) ?: throw ValidationException("Give the academic period a name, for example the academic year.")
        val grace = request.notAllottedGraceDays?.let { validGrace(it) ?: throw ValidationException("The grace period is 1 to 60 days.") }
            ?: DEFAULT_GRACE_DAYS
        val existing = openPeriodForUpdate(hostel)
        if (existing != null && !request.replaceOpen) {
            throw ValidationException("${existing.label} is already open for ${hostel.name}. Confirm that a new period should replace it.")
        }
        val period = openPeriod(hostel, label, grace, "OFFICE", actorId)
        audit(actorId, null, "ROOM_PERIOD_OPENED", existing?.let { "${hostel.name}: ${it.label}" }, "${hostel.name}: $label")
        evictAllGates()
        val notice = if (request.notifyStudents) noticeForPeriod(period) else null
        return period to notice
    }

    @Transactional
    fun updatePeriod(actorId: String, periodId: Long, request: UpdatePeriodRequest): PeriodView {
        requireOffice(actorId)
        val period = periodById(periodId) ?: throw ResourceNotFoundException("Academic period", periodId.toString())
        val label = request.label?.let { validLabel(it) ?: throw ValidationException("A period name has 3 to 40 characters.") } ?: period.label
        val grace = request.notAllottedGraceDays?.let { validGrace(it) ?: throw ValidationException("The grace period is 1 to 60 days.") }
            ?: period.notAllottedGraceDays
        jdbc.update(
            "UPDATE academic_periods SET label = :l, not_allotted_grace_days = :g WHERE id = :id",
            MapSqlParameterSource().addValue("l", label).addValue("g", grace).addValue("id", periodId)
        )
        audit(actorId, null, "ROOM_PERIOD_UPDATED", "${period.label} / ${period.notAllottedGraceDays} days", "$label / $grace days")
        evictAllGates()
        return periodById(periodId)!!
    }

    /**
     * Refuses a hostel-wide promotion into the academic period the hostel is already in, so
     * a repeated promotion (a double submit, or a second run the same day) cannot promote
     * students twice and remove the new final years as graduates. Called before anything changes.
     */
    fun assertPromotionAllowed(hostels: Set<Hostel>, label: String?) {
        val name = validLabel(label) ?: defaultLabel()
        for (hostel in hostels) {
            val open = openPeriod(hostel) ?: continue
            if (open.openedReason != "PROMOTION") continue
            val on = open.openedAt.atZoneSameInstant(ZONE).toLocalDate()
            if (open.label.equals(name, ignoreCase = true)) {
                throw ValidationException("${hostel.name} students were already promoted into $name on $on. Nothing was changed.")
            }
            if (open.openedAt.isAfter(OffsetDateTime.now(ZONE).minusDays(RECENT_PROMOTION_DAYS))) {
                throw ValidationException(
                    "${hostel.name} students were already promoted into ${open.label} on $on. A second promotion within " +
                        "$RECENT_PROMOTION_DAYS days is not allowed, so students are not promoted twice. Nothing was changed."
                )
            }
        }
    }

    /**
     * Called inside the promotion transaction, after the years have changed.
     *
     * A hostel-wide promotion starts a new academic period for each hostel it covered, so
     * every student of that hostel gives the room for the new year. A department-only
     * promotion keeps the period and ends the promoted students' current records, so only
     * they are asked again. Returns the notices to send once the promotion has committed.
     */
    @Transactional
    fun onPromotion(actorId: String, hostels: Set<Hostel>, promotedIds: List<String>, hostelWide: Boolean, label: String?): List<RoomNotice> {
        val notices = mutableListOf<RoomNotice>()
        if (hostelWide) {
            val name = validLabel(label) ?: defaultLabel()
            for (hostel in hostels) {
                val previous = openPeriodForUpdate(hostel)
                val period = openPeriod(hostel, name, previous?.notAllottedGraceDays ?: DEFAULT_GRACE_DAYS, "PROMOTION", actorId)
                notices += noticeForPeriod(period)
            }
        } else if (promotedIds.isNotEmpty()) {
            val ended = jdbc.query(
                """UPDATE student_room_records r SET ended_at = now(), end_reason = 'PROMOTED'
                   FROM academic_periods p
                   WHERE p.id = r.period_id AND p.closed_at IS NULL AND r.ended_at IS NULL AND r.student_id IN (:ids)
                   RETURNING r.student_id, r.period_id""",
                MapSqlParameterSource("ids", promotedIds)
            ) { rs, _ -> rs.getString(1) }
            // Students without a record yet are already asked; the notice goes to everyone promoted in a hostel that is collecting rooms.
            val inOpenHostels = promotedIds.filter { id -> loadStudent(id)?.let { Hostel.ofGender(it.gender) }?.let { openPeriod(it) } != null }
            if (inOpenHostels.isNotEmpty()) {
                notices += RoomNotice(
                    dedupeKey = "ROOM_UPDATE:PROMOTION:${System.currentTimeMillis()}:${inOpenHostels.size}",
                    studentIds = inOpenHostels,
                    title = "Update your room number",
                    body = "You have been promoted. Open the hostel app and confirm or update your room number for this academic year.",
                    summary = "Room update after promotion (${inOpenHostels.size} students, ${ended.size} records reopened)"
                )
            }
        }
        evictAllGates()
        return notices
    }

    // ── Office reads ─────────────────────────────────────────────────────

    fun periods(actorId: String, hostel: Hostel?): List<PeriodView> {
        requireOffice(actorId)
        return jdbc.query(
            "$PERIOD_SELECT ${if (hostel != null) "WHERE p.hostel = :h" else ""} ORDER BY p.opened_at DESC, p.id DESC",
            MapSqlParameterSource("h", hostel?.name)
        ) { rs, _ -> periodOf(rs) }
    }

    @Transactional(readOnly = true)
    fun list(actorId: String, hostelName: String?, periodId: Long?, recentDays: Int?): RoomListView {
        requireOffice(actorId)
        val hostel = hostelName?.let { h -> Hostel.entries.firstOrNull { it.name == h } } ?: throw ValidationException("Choose a hostel.")
        val days = (recentDays ?: 7).coerceIn(1, 90)
        val all = periods(actorId, hostel)
        val period = if (periodId != null) all.firstOrNull { it.id == periodId } ?: throw ResourceNotFoundException("Academic period", periodId.toString())
        else all.firstOrNull { it.closedAt == null }
        if (period == null) return RoomListView(hostel.name, null, all, null, emptyList(), days)
        val since = OffsetDateTime.now(ZONE).minusDays(days.toLong())
        val rows = if (period.closedAt == null) openPeriodRows(hostel, period, since) else closedPeriodRows(period, since)
        val summary = if (period.closedAt == null) RoomSummary(
            total = rows.size,
            provided = rows.count { it.state == RoomState.PROVIDED },
            notAllotted = rows.count { it.state == RoomState.NOT_ALLOTTED },
            notAllottedExpired = rows.count { it.state == RoomState.NOT_ALLOTTED_EXPIRED },
            missing = rows.count { it.state == RoomState.MISSING },
            pendingAfterPromotion = rows.count { it.state == RoomState.PENDING_AFTER_PROMOTION },
            correctionRequested = rows.count { it.state == RoomState.CORRECTION_REQUESTED },
            recentlyChanged = rows.count { it.recentlyChanged }
        ) else null
        return RoomListView(hostel.name, period, all, summary, rows, days)
    }

    fun history(actorId: String, studentId: String): List<RoomRecordView> {
        requireOffice(actorId)
        return jdbc.query(
            "$RECORD_SELECT WHERE r.student_id = :s ORDER BY r.recorded_at DESC, r.id DESC",
            MapSqlParameterSource("s", studentId)
        ) { rs, _ -> recordOf(rs) }
    }

    /** Students of a hostel (or both) whose room details are needed now; used for reminders. */
    fun studentIdsNeedingUpdate(hostel: Hostel?): List<String> =
        (hostel?.let { listOf(it) } ?: Hostel.entries).flatMap { h ->
            val period = openPeriod(h) ?: return@flatMap emptyList()
            openPeriodRows(h, period, OffsetDateTime.now(ZONE)).filter { it.state.needsStudent && it.accountEnabled }.map { it.studentId }
        }

    /** Students moved up by a promotion in the last [days] days: by a hostel-wide period opened by promotion, or a reopened record. */
    fun recentlyPromotedIds(hostel: Hostel?, days: Int): Set<String> {
        val since = OffsetDateTime.now(ZONE).minusDays(days.toLong())
        val ids = mutableSetOf<String>()
        for (h in hostel?.let { listOf(it) } ?: Hostel.entries) {
            val period = openPeriod(h) ?: continue
            if (period.openedReason == "PROMOTION" && period.openedAt.isAfter(since)) {
                // Everyone of the hostel who was already a student when the period opened was promoted (or is the HEAD who promoted).
                ids += jdbc.queryForList(
                    """SELECT s.user_id FROM students s WHERE upper(s.gender) = :g AND s.year > 1
                         AND (s.created_at IS NULL OR s.created_at < :t)""",
                    MapSqlParameterSource().addValue("g", h.gender).addValue("t", period.openedAt), String::class.java
                )
            }
        }
        ids += jdbc.queryForList(
            "SELECT DISTINCT student_id FROM student_room_records WHERE end_reason = 'PROMOTED' AND ended_at > :t",
            MapSqlParameterSource("t", since), String::class.java
        ).filter { id -> hostel == null || loadStudent(id)?.let { Hostel.ofGender(it.gender) } == hostel }
        return ids
    }

    /** Current room per student for the office notification search. */
    fun currentRooms(): Map<String, Pair<String?, RoomState>> {
        val out = mutableMapOf<String, Pair<String?, RoomState>>()
        for (h in Hostel.entries) {
            val period = openPeriod(h) ?: continue
            openPeriodRows(h, period, OffsetDateTime.now(ZONE)).forEach { out[it.studentId] = it.roomNumber to it.state }
        }
        return out
    }

    // ── Billing ──────────────────────────────────────────────────────────

    /**
     * Each student's room for a billing month: the room in force on the last day of the
     * month (or [cap], if earlier), and the room at the start of the month if it differs.
     * Corrected records are void and ignored; a record stays in force until the next
     * valid record starts, across periods.
     */
    fun roomsForMonth(month: YearMonth, cap: LocalDate): Map<String, MonthRoom> {
        val end = minOf(month.atEndOfMonth(), cap)
        val atEnd = roomsOn(end)
        val atStart = roomsOn(month.atDay(1))
        return atEnd.mapValues { (id, r) ->
            val before = atStart[id]?.roomNumber
            if (r.roomNumber != null && before != null && before != r.roomNumber) {
                // The move is the start of the latest unbroken run of records for this room: a later
                // record that keeps the same room (for example a confirmation after a promotion) is not a move.
                val history = jdbc.query(
                    """SELECT room_number, effective_from FROM student_room_records
                       WHERE student_id = :s AND (end_reason IS NULL OR end_reason <> 'CORRECTED') AND effective_from <= :d
                       ORDER BY effective_from DESC, id DESC""",
                    MapSqlParameterSource().addValue("s", id).addValue("d", end)
                ) { rs, _ -> rs.getString("room_number") to rs.getObject("effective_from", LocalDate::class.java) }
                val movedOn = history.takeWhile { it.first == r.roomNumber }.lastOrNull()?.second
                MonthRoom(r.roomNumber, before, movedOn)
            } else MonthRoom(r.roomNumber, null, null)
        }
    }

    private fun roomsOn(day: LocalDate): Map<String, RoomOnDate> = jdbc.query(
        """SELECT DISTINCT ON (student_id) student_id, status, room_number
           FROM student_room_records
           WHERE (end_reason IS NULL OR end_reason <> 'CORRECTED') AND effective_from <= :d
           ORDER BY student_id, effective_from DESC, id DESC""",
        MapSqlParameterSource("d", day)
    ) { rs, _ -> rs.getString("student_id") to RoomOnDate(rs.getString("room_number"), rs.getString("status") == "NOT_ALLOTTED") }.toMap()

    // ── Internals ────────────────────────────────────────────────────────

    private data class StudentRow(val id: String, val registerNo: String?, val name: String, val gender: String?)

    private fun loadStudent(id: String): StudentRow? = jdbc.query(
        """SELECT u.id, CAST(u.register_number AS text) AS reg, u.name, s.gender
           FROM students s JOIN users u ON u.id = s.user_id WHERE u.id = :id""",
        MapSqlParameterSource("id", id)
    ) { rs, _ -> StudentRow(rs.getString("id"), rs.getString("reg"), rs.getString("name") ?: "", rs.getString("gender")) }.firstOrNull()

    /** Locks the student row so two submissions for one student cannot race. */
    private fun lockStudent(id: String): StudentRow? {
        jdbc.query("SELECT user_id FROM students WHERE user_id = :id FOR UPDATE", MapSqlParameterSource("id", id)) { rs, _ -> rs.getString(1) }
            .firstOrNull() ?: return null
        return loadStudent(id)
    }

    private val PERIOD_SELECT = """SELECT p.*, u.name AS opened_by_name FROM academic_periods p LEFT JOIN users u ON u.id = p.opened_by"""

    private val RECORD_SELECT = """SELECT r.*, p.label AS period_label, u.name AS recorded_by_name
           FROM student_room_records r JOIN academic_periods p ON p.id = r.period_id
           LEFT JOIN users u ON u.id = r.recorded_by"""

    private fun periodOf(rs: ResultSet) = PeriodView(
        id = rs.getLong("id"), hostel = rs.getString("hostel"), label = rs.getString("label"),
        openedReason = rs.getString("opened_reason"), openedBy = rs.getString("opened_by"),
        openedByName = rs.getString("opened_by_name"),
        openedAt = rs.getObject("opened_at", OffsetDateTime::class.java),
        closedAt = rs.getObject("closed_at", OffsetDateTime::class.java),
        notAllottedGraceDays = rs.getInt("not_allotted_grace_days")
    )

    private fun recordOf(rs: ResultSet) = RoomRecordView(
        id = rs.getLong("id"), periodId = rs.getLong("period_id"), periodLabel = rs.getString("period_label"),
        status = rs.getString("status"), roomNumber = rs.getString("room_number"),
        effectiveFrom = rs.getObject("effective_from", LocalDate::class.java),
        source = rs.getString("source"), recordedBy = rs.getString("recorded_by"),
        recordedByName = rs.getString("recorded_by_name"),
        recordedAt = rs.getObject("recorded_at", OffsetDateTime::class.java), note = rs.getString("note"),
        endedAt = rs.getObject("ended_at", OffsetDateTime::class.java), endReason = rs.getString("end_reason"),
        correctionRequestedAt = rs.getObject("correction_requested_at", OffsetDateTime::class.java),
        correctionReason = rs.getString("correction_reason")
    )

    /**
     * A hostel with no academic period yet (a new installation) gets one the first time a
     * student of that hostel is checked, so every student gives a room at first sign-in
     * without the office opening the period by hand. Promotion opens the following ones.
     * Never replaces an open period. Two requests at once: the unique index on the open
     * period keeps one, and the other reads it.
     */
    private fun autoOpenPeriod(hostel: Hostel): PeriodView? = try {
        newTransaction.execute {
            openPeriodForUpdate(hostel) ?: run {
                val label = "From " + LocalDate.now(ZONE).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
                openPeriod(hostel, label, DEFAULT_GRACE_DAYS, "AUTOMATIC", "SYSTEM").also {
                    audit("SYSTEM", null, "ROOM_PERIOD_OPENED", null, "${hostel.name}: $label (automatic)")
                }
            }
        }
        // No cache eviction here: this runs inside the gate cache's loader. Other students'
        // cached answers expire within 30 seconds.
    } catch (e: org.springframework.dao.DataIntegrityViolationException) {
        openPeriod(hostel)
    }

    private fun openPeriod(hostel: Hostel): PeriodView? = jdbc.query(
        "$PERIOD_SELECT WHERE p.hostel = :h AND p.closed_at IS NULL", MapSqlParameterSource("h", hostel.name)
    ) { rs, _ -> periodOf(rs) }.firstOrNull()

    private fun openPeriodForUpdate(hostel: Hostel): PeriodView? {
        jdbc.query("SELECT id FROM academic_periods WHERE hostel = :h AND closed_at IS NULL FOR UPDATE", MapSqlParameterSource("h", hostel.name)) { rs, _ -> rs.getLong(1) }
        return openPeriod(hostel)
    }

    private fun periodById(id: Long): PeriodView? =
        jdbc.query("$PERIOD_SELECT WHERE p.id = :id", MapSqlParameterSource("id", id)) { rs, _ -> periodOf(rs) }.firstOrNull()

    /** Closes the hostel's open period, if any, and opens a new one. */
    private fun openPeriod(hostel: Hostel, label: String, grace: Int, reason: String, actorId: String): PeriodView {
        jdbc.update("UPDATE academic_periods SET closed_at = now() WHERE hostel = :h AND closed_at IS NULL", MapSqlParameterSource("h", hostel.name))
        val id = jdbc.queryForObject(
            """INSERT INTO academic_periods (hostel, label, opened_reason, opened_by, not_allotted_grace_days)
               VALUES (:h, :l, :r, :a, :g) RETURNING id""",
            MapSqlParameterSource().addValue("h", hostel.name).addValue("l", label).addValue("r", reason)
                .addValue("a", actorId).addValue("g", grace),
            Long::class.java
        )!!
        return periodById(id)!!
    }

    private fun noticeForPeriod(period: PeriodView): RoomNotice {
        val ids = jdbc.queryForList(
            """SELECT s.user_id FROM students s JOIN users u ON u.id = s.user_id
               WHERE upper(s.gender) = :g AND s.year > 0 AND u.is_enabled = true""",
            MapSqlParameterSource("g", Hostel.valueOf(period.hostel).gender), String::class.java
        )
        val promoted = period.openedReason == "PROMOTION"
        return RoomNotice(
            dedupeKey = "ROOM_UPDATE:PERIOD:${period.id}",
            studentIds = ids,
            title = if (promoted) "Update your room number" else "Add your room number",
            body = if (promoted) "A new academic year (${period.label}) has started. Open the hostel app and confirm or update your room number."
            else "The hostel office is collecting room numbers for ${period.label}. Open the hostel app and add your room number.",
            summary = "${if (promoted) "Room update after promotion" else "Room collection"}: ${period.hostel}, ${period.label}"
        )
    }

    private fun currentRecord(studentId: String, periodId: Long): RoomRecordView? = jdbc.query(
        "$RECORD_SELECT WHERE r.student_id = :s AND r.period_id = :p AND r.ended_at IS NULL",
        MapSqlParameterSource().addValue("s", studentId).addValue("p", periodId)
    ) { rs, _ -> recordOf(rs) }.firstOrNull()

    private fun hadEarlierRecord(studentId: String, periodId: Long): Boolean = jdbc.queryForObject(
        """SELECT EXISTS (SELECT 1 FROM student_room_records
             WHERE student_id = :s AND (period_id <> :p OR end_reason = 'PROMOTED'))""",
        MapSqlParameterSource().addValue("s", studentId).addValue("p", periodId), Boolean::class.java
    ) == true

    private fun previousRoom(studentId: String, excludeId: Long?): String? = jdbc.query(
        """SELECT room_number FROM student_room_records
           WHERE student_id = :s AND status = 'ROOM' AND (end_reason IS NULL OR end_reason <> 'CORRECTED')
             AND (CAST(:x AS bigint) IS NULL OR id <> CAST(:x AS bigint))
           ORDER BY effective_from DESC, id DESC LIMIT 1""",
        MapSqlParameterSource().addValue("s", studentId).addValue("x", excludeId)
    ) { rs, _ -> rs.getString(1) }.firstOrNull()

    private fun studentSubmissions(studentId: String, periodId: Long): Int = jdbc.queryForObject(
        "SELECT count(*) FROM student_room_records WHERE student_id = :s AND period_id = :p AND source = 'STUDENT'",
        MapSqlParameterSource().addValue("s", studentId).addValue("p", periodId), Int::class.java
    ) ?: 0

    private fun notAllottedUntil(record: RoomRecordView, period: PeriodView): OffsetDateTime =
        record.recordedAt.plusDays(period.notAllottedGraceDays.toLong())

    private fun expired(record: RoomRecordView, period: PeriodView): Boolean =
        record.status == "NOT_ALLOTTED" && notAllottedUntil(record, period).isBefore(OffsetDateTime.now(ZONE))

    private fun stateOf(current: RoomRecordView?, period: PeriodView, hadEarlier: Boolean): RoomState = when {
        current == null -> if (hadEarlier) RoomState.PENDING_AFTER_PROMOTION else RoomState.MISSING
        current.correctionRequestedAt != null -> RoomState.CORRECTION_REQUESTED
        current.status == "NOT_ALLOTTED" -> if (expired(current, period)) RoomState.NOT_ALLOTTED_EXPIRED else RoomState.NOT_ALLOTTED
        else -> RoomState.PROVIDED
    }

    /** A room number, or null for "not allotted yet". */
    private fun parseRoom(raw: String?, notAllotted: Boolean): String? {
        val value = raw?.trim()?.uppercase()?.replace(Regex("\\s+"), "")?.takeIf { it.isNotEmpty() }
        if (notAllotted) {
            if (value != null) throw ValidationException("Give a room number or say that no room is allotted yet, not both.")
            return null
        }
        if (value == null) throw ValidationException("Enter your room number, or say that no room is allotted yet.")
        if (!ROOM_PATTERN.matches(value)) throw ValidationException("A room number has up to 16 letters, digits, '/' or '-', for example B-12.")
        return value
    }

    private fun sameAs(record: RoomRecordView, room: String?) =
        if (room == null) record.status == "NOT_ALLOTTED" else record.status == "ROOM" && record.roomNumber == room

    private fun insertRecord(
        period: PeriodView, st: StudentRow, room: String?, from: LocalDate, source: String, actorId: String, note: String?, replaces: Long?
    ): Long {
        val id = jdbc.queryForObject(
            """INSERT INTO student_room_records (period_id, student_id, register_no, student_name, hostel, status, room_number,
                 effective_from, source, recorded_by, note)
               VALUES (:p, :s, :reg, :name, :h, :st, :room, :from, :src, :by, :note) RETURNING id""",
            MapSqlParameterSource().addValue("p", period.id).addValue("s", st.id).addValue("reg", st.registerNo)
                .addValue("name", st.name).addValue("h", period.hostel)
                .addValue("st", if (room == null) "NOT_ALLOTTED" else "ROOM").addValue("room", room)
                .addValue("from", from).addValue("src", source).addValue("by", actorId).addValue("note", note),
            Long::class.java
        )!!
        if (replaces != null) {
            jdbc.update("UPDATE student_room_records SET replaced_by = :n WHERE id = :o", MapSqlParameterSource().addValue("n", id).addValue("o", replaces))
        }
        return id
    }

    private fun replace(
        current: RoomRecordView, endReason: String, period: PeriodView, st: StudentRow, room: String?,
        from: LocalDate, source: String, actorId: String, note: String?
    ) {
        val ended = jdbc.update(
            "UPDATE student_room_records SET ended_at = now(), end_reason = :e WHERE id = :id AND ended_at IS NULL",
            MapSqlParameterSource().addValue("e", endReason).addValue("id", current.id)
        )
        if (ended != 1) throw ValidationException("The room record changed while you were saving. Reload and try again.")
        insertRecord(period, st, room, from, source, actorId, note, current.id)
    }

    private fun openPeriodRows(hostel: Hostel, period: PeriodView, since: OffsetDateTime): List<RoomRow> = jdbc.query(
        """SELECT u.id, CAST(u.register_number AS text) AS reg, u.name, u.is_enabled, (u.fcm_token IS NOT NULL) AS has_device,
                  s.dept, s.year,
                  r.id AS rid, r.status, r.room_number, r.effective_from, r.source, r.recorded_at,
                  r.correction_requested_at, r.correction_reason,
                  EXISTS (SELECT 1 FROM student_room_records e WHERE e.student_id = u.id AND (e.period_id <> :p OR e.end_reason = 'PROMOTED')) AS had_earlier,
                  (SELECT e.room_number FROM student_room_records e
                    WHERE e.student_id = u.id AND e.status = 'ROOM' AND (e.end_reason IS NULL OR e.end_reason <> 'CORRECTED')
                      AND (r.id IS NULL OR e.id <> r.id)
                    ORDER BY e.effective_from DESC, e.id DESC LIMIT 1) AS previous_room
           FROM students s JOIN users u ON u.id = s.user_id
           LEFT JOIN student_room_records r ON r.student_id = u.id AND r.period_id = :p AND r.ended_at IS NULL
           WHERE upper(s.gender) = :g AND s.year > 0
           ORDER BY s.year, u.register_number NULLS LAST, u.name""",
        MapSqlParameterSource().addValue("p", period.id).addValue("g", hostel.gender)
    ) { rs, _ ->
        val hasRecord = rs.getObject("rid") != null
        val recordedAt = rs.getObject("recorded_at", OffsetDateTime::class.java)
        val status = rs.getString("status")
        val correctionAt = rs.getObject("correction_requested_at", OffsetDateTime::class.java)
        val until = if (status == "NOT_ALLOTTED" && recordedAt != null) recordedAt.plusDays(period.notAllottedGraceDays.toLong()) else null
        val state = when {
            !hasRecord -> if (rs.getBoolean("had_earlier")) RoomState.PENDING_AFTER_PROMOTION else RoomState.MISSING
            correctionAt != null -> RoomState.CORRECTION_REQUESTED
            status == "NOT_ALLOTTED" -> if (until!!.isBefore(OffsetDateTime.now(ZONE))) RoomState.NOT_ALLOTTED_EXPIRED else RoomState.NOT_ALLOTTED
            else -> RoomState.PROVIDED
        }
        RoomRow(
            studentId = rs.getString("id"), registerNo = rs.getString("reg"), name = rs.getString("name") ?: "",
            dept = rs.getString("dept"), year = rs.getInt("year").takeIf { !rs.wasNull() }, state = state,
            roomNumber = rs.getString("room_number"), effectiveFrom = rs.getObject("effective_from", LocalDate::class.java),
            source = rs.getString("source"), recordedAt = recordedAt, previousRoom = rs.getString("previous_room"),
            recentlyChanged = hasRecord && recordedAt != null && recordedAt.isAfter(since) &&
                rs.getString("previous_room") != null && rs.getString("previous_room") != rs.getString("room_number"),
            notAllottedUntil = until, correctionReason = rs.getString("correction_reason"),
            accountEnabled = rs.getBoolean("is_enabled"), deviceRegistered = rs.getBoolean("has_device"), currentStudent = true
        )
    }

    /** A closed period shows what was recorded in it: the last valid record of each student, including students who have since left. */
    private fun closedPeriodRows(period: PeriodView, since: OffsetDateTime): List<RoomRow> = jdbc.query(
        """SELECT DISTINCT ON (r.student_id) r.student_id, r.register_no, r.student_name, r.status, r.room_number,
                  r.effective_from, r.source, r.recorded_at, s.dept, s.year, (s.user_id IS NOT NULL) AS still_student
           FROM student_room_records r LEFT JOIN students s ON s.user_id = r.student_id
           WHERE r.period_id = :p AND (r.end_reason IS NULL OR r.end_reason <> 'CORRECTED')
           ORDER BY r.student_id, r.effective_from DESC, r.id DESC""",
        MapSqlParameterSource("p", period.id)
    ) { rs, _ ->
        RoomRow(
            studentId = rs.getString("student_id"), registerNo = rs.getString("register_no"), name = rs.getString("student_name") ?: "",
            dept = rs.getString("dept"), year = rs.getInt("year").takeIf { !rs.wasNull() },
            state = if (rs.getString("status") == "ROOM") RoomState.PROVIDED else RoomState.NOT_ALLOTTED,
            roomNumber = rs.getString("room_number"), effectiveFrom = rs.getObject("effective_from", LocalDate::class.java),
            source = rs.getString("source"), recordedAt = rs.getObject("recorded_at", OffsetDateTime::class.java),
            previousRoom = null, recentlyChanged = false, notAllottedUntil = null, correctionReason = null,
            accountEnabled = true, deviceRegistered = false, currentStudent = rs.getBoolean("still_student")
        )
    }.sortedWith(compareBy({ it.year ?: 9 }, { it.registerNo ?: "" }, { it.name }))

    private fun describe(r: RoomRecordView) = if (r.status == "ROOM") "Room ${r.roomNumber} from ${r.effectiveFrom}" else "Not allotted yet (${r.effectiveFrom})"

    private fun validLabel(raw: String?): String? = raw?.trim()?.replace(Regex("\\s+"), " ")?.takeIf { it.length in 3..40 }
    private fun validGrace(raw: Int?): Int? = raw?.takeIf { it in 1..60 }

    /** Used only when the promoter gives no name; the office can rename the period. */
    private fun defaultLabel(): String =
        "From " + LocalDate.now(ZONE).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))

    private fun requireOffice(actorId: String) {
        val role = userRepository.findById(actorId).orElseThrow { PermissionDeniedException("Unknown user") }.role
        if (role !in OFFICE_ROLES) throw PermissionDeniedException("Only the hostel office can manage room records.")
    }

    private fun audit(actorId: String, targetId: String?, action: String, before: String?, after: String?) {
        auditLogRepository.save(AdminAuditLog(actorId = actorId, targetId = targetId, actionType = action, previousValue = before, newValue = after))
    }
}
