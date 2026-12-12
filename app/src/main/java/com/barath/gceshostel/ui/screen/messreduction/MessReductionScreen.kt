package com.barath.gceshostel.ui.screen.messreduction

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.data.model.messreduction.MrDetailDto
import com.barath.gceshostel.data.model.messreduction.MrFormDto
import com.barath.gceshostel.data.model.messreduction.MrOverviewDto
import com.barath.gceshostel.ui.components.HostelSegmentedTabBar
import com.barath.gceshostel.ui.components.HostelSegmentedTabItem
import com.barath.gceshostel.ui.components.HostelSubScreenScaffold
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)
private val SHORT_DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val STAMP = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)

private fun day(iso: String?) = iso?.let { runCatching { LocalDate.parse(it).format(DAY) }.getOrNull() } ?: "-"
private fun shortDay(iso: String?) = iso?.let { runCatching { LocalDate.parse(it).format(SHORT_DAY) }.getOrNull() } ?: "-"
private fun time(iso: String?) = iso?.let { runCatching { LocalTime.parse(it).format(TIME) }.getOrNull() }
private fun stamp(iso: String?) = iso?.let { runCatching { LocalDateTime.parse(it.take(19)).format(STAMP) }.getOrNull() }

/** "position (Name, STAFFID)" from Mess Reduction, shown as the person's name. */
private fun personName(actor: String?): String? {
    if (actor.isNullOrBlank()) return null
    val inside = actor.substringAfter("(", "").substringBefore(")", "")
    return inside.substringBefore(",").trim().ifEmpty { if (actor.startsWith("SYSTEM")) "Automatic" else actor }
}

private enum class Tone { WAITING, INFO, DONE, REFUSED }

private data class StatusMeta(val label: String, val tone: Tone)

private fun statusMeta(status: String, f: MrFormDto? = null): StatusMeta = when (status) {
    "PendingDeputyWarden" -> StatusMeta("With deputy warden", Tone.WAITING)
    "PendingWarden" -> StatusMeta("With warden", Tone.WAITING)
    "PendingOffice" -> if (f?.officeVerified == true) StatusMeta("Verified at office", Tone.INFO) else StatusMeta("Visit hostel office", Tone.WAITING)
    "Approved" -> StatusMeta("Approved", Tone.DONE)
    "RejectedDeputyWarden" -> StatusMeta("Rejected by deputy warden", Tone.REFUSED)
    "RejectedWarden" -> StatusMeta("Rejected by warden", Tone.REFUSED)
    "RejectedOffice" -> StatusMeta("Rejected by hostel office", Tone.REFUSED)
    else -> StatusMeta(status.ifBlank { "Unknown" }, Tone.INFO)
}

@Composable
private fun toneColors(tone: Tone): Pair<Color, Color> {
    val t = LocalHostelTokens.current
    return when (tone) {
        Tone.WAITING -> t.warningBg to t.warningInk
        Tone.INFO -> t.brandContainerActive to t.onBrandContainerActive
        Tone.DONE -> t.successBg to t.successInk
        Tone.REFUSED -> t.errorSoftBg to t.errorSoftInk
    }
}

