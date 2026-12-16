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
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.barath.gceshostel.ui.theme.ShapeSmall
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val SHORT_DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val STAMP = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)

private fun day(iso: String?) = iso?.let { runCatching { LocalDate.parse(it).format(DAY) }.getOrNull() } ?: "-"
private fun shortDay(iso: String?) = iso?.let { runCatching { LocalDate.parse(it).format(SHORT_DAY) }.getOrNull() } ?: "-"
private fun time(iso: String?) = iso?.let { runCatching { LocalTime.parse(it).format(TIME) }.getOrNull() }
private fun stamp(iso: String?) = iso?.let { runCatching { LocalDateTime.parse(it.take(19)).format(STAMP) }.getOrNull() }

private fun personName(actor: String?): String? {
    if (actor.isNullOrBlank()) return null
    val inside = actor.substringAfter("(", "").substringBefore(")", "")
    return inside.substringBefore(",").trim().ifEmpty { if (actor.startsWith("SYSTEM")) "Automatic" else actor }
}

private enum class Tone { WAITING, INFO, DONE, REFUSED }

private data class StatusMeta(val label: String, val tone: Tone)

private fun statusMeta(status: String, f: MrFormDto? = null): StatusMeta = when (status) {
    "PendingDeputyWarden" -> StatusMeta("Deputy warden", Tone.WAITING)
    "PendingWarden" -> StatusMeta("Warden", Tone.WAITING)
    "PendingOffice" -> if (f?.officeVerified == true) StatusMeta("Office verified", Tone.INFO) else StatusMeta("Visit office", Tone.WAITING)
    "Approved" -> StatusMeta("Approved", Tone.DONE)
    "RejectedDeputyWarden" -> StatusMeta("Rejected · Deputy", Tone.REFUSED)
    "RejectedWarden" -> StatusMeta("Rejected · Warden", Tone.REFUSED)
    "RejectedOffice" -> StatusMeta("Rejected · Office", Tone.REFUSED)
    "Expired" -> StatusMeta("Expired", Tone.REFUSED)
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
        Text(
            text = meta.label,
            color = ink,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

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
        onNavBack = onNavigateBack,
        modifier = Modifier.testTag("mess_reduction_screen")
    ) { padding ->
        val overview = state.overview
        when {
            state.loading && overview == null -> {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = tokens.brandPrimary)
                }
            }
            overview == null -> {
                ErrorPanel(
                    message = state.loadError ?: "Could not load Mess Reduction.",
                    modifier = Modifier.padding(padding),
                    onRetry = { viewModel.load() }
                )
            }
            overview.onboardingRequired -> {
                SetupPanel(state, Modifier.padding(padding), viewModel::completeProfile)
            }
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
                PullToRefreshBox(
                    isRefreshing = state.refreshing,
                    onRefresh = { viewModel.load(refresh = true) },
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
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

@Composable
private fun StatusTab(state: MrUiState, o: MrOverviewDto, vm: MessReductionViewModel) {
    val tokens = LocalHostelTokens.current
    val current = state.current
    if (current == null) {
        Surface(
            shape = ShapeBentoTile,
            color = tokens.cardSurface,
            border = BorderStroke(1.dp, tokens.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "No active request",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.headingInk,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = vm::startNew,
                    enabled = state.blocker == null,
                    shape = ShapeSmall,
                    modifier = Modifier.heightIn(min = 44.dp).testTag("mr_new_request")
                ) { Text("New request") }
            }
        }
    } else {
        CurrentRequestCard(current, state, vm)
    }
    LimitsRow(state, o, vm)
}

@Composable
private fun CurrentRequestCard(f: MrFormDto, state: MrUiState, vm: MessReductionViewModel) {
    val tokens = LocalHostelTokens.current
    val rejected = f.currentStatus.startsWith("Rejected")
    val rangeTitle = "${shortDay(f.leaveDate)} – ${shortDay(f.arrivalDate)}"

    Card(
        title = rangeTitle,
        trailing = { StatusChip(f.currentStatus, f) },
        tag = "mr_current_request"
    ) {
        LeaveSummary(f)
        Spacer(Modifier.height(14.dp))
        Stepper(f)
        when {
            f.currentStatus == "PendingOffice" && !f.officeVerified -> Notice(
                Tone.WAITING,
                "Visit the hostel office with your latest mess bill receipt (and hall ticket during exams)."
            )
            rejected -> Notice(
                Tone.REFUSED,
                f.rejectReason?.takeIf { it.isNotBlank() } ?: "Rejected without a recorded reason."
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (rejected) {
                Button(
                    onClick = { vm.startResubmit(f) },
                    shape = ShapeSmall,
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag("mr_resubmit")
                ) { Text("Edit & resend") }
            }
            OutlinedButton(
                onClick = { vm.openDetail(f.formId) },
                shape = ShapeSmall,
                modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag("mr_open_detail")
            ) { Text("Details") }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 10.dp), color = tokens.brandPrimary)
    }
}

@Composable
private fun LeaveSummary(f: MrFormDto) {
    val tokens = LocalHostelTokens.current
    Surface(shape = ShapeInnerSlot, color = tokens.tonalWellFill, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Leaves", style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
                Text(day(f.leaveDate), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.headingInk)
                time(f.leaveTime)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Returns", style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
                Text(day(f.arrivalDate), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.headingInk)
                time(f.arrivalTime)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk) }
            }
            f.totalHolidays?.let { days ->
                Surface(shape = ShapeSmall, color = tokens.cardSurface) {
                    Text(
                        text = "${days}d",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Stepper(f: MrFormDto) {
    val tokens = LocalHostelTokens.current
    val steps = listOf("Sent", "Deputy", "Warden", "Office")
    val reached = when (f.currentStatus) {
        "PendingDeputyWarden", "RejectedDeputyWarden" -> 1
        "PendingWarden", "RejectedWarden" -> 2
        "PendingOffice", "RejectedOffice" -> 3
        "Approved" -> 4
        else -> 0
    }
    val refused = f.currentStatus.startsWith("Rejected")

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { index, _ ->
                val done = index < reached || (index == 3 && f.currentStatus == "Approved")
                val current = index == reached && !done
                val dotColor = when {
                    refused && index == reached -> tokens.errorSoftInk
                    done -> tokens.successInk
                    current -> tokens.warningInk
                    else -> tokens.dividerHairline
                }
                Box(Modifier.size(10.dp).background(dotColor, CircleShape))
                if (index < steps.lastIndex) {
                    val lineDone = index < reached - 1 || (index == 2 && f.currentStatus == "Approved")
                    Box(
                        Modifier
                            .weight(1f)
                            .height(2.dp)
                            .background(if (lineDone) tokens.successInk else tokens.dividerHairline)
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            steps.forEachIndexed { index, label ->
                val done = index < reached || (index == 3 && f.currentStatus == "Approved")
                val current = index == reached && !done
                val textColor = when {
                    refused && index == reached -> tokens.errorSoftInk
                    done -> tokens.successInk
                    current -> tokens.warningInk
                    else -> tokens.subtitleInk
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LimitsRow(state: MrUiState, o: MrOverviewDto, vm: MessReductionViewModel) {
    val tokens = LocalHostelTokens.current
    var askExtra by remember { mutableStateOf(false) }

    Surface(
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daily submissions", style = MaterialTheme.typography.bodyMedium, color = tokens.subtitleInk, modifier = Modifier.weight(1f))
                Text(
                    text = "${o.limits.dailyCount} / ${o.limits.totalAllowed}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.headingInk
                )
            }
            val latest = o.extraRequests.maxByOrNull { it.id }
            latest?.let {
                val text = when (it.status) {
                    "APPROVED" -> if (it.used) "Extra submission used" else "Extra submission approved"
                    "REJECTED" -> "Extra submission declined"
                    else -> "Extra submission pending"
                }
                Text(text, style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk)
            }
            if (o.limits.limitReached && !state.pendingExtra) {
                TextButton(
                    onClick = { askExtra = true },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.testTag("mr_extra_request")
                ) { Text("Request extra submission") }
            }
        }
    }

    if (askExtra) {
        var reason by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askExtra = false },
            title = { Text("Request extra submission") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    label = { Text("Reason") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = reason.isNotBlank() && !state.busy,
                    onClick = { vm.requestExtra(reason) { ok -> if (ok) askExtra = false } }
                ) { Text("Send") }
            },
            dismissButton = { TextButton(onClick = { askExtra = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ApplyTab(state: MrUiState, o: MrOverviewDto, vm: MessReductionViewModel) {
    val tokens = LocalHostelTokens.current
    val f = state.form
    val resubmitting = f.editingFormId != null
    state.placementBlocker?.let {
        Notice(Tone.INFO, it)
        return
    }
    if (!resubmitting && state.blocker != null) {
        Notice(Tone.INFO, state.blocker!!)
        return
    }

    var pick by remember { mutableStateOf<String?>(null) }

    Card(title = if (resubmitting) "Edit request" else "New request") {
        val hostel = o.student.hostel
        Surface(
            shape = ShapeInnerSlot,
            color = tokens.tonalWellFill,
            modifier = Modifier.fillMaxWidth().testTag("mr_hostel_details")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.weight(1f)) { Labelled("Dept", hostel?.department ?: "-") }
                Box(Modifier.weight(1f)) { Labelled("Year", hostel?.year?.let { "Year $it" } ?: "-") }
                Box(Modifier.weight(1f)) { Labelled("Room", hostel?.roomNo ?: "-") }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1.25f)) {
                PickerField("Leaving", f.leaveDate?.format(DAY), f.errors["leaveDate"], "mr_leave_date") { pick = "leaveDate" }
            }
            Box(Modifier.weight(0.75f)) {
                PickerField("Time", f.leaveTime?.format(TIME), f.errors["leaveTime"], "mr_leave_time") { pick = "leaveTime" }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1.25f)) {
                PickerField("Returning", f.arrivalDate?.format(DAY), f.errors["arrivalDate"], "mr_arrival_date") { pick = "arrivalDate" }
            }
            Box(Modifier.weight(0.75f)) {
                PickerField("Time", f.arrivalTime?.format(TIME), f.errors["arrivalTime"], "mr_arrival_time") { pick = "arrivalTime" }
            }
        }

        Spacer(Modifier.height(10.dp))

        ReasonPicker(f.reason, f.errors["reason"]) { r -> vm.editForm { it.copy(reason = r) } }

        if (f.reason == MR_OTHER) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = f.otherReason,
                onValueChange = { v -> vm.editForm { it.copy(otherReason = v.take(200)) } },
                label = { Text("Reason details") },
                isError = f.errors["otherReason"] != null,
                supportingText = f.errors["otherReason"]?.let { err -> { Text(err) } },
                shape = ShapeSmall,
                modifier = Modifier.fillMaxWidth().testTag("mr_other_reason")
            )
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = f.remarks,
            onValueChange = { v -> vm.editForm { it.copy(remarks = v.take(500)) } },
            label = { Text("Remarks") },
            placeholder = { Text("Optional") },
            minLines = 2,
            isError = f.errors["remarks"] != null,
            supportingText = f.errors["remarks"]?.let { err -> { Text(err) } },
            shape = ShapeSmall,
            modifier = Modifier.fillMaxWidth().testTag("mr_remarks")
        )

        state.submitError?.let { Notice(Tone.REFUSED, it) }

        Spacer(Modifier.height(14.dp))

        LoadingButton(
            onClick = vm::submit,
            loading = state.submitting,
            enabled = !state.submitting,
            shape = ShapeSmall,
            colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary, contentColor = tokens.onBrandPrimary),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("mr_submit")
        ) { Text(if (resubmitting) "Resubmit" else "Submit") }

        if (resubmitting) {
            TextButton(onClick = vm::startNew, modifier = Modifier.fillMaxWidth()) { Text("Start new request") }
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
private fun ReasonPicker(value: String, error: String?, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text("Reason") },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
            shape = ShapeSmall,
            modifier = Modifier.menuAnchor().fillMaxWidth().testTag("mr_reason")
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            (MR_REASONS + MR_OTHER).forEach { r ->
                DropdownMenuItem(text = { Text(r) }, onClick = { onPick(r); open = false })
            }
        }
    }
}

@Composable
private fun PickerField(label: String, value: String?, error: String?, tag: String, onClick: () -> Unit) {
    val tokens = LocalHostelTokens.current
    Column(Modifier.fillMaxWidth()) {
        Surface(
            shape = ShapeInnerSlot,
            color = tokens.tonalWellFill,
            border = if (error != null) BorderStroke(1.dp, tokens.errorSoftInk) else null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(onClick = onClick).testTag(tag)
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
                Text(
                    text = value ?: "Select",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (value != null) FontWeight.Medium else FontWeight.Normal,
                    color = if (value == null) tokens.subtitleInk else tokens.headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        error?.let {
            Text(it, color = tokens.errorSoftInk, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        }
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
                picker.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
            }) { Text("Select") }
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
        confirmButton = { TextButton(onClick = { onPick(LocalTime.of(picker.hour, picker.minute)) }) { Text("Select") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun HistoryTab(state: MrUiState, vm: MessReductionViewModel) {
    val tokens = LocalHostelTokens.current
    if (state.forms.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
            Text("No past requests", style = MaterialTheme.typography.bodyMedium, color = tokens.subtitleInk)
        }
        return
    }
    state.forms.forEach { f ->
        Surface(
            shape = ShapeBentoTile,
            color = tokens.cardSurface,
            border = BorderStroke(1.dp, tokens.cardBorder),
            modifier = Modifier.fillMaxWidth().clickable { vm.openDetail(f.formId) }.testTag("mr_history_${f.formId}")
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${shortDay(f.leaveDate)} – ${shortDay(f.arrivalDate)}", style = MaterialTheme.typography.titleSmall, color = tokens.headingInk)
                    Text(
                        text = listOfNotNull(f.reason, f.totalHolidays?.let { "${it}d" }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusChip(f.currentStatus, f)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailSheet(state: MrUiState, f: MrFormDto?, vm: MessReductionViewModel) {
    val tokens = LocalHostelTokens.current
    var confirmDelete by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = vm::closeDetail, containerColor = tokens.cardSurface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Request #${state.detailFormId}",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.headingInk,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
                f?.let { StatusChip(it.currentStatus, it) }
            }
            if (f != null) {
                LeaveSummary(f)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                    f.reason?.let { Box(Modifier.weight(1f)) { Labelled("Reason", it) } }
                    Box(Modifier.weight(1f)) { Labelled("Room", "${f.roomNo ?: "-"} · Year ${f.year ?: "-"}") }
                }
                f.additionalRemarks?.takeIf { it.isNotBlank() }?.let { Labelled("Remarks", it) }
                if (f.resubmissionCount > 0) Labelled("Resubmitted", "${f.resubmissionCount}x")
            }
            HorizontalDivider(color = tokens.dividerHairline)
            Text("Timeline", style = MaterialTheme.typography.titleSmall, color = tokens.headingInk)
            when {
                state.detailLoading -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = tokens.brandPrimary)
                state.detailError != null -> Notice(Tone.REFUSED, state.detailError)
                else -> Timeline(state.detail)
            }
            if (f != null && f.active && f.currentStatus != "Approved") {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    enabled = !state.busy,
                    shape = ShapeSmall,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("mr_withdraw")
                ) {
                    Text("Withdraw request", color = tokens.errorSoftInk)
                }
            }
        }
    }

    if (confirmDelete && f != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Withdraw request?") },
            text = { Text("Today's submission still counts toward your daily limit.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(f.formId) }) { Text("Withdraw") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Timeline(d: MrDetailDto?) {
    val tokens = LocalHostelTokens.current
    val events = d?.history.orEmpty().sortedBy { it.eventTimestamp ?: "" }
    if (events.isEmpty()) {
        Text("No events yet", style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        events.forEach { h ->
            val label = if (h.eventType.equals("AUTO_ACCEPT", true)) "Forwarded automatically" else h.eventType ?: "Update"
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 6.dp).size(7.dp).background(tokens.brandPrimary, CircleShape))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.headingInk)
                    Text(
                        text = listOfNotNull(personName(h.performedBy)?.takeIf { it != "student" }, stamp(h.eventTimestamp)).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                    h.comment?.takeIf { it.isNotBlank() && !h.eventType.equals("Student Submitted", true) }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = tokens.bodyInk)
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupPanel(state: MrUiState, modifier: Modifier, onSave: (String, String) -> Unit) {
    val tokens = LocalHostelTokens.current
    var phone by rememberSaveable { mutableStateOf(state.overview?.student?.phoneNo.orEmpty()) }
    var roll by rememberSaveable { mutableStateOf(state.overview?.student?.rollNo.orEmpty()) }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(title = "Contact details") {
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.filter(Char::isDigit).take(10) },
                label = { Text("Phone number") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = ShapeSmall,
                modifier = Modifier.fillMaxWidth().testTag("mr_setup_phone")
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = roll,
                onValueChange = { roll = it.uppercase().take(20) },
                label = { Text("Roll number") },
                placeholder = { Text("Optional") },
                singleLine = true,
                shape = ShapeSmall,
                modifier = Modifier.fillMaxWidth().testTag("mr_setup_roll")
            )
            state.profileError?.let { Notice(Tone.REFUSED, it) }
            Spacer(Modifier.height(14.dp))
            LoadingButton(
                onClick = { onSave(phone, roll) },
                loading = state.profileSaving,
                enabled = !state.profileSaving,
                shape = ShapeSmall,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary, contentColor = tokens.onBrandPrimary),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("mr_setup_save")
            ) { Text("Save") }
        }
    }
}

@Composable
private fun Card(
    title: String,
    tag: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalHostelTokens.current
    Surface(
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder),
        modifier = Modifier.fillMaxWidth().then(if (tag != null) Modifier.testTag(tag) else Modifier)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.headingInk,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
                trailing?.invoke()
            }
            Spacer(Modifier.height(12.dp))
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
    Surface(shape = ShapeInnerSlot, color = bg, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, color = ink, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Labelled(label: String, value: String) {
    val tokens = LocalHostelTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = tokens.headingInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ErrorPanel(message: String, modifier: Modifier, onRetry: () -> Unit) {
    val tokens = LocalHostelTokens.current
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = tokens.errorSoftInk, modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(10.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = tokens.bodyInk, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onRetry, shape = ShapeSmall, modifier = Modifier.heightIn(min = 44.dp).testTag("mr_retry")) {
            Text("Retry")
        }
    }
}
