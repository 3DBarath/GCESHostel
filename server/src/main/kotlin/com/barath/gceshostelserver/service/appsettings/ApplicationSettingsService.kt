package com.barath.gceshostelserver.service.appsettings

import com.barath.common.exception.PermissionDeniedException
import com.barath.common.exception.ResourceNotFoundException
import com.barath.common.exception.ValidationException
import com.barath.gceshostelserver.repository.UserRepository
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.OffsetDateTime

/**
 * Settings of Mess Reduction and Outpass, managed from GCES Office.
 *
 * There is one copy of each value: the table the application itself reads
 * (mr_system_settings, op_settings). Both applications only read them; this
 * service is the only writer and records every change in app_settings_audit.
 * Values already used by a request (for example the reduced days stored on a
 * mess reduction form, or a finalized mess bill) are never rewritten.
 */
@Service
class ApplicationSettingsService(
    private val jdbc: NamedParameterJdbcTemplate,
    private val userRepository: UserRepository
) {

    enum class App(val label: String, val table: String, val keyColumn: String, val valueColumn: String) {
        MESS_REDUCTION("Mess Reduction", "mr_system_settings", "setting_key", "setting_value"),
        OUTPASS("Outpass", "op_settings", "key", "value")
    }

    enum class Kind { NUMBER, TIME }

    data class Definition(
        val app: App,
        val key: String,
        val label: String,
        val description: String,
        val effect: String,
        val kind: Kind,
        val unit: String?,
        val min: Int?,
        val max: Int?,
        val default: String
    )

    data class SettingView(
        val app: String,
        val appLabel: String,
        val key: String,
        val label: String,
        val description: String,
        val effect: String,
        val kind: String,
        val unit: String?,
        val min: Int?,
        val max: Int?,
        val defaultValue: String,
        val value: String?,
        val available: Boolean,
        val lastChangedBy: String?,
        val lastChangedByName: String?,
        val lastChangedAt: OffsetDateTime?,
        val lastReason: String?
    )

    data class AutoAcceptView(
        val username: String?, val role: String?, val department: String?, val year: String?,
        val enabled: Boolean, val fromDate: String?, val toDate: String?, val reason: String?
    )

    data class SettingsOverview(
        val settings: List<SettingView>,
        val autoAccept: List<AutoAcceptView>,
        val messReductionRequests: Map<String, Int>
    )

    data class ChangeRequest(val value: String?, val reason: String?, val expectedValue: String? = null)

    data class AuditView(
        val app: String, val key: String, val label: String?, val oldValue: String?, val newValue: String,
        val actorId: String, val actorName: String?, val reason: String, val at: OffsetDateTime
    )

    private val definitions: List<Definition> = listOf(
        Definition(
            App.MESS_REDUCTION, "HOLIDAY_DEDUCTION_DAYS", "Days deducted from each leave",
            "The leaving day and the arrival day are always billed. Of the days in between, this many are not reduced; the rest are reduced, starting the day after leaving. A request needs more days in between than this.",
            "Applies to requests submitted or resubmitted after the change. Requests already submitted, pending or approved, keep the deduction they were counted with, and finalized mess bills do not change.",
            Kind.NUMBER, "days", 0, 15, "3"
        ),
        Definition(
            App.MESS_REDUCTION, "DAILY_SUBMISSION_LIMIT", "Requests per student per day",
            "How many mess reduction requests a student can submit in one day. Extra requests granted by the administration are added for that day.",
            "Applies from the next submission. Requests already submitted are not affected.",
            Kind.NUMBER, "requests", 1, 10, "3"
        ),
        Definition(
            App.MESS_REDUCTION, "REMINDER_BEFORE_ARRIVAL_DAYS", "Reminder before arrival",
            "How many days before a student returns the wardens are reminded.",
            "Applies to reminders sent after the change.",
            Kind.NUMBER, "days", 1, 30, "3"
        ),
        Definition(
            App.OUTPASS, "MAX_RETURN_DAYS", "Longest outpass",
            "The return date must be within this many days of the out date.",
            "Applies to outpasses requested after the change. Outpasses already requested or approved keep their dates.",
            Kind.NUMBER, "days", 1, 30, "7"
        ),
        Definition(
            App.OUTPASS, "RETURN_EARLIEST_TIME", "Earliest return time",
            "The expected return time cannot be earlier than this.",
            "Applies to outpasses requested after the change.",
            Kind.TIME, null, null, null, "05:00"
        ),
        Definition(
            App.OUTPASS, "RETURN_LATEST_TIME", "Latest return time",
            "The expected return time cannot be later than this.",
            "Applies to outpasses requested after the change.",
            Kind.TIME, null, null, null, "18:30"
        ),
        Definition(
            App.OUTPASS, "REQUEST_COOLDOWN_SECONDS", "Wait between requests",
            "How long a student must wait after one outpass request before submitting another. 0 turns the wait off.",
            "Applies immediately to new requests.",
            Kind.NUMBER, "seconds", 0, 3600, "60"
        ),
        Definition(
            App.OUTPASS, "PARENT_CALL_ATTEMPTS", "Calls to a parent before escalation",
            "Unanswered automated calls to a parent before the request is passed to the controller.",
            "Applies to calls made after the change, including requests already waiting for a parent.",
            Kind.NUMBER, "calls", 1, 10, "3"
        ),
        Definition(
            App.OUTPASS, "OUT_EARLIEST_TIME", "Earliest out time",
            "A student cannot ask to leave earlier than this, for any outpass type.",
            "Applies to outpasses requested after the change. Outpasses already requested or approved keep their times.",
            Kind.TIME, null, null, null, "06:00"
        ),
        Definition(
            App.OUTPASS, "OUT_LATEST_TIME", "Latest out time",
            "A student cannot ask to leave later than this, for any outpass type.",
            "Applies to outpasses requested after the change. Outpasses already requested or approved keep their times.",
            Kind.TIME, null, null, null, "18:00"
        ),
        Definition(
            App.OUTPASS, "OUTING_DURATION_HOURS", "Length of an outing",
            "An outing (Saturday or Sunday) returns this many hours after the out time, on the same day.",
            "Applies to outings requested after the change.",
            Kind.NUMBER, "hours", 1, 12, "5"
        ),
        Definition(
            App.OUTPASS, "OUTING_RETURN_LATEST_TIME", "Latest outing return time",
            "An outing must be back by this time, so the latest out time for an outing is this time minus its length.",
            "Applies to outings requested after the change.",
            Kind.TIME, null, null, null, "18:00"
        ),
        Definition(
            App.OUTPASS, "OUTING_MIN_YEAR", "First year allowed an outing",
            "Students in this study year and later years can ask for an outing. 4 means final-year students only.",
            "Applies to outings requested after the change.",
            Kind.NUMBER, null, 1, 4, "4"
        )
    )

    /** Time settings that bound one window: the first must be before the second. */
    private val timeWindows = listOf(
        "RETURN_EARLIEST_TIME" to "RETURN_LATEST_TIME",
        "OUT_EARLIEST_TIME" to "OUT_LATEST_TIME"
    )

    @Transactional(readOnly = true)
    fun overview(actorId: String): SettingsOverview {
        requireOffice(actorId)
        val last = latestChanges()
        val names = HashMap<String, String?>()
        val settings = definitions.map { d ->
            val current = read(d)
            val change = last[d.app.name to d.key]
            val by = change?.actorId
            SettingView(
                app = d.app.name, appLabel = d.app.label, key = d.key, label = d.label, description = d.description,
                effect = d.effect, kind = d.kind.name, unit = d.unit, min = d.min, max = d.max, defaultValue = d.default,
                value = current.value, available = current.available,
                lastChangedBy = by, lastChangedByName = by?.let { id -> names.getOrPut(id) { nameOf(id) } },
                lastChangedAt = change?.at, lastReason = change?.reason
            )
        }
        return SettingsOverview(settings, autoAccept(), requestCounts())
    }

    @Transactional
    fun change(actorId: String, app: String, key: String, req: ChangeRequest): SettingView {
        requireOffice(actorId)
        val d = definitions.firstOrNull { it.app.name == app.uppercase() && it.key == key.uppercase() }
            ?: throw ResourceNotFoundException("Setting", "$app/$key")
        val reason = req.reason?.trim().orEmpty()
        if (reason.length < 10) throw ValidationException("Give a reason of at least 10 characters for the change.")
        if (reason.length > 500) throw ValidationException("The reason can be at most 500 characters.")
        val value = normalize(d, req.value)

        val current = read(d, forUpdate = true)
        if (!current.available) {
            throw ValidationException("${d.app.label} has not created its settings table yet. Start the ${d.app.label} service once, then try again.")
        }
        if (req.expectedValue != null && req.expectedValue.trim() != (current.value ?: d.default)) {
            throw ValidationException("${d.label} was changed by someone else to ${current.value}. Reload and try again.")
        }
        if (value == (current.value ?: d.default) && current.value != null) {
            return overview(actorId).settings.first { it.app == d.app.name && it.key == d.key }
        }
        crossCheck(d, value)

        val p = MapSqlParameterSource().addValue("k", d.key).addValue("v", value)
        val updated = if (d.app == App.OUTPASS) {
            jdbc.update(
                """INSERT INTO op_settings ("key", "value", updated_at, updated_by) VALUES (:k, :v, NOW(), :a)
                   ON CONFLICT ("key") DO UPDATE SET "value" = EXCLUDED."value", updated_at = NOW(), updated_by = EXCLUDED.updated_by""",
                p.addValue("a", actorId)
            )
        } else {
            jdbc.update(
                """INSERT INTO mr_system_settings (setting_key, setting_value) VALUES (:k, :v)
                   ON CONFLICT (setting_key) DO UPDATE SET setting_value = EXCLUDED.setting_value""",
                p
            )
        }
        check(updated == 1) { "Setting ${d.key} was not saved" }
        jdbc.update(
            """INSERT INTO app_settings_audit (app, setting_key, old_value, new_value, actor_id, reason)
               VALUES (:app, :k, :o, :n, :a, :r)""",
            MapSqlParameterSource().addValue("app", d.app.name).addValue("k", d.key).addValue("o", current.value)
                .addValue("n", value).addValue("a", actorId).addValue("r", reason)
        )
        return overview(actorId).settings.first { it.app == d.app.name && it.key == d.key }
    }

    @Transactional(readOnly = true)
    fun history(actorId: String, limit: Int): List<AuditView> {
        requireOffice(actorId)
        val labels = definitions.associate { (it.app.name to it.key) to it.label }
        val rows = jdbc.query(
            """SELECT app, setting_key, old_value, new_value, actor_id, reason, created_at
               FROM app_settings_audit ORDER BY created_at DESC, id DESC LIMIT :n""",
            MapSqlParameterSource("n", limit.coerceIn(1, 500))
        ) { rs, _ ->
            AuditView(
                app = rs.getString("app"), key = rs.getString("setting_key"),
                label = labels[rs.getString("app") to rs.getString("setting_key")],
                oldValue = rs.getString("old_value"), newValue = rs.getString("new_value"),
                actorId = rs.getString("actor_id"), actorName = null, reason = rs.getString("reason"),
                at = rs.getObject("created_at", OffsetDateTime::class.java)
            )
        }
        val names = rows.map { it.actorId }.distinct().associateWith { nameOf(it) }
        return rows.map { it.copy(actorName = names[it.actorId]) }
    }

    // ── Internals ────────────────────────────────────────────────────────

    private data class Current(val value: String?, val available: Boolean)
    private data class LastChange(val actorId: String, val at: OffsetDateTime, val reason: String)

    /** Each application creates its own table; it may not exist yet on a fresh database. */
    private fun tableExists(table: String): Boolean =
        jdbc.queryForObject("SELECT to_regclass(:t) IS NOT NULL", MapSqlParameterSource("t", "public.$table"), Boolean::class.java) == true

    private fun read(d: Definition, forUpdate: Boolean = false): Current {
        if (!tableExists(d.app.table)) return Current(null, false)
        val rows = jdbc.queryForList(
            "SELECT \"${d.app.valueColumn}\" AS v FROM ${d.app.table} WHERE \"${d.app.keyColumn}\" = :k" + if (forUpdate) " FOR UPDATE" else "",
            MapSqlParameterSource("k", d.key), String::class.java
        )
        return Current(rows.firstOrNull(), true)
    }

    private fun normalize(d: Definition, raw: String?): String {
        val v = raw?.trim().orEmpty()
        return when (d.kind) {
            Kind.NUMBER -> {
                val n = v.toIntOrNull() ?: throw ValidationException("${d.label} must be a whole number.")
                if ((d.min != null && n < d.min) || (d.max != null && n > d.max)) {
                    throw ValidationException("${d.label} must be between ${d.min} and ${d.max}${d.unit?.let { " $it" } ?: ""}.")
                }
                n.toString()
            }
            Kind.TIME -> {
                if (!Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(v)) throw ValidationException("${d.label} must be a time such as 18:30.")
                v
            }
        }
    }

    private fun crossCheck(d: Definition, value: String) {
        if (d.app != App.OUTPASS) return
        val window = timeWindows.firstOrNull { d.key == it.first || d.key == it.second }
        if (window != null) {
            val otherKey = if (d.key == window.first) window.second else window.first
            val other = definitions.first { it.app == App.OUTPASS && it.key == otherKey }
            val otherValue = read(other).value ?: other.default
            val (earliest, latest) = if (d.key == window.first) value to otherValue else otherValue to value
            if (earliest >= latest) {
                val first = definitions.first { it.key == window.first }.label.lowercase()
                val second = definitions.first { it.key == window.second }.label.lowercase()
                throw ValidationException("The $first must be before the $second ($earliest is not before $latest).")
            }
        }
        // An outing must fit between the earliest out time and its latest return time.
        if (d.key in setOf("OUTING_DURATION_HOURS", "OUTING_RETURN_LATEST_TIME", "OUT_EARLIEST_TIME")) {
            fun current(key: String) = if (key == d.key) value else definitions.first { it.key == key }.let { read(it).value ?: it.default }
            val hours = current("OUTING_DURATION_HOURS").toInt()
            val earliestOut = minutes(current("OUT_EARLIEST_TIME"))
            val latestBack = minutes(current("OUTING_RETURN_LATEST_TIME"))
            if (earliestOut + hours * 60 > latestBack) {
                throw ValidationException("An outing of $hours hours starting at the earliest out time ${current("OUT_EARLIEST_TIME")} would end after the latest outing return time ${current("OUTING_RETURN_LATEST_TIME")}. No outing could be requested.")
            }
        }
    }

    private fun minutes(hhmm: String): Int = hhmm.split(":").let { it[0].toInt() * 60 + it[1].toInt() }

    private fun latestChanges(): Map<Pair<String, String>, LastChange> = jdbc.query(
        """SELECT DISTINCT ON (app, setting_key) app, setting_key, actor_id, created_at, reason
           FROM app_settings_audit ORDER BY app, setting_key, created_at DESC, id DESC""",
        MapSqlParameterSource()
    ) { rs, _ ->
        (rs.getString("app") to rs.getString("setting_key")) to
            LastChange(rs.getString("actor_id"), rs.getObject("created_at", OffsetDateTime::class.java), rs.getString("reason"))
    }.toMap()

    private fun autoAccept(): List<AutoAcceptView> = if (!tableExists("mr_auto_accept_settings")) emptyList() else
        jdbc.query(
            """SELECT username, role, department, year, enabled, from_date::text AS f, to_date::text AS t, reason
               FROM mr_auto_accept_settings ORDER BY enabled DESC, role, username""",
            MapSqlParameterSource()
        ) { rs, _ ->
            AutoAcceptView(
                rs.getString("username"), rs.getString("role"), rs.getString("department"), rs.getString("year"),
                rs.getBoolean("enabled"), rs.getString("f"), rs.getString("t"), rs.getString("reason")
            )
        }

    private fun requestCounts(): Map<String, Int> = if (!tableExists("mr_reduction_form")) emptyMap() else
        jdbc.query(
            """SELECT CASE WHEN current_status LIKE 'Pending%' THEN 'pending'
                           WHEN current_status = 'Approved' THEN 'approved' ELSE 'other' END AS s, COUNT(*)::int AS n
               FROM mr_reduction_form WHERE deleted_by_student = false AND archived_at IS NULL GROUP BY 1""",
            MapSqlParameterSource()
        ) { rs, _ -> rs.getString("s") to rs.getInt("n") }.toMap()

    private fun nameOf(id: String): String? = userRepository.findById(id).map { it.name }.orElse(null)

    private fun requireOffice(actorId: String) {
        val user = userRepository.findById(actorId).orElseThrow { PermissionDeniedException("Unknown user") }
        if (user.role !in OFFICE_ROLES || !user.isEnabled) throw PermissionDeniedException("Only the hostel office can manage application settings.")
    }

    companion object {
        private val OFFICE_ROLES = setOf("STAFF_ADMIN", "DEV_ADMIN")
    }
}
