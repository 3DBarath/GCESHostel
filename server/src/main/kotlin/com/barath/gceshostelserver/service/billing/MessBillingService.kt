package com.barath.gceshostelserver.service.billing

import com.barath.common.dto.MealTime
import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.data.entity.AdminAuditLog
import com.barath.gceshostelserver.repository.AdminAuditLogRepository
import com.barath.gceshostelserver.repository.UserRepository
import com.barath.gceshostelserver.service.lifecycle.Stay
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
    private val roomRecords: com.barath.gceshostelserver.service.rooms.RoomRecordService,
    private val lifecycle: com.barath.gceshostelserver.service.lifecycle.StudentLifecycleService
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
        if (period != null && period.status == "FINALIZED") {
            val finalized = finalizedView(period)
            // What the records give now, so a late approval or a corrected stay is visible
            // without changing the finalized bill. The office reopens the month to apply it.
            val live = draftView(ym, period, period.config, MessBillCalculator.calculate(loadInput(period.config, period.id, loadMenu())), loadMenu())
            return finalized.copy(
                changesSinceFinalization = compareLines(finalized.lines, live.lines),
                liveBlocking = live.issues.filter { it.severity == Severity.BLOCKING }
            )
        }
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
        if (view.status == "DRAFT" && !view.balancesUploaded) {
            throw ValidationException("Upload previous dues for both hostels before generating a draft report.")
        }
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
        val before = existing?.config ?: emptyConfig(ym)
        val next = validateConfig(ym, req, before.extraExpenses, before.additionalCharges)
        val periodId = existing?.id ?: insertPeriod(ym, actorId)

        jdbc.update(
            """UPDATE mess_bill_periods SET
                 grocery_amount = :grocery, rice_amount = :rice, vegetables_amount = :vegetables, milk_amount = :milk,
                 gas_amount = :gas, miscellaneous_amount = :misc, bread_jam_amount = :breadJam,
                 guest_income_amount = :guest, workers_salary_amount = :salary,
                 approved_daily_rate = :rDaily, approved_salary_rate = :rSalary,
                 common_reduction_dates = CAST(:common AS jsonb), token_charges = CAST(:tokens AS jsonb),
                 mess_halts = CAST(:halts AS jsonb), extra_expenses = CAST(:extras AS jsonb),
                 additional_charges = CAST(:charges AS jsonb),
                 updated_by = :actor, updated_at = now(), version = version + 1
               WHERE id = :id""",
            MapSqlParameterSource()
                .addValue("grocery", next.grocery).addValue("rice", next.rice).addValue("vegetables", next.vegetables)
                .addValue("milk", next.milk).addValue("gas", next.gas).addValue("misc", next.miscellaneous)
                .addValue("breadJam", next.breadJam).addValue("guest", next.guestIncome).addValue("salary", next.workersSalary)
                .addValue("rDaily", next.approvedDailyRate).addValue("rSalary", next.approvedSalaryRate)
                .addValue("common", json(next.commonReductionDates.sorted().map { it.toString() }))
                .addValue("tokens", json(next.tokenCharges))
                .addValue("halts", json(next.messHalts))
                .addValue("extras", json(next.extraExpenses))
                .addValue("charges", json(next.additionalCharges))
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
        val student = loadStudents(ym).students.firstOrNull { it.studentId == studentId }
            ?: throw ResourceNotFoundException("Student", studentId)
        if (req.joinedOn != null || req.vacatedOn != null) {
            throw ValidationException(
                "Joining and leaving dates are kept in the student's hostel stay, not in a month's bill. " +
                    "Open the student's bill and use Hostel stay to record or correct them."
            )
        }

        val dues = req.previousDues ?: BigDecimal.ZERO
        if (dues.signum() < 0) throw ValidationException("Previous dues cannot be negative.")
        if (dues.scale() > 2) throw ValidationException("Previous dues can have at most two decimal places.")
        if (dues > BigDecimal("9999999999")) throw ValidationException("Previous dues are too large.")
        val remarks = req.remarks?.trim()?.takeIf { it.isNotEmpty() }
        if ((remarks?.length ?: 0) > 500) throw ValidationException("Remarks can be at most 500 characters.")

        val periodId = existing?.id ?: insertPeriod(ym, actorId)
        val before = loadAdjustments(periodId)[studentId]
        val after = BillAdjustment(dues.setScale(2), remarks)
        if (before == after || (before == null && after == BillAdjustment(previousDues = BigDecimal.ZERO.setScale(2)))) {
            return getMonth(actorId, year, month)
        }
        jdbc.update(
            """INSERT INTO mess_bill_adjustments (period_id, student_id, joined_on, vacated_on, previous_dues, remarks, updated_by, updated_at)
               VALUES (:p, :s, :j, :v, :d, :r, :a, now())
               ON CONFLICT (period_id, student_id) DO UPDATE SET joined_on = EXCLUDED.joined_on, vacated_on = EXCLUDED.vacated_on,
                 previous_dues = EXCLUDED.previous_dues, remarks = EXCLUDED.remarks, updated_by = EXCLUDED.updated_by, updated_at = now()""",
            MapSqlParameterSource().addValue("p", periodId).addValue("s", studentId).addValue("j", null)
                .addValue("v", null).addValue("d", after.previousDues).addValue("r", remarks).addValue("a", actorId)
        )
        jdbc.update("UPDATE mess_bill_periods SET updated_by = :a, updated_at = now(), version = version + 1 WHERE id = :id",
            MapSqlParameterSource().addValue("a", actorId).addValue("id", periodId))
        audit(periodId, actorId, "ADJUSTMENT_UPDATED", mapOf(
            "studentId" to studentId, "registerNo" to student.registerNo, "name" to student.name,
            "before" to before?.let(::adjustmentMap), "after" to adjustmentMap(after)
        ))
        return getMonth(actorId, year, month)
    }

    private fun BillResult.balances() = lines.map {
        BalanceEntry(it.student.studentId, it.student.registerNo, it.previousDues)
    }

    private fun currentUpload(periodId: Long, result: BillResult): Boolean {
        val last = jdbc.query(
            """SELECT detail->>'fingerprint' FROM mess_bill_audit WHERE period_id = :id
               AND action IN ('BALANCES_IMPORTED','REOPENED') ORDER BY id DESC LIMIT 1""",
            mapOf("id" to periodId)
        ) { rs, _ -> rs.getString(1).orEmpty() }.firstOrNull() ?: return false
        return last == BalanceSheet.fingerprint(result.balances())
    }

    @Transactional(readOnly = true)
    fun balanceTemplate(actorId: String, year: Int, month: Int): ByteArray {
        val view = getMonth(actorId, year, month)
        if (view.status != "DRAFT") throw ValidationException("Choose a draft month.")
        return BalanceSheet.template(view.lines.map { BalanceEntry(it.studentId, it.registerNo, it.previousDues) })
    }

    @Transactional
    fun uploadBalances(actorId: String, year: Int, month: Int, version: Long, file: org.springframework.web.multipart.MultipartFile): BillMonthView {
        requireBillingRole(actorId)
        if (file.isEmpty || file.size > 2_097_152 || file.originalFilename?.endsWith(".xlsx", true) != true)
            throw ValidationException("Upload a completed .xlsx file up to 2 MB.")
        val period = lockPeriod(yearMonth(year, month)) ?: throw ValidationException("Save the month's amounts first.")
        requireDraft(period)
        if (version != period.version) conflict()
        val result = MessBillCalculator.calculate(loadInput(period.config, period.id, loadMenu()))
        val (imported, summary) = BalanceSheet.read(file.bytes, result.balances())
        if (imported.isNotEmpty()) jdbc.batchUpdate(
            """INSERT INTO mess_bill_adjustments (period_id, student_id, previous_dues, updated_by)
               VALUES (:p, :s, :d, :a)
               ON CONFLICT (period_id,student_id) DO UPDATE SET previous_dues = EXCLUDED.previous_dues,
               updated_by = EXCLUDED.updated_by, updated_at = now()""",
            imported.map { entry -> MapSqlParameterSource().addValue("p", period.id).addValue("s", entry.id)
                .addValue("d", entry.amount).addValue("a", actorId) }.toTypedArray()
        )
        jdbc.update("UPDATE mess_bill_periods SET updated_by=:a, updated_at=now(), version=version+1 WHERE id=:id",
            mapOf("a" to actorId, "id" to period.id))
        audit(period.id, actorId, "BALANCES_IMPORTED", mapOf("students" to imported.size,
            "skipped" to summary.skipped.size, "missing" to summary.missing.size,
            "total" to imported.sumOf { it.amount }, "fingerprint" to BalanceSheet.fingerprint(imported)))
        return getMonth(actorId, year, month).copy(balanceUpload = summary)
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
        if (!messReductionAvailable()) throw ValidationException("Cannot finalize until Mess Reduction data is available.")
        val result = MessBillCalculator.calculate(loadInput(period.config, period.id, menu))
        if (!currentUpload(period.id, result)) throw ValidationException(
            "Upload the latest outstanding balances for all billed students before finalizing."
        )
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
                .addValue("detail", json(mapOf(
                    "remarks" to l.remarks, "reductions" to l.reductions, "salaryApplies" to l.salaryApplies,
                    "stays" to l.stays, "accountActive" to l.accountActive, "unbilledTokens" to l.unbilledTokens,
                    "haltsApplied" to l.haltsApplied, "additionalAmount" to l.additionalAmount
                )))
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
        val loaded = loadStudents(ym)
        val students = loaded.students

        // Token history stays under the account that booked it; a student who left and
        // rejoined has history under both accounts, billed on their one line.
        val lineOf = loaded.accountsByLine.flatMap { (line, ids) -> ids.map { it to line } }.toMap()
        val tokenDates = HashMap<String, MutableMap<String, MutableList<LocalDate>>>()
        jdbc.query(
            "SELECT student_id, token_name, date FROM student_token_history WHERE date BETWEEN :f AND :l",
            MapSqlParameterSource().addValue("f", first).addValue("l", last),
            RowCallbackHandler { rs: ResultSet ->
                val line = lineOf[rs.getString("student_id")] ?: return@RowCallbackHandler
                val name = rs.getString("token_name")?.trim()?.takeIf { it.isNotEmpty() } ?: return@RowCallbackHandler
                tokenDates.getOrPut(line) { HashMap() }.getOrPut(name) { ArrayList() }.add(rs.getObject("date", LocalDate::class.java))
            }
        )

        val byRegister = students.filter { !it.registerNo.isNullOrBlank() }.associateBy { it.registerNo!! }
        val reductions = mutableListOf<ApprovedReduction>()
        val unmatched = mutableListOf<String>()
        var pending = 0
        val mrAvailable = messReductionAvailable()
        if (mrAvailable) {
            val currentDeduction = mrHolidayDeduction()
            // Requests record the deduction they were counted with (V72); a Mess Reduction
            // version that does not write it yet leaves it NULL, like older requests.
            val storedDeduction = if (jdbc.queryForObject(
                    "SELECT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'mr_reduction_form' AND column_name = 'holiday_deduction_days')",
                    MapSqlParameterSource(), Boolean::class.java) == true) "f.holiday_deduction_days" else "NULL::int"
            jdbc.query(
                """SELECT f.form_id, i.user_id AS linked_id, TRIM(d.register_no) AS register_no, f.leave_date, f.to_date,
                          f.arrival_date, f.total_holidays, $storedDeduction AS deduction, f.current_status
                   FROM mr_reduction_form f LEFT JOIN mr_student_details d ON d.student_id = f.student_id
                   LEFT JOIN hostel_reduction_identity i ON i.mr_student_id=d.student_id
                   WHERE f.deleted_by_student = false
                     AND f.leave_date <= :l AND COALESCE(f.to_date, f.arrival_date) >= :f""",
                MapSqlParameterSource().addValue("f", first).addValue("l", last),
                RowCallbackHandler { rs: ResultSet ->
                    val status = rs.getString("current_status")
                    when {
                        status == "Approved" -> {
                            val reg = rs.getString("register_no")
                            val linked = rs.getString("linked_id")
                            val student = if (linked == null) reg?.let { byRegister[it] }
                                else students.firstOrNull { it.studentId == (lineOf[linked] ?: linked) }
                            if (student == null) {
                                unmatched += (reg ?: "(none)")
                            } else {
                                val leave = rs.getObject("leave_date", LocalDate::class.java)
                                val toDate = rs.getObject("to_date", LocalDate::class.java)
                                val arrival = rs.getObject("arrival_date", LocalDate::class.java) ?: toDate?.plusDays(1) ?: leave
                                val stored = rs.getObject("total_holidays")?.let { (it as Number).toLong() }
                                // The deduction the request was counted with; for older requests it is
                                // worked out from the days they stored; the current setting only when
                                // neither is known.
                                val deduction = (rs.getObject("deduction") as? Number)?.toInt()
                                    ?: stored?.let { ApprovedReduction.legacyDeduction(leave, toDate, arrival, it) }
                                    ?: currentDeduction
                                reductions += ApprovedReduction(
                                    formId = rs.getLong("form_id"), studentId = student.studentId,
                                    leaveDate = leave, arrivalDate = arrival, deduction = deduction,
                                    toDate = toDate, storedDays = stored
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
            config, students, tokenDates, reductions, adjustments,
            if (mrAvailable) unmatched else emptyList(), pending, menu.map { it.name }, loaded.excluded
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

    private data class LoadedStudents(
        val students: List<BillStudent>,
        /** Line student id -> every account id of that student (more than one after a rejoin). */
        val accountsByLine: Map<String, Set<String>>,
        val excluded: List<Pair<BillStudent, String>>
    )

    /**
     * The month's residents, from their hostel stays (not from the active student
     * list): a student who left during the month, or later, is still billed for
     * the days they were in the hostel. Stays are joined by register number, so a
     * student who left and rejoined is billed once. Identity comes from the
     * current account when there is one, otherwise from the stay as it was when
     * the student left. Rooms come from the academic-period room records.
     */
    private fun loadStudents(ym: YearMonth): LoadedStudents {
        val last = ym.atEndOfMonth()
        val rooms = roomRecords.roomsForMonth(ym, LocalDate.now(ZONE))
        data class Live(val registerNo: String?, val name: String, val dept: String?, val year: Int?, val gender: String?)
        val live = jdbc.query(
            """SELECT u.id, COALESCE(u.student_number, CAST(u.register_number AS text)) AS register_no, u.name, s.dept, s.year, s.gender
               FROM students s JOIN users u ON u.id = s.user_id""",
            MapSqlParameterSource()
        ) { rs, _ ->
            rs.getString("id") to Live(
                rs.getString("register_no"), rs.getString("name") ?: "", rs.getString("dept"),
                rs.getInt("year").takeIf { !rs.wasNull() }, rs.getString("gender")
            )
        }.toMap()

        val stays = lifecycle.staysTouching(ym)
        // Every account a register number has had, so tokens booked on an earlier
        // account (before a rejoin) are still counted on that person's stay days.
        val accountsOfRegister = jdbc.query(
            "SELECT DISTINCT TRIM(register_no) AS reg, student_id FROM student_hostel_stays WHERE register_no IS NOT NULL",
            MapSqlParameterSource()
        ) { rs, _ -> rs.getString("reg") to rs.getString("student_id") }
            .groupBy({ it.first }, { it.second })
        val firstDay = ym.atDay(1)
        // A stay recorded as "resident before tracking" has no joining date. Its account
        // creation date is the only evidence: if the account was created after the first
        // day of this month, the joining date is unknown for this month and must be recorded.
        fun joinUnknown(st: Stay) = st.joinMissing ||
            (st.joinedOn == null && st.residentBeforeTracking && st.accountCreatedOn != null && st.accountCreatedOn.isAfter(firstDay))
        val groups = stays.groupBy { st ->
            (live[st.studentId]?.registerNo ?: st.registerNo)?.trim()?.takeIf { it.isNotEmpty() } ?: "id:${st.studentId}"
        }
        val students = mutableListOf<BillStudent>()
        val accounts = HashMap<String, Set<String>>()
        val excluded = mutableListOf<Pair<BillStudent, String>>()
        for ((_, group) in groups) {
            val lineStay = group.firstOrNull { it.studentId in live } ?: group.maxBy { it.id }
            val who = live[lineStay.studentId]
            val room = rooms[lineStay.studentId] ?: group.asSequence().mapNotNull { rooms[it.studentId] }.firstOrNull()
            // A stay with no joining date whose account was created after the month did not touch it.
            val counted = group.filterNot { joinUnknown(it) && it.accountCreatedOn != null && it.accountCreatedOn.isAfter(last) }
            val student = BillStudent(
                studentId = lineStay.studentId,
                registerNo = who?.registerNo ?: lineStay.registerNo,
                name = who?.name ?: lineStay.name,
                dept = who?.dept ?: lineStay.dept,
                year = who?.year ?: lineStay.year,
                gender = who?.gender ?: lineStay.gender,
                roomNumber = room?.roomNumber,
                stays = counted.map { st ->
                    StayPeriod(
                        stayId = st.id, from = st.joinedOn, to = st.endsOn,
                        admissionCategory = st.category.name, admissionLabel = st.category.label,
                        exitReason = (st.exitReason ?: st.plannedExitReason.takeIf { st.open })?.name,
                        exitLabel = (st.exitReason ?: st.plannedExitReason.takeIf { st.open })?.label,
                        joinMissing = joinUnknown(st), lastDayMissing = st.lastDayMissing,
                        accountCreatedOn = st.accountCreatedOn,
                        plannedExit = st.open && st.plannedLastDay != null
                    )
                },
                roomMovedFrom = room?.movedFrom,
                roomMovedOn = room?.movedOn,
                accountActive = who != null
            )
            when {
                counted.isEmpty() -> excluded += student to "Added on ${group.mapNotNull { it.accountCreatedOn }.minOrNull()}, after this month, without a joining date."
                who != null && (who.year ?: 0) <= 0 -> excluded += student to "Year of study is not set."
                else -> {
                    students += student
                    val reg = student.registerNo?.trim()
                    accounts[student.studentId] = group.map { it.studentId }.toSet() + (reg?.let { accountsOfRegister[it] } ?: emptyList())
                }
            }
        }
        return LoadedStudents(students, accounts, excluded)
    }

    private fun loadAdjustments(periodId: Long): Map<String, BillAdjustment> = jdbc.query(
        "SELECT student_id, previous_dues, remarks FROM mess_bill_adjustments WHERE period_id = :p",
        MapSqlParameterSource("p", periodId)
    ) { rs, _ ->
        rs.getString("student_id") to BillAdjustment(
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
        "SELECT *, finalized_summary::text AS summary_text, token_charges::text AS token_charges_text, mess_halts::text AS mess_halts_text, extra_expenses::text AS extra_expenses_text " +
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
                tokenCharges = tokenCharges(rs.getString("token_charges_text")),
                messHalts = messHalts(rs.getString("mess_halts_text")),
                extraExpenses = extraExpenses(rs.getString("extra_expenses_text")),
                additionalCharges = objectMapper.readValue(rs.getString("additional_charges"), object : TypeReference<List<AdditionalCharge>>() {})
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
                salaryAmount = l.salaryAmount, additionalAmount = l.additionalAmount, salaryApplies = l.salaryApplies,
                currentAmount = l.currentAmount, previousDues = l.previousDues, totalAmount = l.totalAmount,
                joinedOn = l.joinedOn, vacatedOn = l.vacatedOn, remarks = l.adjustment.remarks,
                reductions = l.reductionsUsed, stays = l.student.stays, accountActive = l.student.accountActive,
                unbilledTokens = l.unbilledTokens, haltsApplied = l.haltsApplied
            )
        }
        val menuByName = menu.associateBy { it.name }
        return BillMonthView(
            year = ym.year, month = ym.monthValue, monthDays = ym.lengthOfMonth(),
            status = "DRAFT", saved = period != null,
            balancesUploaded = period != null && currentUpload(period.id, result),
            revision = period?.revision ?: 0, version = period?.version,
            config = configView(config, result.lines),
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
                additionalAmount = detail.path("additionalAmount").decimalValue(),
                salaryAmount = rs.getBigDecimal("salary_amount"), salaryApplies = detail.path("salaryApplies").asBoolean(true),
                currentAmount = rs.getBigDecimal("current_amount"), previousDues = rs.getBigDecimal("previous_dues"),
                totalAmount = rs.getBigDecimal("total_amount"),
                joinedOn = rs.getObject("joined_on", LocalDate::class.java), vacatedOn = rs.getObject("vacated_on", LocalDate::class.java),
                remarks = detail.path("remarks").takeIf { !it.isNull && !it.isMissingNode }?.asText(),
                reductions = objectMapper.convertValue(detail.path("reductions"), object : TypeReference<List<ReductionUse>>() {}),
                stays = if (detail.has("stays")) objectMapper.convertValue(detail.path("stays"), object : TypeReference<List<StayPeriod>>() {}) else emptyList(),
                accountActive = detail.path("accountActive").asBoolean(true),
                unbilledTokens = detail.path("unbilledTokens").asInt(0),
                haltsApplied = if (detail.has("haltsApplied")) objectMapper.convertValue(detail.path("haltsApplied"), object : TypeReference<List<Int>>() {}) else emptyList()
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

    private fun configView(c: BillConfig, lines: List<BillLine> = emptyList()) = ConfigView(
        grocery = c.grocery, rice = c.rice, vegetables = c.vegetables, milk = c.milk, gas = c.gas,
        miscellaneous = c.miscellaneous, breadJam = c.breadJam, guestIncome = c.guestIncome,
        workersSalary = c.workersSalary, approvedDailyRate = c.approvedDailyRate, approvedSalaryRate = c.approvedSalaryRate,
        commonReductionDates = c.commonReductionDates.sorted(),
        tokenCharges = c.tokenCharges.map { TokenChargeView(it.name, it.purchase, it.approvedRate) },
        messHalts = c.messHalts.mapIndexed { i, h ->
            MessHaltView(h.from, h.to, h.reason, h.targets, h.describe(), lines.count { i in it.haltsApplied })
        },
        extraExpenses = c.extraExpenses, additionalCharges = c.additionalCharges
    )

    private fun rateView(r: RateFigure) = RateView(r.amount, r.divisor, r.calculated, r.suggested, r.approved)

    // ── Validation and helpers ───────────────────────────────────────────

    private fun validateConfig(ym: YearMonth, req: BillConfigRequest, savedExtras: List<ExtraExpense>, savedCharges: List<AdditionalCharge>): BillConfig {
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
        val halts = validateHalts(ym, req.messHalts.orEmpty())
        val perStudentCharges = req.additionalCharges?.let { list ->
            if (list.size > 20) throw ValidationException("Add at most 20 additional charges.")
            val items = list.map { item ->
                val label = item.label.trim()
                val dept = item.dept?.trim()?.uppercase()
                if (label.length !in 1..60) throw ValidationException("Enter a charge name of up to 60 characters.")
                if (dept != null && dept.length !in 1..50) throw ValidationException("Choose a valid department.")
                if (item.year != null && item.year !in 1..4) throw ValidationException("Choose a year from 1 to 4.")
                if (item.amount.signum() <= 0 || item.amount.scale() > 2 || item.amount > BigDecimal("9999999"))
                    throw ValidationException("Enter a positive charge up to 9999999 with at most two decimal places.")
                item.copy(label = label, dept = dept, amount = item.amount.setScale(2))
            }
            items.forEachIndexed { i, a ->
                if (items.take(i).any { b -> a.label.equals(b.label, true) &&
                        (a.dept == null || b.dept == null || a.dept == b.dept) &&
                        (a.year == null || b.year == null || a.year == b.year) })
                    throw ValidationException("The groups for the same charge overlap. Check the department and year.")
            }
            items
        } ?: savedCharges
        val extras = req.extraExpenses?.let { list ->
            if (list.size > MAX_EXTRA_EXPENSES) throw ValidationException("At most $MAX_EXTRA_EXPENSES extra expense items can be added.")
            list.map { e ->
                val label = e.label?.trim()?.replace(Regex("\\s+"), " ").orEmpty()
                if (label.isEmpty()) throw ValidationException("An extra expense item has no name.")
                if (label.length > 40) throw ValidationException("Extra expense name \"${label.take(40)}...\" is too long (40 characters at most).")
                if (label.lowercase() in STANDARD_EXPENSES) throw ValidationException("\"$label\" is already a standard expense. Enter it there.")
                ExtraExpense(label, amount(e.amount, label) ?: throw ValidationException("Enter the amount for \"$label\"."))
            }.also { items ->
                val twice = items.groupBy { it.label.lowercase() }.filterValues { it.size > 1 }.keys
                if (twice.isNotEmpty()) throw ValidationException("Extra expense \"${twice.first()}\" is listed twice.")
            }
        } ?: savedExtras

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
            messHalts = halts,
            extraExpenses = extras, additionalCharges = perStudentCharges,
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
            "commonReductionDates" to { c -> c.commonReductionDates.sorted().map { it.toString() } },
            "messHalts" to { c -> c.messHalts.map { h -> "${h.from} to ${h.to}, ${h.describe()}: ${h.reason}" } },
            "additionalCharges" to { c -> c.additionalCharges.map { "${it.label} (${HaltTarget(dept = it.dept, year = it.year).describe()}): ${it.amount.toPlainString()}" } },
            "extraExpenses" to { c -> c.extraExpenses.map { "${it.label}: ${it.amount.toPlainString()}" } }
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

    private fun adjustmentMap(a: BillAdjustment) = mapOf("previousDues" to a.previousDues, "remarks" to a.remarks)

    /**
     * Students whose bill would be different if the finalized month were
     * calculated again from today's records: added, gone, or with other days,
     * tokens or totals.
     */
    private fun compareLines(finalized: List<LineView>, live: List<LineView>): List<LineChangeView> {
        // One line per person: a rejoin gives a new account, so match on the register number.
        fun key(l: LineView) = l.registerNo?.trim()?.takeIf { it.isNotEmpty() } ?: "id:${l.studentId}"
        val before = finalized.associateBy(::key)
        val now = live.associateBy(::key)
        fun tokens(l: LineView) = l.tokens.filter { it.count > 0 }.associate { it.name to it.count }
        return (before.keys + now.keys).mapNotNull { id ->
            val b = before[id]
            val n = now[id]
            val changes = when {
                b == null -> listOf("not in the finalized bill")
                n == null -> listOf("no longer billed for this month")
                else -> listOfNotNull(
                    if (b.messDays != n.messDays) "mess days ${b.messDays} to ${n.messDays}" else null,
                    if (b.commonDays != n.commonDays) "common reduction ${b.commonDays} to ${n.commonDays}" else null,
                    if (b.admissionDays != n.admissionDays) "admission reduction ${b.admissionDays} to ${n.admissionDays}" else null,
                    if (b.reductionDays != n.reductionDays) "individual reduction ${b.reductionDays} to ${n.reductionDays}" else null,
                    if (tokens(b) != tokens(n)) "tokens ${tokens(b)} to ${tokens(n)}" else null,
                    if (b.totalAmount.compareTo(n.totalAmount) != 0) "total ${b.totalAmount.toPlainString()} to ${n.totalAmount.toPlainString()}" else null
                )
            }
            if (changes.isEmpty()) null
            else LineChangeView((n ?: b)!!.studentId, (n ?: b)!!.registerNo, (n ?: b)!!.name, changes, b?.totalAmount, n?.totalAmount)
        }.sortedBy { it.name.uppercase() }
    }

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

    private fun messHalts(jsonText: String?): List<MessHalt> =
        if (jsonText.isNullOrBlank()) emptyList() else objectMapper.readValue(jsonText, object : TypeReference<List<MessHalt>>() {})

    private fun extraExpenses(jsonText: String?): List<ExtraExpense> =
        if (jsonText.isNullOrBlank()) emptyList() else objectMapper.readValue(jsonText, object : TypeReference<List<ExtraExpense>>() {})

    /**
     * Mess halts: inside the month, with a reason, and aimed at groups that exist.
     * Departments are checked against the departments table, years against 1 to 5,
     * hostels against the two hostels.
     */
    private fun validateHalts(ym: YearMonth, reqs: List<MessHaltRequest>): List<MessHalt> {
        if (reqs.size > 50) throw ValidationException("Too many mess halts in one month.")
        val departments = jdbc.query("SELECT UPPER(code) FROM departments", MapSqlParameterSource()) { rs, _ -> rs.getString(1) }.toSet()
        val halts = reqs.mapIndexed { i, r ->
            val n = i + 1
            val from = parseDate(r.from ?: "", "Mess halt $n start")
            val to = parseDate(r.to ?: "", "Mess halt $n end")
            if (to.isBefore(from)) throw ValidationException("Mess halt $n ends before it starts.")
            if (YearMonth.from(from) != ym || YearMonth.from(to) != ym) {
                throw ValidationException("Mess halt $n ($from to $to) must be inside $ym. Enter a halt that crosses months in each month.")
            }
            val reason = r.reason?.trim().orEmpty()
            if (reason.length < 3) throw ValidationException("Give a reason for mess halt $n, for example the holiday or event.")
            if (reason.length > 200) throw ValidationException("The reason for mess halt $n is too long (200 characters at most).")
            val raw = r.targets.orEmpty()
            if (raw.size > 100) throw ValidationException("Mess halt $n has too many groups.")
            val targets = raw.map { t ->
                val hostel = t.hostel?.trim()?.uppercase()?.ifEmpty { null }
                if (hostel != null && Hostel.entries.none { it.name == hostel }) throw ValidationException("Mess halt $n: unknown hostel \"${t.hostel}\".")
                val dept = t.dept?.trim()?.uppercase()?.ifEmpty { null }
                if (dept != null && dept !in departments) throw ValidationException("Mess halt $n: unknown department \"${t.dept}\".")
                if (t.year != null && t.year !in 1..5) throw ValidationException("Mess halt $n: year must be 1 to 5.")
                HaltTarget(hostel, dept, t.year)
            }.distinct()
            // No group, or a group with nothing chosen, is every student.
            MessHalt(from, to, reason, if (targets.isEmpty() || targets.any { it == HaltTarget() }) listOf(HaltTarget()) else targets)
        }
        if (halts.size != halts.distinct().size) throw ValidationException("A mess halt is listed twice.")
        return halts
    }

    private fun tokenCharges(jsonText: String?): List<TokenCharge> =
        if (jsonText.isNullOrBlank()) emptyList() else objectMapper.readValue(jsonText, object : TypeReference<List<TokenCharge>>() {})

    private fun json(value: Any?): String = objectMapper.writeValueAsString(value)

    private fun conflict(): Nothing =
        throw ObjectOptimisticLockingFailureException("Mess bill changed by another request", null)


    companion object {
        /** Without these a report would show amounts that are not real. */
        const val MAX_EXTRA_EXPENSES = 20
        /** Names of the fixed expense fields; an extra item may not repeat one. */
        val STANDARD_EXPENSES = setOf("grocery", "rice", "vegetables", "milk", "gas", "miscellaneous", "bread and jam", "bread & jam", "bread jam")
        val REPORT_BLOCKERS = setOf("AMOUNT_MISSING", "RATE_NOT_APPROVED", "RATE_NEGATIVE", "NO_HOSTEL")
    }
}
