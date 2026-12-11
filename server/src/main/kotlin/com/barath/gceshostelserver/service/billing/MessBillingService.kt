package com.barath.gceshostelserver.service.billing

import com.barath.common.dto.MealTime
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.jdbc.core.RowCallbackHandler
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.sql.ResultSet
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** Who may prepare and finalize mess bills. HEAD (a student role) is deliberately not included. */
private val BILLING_ROLES = setOf("STAFF_ADMIN", "DEV_ADMIN")
private val PENDING_STATUSES = listOf("PendingWarden", "PendingDeputyWarden", "PendingOffice")
private val ZONE: ZoneId = ZoneId.of("Asia/Kolkata")

@Service
class MessBillingService(
    private val jdbc: NamedParameterJdbcTemplate,
    private val userRepository: UserRepository,
    private val adminAuditLogRepository: AdminAuditLogRepository,
    private val objectMapper: ObjectMapper,
    private val roomRecords: com.barath.gceshostelserver.service.rooms.RoomRecordService
) {

    // ── Reads ────────────────────────────────────────────────────────────

    fun listPeriods(actorId: String): List<PeriodSummary> {
        requireBillingRole(actorId)
        return jdbc.query(
            """SELECT bill_year, bill_month, status, revision, updated_by, updated_at, finalized_by, finalized_at
               FROM mess_bill_periods ORDER BY bill_year DESC, bill_month DESC""",
            MapSqlParameterSource()
        ) { rs, _ ->
            PeriodSummary(
                year = rs.getInt("bill_year"), month = rs.getInt("bill_month"),
                status = rs.getString("status"), revision = rs.getInt("revision"),
                updatedBy = rs.getString("updated_by"), updatedAt = rs.getObject("updated_at", OffsetDateTime::class.java),
                finalizedBy = rs.getString("finalized_by"), finalizedAt = rs.getObject("finalized_at", OffsetDateTime::class.java)
            )
        }
    }

    /** The month as the office sees it: live figures for a draft, the stored snapshot for a finalized month. */
    @Transactional(readOnly = true)
    fun getMonth(actorId: String, year: Int, month: Int): BillMonthView {
        requireBillingRole(actorId)
        val ym = yearMonth(year, month)
        val period = findPeriod(ym)
        if (period != null && period.status == "FINALIZED") return finalizedView(period)
        val config = period?.config ?: emptyConfig(ym)
        val menu = loadMenu()
        val result = MessBillCalculator.calculate(loadInput(config, period?.id, menu))
        return draftView(ym, period, config, result, menu)
    }

    fun audit(actorId: String, year: Int, month: Int): List<AuditEntry> {
        requireBillingRole(actorId)
        val period = findPeriod(yearMonth(year, month)) ?: return emptyList()
        return jdbc.query(
            "SELECT actor_id, action, detail::text AS detail, created_at FROM mess_bill_audit WHERE period_id = :id ORDER BY created_at DESC, id DESC",
            MapSqlParameterSource("id", period.id)
        ) { rs, _ ->
            AuditEntry(
                actorId = rs.getString("actor_id"), actorName = null, action = rs.getString("action"),
                detail = objectMapper.readValue(rs.getString("detail"), object : TypeReference<Map<String, Any?>>() {}),
                at = rs.getObject("created_at", OffsetDateTime::class.java)
            )
        }.let { entries ->
            val names = entries.map { it.actorId }.distinct().associateWith { id -> userRepository.findById(id).map { it.name }.orElse(null) }
            entries.map { it.copy(actorName = names[it.actorId]) }
        }
    }

    /** Lines and rates for one hostel's report, from the same figures the office sees. */
    @Transactional(readOnly = true)
    fun reportData(actorId: String, year: Int, month: Int, hostel: Hostel): BillReport {
        val view = getMonth(actorId, year, month)
        if (view.status != "FINALIZED" && view.issues.any { it.severity == Severity.BLOCKING && it.code in REPORT_BLOCKERS }) {
            throw ValidationException("Enter all amounts and approved rates before generating a report.")
        }
        return BillReport(
            month = YearMonth.of(year, month),
            hostel = hostel,
            finalized = view.status == "FINALIZED",
            revision = view.revision,
            dailyRate = view.rates.getValue("daily").approved ?: BigDecimal.ZERO,
            salaryRate = view.rates.getValue("salary").approved ?: BigDecimal.ZERO,
            tokens = view.tokens.map { ReportToken(it.name, it.rate.approved ?: BigDecimal.ZERO) },
            lines = view.lines.filter { it.hostel == hostel.name },
            view = view
        )
    }

    // ── Writes ───────────────────────────────────────────────────────────

    @Transactional
    fun saveConfig(actorId: String, year: Int, month: Int, req: BillConfigRequest): BillMonthView {
        requireBillingRole(actorId)
        val ym = yearMonth(year, month)
        val existing = lockPeriod(ym)
        if (existing != null) {
            requireDraft(existing)
            if (req.version != null && req.version != existing.version) conflict()
        }
        val next = validateConfig(ym, req)
        val before = existing?.config ?: emptyConfig(ym)
        val periodId = existing?.id ?: insertPeriod(ym, actorId)

        jdbc.update(
            """UPDATE mess_bill_periods SET
                 grocery_amount = :grocery, rice_amount = :rice, vegetables_amount = :vegetables, milk_amount = :milk,
                 gas_amount = :gas, miscellaneous_amount = :misc, bread_jam_amount = :breadJam,
                 guest_income_amount = :guest, workers_salary_amount = :salary,
                 approved_daily_rate = :rDaily, approved_salary_rate = :rSalary,
                 common_reduction_dates = CAST(:common AS jsonb), token_charges = CAST(:tokens AS jsonb),
                 updated_by = :actor, updated_at = now(), version = version + 1
               WHERE id = :id""",
            MapSqlParameterSource()
                .addValue("grocery", next.grocery).addValue("rice", next.rice).addValue("vegetables", next.vegetables)
                .addValue("milk", next.milk).addValue("gas", next.gas).addValue("misc", next.miscellaneous)
                .addValue("breadJam", next.breadJam).addValue("guest", next.guestIncome).addValue("salary", next.workersSalary)
                .addValue("rDaily", next.approvedDailyRate).addValue("rSalary", next.approvedSalaryRate)
                .addValue("common", json(next.commonReductionDates.sorted().map { it.toString() }))
                .addValue("tokens", json(next.tokenCharges))
                .addValue("actor", actorId).addValue("id", periodId)
        )
        val changes = configChanges(before, next)
        if (changes.isNotEmpty()) {
            audit(periodId, actorId, "CONFIG_UPDATED", mapOf("changes" to changes))
        }
        return getMonth(actorId, year, month)
    }

    @Transactional
    fun saveAdjustment(actorId: String, year: Int, month: Int, studentId: String, req: BillAdjustmentRequest): BillMonthView {
        requireBillingRole(actorId)
        val ym = yearMonth(year, month)
        val existing = lockPeriod(ym)
        existing?.let { requireDraft(it) }
        val student = loadStudents(ym).firstOrNull { it.studentId == studentId }
            ?: throw ResourceNotFoundException("Student", studentId)

        val dues = req.previousDues ?: BigDecimal.ZERO
        if (dues.signum() < 0) throw ValidationException("Previous dues cannot be negative.")
        if (dues.scale() > 2) throw ValidationException("Previous dues can have at most two decimal places.")
        if (dues > BigDecimal("9999999999")) throw ValidationException("Previous dues are too large.")
        val joined = req.joinedOn?.let { parseDate(it, "Joining date") }
        val vacated = req.vacatedOn?.let { parseDate(it, "Vacating date") }
        if (joined != null && vacated != null && joined.isAfter(vacated)) throw ValidationException("The joining date is after the vacating date.")
        listOfNotNull(joined, vacated).forEach {
            if (it.isBefore(ym.atDay(1).minusYears(1)) || it.isAfter(ym.atEndOfMonth().plusYears(1))) {
                throw ValidationException("Date $it is too far from ${ym}.")
            }
        }
        val remarks = req.remarks?.trim()?.takeIf { it.isNotEmpty() }
        if ((remarks?.length ?: 0) > 500) throw ValidationException("Remarks can be at most 500 characters.")
        if ((joined != null || vacated != null) && remarks == null) {
            throw ValidationException("Add a remark that explains the joining or vacating date.")
        }

        val periodId = existing?.id ?: insertPeriod(ym, actorId)
        val before = loadAdjustments(periodId)[studentId]
        val after = BillAdjustment(joined, vacated, dues.setScale(2), remarks)
        if (before == after || (before == null && after == BillAdjustment(previousDues = BigDecimal.ZERO.setScale(2)))) {
            return getMonth(actorId, year, month)
        }
        jdbc.update(
            """INSERT INTO mess_bill_adjustments (period_id, student_id, joined_on, vacated_on, previous_dues, remarks, updated_by, updated_at)
               VALUES (:p, :s, :j, :v, :d, :r, :a, now())
               ON CONFLICT (period_id, student_id) DO UPDATE SET joined_on = EXCLUDED.joined_on, vacated_on = EXCLUDED.vacated_on,
                 previous_dues = EXCLUDED.previous_dues, remarks = EXCLUDED.remarks, updated_by = EXCLUDED.updated_by, updated_at = now()""",
            MapSqlParameterSource().addValue("p", periodId).addValue("s", studentId).addValue("j", joined)
                .addValue("v", vacated).addValue("d", after.previousDues).addValue("r", remarks).addValue("a", actorId)
        )
        jdbc.update("UPDATE mess_bill_periods SET updated_by = :a, updated_at = now(), version = version + 1 WHERE id = :id",
            MapSqlParameterSource().addValue("a", actorId).addValue("id", periodId))
        audit(periodId, actorId, "ADJUSTMENT_UPDATED", mapOf(
            "studentId" to studentId, "registerNo" to student.registerNo, "name" to student.name,
            "before" to before?.let(::adjustmentMap), "after" to adjustmentMap(after)
        ))
        return getMonth(actorId, year, month)
    }

    @Transactional
    fun finalizeMonth(actorId: String, year: Int, month: Int, version: Long?): BillMonthView {
        requireBillingRole(actorId)
        val ym = yearMonth(year, month)
        if (!ym.atEndOfMonth().isBefore(LocalDate.now(ZONE))) {
            throw ValidationException("$ym has not ended yet. A month can be finalized from the day after its last day.")
        }
        val period = lockPeriod(ym) ?: throw ValidationException("Save the month's amounts and rates before finalizing.")
        requireDraft(period)
        if (version != null && version != period.version) conflict()

        val menu = loadMenu()
        val result = MessBillCalculator.calculate(loadInput(period.config, period.id, menu))
        val blocking = result.issues.filter { it.severity == Severity.BLOCKING }
        if (blocking.isNotEmpty()) {
            throw ValidationException("The month cannot be finalized: " + blocking.joinToString(" ") { it.message })
        }
        val view = draftView(ym, period, period.config, result, menu)
        val revision = period.revision + 1
        val batch = view.lines.map { l ->
            MapSqlParameterSource()
                .addValue("p", period.id).addValue("rev", revision).addValue("hostel", l.hostel).addValue("sn", l.serialNo)
                .addValue("sid", l.studentId).addValue("reg", l.registerNo).addValue("name", l.name).addValue("dept", l.dept)
                .addValue("yr", l.year).addValue("room", l.roomNumber).addValue("md", l.monthDays).addValue("ad", l.admissionDays)
                .addValue("cd", l.commonDays).addValue("rd", l.reductionDays).addValue("mess", l.messDays)
                .addValue("ma", l.messAmount).addValue("tokens", json(l.tokens)).addValue("sa", l.salaryAmount)
                .addValue("cur", l.currentAmount).addValue("prev", l.previousDues).addValue("tot", l.totalAmount)
                .addValue("j", l.joinedOn).addValue("v", l.vacatedOn)
                .addValue("detail", json(mapOf("remarks" to l.remarks, "reductions" to l.reductions, "salaryApplies" to l.salaryApplies)))
        }
        jdbc.batchUpdate(
            """INSERT INTO mess_bill_lines (period_id, revision, hostel, serial_no, student_id, register_no, student_name, dept, study_year,
                 room_number, month_days, admission_days, common_days, reduction_days, mess_days, mess_amount, token_charges,
                 salary_amount, current_amount, previous_dues, total_amount, joined_on, vacated_on, detail)
               VALUES (:p, :rev, :hostel, :sn, :sid, :reg, :name, :dept, :yr, :room, :md, :ad, :cd, :rd, :mess, :ma, CAST(:tokens AS jsonb),
                 :sa, :cur, :prev, :tot, :j, :v, CAST(:detail AS jsonb))""",
            batch.toTypedArray()
        )
        val summary = view.copy(lines = emptyList())
        jdbc.update(
            """UPDATE mess_bill_periods SET status = 'FINALIZED', revision = :rev, finalized_summary = CAST(:summary AS jsonb),
                 finalized_by = :a, finalized_at = now(), updated_by = :a, updated_at = now(), version = version + 1
               WHERE id = :id""",
            MapSqlParameterSource().addValue("rev", revision).addValue("summary", json(summary))
                .addValue("a", actorId).addValue("id", period.id)
        )
        audit(period.id, actorId, "FINALIZED", mapOf(
            "revision" to revision, "students" to view.lines.size,
            "totals" to view.totals, "warnings" to view.issues.size
        ))
        return getMonth(actorId, year, month)
    }

    @Transactional
    fun reopenMonth(actorId: String, year: Int, month: Int, reason: String?): BillMonthView {
        requireBillingRole(actorId)
        val text = reason?.trim().orEmpty()
        if (text.length < 10) throw ValidationException("Give a reason of at least 10 characters for reopening a finalized month.")
        if (text.length > 500) throw ValidationException("The reason can be at most 500 characters.")
        val period = lockPeriod(yearMonth(year, month)) ?: throw ResourceNotFoundException("Mess bill", "$year-$month")
        if (period.status != "FINALIZED") throw ValidationException("Only a finalized month can be reopened.")
        jdbc.update(
            """UPDATE mess_bill_periods SET status = 'DRAFT', finalized_summary = NULL, finalized_by = NULL, finalized_at = NULL,
                 updated_by = :a, updated_at = now(), version = version + 1 WHERE id = :id""",
            MapSqlParameterSource().addValue("a", actorId).addValue("id", period.id)
        )
        audit(period.id, actorId, "REOPENED", mapOf("reason" to text, "revision" to period.revision))
        return getMonth(actorId, year, month)
    }

    // ── Loading ──────────────────────────────────────────────────────────

    /** A token in the current weekly menu: its slots in menu order and whether it is halted. */
    private data class MenuToken(val name: String, val firstSlot: Int, val servedOn: List<String>, val halted: Boolean)

    /**
     * The tokens the mess head has set up in the weekly menu (`menu_tokens`),
     * in menu order: Monday to Sunday, then breakfast, lunch, snacks, dinner.
     */
    private fun loadMenu(): List<MenuToken> {
        data class Slot(val name: String, val order: Int, val label: String, val halted: Boolean)
        val slots = jdbc.query(
            "SELECT token_name, day, meal_time, is_halted FROM menu_tokens WHERE token_name IS NOT NULL",
            MapSqlParameterSource()
        ) { rs, _ ->
            val day = runCatching { DayOfWeek.valueOf(rs.getString("day").trim().uppercase()) }.getOrNull()
            val meal = runCatching { MealTime.valueOf(rs.getString("meal_time").trim().uppercase()) }.getOrNull()
            val dayIndex = day?.ordinal ?: 7
            val mealIndex = meal?.ordinal ?: MealTime.entries.size
            Slot(
                name = rs.getString("token_name").trim(),
                order = dayIndex * 10 + mealIndex,
                label = listOfNotNull(
                    day?.getDisplayName(TextStyle.FULL, Locale.ENGLISH) ?: rs.getString("day"),
                    (meal?.name ?: rs.getString("meal_time"))?.lowercase()
                ).joinToString(" "),
                halted = rs.getBoolean("is_halted")
            )
        }
        return slots.filter { it.name.isNotEmpty() }.groupBy { it.name }.map { (name, list) ->
            val sorted = list.sortedBy { it.order }
            MenuToken(name, sorted.first().order, sorted.map { it.label }, list.all { it.halted })
        }.sortedWith(compareBy({ it.firstSlot }, { it.name.lowercase() }))
    }

    private fun loadInput(config: BillConfig, periodId: Long?, menu: List<MenuToken>): BillInput {
        val ym = config.month
        val first = ym.atDay(1)
        val last = ym.atEndOfMonth()
        val students = loadStudents(ym)

        val tokenCounts = HashMap<String, MutableMap<String, Int>>()
        val tokenDates = HashMap<String, MutableMap<String, MutableList<LocalDate>>>()
        jdbc.query(
            "SELECT student_id, token_name, date FROM student_token_history WHERE date BETWEEN :f AND :l",
            MapSqlParameterSource().addValue("f", first).addValue("l", last),
            RowCallbackHandler { rs: ResultSet ->
                val sid = rs.getString("student_id")
                val name = rs.getString("token_name")?.trim()?.takeIf { it.isNotEmpty() } ?: return@RowCallbackHandler
                tokenCounts.getOrPut(sid) { HashMap() }.merge(name, 1, Int::plus)
                tokenDates.getOrPut(sid) { HashMap() }.getOrPut(name) { ArrayList() }.add(rs.getObject("date", LocalDate::class.java))
            }
        )
        val studentIds = students.map { it.studentId }.toSet()
        tokenCounts.keys.retainAll(studentIds)
        tokenDates.keys.retainAll(studentIds)

        val byRegister = students.filter { !it.registerNo.isNullOrBlank() }.associateBy { it.registerNo!! }
        val reductions = mutableListOf<ApprovedReduction>()
        val unmatched = mutableListOf<String>()
        var pending = 0
        val mrAvailable = messReductionAvailable()
        if (mrAvailable) {
            val deduction = mrHolidayDeduction()
            jdbc.query(
                """SELECT f.form_id, TRIM(d.register_no) AS register_no, f.leave_date, COALESCE(f.to_date, f.arrival_date) AS last_date,
                          f.arrival_date, f.total_holidays, f.current_status
                   FROM mr_reduction_form f JOIN mr_student_details d ON d.student_id = f.student_id
                   WHERE f.deleted_by_student = false
                     AND f.leave_date <= :l AND COALESCE(f.to_date, f.arrival_date) >= :f""",
                MapSqlParameterSource().addValue("f", first).addValue("l", last),
                RowCallbackHandler { rs: ResultSet ->
                    val status = rs.getString("current_status")
                    when {
                        status == "Approved" -> {
                            val reg = rs.getString("register_no")
                            val student = reg?.let { byRegister[it] }
                            if (student == null) {
                                unmatched += (reg ?: "(none)")
                            } else {
                                val leave = rs.getObject("leave_date", LocalDate::class.java)
                                val arrival = rs.getObject("arrival_date", LocalDate::class.java)
                                reductions += ApprovedReduction(
                                    formId = rs.getLong("form_id"), studentId = student.studentId,
                                    leaveDate = leave,
                                    lastLeaveDate = rs.getObject("last_date", LocalDate::class.java),
                                    reducedDays = rs.getLong("total_holidays"),
                                    // Same rule as Mess Reduction's office report (HolidayReportHelper / mapToOfficeReportDTO).
                                    mrReportDays = if (arrival != null && !arrival.isBefore(leave))
                                        maxOf(0L, java.time.temporal.ChronoUnit.DAYS.between(leave, arrival) + 1 - deduction) else null
                                )
                            }
                        }
                        status in PENDING_STATUSES -> pending++
                    }
                }
            )
        }
        val adjustments = periodId?.let { loadAdjustments(it) } ?: emptyMap()
        return BillInput(
            config, students, tokenCounts, tokenDates, reductions, adjustments,
            if (mrAvailable) unmatched else emptyList(), pending, menu.map { it.name }
        )
    }

    /** Mess Reduction's HOLIDAY_DEDUCTION_DAYS setting; 3 when unset, as in Mess Reduction itself. */
    private fun mrHolidayDeduction(): Int {
        if (jdbc.queryForObject("SELECT to_regclass('public.mr_system_settings') IS NOT NULL", MapSqlParameterSource(), Boolean::class.java) != true) return 3
        val raw = jdbc.query(
            "SELECT setting_value FROM mr_system_settings WHERE setting_key = 'HOLIDAY_DEDUCTION_DAYS'",
            MapSqlParameterSource()
        ) { rs, _ -> rs.getString(1) }.firstOrNull()
        return raw?.trim()?.toIntOrNull()?.coerceAtLeast(0) ?: 3
    }

    private fun messReductionAvailable(): Boolean =
        jdbc.queryForObject(
            "SELECT to_regclass('public.mr_reduction_form') IS NOT NULL AND to_regclass('public.mr_student_details') IS NOT NULL",
            MapSqlParameterSource(), Boolean::class.java
        ) == true

    /** Students with their room for the month, from the academic-period room records. */
    private fun loadStudents(ym: YearMonth): List<BillStudent> {
        val rooms = roomRecords.roomsForMonth(ym, LocalDate.now(ZONE))
        return jdbc.query(
            """SELECT u.id, CAST(u.register_number AS text) AS register_no, u.name, s.dept, s.year, s.gender, s.created_at
               FROM students s JOIN users u ON u.id = s.user_id
               WHERE s.year > 0""",
            MapSqlParameterSource()
        ) { rs, _ ->
            BillStudent(
                studentId = rs.getString("id"),
                registerNo = rs.getString("register_no"),
                name = rs.getString("name") ?: "",
                dept = rs.getString("dept"),
                year = rs.getInt("year").takeIf { !rs.wasNull() },
                gender = rs.getString("gender"),
                roomNumber = rooms[rs.getString("id")]?.roomNumber,
                createdAt = rs.getObject("created_at", OffsetDateTime::class.java)?.atZoneSameInstant(ZONE)?.toLocalDate(),
                roomMovedFrom = rooms[rs.getString("id")]?.movedFrom,
                roomMovedOn = rooms[rs.getString("id")]?.movedOn
            )
        }
    }

    private fun loadAdjustments(periodId: Long): Map<String, BillAdjustment> = jdbc.query(
        "SELECT student_id, joined_on, vacated_on, previous_dues, remarks FROM mess_bill_adjustments WHERE period_id = :p",
        MapSqlParameterSource("p", periodId)
    ) { rs, _ ->
        rs.getString("student_id") to BillAdjustment(
            joinedOn = rs.getObject("joined_on", LocalDate::class.java),
            vacatedOn = rs.getObject("vacated_on", LocalDate::class.java),
            previousDues = rs.getBigDecimal("previous_dues"),
            remarks = rs.getString("remarks")
        )
    }.toMap()

    private data class Period(
        val id: Long, val month: YearMonth, val status: String, val revision: Int, val version: Long,
        val config: BillConfig, val summary: String?,
        val updatedBy: String?, val updatedAt: OffsetDateTime?, val finalizedBy: String?, val finalizedAt: OffsetDateTime?
    )

    private fun findPeriod(ym: YearMonth, forUpdate: Boolean = false): Period? = jdbc.query(
        "SELECT *, finalized_summary::text AS summary_text, token_charges::text AS token_charges_text " +
            "FROM mess_bill_periods WHERE bill_year = :y AND bill_month = :m" + if (forUpdate) " FOR UPDATE" else "",
        MapSqlParameterSource().addValue("y", ym.year).addValue("m", ym.monthValue)
    ) { rs, _ ->
        Period(
            id = rs.getLong("id"), month = ym, status = rs.getString("status"), revision = rs.getInt("revision"),
            version = rs.getLong("version"),
            config = BillConfig(
                month = ym,
                grocery = rs.getBigDecimal("grocery_amount"), rice = rs.getBigDecimal("rice_amount"),
                vegetables = rs.getBigDecimal("vegetables_amount"), milk = rs.getBigDecimal("milk_amount"),
                gas = rs.getBigDecimal("gas_amount"), miscellaneous = rs.getBigDecimal("miscellaneous_amount"),
                breadJam = rs.getBigDecimal("bread_jam_amount"), guestIncome = rs.getBigDecimal("guest_income_amount"),
                workersSalary = rs.getBigDecimal("workers_salary_amount"),
                approvedDailyRate = rs.getBigDecimal("approved_daily_rate"),
                approvedSalaryRate = rs.getBigDecimal("approved_salary_rate"),
                commonReductionDates = stringList(rs.getString("common_reduction_dates")).map(LocalDate::parse).toSet(),
                tokenCharges = tokenCharges(rs.getString("token_charges_text"))
            ),
            summary = rs.getString("summary_text"),
            updatedBy = rs.getString("updated_by"), updatedAt = rs.getObject("updated_at", OffsetDateTime::class.java),
            finalizedBy = rs.getString("finalized_by"), finalizedAt = rs.getObject("finalized_at", OffsetDateTime::class.java)
        )
    }.firstOrNull()

    private fun lockPeriod(ym: YearMonth): Period? = findPeriod(ym, forUpdate = true)

    private fun insertPeriod(ym: YearMonth, actorId: String): Long {
        val id = jdbc.query(
            """INSERT INTO mess_bill_periods (bill_year, bill_month, created_by, updated_by)
               VALUES (:y, :m, :a, :a)
               ON CONFLICT (bill_year, bill_month) DO NOTHING RETURNING id""",
            MapSqlParameterSource().addValue("y", ym.year).addValue("m", ym.monthValue).addValue("a", actorId)
        ) { rs, _ -> rs.getLong(1) }.firstOrNull() ?: conflict()
        audit(id, actorId, "CREATED", emptyMap())
        return id
    }

    /** A month not saved yet: nothing entered. Amounts and rates change every month, so nothing is carried over. */
    private fun emptyConfig(ym: YearMonth) = BillConfig(
        month = ym, grocery = null, rice = null, vegetables = null, milk = null, gas = null, miscellaneous = null,
        breadJam = null, guestIncome = null, workersSalary = null, approvedDailyRate = null, approvedSalaryRate = null,
        commonReductionDates = emptySet(), tokenCharges = emptyList()
    )

    // ── Views ────────────────────────────────────────────────────────────

    private fun draftView(ym: YearMonth, period: Period?, config: BillConfig, result: BillResult, menu: List<MenuToken>): BillMonthView {
        val serials = HashMap<String, Int>()
        val lines = result.lines.map { l ->
            val hostelKey = l.hostel?.name ?: "UNASSIGNED"
            val sn = serials.merge(hostelKey, 1, Int::plus)!!
            LineView(
                studentId = l.student.studentId, hostel = hostelKey, serialNo = sn,
                registerNo = l.student.registerNo, name = l.student.name, dept = l.student.dept, year = l.student.year,
                roomNumber = l.student.roomNumber, monthDays = l.monthDays, admissionDays = l.admissionDays,
                commonDays = l.commonDays, reductionDays = l.reductionDays, messDays = l.messDays,
                messAmount = l.messAmount, tokens = l.tokens.map { LineTokenView(it.name, it.count, it.amount) },
                salaryAmount = l.salaryAmount, salaryApplies = l.salaryApplies,
                currentAmount = l.currentAmount, previousDues = l.previousDues, totalAmount = l.totalAmount,
                joinedOn = l.adjustment.joinedOn, vacatedOn = l.adjustment.vacatedOn, remarks = l.adjustment.remarks,
                reductions = l.reductionsUsed
            )
        }
        val menuByName = menu.associateBy { it.name }
        return BillMonthView(
            year = ym.year, month = ym.monthValue, monthDays = ym.lengthOfMonth(),
            status = "DRAFT", saved = period != null,
            revision = period?.revision ?: 0, version = period?.version,
            config = configView(config),
            totalExpense = result.totalExpense, netExpense = result.netExpense,
            rates = mapOf("daily" to rateView(result.daily), "salary" to rateView(result.salary)),
            tokens = result.tokens.map { t ->
                val m = menuByName[t.name]
                TokenView(t.name, t.consumed, m?.servedOn.orEmpty(), m?.halted ?: false, rateView(t.rate))
            },
            issues = result.issues.map { IssueView(it.severity, it.code, it.message, it.studentId) },
            totals = totals(lines, result),
            lines = lines,
            excluded = result.excluded.map { (s, reason) -> ExcludedView(s.studentId, s.registerNo, s.name, reason) },
            updatedBy = period?.updatedBy, updatedAt = period?.updatedAt,
            finalizedBy = null, finalizedAt = null
        )
    }

    private fun finalizedView(period: Period): BillMonthView {
        val summary = objectMapper.readValue(period.summary, BillMonthView::class.java)
        val lines = jdbc.query(
            """SELECT *, detail::text AS detail_text, token_charges::text AS tokens_text FROM mess_bill_lines
               WHERE period_id = :p AND revision = :r ORDER BY hostel, serial_no""",
            MapSqlParameterSource().addValue("p", period.id).addValue("r", period.revision)
        ) { rs, _ ->
            val detail = objectMapper.readTree(rs.getString("detail_text"))
            LineView(
                studentId = rs.getString("student_id"), hostel = rs.getString("hostel"), serialNo = rs.getInt("serial_no"),
                registerNo = rs.getString("register_no"), name = rs.getString("student_name"), dept = rs.getString("dept"),
                year = rs.getInt("study_year").takeIf { !rs.wasNull() }, roomNumber = rs.getString("room_number"),
                monthDays = rs.getInt("month_days"), admissionDays = rs.getInt("admission_days"),
                commonDays = rs.getInt("common_days"), reductionDays = rs.getInt("reduction_days"), messDays = rs.getInt("mess_days"),
                messAmount = rs.getBigDecimal("mess_amount"),
                tokens = objectMapper.readValue(rs.getString("tokens_text"), object : TypeReference<List<LineTokenView>>() {}),
                salaryAmount = rs.getBigDecimal("salary_amount"), salaryApplies = detail.path("salaryApplies").asBoolean(true),
                currentAmount = rs.getBigDecimal("current_amount"), previousDues = rs.getBigDecimal("previous_dues"),
                totalAmount = rs.getBigDecimal("total_amount"),
                joinedOn = rs.getObject("joined_on", LocalDate::class.java), vacatedOn = rs.getObject("vacated_on", LocalDate::class.java),
                remarks = detail.path("remarks").takeIf { !it.isNull && !it.isMissingNode }?.asText(),
                reductions = objectMapper.convertValue(detail.path("reductions"), object : TypeReference<List<ReductionUse>>() {})
            )
        }
        return summary.copy(
            status = "FINALIZED", revision = period.revision, version = period.version, saved = true,
            lines = lines, updatedBy = period.updatedBy, updatedAt = period.updatedAt,
            finalizedBy = period.finalizedBy, finalizedAt = period.finalizedAt
        )
    }

    private fun totals(lines: List<LineView>, result: BillResult): Map<String, Any?> {
        fun sum(ls: List<LineView>, f: (LineView) -> BigDecimal) = ls.fold(BigDecimal.ZERO.setScale(2)) { a, l -> a + f(l) }
        fun tokenSum(ls: List<LineView>, name: String) = sum(ls) { l -> l.tokens.firstOrNull { it.name == name }?.amount ?: BigDecimal.ZERO }
        val byHostel = Hostel.entries.associate { h ->
            val ls = lines.filter { it.hostel == h.name }
            h.name to mapOf(
                "students" to ls.size, "messDays" to ls.sumOf { it.messDays },
                "tokens" to result.tokens.associate { t -> t.name to ls.sumOf { l -> l.tokens.firstOrNull { it.name == t.name }?.count ?: 0 } },
                "current" to sum(ls) { it.currentAmount }, "previous" to sum(ls) { it.previousDues }, "total" to sum(ls) { it.totalAmount }
            )
        }
        return mapOf(
            "students" to lines.size,
            "hostels" to byHostel,
            "current" to sum(lines) { it.currentAmount },
            "previous" to sum(lines) { it.previousDues },
            "total" to sum(lines) { it.totalAmount },
            // What the approved rates recover against what was spent, so rounding differences are visible.
            "recovery" to listOf(recovery("daily", null, result.netExpense, sum(lines) { it.messAmount })) +
                result.tokens.map { t -> recovery("token", t.name, t.rate.amount, tokenSum(lines, t.name)) } +
                listOf(recovery("salary", null, result.salary.amount, sum(lines) { it.salaryAmount }))
        )
    }

    private fun recovery(key: String, name: String?, spent: BigDecimal?, recovered: BigDecimal) = mapOf(
        "key" to key, "name" to name, "spent" to spent, "recovered" to recovered, "difference" to spent?.let { recovered - it }
    )

    private fun configView(c: BillConfig) = ConfigView(
        grocery = c.grocery, rice = c.rice, vegetables = c.vegetables, milk = c.milk, gas = c.gas,
        miscellaneous = c.miscellaneous, breadJam = c.breadJam, guestIncome = c.guestIncome,
        workersSalary = c.workersSalary, approvedDailyRate = c.approvedDailyRate, approvedSalaryRate = c.approvedSalaryRate,
        commonReductionDates = c.commonReductionDates.sorted(),
        tokenCharges = c.tokenCharges.map { TokenChargeView(it.name, it.purchase, it.approvedRate) }
    )

    private fun rateView(r: RateFigure) = RateView(r.amount, r.divisor, r.calculated, r.suggested, r.approved)

    // ── Validation and helpers ───────────────────────────────────────────

    private fun validateConfig(ym: YearMonth, req: BillConfigRequest): BillConfig {
        fun amount(v: BigDecimal?, label: String): BigDecimal? {
            if (v == null) return null
            if (v.signum() < 0) throw ValidationException("$label cannot be negative.")
            if (v.scale() > 2) throw ValidationException("$label can have at most two decimal places.")
            if (v >= BigDecimal("1000000000000")) throw ValidationException("$label is too large.")
            return v.setScale(2)
        }
        fun rate(v: BigDecimal?, label: String): BigDecimal? {
            val a = amount(v, label) ?: return null
            if (a >= BigDecimal("100000000")) throw ValidationException("$label is too large.")
            return a
        }
        val dates = req.commonReductionDates.orEmpty().map { parseDate(it, "Common reduction date") }
        dates.forEach { if (YearMonth.from(it) != ym) throw ValidationException("Common reduction date $it is not in $ym.") }
        if (dates.size != dates.toSet().size) throw ValidationException("A common reduction date is listed twice.")

        val charges = req.tokenCharges.orEmpty()
        if (charges.size > 100) throw ValidationException("Too many token types.")
        val tokens = charges.map { c ->
            val name = c.name?.trim().orEmpty()
            if (name.isEmpty()) throw ValidationException("A token type has no name.")
            if (name.length > 255) throw ValidationException("Token name \"${name.take(40)}...\" is too long.")
            TokenCharge(name, amount(c.purchase, "$name purchase"), rate(c.approvedRate, "$name rate"))
        }
        val twice = tokens.groupBy { it.name }.filterValues { it.size > 1 }.keys
        if (twice.isNotEmpty()) throw ValidationException("Token ${twice.joinToString(", ") { "\"$it\"" }} is listed twice.")

        return BillConfig(
            month = ym,
            grocery = amount(req.grocery, "Grocery"), rice = amount(req.rice, "Rice"),
            vegetables = amount(req.vegetables, "Vegetables"), milk = amount(req.milk, "Milk"), gas = amount(req.gas, "Gas"),
            miscellaneous = amount(req.miscellaneous, "Miscellaneous"), breadJam = amount(req.breadJam, "Bread and jam"),
            guestIncome = amount(req.guestIncome, "Guest income"), workersSalary = amount(req.workersSalary, "Mess workers salary"),
            approvedDailyRate = rate(req.approvedDailyRate, "Daily rate"), approvedSalaryRate = rate(req.approvedSalaryRate, "Salary rate"),
            commonReductionDates = dates.toSet(),
            // Only token types with a figure are kept; an empty entry is the same as not entered.
            tokenCharges = tokens.filter { it.purchase != null || it.approvedRate != null }.sortedBy { it.name }
        )
    }

    private fun configChanges(before: BillConfig, after: BillConfig): List<Map<String, Any?>> {
        val fields = listOf<Pair<String, (BillConfig) -> Any?>>(
            "grocery" to { it.grocery }, "rice" to { it.rice }, "vegetables" to { it.vegetables }, "milk" to { it.milk },
            "gas" to { it.gas }, "miscellaneous" to { it.miscellaneous }, "breadJam" to { it.breadJam },
            "guestIncome" to { it.guestIncome }, "workersSalary" to { it.workersSalary },
            "approvedDailyRate" to { it.approvedDailyRate }, "approvedSalaryRate" to { it.approvedSalaryRate },
            "commonReductionDates" to { c -> c.commonReductionDates.sorted().map { it.toString() } }
        )
        fun same(b: Any?, a: Any?) = if (b is BigDecimal && a is BigDecimal) b.compareTo(a) == 0 else b == a
        val plain = fields.mapNotNull { (name, get) ->
            val b = get(before)
            val a = get(after)
            if (same(b, a)) null else mapOf("field" to name, "before" to b, "after" to a)
        }
        val names = (before.tokenCharges.map { it.name } + after.tokenCharges.map { it.name }).distinct().sorted()
        val tokens = names.flatMap { name ->
            val b = before.charge(name)
            val a = after.charge(name)
            listOfNotNull(
                if (same(b?.purchase, a?.purchase)) null else mapOf("field" to "tokenPurchase", "token" to name, "before" to b?.purchase, "after" to a?.purchase),
                if (same(b?.approvedRate, a?.approvedRate)) null else mapOf("field" to "tokenRate", "token" to name, "before" to b?.approvedRate, "after" to a?.approvedRate)
            )
        }
        return plain + tokens
    }

    private fun adjustmentMap(a: BillAdjustment) = mapOf(
        "joinedOn" to a.joinedOn?.toString(), "vacatedOn" to a.vacatedOn?.toString(),
        "previousDues" to a.previousDues, "remarks" to a.remarks
    )

    private fun audit(periodId: Long, actorId: String, action: String, detail: Map<String, Any?>) {
        jdbc.update(
            "INSERT INTO mess_bill_audit (period_id, actor_id, action, detail) VALUES (:p, :a, :act, CAST(:d AS jsonb))",
            MapSqlParameterSource().addValue("p", periodId).addValue("a", actorId).addValue("act", action).addValue("d", json(detail))
        )
    }

    private fun requireBillingRole(actorId: String) {
        val user = userRepository.findById(actorId).orElseThrow { PermissionDeniedException("Unknown user") }
        if (user.role !in BILLING_ROLES || !user.isEnabled) {
            throw PermissionDeniedException("Only the hostel office can prepare mess bills.")
        }
    }

    private fun requireDraft(p: Period) {
        if (p.status != "DRAFT") throw ValidationException("${p.month} is finalized. Reopen it, with a reason, to make changes.")
    }

    private fun yearMonth(year: Int, month: Int): YearMonth {
        if (month !in 1..12 || year !in 2020..2100) throw ValidationException("Choose a valid month.")
        val ym = YearMonth.of(year, month)
        if (ym.isAfter(YearMonth.now(ZONE))) throw ValidationException("$ym is in the future.")
        return ym
    }

    private fun parseDate(s: String, label: String): LocalDate =
        try { LocalDate.parse(s.trim()) } catch (e: Exception) { throw ValidationException("$label \"$s\" is not a valid date (YYYY-MM-DD).") }

    private fun stringList(jsonText: String?): List<String> =
        if (jsonText.isNullOrBlank()) emptyList() else objectMapper.readValue(jsonText, object : TypeReference<List<String>>() {})

    private fun tokenCharges(jsonText: String?): List<TokenCharge> =
        if (jsonText.isNullOrBlank()) emptyList() else objectMapper.readValue(jsonText, object : TypeReference<List<TokenCharge>>() {})

    private fun json(value: Any?): String = objectMapper.writeValueAsString(value)

    private fun conflict(): Nothing =
        throw ObjectOptimisticLockingFailureException("Mess bill changed by another request", null)


    companion object {
        /** Without these a report would show amounts that are not real. */
        val REPORT_BLOCKERS = setOf("AMOUNT_MISSING", "RATE_NOT_APPROVED", "RATE_NEGATIVE", "NO_HOSTEL")
    }
}