@Composable
private fun StatusChip(status: String, form: MrFormDto? = null) {
    val meta = statusMeta(status, form)
    val (bg, ink) = toneColors(meta.tone)
    Surface(shape = ShapePill, color = bg) {
        Text(meta.label, color = ink, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

/**
 * Mess Reduction for students, inside the GCES Hostel app: the current request and its
 * approval progress, a new request, and the history. Staff keep the web workspace.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessReductionScreen(
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: MessReductionViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tokens = LocalHostelTokens.current

    LaunchedEffect(state.message) {
        state.message?.let { onShowToast(it); viewModel.consumeMessage() }
    }

    HostelSubScreenScaffold(
        title = "Mess Reduction",
        subtitle = "Apply and follow your requests",
        onNavBack = onNavigateBack,
        modifier = Modifier.testTag("mess_reduction_screen")
    ) { padding ->
        val overview = state.overview
        when {
            state.loading && overview == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = tokens.brandPrimary)
            }
            overview == null -> ErrorPanel(state.loadError ?: "Mess Reduction could not be loaded.", Modifier.padding(padding), onRetry = { viewModel.load() })
            overview.onboardingRequired -> SetupPanel(state, Modifier.padding(padding), viewModel::completeProfile)
            else -> Column(Modifier.fillMaxSize().padding(padding)) {
                HostelSegmentedTabBar(
                    tabs = listOf(
                        HostelSegmentedTabItem("Status", Icons.Rounded.Schedule, "mr_tab_status"),
                        HostelSegmentedTabItem("Apply", Icons.Rounded.AddCircleOutline, "mr_tab_apply"),
                        HostelSegmentedTabItem("History", Icons.Rounded.History, "mr_tab_history")
                    ),
                    selectedIndex = state.tab.ordinal,
                    onTabSelected = { viewModel.selectTab(MrTab.entries[it]) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = { viewModel.load(refresh = true) }, modifier = Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (state.tab) {
                            MrTab.STATUS -> StatusTab(state, overview, viewModel)
                            MrTab.APPLY -> ApplyTab(state, overview, viewModel)
                            MrTab.HISTORY -> HistoryTab(state, viewModel)
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    if (state.detailFormId != null) {
        val form = state.forms.firstOrNull { it.formId == state.detailFormId }
        DetailSheet(state, form, viewModel)
    }
}

// ── Status ──────────────────────────────────────────────────────────────

@Composable
private fun StatusTab(state: MrUiState, o: MrOverviewDto, vm: MessReductionViewModel) {
    val current = state.current
    if (current == null) {
        Card(icon = Icons.Rounded.Info, title = "No request in progress") {
            Text("When you will be away from the hostel for more than ${o.holidayDeductionDays} days, apply here before you leave.",
                style = MaterialTheme.typography.bodyMedium, color = LocalHostelTokens.current.bodyInk)
            Spacer(Modifier.height(12.dp))
            Button(onClick = vm::startNew, enabled = state.blocker == null, modifier = Modifier.testTag("mr_new_request")) { Text("Apply for mess reduction") }
        }
    } else {
        CurrentRequestCard(current, state, vm)
    }
    LimitsCard(state, o, vm)
}

@Composable
private fun CurrentRequestCard(f: MrFormDto, state: MrUiState, vm: MessReductionViewModel) {
    val tokens = LocalHostelTokens.current
    val rejected = f.currentStatus.startsWith("Rejected")
    val headline = when {
        f.currentStatus == "Approved" -> "Your mess reduction is approved"
        rejected -> statusMeta(f.currentStatus).label
        f.currentStatus == "PendingOffice" -> if (f.officeVerified) "Verified at the hostel office" else "Visit the hostel office"
        else -> "${statusMeta(f.currentStatus).label} for review"
    }
    Card(title = headline, trailing = { StatusChip(f.currentStatus, f) }, tag = "mr_current_request") {
        LeaveSummary(f)
        Spacer(Modifier.height(12.dp))
        Stepper(f)
        when {
            f.currentStatus == "PendingOffice" && !f.officeVerified -> Notice(Tone.WAITING,
                "Go to the hostel office in person with your latest mess bill payment receipt. The office gives its final approval only after checking it.")
            f.currentStatus == "PendingOffice" -> Notice(Tone.INFO, "The hostel office has checked your visit and receipt. Your request is waiting for its final approval.")
            f.currentStatus == "Approved" -> Notice(Tone.DONE, "Your mess reduction is confirmed. These days are not charged in your mess bill.")
            rejected -> Notice(Tone.REFUSED, "Reason: " + (f.rejectReason?.takeIf { it.isNotBlank() } ?: "No reason was recorded."))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (rejected) {
                Button(onClick = { vm.startResubmit(f) }, modifier = Modifier.weight(1f).testTag("mr_resubmit")) { Text("Edit and resend") }
            }
            OutlinedButton(onClick = { vm.openDetail(f.formId) }, modifier = Modifier.weight(1f).testTag("mr_open_detail")) { Text("Details") }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp), color = tokens.brandPrimary)
    }
}

@Composable
private fun LeaveSummary(f: MrFormDto) {
    val tokens = LocalHostelTokens.current
    Surface(shape = ShapeInnerSlot, color = tokens.tonalWellFill, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Leaves", style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
                Text(day(f.leaveDate), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.headingInk)
                time(f.leaveTime)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = tokens.bodyInk) }
            }
            Column(Modifier.weight(1f)) {
                Text("Returns", style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
                Text(day(f.arrivalDate), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.headingInk)
                time(f.arrivalTime)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = tokens.bodyInk) }
            }
        }
    }
    f.totalHolidays?.let {
        Text("Reduction days counted: $it", style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Submitted, deputy warden, warden, hostel office: done, current, refused or still to come. */
@Composable
private fun Stepper(f: MrFormDto) {
    val tokens = LocalHostelTokens.current
    val order = listOf("Submitted", "Deputy warden", "Warden", "Hostel office")
    val reached = when (f.currentStatus) {
        "PendingDeputyWarden", "RejectedDeputyWarden" -> 1
        "PendingWarden", "RejectedWarden" -> 2
        "PendingOffice", "RejectedOffice" -> 3
        "Approved" -> 4
        else -> 0
    }
    val refused = f.currentStatus.startsWith("Rejected")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        order.forEachIndexed { i, label ->
            val done = i < reached || (i == 3 && f.currentStatus == "Approved")
            val isCurrent = i == reached && !done
            val color = when {
                refused && i == reached -> tokens.errorSoftInk
                done -> tokens.successInk
                isCurrent -> tokens.warningInk
                else -> tokens.subtitleInk.copy(alpha = 0.6f)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Box(Modifier.size(12.dp).background(color, CircleShape))
                Text(label, style = MaterialTheme.typography.labelSmall, color = color, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun LimitsCard(state: MrUiState, o: MrOverviewDto, vm: MessReductionViewModel) {
    val tokens = LocalHostelTokens.current
    var askExtra by remember { mutableStateOf(false) }
    Card(title = "Today's submissions") {
        Text("${o.limits.dailyCount} of ${o.limits.totalAllowed} used", style = MaterialTheme.typography.titleMedium, color = tokens.headingInk)
        val latest = o.extraRequests.maxByOrNull { it.id }
        latest?.let {
            val text = when (it.status) {
                "APPROVED" -> "An extra submission was granted" + (if (it.used) " and used." else ".")
                "REJECTED" -> "Your request for an extra submission was declined."
                else -> "Your request for an extra submission is with the hostel office."
            }
            Text(text, style = MaterialTheme.typography.bodySmall, color = tokens.bodyInk, modifier = Modifier.padding(top = 4.dp))
        }
        if (o.limits.limitReached && !state.pendingExtra) {
            TextButton(onClick = { askExtra = true }, modifier = Modifier.testTag("mr_extra_request")) { Text("Ask for one more submission") }
        }
    }
    if (askExtra) {
        var reason by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askExtra = false },
            title = { Text("Ask for one more submission") },
            text = {
                OutlinedTextField(value = reason, onValueChange = { reason = it.take(300) }, label = { Text("Reason") },
                    supportingText = { Text("${reason.length}/300") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = { TextButton(enabled = reason.isNotBlank() && !state.busy, onClick = { vm.requestExtra(reason) { ok -> if (ok) askExtra = false } }) { Text("Send") } },
            dismissButton = { TextButton(onClick = { askExtra = false }) { Text("Cancel") } }
        )
    }
}

// ── Apply ───────────────────────────────────────────────────────────────

@Composable
private fun ApplyTab(state: MrUiState, o: MrOverviewDto, vm: MessReductionViewModel) {
    val tokens = LocalHostelTokens.current
    val f = state.form
    val resubmitting = f.editingFormId != null
    if (!resubmitting && state.blocker != null) {
        Notice(Tone.INFO, state.blocker!!)
        return
    }
    var pick by remember { mutableStateOf<String?>(null) }
    Card(title = if (resubmitting) "Correct and send again" else "New request") {
        Text("Apply before you leave. Leave days, both ends included, minus ${o.holidayDeductionDays} are reduced; the leave must be longer than ${o.holidayDeductionDays} days.",
            style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            YearPicker(f.year, f.errors["year"], Modifier.weight(1f)) { y -> vm.editForm { it.copy(year = y) } }
            OutlinedTextField(
                value = f.room, onValueChange = { v -> vm.editForm { it.copy(room = v.filter(Char::isDigit).take(6)) } },
                label = { Text("Room") }, singleLine = true, isError = f.errors["room"] != null,
                supportingText = f.errors["room"]?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f).testTag("mr_room")
            )
        }
        PickerField("Leaving day", f.leaveDate?.format(DAY), f.errors["leaveDate"], "mr_leave_date") { pick = "leaveDate" }
        PickerField("Leaving time", f.leaveTime?.format(TIME), f.errors["leaveTime"], "mr_leave_time") { pick = "leaveTime" }
        PickerField("Return day", f.arrivalDate?.format(DAY), f.errors["arrivalDate"], "mr_arrival_date") { pick = "arrivalDate" }
        PickerField("Return time", f.arrivalTime?.format(TIME), f.errors["arrivalTime"], "mr_arrival_time") { pick = "arrivalTime" }
        f.leaveDays?.let { d ->
            val reduced = d - o.holidayDeductionDays
            Text(
                if (reduced > 0) "$d leave days: $reduced would be reduced." else "$d leave days: the leave must be longer than ${o.holidayDeductionDays} days.",
                style = MaterialTheme.typography.bodySmall, color = if (reduced > 0) tokens.bodyInk else tokens.errorSoftInk,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        ReasonPicker(f.reason, f.errors["reason"]) { r -> vm.editForm { it.copy(reason = r) } }
        if (f.reason == MR_OTHER) {
            OutlinedTextField(
                value = f.otherReason, onValueChange = { v -> vm.editForm { it.copy(otherReason = v.take(200)) } },
                label = { Text("Describe the reason") }, isError = f.errors["otherReason"] != null,
                supportingText = { Text(f.errors["otherReason"] ?: "${f.otherReason.length}/200") },
                modifier = Modifier.fillMaxWidth().testTag("mr_other_reason")
            )
        }
        OutlinedTextField(
            value = f.remarks, onValueChange = { v -> vm.editForm { it.copy(remarks = v.take(500)) } },
            label = { Text("Additional remarks (optional)") }, minLines = 2,
            supportingText = { Text(f.errors["remarks"] ?: "${f.remarks.length}/500") },
            modifier = Modifier.fillMaxWidth().testTag("mr_remarks")
        )
        state.submitError?.let { Notice(Tone.REFUSED, it) }
        Spacer(Modifier.height(8.dp))
        LoadingButton(
            onClick = vm::submit, loading = state.submitting, enabled = !state.submitting,
            colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary, contentColor = tokens.onBrandPrimary),
            modifier = Modifier.fillMaxWidth().testTag("mr_submit")
        ) { Text(if (resubmitting) "Send again" else "Send request") }
        if (resubmitting) {
            TextButton(onClick = vm::startNew, modifier = Modifier.fillMaxWidth()) { Text("Start a new request instead") }
        }
    }

    when (pick) {
        "leaveDate", "arrivalDate" -> {
            val initial = if (pick == "leaveDate") f.leaveDate else f.arrivalDate ?: f.leaveDate
            val min = if (pick == "arrivalDate") (f.leaveDate ?: state.today) else state.today
            DateDialog(initial, min, onDismiss = { pick = null }) { d ->
                val which = pick
                vm.editForm { if (which == "leaveDate") it.copy(leaveDate = d) else it.copy(arrivalDate = d) }
                pick = null
            }
        }
        "leaveTime", "arrivalTime" -> {
            val initial = (if (pick == "leaveTime") f.leaveTime else f.arrivalTime) ?: LocalTime.of(if (pick == "leaveTime") 8 else 18, 0)
            TimeDialog(initial, onDismiss = { pick = null }) { t ->
                val which = pick
                vm.editForm { if (which == "leaveTime") it.copy(leaveTime = t) else it.copy(arrivalTime = t) }
                pick = null
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YearPicker(value: String, error: String?, modifier: Modifier, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }, modifier = modifier) {
        OutlinedTextField(
            value = value.takeIf { it.isNotEmpty() }?.let { "Year $it" } ?: "", onValueChange = {}, readOnly = true,
            label = { Text("Year") }, isError = error != null, supportingText = error?.let { { Text(it) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
            modifier = Modifier.menuAnchor().fillMaxWidth().testTag("mr_year")
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            (1..4).forEach { y -> DropdownMenuItem(text = { Text("Year $y") }, onClick = { onPick(y.toString()); open = false }) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReasonPicker(value: String, error: String?, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = value, onValueChange = {}, readOnly = true, label = { Text("Reason") },
            isError = error != null, supportingText = error?.let { { Text(it) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
            modifier = Modifier.menuAnchor().fillMaxWidth().testTag("mr_reason")
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            (MR_REASONS + MR_OTHER).forEach { r -> DropdownMenuItem(text = { Text(r) }, onClick = { onPick(r); open = false }) }
        }
    }
}

@Composable
private fun PickerField(label: String, value: String?, error: String?, tag: String, onClick: () -> Unit) {
    val tokens = LocalHostelTokens.current
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Surface(
            shape = ShapeInnerSlot, color = tokens.tonalWellFill,
            border = if (error != null) BorderStroke(1.dp, tokens.errorSoftInk) else null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).testTag(tag)
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
                Text(value ?: "Choose", style = MaterialTheme.typography.bodyLarge,
                    color = if (value == null) tokens.subtitleInk else tokens.headingInk)
            }
        }
        error?.let { Text(it, color = tokens.errorSoftInk, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, top = 2.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(initial: LocalDate?, min: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val minMillis = min.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = (initial ?: min).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= minMillis
            override fun isSelectableYear(year: Int) = year >= min.year
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                picker.selectedDateMillis?.let { onPick(java.time.Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
            }) { Text("Choose") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) { DatePicker(state = picker) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: LocalTime, onDismiss: () -> Unit, onPick: (LocalTime) -> Unit) {
    val picker = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state = picker) },
        confirmButton = { TextButton(onClick = { onPick(LocalTime.of(picker.hour, picker.minute)) }) { Text("Choose") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ── History ─────────────────────────────────────────────────────────────

@Composable
private fun HistoryTab(state: MrUiState, vm: MessReductionViewModel) {
    val tokens = LocalHostelTokens.current
    if (state.forms.isEmpty()) {
        Notice(Tone.INFO, "Your requests will be listed here.")
        return
    }
    state.forms.forEach { f ->
        Surface(
            shape = ShapeBentoTile, color = tokens.cardSurface, border = BorderStroke(1.dp, tokens.cardBorder),
            modifier = Modifier.fillMaxWidth().clickable { vm.openDetail(f.formId) }.testTag("mr_history_${f.formId}")
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${shortDay(f.leaveDate)} to ${shortDay(f.arrivalDate)}", style = MaterialTheme.typography.titleSmall, color = tokens.headingInk)
                    Text(listOfNotNull(f.reason, f.totalHolidays?.let { "$it days" }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk)
                }
                StatusChip(f.currentStatus, f)
            }
        }
    }
}

// ── Detail ──────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailSheet(state: MrUiState, f: MrFormDto?, vm: MessReductionViewModel) {
    val tokens = LocalHostelTokens.current
    var confirmDelete by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = vm::closeDetail, containerColor = tokens.cardSurface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Request #${state.detailFormId}", style = MaterialTheme.typography.titleLarge, color = tokens.headingInk,
                    modifier = Modifier.weight(1f).semantics { heading() })
                f?.let { StatusChip(it.currentStatus, it) }
            }
            if (f != null) {
                LeaveSummary(f)
                f.reason?.let { Labelled("Reason", it) }
                f.additionalRemarks?.takeIf { it.isNotBlank() }?.let { Labelled("Remarks", it) }
                Labelled("Room and year", "Room ${f.roomNo ?: "-"}, year ${f.year ?: "-"}")
                if (f.resubmissionCount > 0) Labelled("Sent again", if (f.resubmissionCount == 1) "Once" else "${f.resubmissionCount} times")
            }
            Text("Progress", style = MaterialTheme.typography.titleSmall, color = tokens.headingInk)
            when {
                state.detailLoading -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = tokens.brandPrimary)
                state.detailError != null -> Notice(Tone.REFUSED, state.detailError)
                else -> Timeline(state.detail)
            }
            if (f != null && f.active && f.currentStatus != "Approved") {
                OutlinedButton(onClick = { confirmDelete = true }, enabled = !state.busy, modifier = Modifier.fillMaxWidth().testTag("mr_withdraw")) {
                    Text("Withdraw request", color = tokens.errorSoftInk)
                }
            }
        }
    }
    if (confirmDelete && f != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Withdraw this request?") },
            text = { Text("It is removed from review. Today's submission still counts towards your daily limit.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(f.formId) }) { Text("Withdraw") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep") } }
        )
    }
}

@Composable
private fun Timeline(d: MrDetailDto?) {
    val tokens = LocalHostelTokens.current
    val events = d?.history.orEmpty().sortedBy { it.eventTimestamp ?: "" }
    if (events.isEmpty()) {
        Text("No steps recorded yet.", style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk)
        return
    }
    events.forEach { h ->
        val label = when {
            h.eventType.equals("AUTO_ACCEPT", true) -> "Forwarded automatically"
            else -> h.eventType ?: "Update"
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Box(Modifier.padding(top = 6.dp).size(8.dp).background(tokens.brandPrimary, CircleShape))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.headingInk)
                Text(listOfNotNull(personName(h.performedBy)?.takeIf { it != "student" }, stamp(h.eventTimestamp)).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk)
                h.comment?.takeIf { it.isNotBlank() && !h.eventType.equals("Student Submitted", true) }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = tokens.bodyInk)
                }
            }
        }
    }
}

// ── First-time setup ────────────────────────────────────────────────────

@Composable
private fun SetupPanel(state: MrUiState, modifier: Modifier, onSave: (String, String) -> Unit) {
    val tokens = LocalHostelTokens.current
    var phone by rememberSaveable { mutableStateOf(state.overview?.student?.phoneNo.orEmpty()) }
    var roll by rememberSaveable { mutableStateOf(state.overview?.student?.rollNo.orEmpty()) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(icon = Icons.Rounded.Storefront, title = "Before your first request") {
            Text("The wardens and the hostel office use your phone number to reach you about your requests.",
                style = MaterialTheme.typography.bodyMedium, color = tokens.bodyInk)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(value = phone, onValueChange = { phone = it.filter(Char::isDigit).take(10) }, label = { Text("Phone number") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth().testTag("mr_setup_phone"))
            OutlinedTextField(value = roll, onValueChange = { roll = it.uppercase().take(20) }, label = { Text("Roll number (optional)") },
                singleLine = true, modifier = Modifier.fillMaxWidth().testTag("mr_setup_roll"))
            state.profileError?.let { Notice(Tone.REFUSED, it) }
            Spacer(Modifier.height(8.dp))
            LoadingButton(onClick = { onSave(phone, roll) }, loading = state.profileSaving, enabled = !state.profileSaving,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary, contentColor = tokens.onBrandPrimary),
                modifier = Modifier.fillMaxWidth().testTag("mr_setup_save")) { Text("Save and continue") }
        }
    }
}

// ── Building blocks ─────────────────────────────────────────────────────

@Composable
private fun Card(
    title: String,
    icon: ImageVector? = null,
    tag: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalHostelTokens.current
    Surface(shape = ShapeBentoTile, color = tokens.cardSurface, border = BorderStroke(1.dp, tokens.cardBorder),
        modifier = Modifier.fillMaxWidth().then(if (tag != null) Modifier.testTag(tag) else Modifier)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon?.let { Icon(it, contentDescription = null, tint = tokens.brandPrimary, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(10.dp)) }
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = tokens.headingInk,
                    modifier = Modifier.weight(1f).semantics { heading() })
                trailing?.invoke()
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun Notice(tone: Tone, text: String) {
    val (bg, ink) = toneColors(tone)
    val icon = when (tone) {
        Tone.DONE -> Icons.Rounded.CheckCircle
        Tone.REFUSED -> Icons.Rounded.ErrorOutline
        else -> Icons.Rounded.Info
    }
    Surface(shape = ShapeInnerSlot, color = bg, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Row(Modifier.padding(12.dp)) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, color = ink, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Labelled(label: String, value: String) {
    val tokens = LocalHostelTokens.current
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = tokens.bodyInk)
    }
}

@Composable
private fun ErrorPanel(message: String, modifier: Modifier, onRetry: () -> Unit) {
    val tokens = LocalHostelTokens.current
    Column(modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = tokens.errorSoftInk, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(10.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = tokens.bodyInk)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onRetry, modifier = Modifier.testTag("mr_retry")) { Text("Try again") }
    }
}
