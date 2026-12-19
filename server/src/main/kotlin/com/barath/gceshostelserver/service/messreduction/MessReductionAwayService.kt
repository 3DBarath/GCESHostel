package com.barath.gceshostelserver.service.messreduction

import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.service.billing.ApprovedReduction
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * When a student is away on an approved Mess Reduction, read from Mess
 * Reduction's own tables in the shared database. One rule for every count,
 * lock and token job, the same one billing uses ([ApprovedReduction]):
 *
 * - away: the days strictly between the leaving day and the arrival day
 *   (capped by the request's "to" date). The student eats nothing in the
 *   hostel then, so they are left out of food and token counts and their
 *   tokens are cancelled.
 * - locked: the leaving day up to the last away day. The student is marked
 *   away and cannot mark present, book tokens or change meals; they are
 *   present again from the arrival day.
 *
 * The leaving day and the arrival day are billed and eaten in the hostel, so
 * they are not away days.
 */
@Service
class MessReductionAwayService(private val jdbc: NamedParameterJdbcTemplate) {
    private val log = LoggerFactory.getLogger(MessReductionAwayService::class.java)

    data class AwayPeriod(
        val formId: Long,
        val userId: String,
        val leaveDate: LocalDate,
        val arrivalDate: LocalDate,
        val toDate: LocalDate?
    ) {
        private val rule = ApprovedReduction(formId, userId, leaveDate, arrivalDate, 0, toDate)

        /** The last day away: the day before arrival, or the "to" date when earlier. */
        val lastAwayDay: LocalDate get() = rule.lastAwayDay

        /** The first day the student is back: the day after [lastAwayDay]. */
        val backOn: LocalDate get() = lastAwayDay.plusDays(1)

        fun awayOn(day: LocalDate): Boolean = day.isAfter(leaveDate) && !day.isAfter(lastAwayDay)

        fun lockedOn(day: LocalDate): Boolean = !day.isBefore(leaveDate) && !day.isAfter(lastAwayDay)
    }

    fun today(): LocalDate = LocalDate.now(IST)

    /** Approved requests whose leaving day to arrival day touch [from]..[to]. */
    fun periods(from: LocalDate, to: LocalDate, userId: String? = null): List<AwayPeriod> {
        if (!available()) return emptyList()
        val params = MapSqlParameterSource().addValue("f", from).addValue("t", to)
        val forUser = if (userId != null) { params.addValue("u", userId); "AND u.id = :u" } else ""
        return jdbc.query(
            """SELECT f.form_id, u.id AS user_id, f.leave_date, f.to_date, f.arrival_date
               FROM mr_reduction_form f
               JOIN mr_student_details d ON d.student_id = f.student_id
               LEFT JOIN hostel_reduction_identity i ON i.mr_student_id=d.student_id
               JOIN users u ON (u.id=i.user_id OR (i.user_id IS NULL AND u.register_number::text=TRIM(d.register_no)))
               JOIN students s ON s.user_id = u.id
               WHERE f.current_status = 'Approved' AND f.deleted_by_student = false
                 AND f.leave_date <= :t
                 AND COALESCE(f.arrival_date, f.to_date + 1, f.leave_date) >= :f
                 $forUser""",
            params
        ) { rs, _ ->
            val leave = rs.getObject("leave_date", LocalDate::class.java)
            val toDate = rs.getObject("to_date", LocalDate::class.java)
            AwayPeriod(
                formId = rs.getLong("form_id"),
                userId = rs.getString("user_id"),
                leaveDate = leave,
                arrivalDate = rs.getObject("arrival_date", LocalDate::class.java) ?: toDate?.plusDays(1) ?: leave,
                toDate = toDate
            )
        }
    }

    /** Students away on [day]: leave them out of that day's food and token counts. */
    fun awayOn(day: LocalDate): Set<String> =
        periods(day, day).filter { it.awayOn(day) }.mapTo(HashSet()) { it.userId }

    /**
     * Students marked away by a reduction today who are back on [target]: they
     * count for that day even though they cannot mark present yet.
     */
    fun backBy(target: LocalDate, today: LocalDate = today()): Set<String> {
        val all = periods(minOf(today, target), maxOf(today, target))
        val awayThen = all.filter { it.awayOn(target) }.mapTo(HashSet()) { it.userId }
        return all.filter { it.lockedOn(today) && !it.awayOn(target) && it.userId !in awayThen }
            .mapTo(HashSet()) { it.userId }
    }

    /** The reduction that locks [userId] on [day], if any. */
    fun lockFor(userId: String, day: LocalDate = today()): AwayPeriod? =
        periods(day, day, userId).filter { it.lockedOn(day) }.maxByOrNull { it.lastAwayDay }

    /** Throws when [userId] is locked today by an approved reduction. */
    fun requireNotLocked(userId: String, what: String) {
        val lock = lockFor(userId) ?: return
        throw ValidationException(lockMessage(lock, what))
    }

    /** Throws when [userId] is away on [day] (a meal or token date). */
    fun requireNotAway(userId: String, day: LocalDate, what: String) {
        val p = periods(day, day, userId).firstOrNull { it.awayOn(day) } ?: return
        throw ValidationException(lockMessage(p, what))
    }

    /**
     * Marks students away for the days their approved reduction locks them, from
     * the leaving day. Runs often so a request approved on the leaving day takes
     * effect the same day; students already away are left alone.
     */
    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent::class)
    @Scheduled(cron = "0 */10 * * * *", zone = "Asia/Kolkata")
    @SchedulerLock(name = "messReductionMarkAway", lockAtMostFor = "5m", lockAtLeastFor = "30s")
    @org.springframework.transaction.annotation.Transactional
    fun markAway() {
        if (!available()) return
        val day = today()
        val active = periods(day, day).filter { it.lockedOn(day) }
        // Group by return day so overlapping or consecutive approvals extend the marker.
        for ((until, rows) in active.groupBy { it.lastAwayDay.plusDays(1) }) {
            val args = MapSqlParameterSource("ids", rows.map { it.userId }).addValue("until", until)
            jdbc.update(
                """WITH changed AS (
                       UPDATE students SET attendance=false WHERE attendance AND user_id IN (:ids)
                       RETURNING user_id
                   )
                   INSERT INTO hostel_reduction_absence(user_id,return_on)
                   SELECT user_id,:until FROM changed
                   ON CONFLICT(user_id) DO UPDATE SET return_on=GREATEST(hostel_reduction_absence.return_on, EXCLUDED.return_on)""", args)
            jdbc.update("""UPDATE hostel_reduction_absence SET return_on=:until
                           WHERE user_id IN (:ids) AND return_on < :until""", args)
        }
        val restored = jdbc.update(
            """WITH due AS (
                 DELETE FROM hostel_reduction_absence a USING users u
                 WHERE a.user_id=u.id AND u.is_enabled AND a.return_on <= :day
                 RETURNING a.user_id
               )
               UPDATE students s SET attendance=true FROM due
               WHERE s.user_id=due.user_id AND NOT s.attendance""",
            MapSqlParameterSource("day", day))
        if (restored > 0) log.info("Restored attendance for $restored returning students")
    }

    fun lockMessage(p: AwayPeriod, what: String): String =
        "You are away on an approved mess reduction (leaving ${p.leaveDate.format(DAY)}, back on ${p.backOn.format(DAY)}). " +
            "$what is closed until you are back."

    private fun available(): Boolean =
        jdbc.queryForObject(
            "SELECT to_regclass('public.mr_reduction_form') IS NOT NULL AND to_regclass('public.mr_student_details') IS NOT NULL",
            MapSqlParameterSource(), Boolean::class.java
        ) == true

    companion object {
        val IST: ZoneId = ZoneId.of("Asia/Kolkata")
        private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")

        /** A JPA/SQL IN list never empty: no user id is the empty string. */
        fun inList(ids: Collection<String>): Collection<String> = ids.ifEmpty { listOf("") }
    }
}
