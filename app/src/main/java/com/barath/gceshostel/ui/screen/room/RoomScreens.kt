package com.barath.gceshostel.ui.screen.room

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.data.model.room.InboxItemDto
import com.barath.gceshostel.data.model.room.RoomStatusDto
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapeSmall
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val DAY_TIME = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)

private fun dayText(iso: String?): String? = iso?.let {
    runCatching { LocalDate.parse(it).format(DAY) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(it).atZoneSameInstant(ZoneId.systemDefault()).format(DAY) }.getOrNull()
}

private fun dayTimeText(iso: String?): String? = iso?.let {
    runCatching { OffsetDateTime.parse(it).atZoneSameInstant(ZoneId.systemDefault()).format(DAY_TIME) }.getOrNull()
}

private fun hostelLabel(h: String?) = when (h) {
    "POTHIGAI" -> "Pothigai hostel"
    "KAVERI" -> "Kaveri hostel"
    else -> "your hostel"
}

/**
 * Shown instead of the app while the server requires the student's room number.
 * It cannot be dismissed; the student can still read notifications and log out.
 * Saving a room that the server accepts lifts the requirement and the app opens.
 */
@Composable
fun RoomGateHost(onLogout: () -> Unit) {
    var showInbox by rememberSaveable { mutableStateOf(false) }
    // The inbox is shown in place of the room form, not as a route: Back returns to the form.
    BackHandler(enabled = showInbox) { showInbox = false }
    if (showInbox) {
        InboxScreen(onBack = { showInbox = false }, onOpenLink = { showInbox = false })
    } else {
        RoomUpdateScreen(
            gate = true,
            onOpenInbox = { showInbox = true },
            onLogout = onLogout
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomUpdateScreen(
    gate: Boolean,
    onOpenInbox: () -> Unit,
    onLogout: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    onShowToast: (String) -> Unit = {},
    viewModel: RoomViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    var confirmLogout by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }

    LaunchedEffect(state.savedMessage) {
        state.savedMessage?.let { onShowToast(it); viewModel.consumeSaved() }
    }

    Scaffold(
        containerColor = tokens.canvasBg,
        topBar = {
            if (!gate && onBack != null) {
                TopAppBar(
                    title = { Text("Room number") },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.canvasBg)
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .then(if (gate) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .testTag("room_screen"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Header(state.status, gate)

                when {
                    state.loading && state.status == null -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = tokens.brandPrimary)
                    }
                    state.status == null -> ErrorPanel(state.loadError ?: "Could not load your room details.", onRetry = viewModel::load)
                    else -> RoomForm(
                        state = state,
                        gate = gate,
                        onRoomInput = viewModel::onRoomInput,
                        onChoice = viewModel::onChoice,
                        onChange = viewModel::onChange,
                        onPickDate = { pickDate = true },
                        onKeepPrevious = viewModel::keepPrevious,
                        onSubmit = { focus.clearFocus(); viewModel.submit() }
                    )
                }

                if (gate) {
                    HorizontalDivider(color = tokens.dividerHairline)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = onOpenInbox, modifier = Modifier.heightIn(min = 48.dp).testTag("room_gate_inbox")) {
                            Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Notifications")
                        }
                        if (onLogout != null) {
                            TextButton(onClick = { confirmLogout = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("room_gate_logout")) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Log out")
                            }
                        }
                    }
                    Text(
                        "Need help? Contact the hostel office if your room is not listed or you are not staying in the hostel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                }
            }
        }
    }

    if (confirmLogout && onLogout != null) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log out?") },
            text = { Text("You will need to give your room number the next time you sign in.") },
            confirmButton = { TextButton(onClick = { confirmLogout = false; onLogout() }) { Text("Log out") } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancel") } }
        )
    }

    if (pickDate) {
        val from = runCatching { LocalDate.parse(state.status?.current?.effectiveFrom) }.getOrNull()
        val today = LocalDate.now()
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = state.movedOn.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val d = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    return !d.isAfter(today) && (from == null || !d.isBefore(from))
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { viewModel.onMovedOn(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    pickDate = false
                }) { Text("Use this date") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } }
        ) { DatePicker(state = picker) }
    }
}

@Composable
private fun Header(status: RoomStatusDto?, gate: Boolean) {
    val tokens = LocalHostelTokens.current
    val period = status?.period?.label
    val title = when (status?.state) {
        "PENDING_AFTER_PROMOTION" -> "Confirm your room for the new year"
        "CORRECTION_REQUESTED" -> "Please check your room number"
        "NOT_ALLOTTED_EXPIRED" -> "Has your room been allotted?"
        "MISSING" -> "Add your room number"
        else -> "Your room number"
    }
    val body = when (status?.state) {
        "PENDING_AFTER_PROMOTION" -> "You have moved up to a new academic year${period?.let { " ($it)" } ?: ""}. Confirm your room in ${hostelLabel(status.hostel)} or give your new one."
        "CORRECTION_REQUESTED" -> "The hostel office asked you to check it: " +
            (status.correctionReason?.trim()?.trimEnd('.') ?: "the saved room may be wrong") + "."
        "NOT_ALLOTTED_EXPIRED" -> "You said earlier that no room was allotted. Give your room number now, or say again that it is still not allotted."
        "MISSING" -> "The hostel office needs your room number in ${hostelLabel(status.hostel)}${period?.let { " for $it" } ?: ""}."
        "PROVIDED" -> "Saved for ${period ?: "this period"}. Change it if you moved or if it is wrong."
        "NOT_ALLOTTED" -> "You said no room is allotted yet${dayText(status.notAllottedUntil)?.let { ". You will be asked again on $it" } ?: ""}."
        "NO_PERIOD" -> "Room numbers are not being collected for ${hostelLabel(status.hostel)} right now."
        "NO_HOSTEL" -> "Your profile has no hostel. Contact the hostel office."
        else -> ""
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier.size(48.dp).background(tokens.brandContainerActive, ShapeSmall),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.MeetingRoom, contentDescription = null, tint = tokens.onBrandContainerActive) }
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = tokens.headingInk,
            modifier = Modifier.semantics { heading() }
        )
    }
    if (body.isNotEmpty()) Text(body, style = MaterialTheme.typography.bodyLarge, color = tokens.bodyInk)
    if (gate) {
        Text(
            "The app opens again as soon as your room is saved.",
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.subtitleInk
        )
    }
}

@Composable
private fun RoomForm(
    state: RoomUiState,
    gate: Boolean,
    onRoomInput: (String) -> Unit,
    onChoice: (RoomChoice) -> Unit,
    onChange: (ChangeKind) -> Unit,
    onPickDate: () -> Unit,
    onKeepPrevious: () -> Unit,
    onSubmit: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    val s = state.status ?: return
    val collecting = s.period != null
    val current = s.current

    if (current != null && current.status == "ROOM" && s.state != "CORRECTION_REQUESTED") {
        InfoSlot("Saved room", current.roomNumber ?: "", "Since ${dayText(current.effectiveFrom) ?: current.effectiveFrom}")
    }
    if (!collecting) {
        s.previousRoom?.let { InfoSlot("Last saved room", it, null) }
        return
    }

    if (s.state == "PENDING_AFTER_PROMOTION" && s.previousRoom != null) {
        Surface(shape = ShapeBentoTile, color = tokens.cardSurface, border = BorderStroke(1.dp, tokens.cardBorder), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Still in room ${s.previousRoom}?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = tokens.headingInk)
                Text("If you have not moved, confirm it. Otherwise enter your new room below.", style = MaterialTheme.typography.bodyMedium, color = tokens.bodyInk)
                LoadingButton(
                    onClick = onKeepPrevious,
                    loading = state.saving,
                    enabled = !state.saving,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("room_keep_previous"),
                    shape = ShapeSmall,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary, contentColor = tokens.onBrandPrimary)
                ) { Text("Yes, I am still in ${s.previousRoom}") }
            }
        }
    }

    Surface(shape = ShapeBentoTile, color = tokens.cardSurface, border = BorderStroke(1.dp, tokens.cardBorder), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (current != null && s.state == "PROVIDED") "Change your room" else "Your room",
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = tokens.headingInk
            )
            OptionRow("I have a room", state.choice == RoomChoice.ROOM, "room_choice_room") { onChoice(RoomChoice.ROOM) }
            if (state.choice == RoomChoice.ROOM) {
                OutlinedTextField(
                    value = state.roomInput,
                    onValueChange = onRoomInput,
                    label = { Text("Room number") },
                    placeholder = { Text("For example B-12") },
                    singleLine = true,
                    isError = state.inputError != null,
                    supportingText = { Text(state.inputError ?: "Exactly as written on your room door") },
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    shape = ShapeSmall,
                    modifier = Modifier.fillMaxWidth().testTag("room_input")
                )
            }
            val canDeclareNone = current == null || current.status == "NOT_ALLOTTED" || s.state == "CORRECTION_REQUESTED"
            if (canDeclareNone) {
                OptionRow("No room is allotted to me yet", state.choice == RoomChoice.NOT_ALLOTTED, "room_choice_none") { onChoice(RoomChoice.NOT_ALLOTTED) }
                if (state.choice == RoomChoice.NOT_ALLOTTED) {
                    Text(
                        "The app opens now. You will be asked again after ${s.period?.notAllottedGraceDays ?: 7} days if no room is saved by then.",
                        style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk
                    )
                }
            }
            if (state.needsChangeKind && state.choice == RoomChoice.ROOM) {
                HorizontalDivider(color = tokens.dividerHairline)
                Text("What changed?", style = MaterialTheme.typography.titleSmall, color = tokens.headingInk)
                OptionRow("I moved to another room", state.change == ChangeKind.MOVED, "room_change_moved") { onChange(ChangeKind.MOVED) }
                if (state.change == ChangeKind.MOVED) {
                    OutlinedButton(onClick = onPickDate, shape = ShapeSmall, modifier = Modifier.heightIn(min = 48.dp).testTag("room_moved_on")) {
                        Text("Moved on ${state.movedOn.format(DAY)}")
                    }
                }
                OptionRow("The saved room is wrong", state.change == ChangeKind.CORRECTION, "room_change_correction") { onChange(ChangeKind.CORRECTION) }
            }
            state.saveError?.let {
                Surface(shape = ShapeInnerSlot, color = tokens.errorSoftBg, modifier = Modifier.fillMaxWidth()) {
                    Text(it, Modifier.padding(12.dp).testTag("room_save_error"), color = tokens.errorSoftInk, style = MaterialTheme.typography.bodyMedium)
                }
            }
            LoadingButton(
                onClick = onSubmit,
                loading = state.saving,
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("room_submit"),
                shape = ShapeSmall,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary, contentColor = tokens.onBrandPrimary)
            ) { Text(if (state.saving) "Saving" else "Save room details") }
            if (!gate && s.changesLeft in 1..2) {
                Text("You can change your room details ${s.changesLeft} more time${if (s.changesLeft == 1) "" else "s"} this period. After that, ask the hostel office.",
                    style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk)
            }
        }
    }
}

@Composable
private fun OptionRow(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = LocalHostelTokens.current.bodyInk)
    }
}

@Composable
private fun InfoSlot(label: String, value: String, sub: String?) {
    val tokens = LocalHostelTokens.current
    Surface(shape = ShapeInnerSlot, color = tokens.tonalWellFill, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = tokens.subtitleInk)
                Text(value, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, color = tokens.headingInk)
            }
            sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk) }
        }
    }
}

@Composable
private fun ErrorPanel(message: String, onRetry: () -> Unit) {
    val tokens = LocalHostelTokens.current
    Surface(shape = ShapeBentoTile, color = tokens.errorSoftBg, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(message, color = tokens.errorSoftInk, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("room_load_error"))
            OutlinedButton(onClick = onRetry, shape = ShapeSmall, modifier = Modifier.heightIn(min = 48.dp).testTag("room_retry")) { Text("Try again") }
        }
    }
}

// ── Inbox ───────────────────────────────────────────────────────────────

private fun categoryLabel(c: String) = when (c) {
    "ROOM_UPDATE" -> "Room update"
    "MESS_BILL" -> "Mess bill"
    "MESS_UPDATE" -> "Mess update"
    "ADMINISTRATIVE" -> "Hostel office"
    "MESS_REDUCTION" -> "Mess reduction"
    else -> "Announcement"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    onBack: () -> Unit,
    onOpenLink: (String) -> Unit,
    viewModel: InboxViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf<Long?>(null) }

    Scaffold(
        containerColor = tokens.canvasBg,
        topBar = {
            TopAppBar(
                title = { Text(if (state.unread > 0) "Notifications (${state.unread} unread)" else "Notifications") },
                navigationIcon = { IconButton(onClick = onBack, modifier = Modifier.testTag("inbox_back")) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                actions = { if (state.unread > 0) TextButton(onClick = viewModel::markAllRead) { Text("Mark all read") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.canvasBg)
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).testTag("inbox_screen")) {
            when {
                state.loading && state.items.isEmpty() -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = tokens.brandPrimary)
                state.error != null && state.items.isEmpty() -> Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(state.error ?: "", color = tokens.errorSoftInk, modifier = Modifier.testTag("inbox_error"))
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = viewModel::refresh, shape = ShapeSmall, modifier = Modifier.heightIn(min = 48.dp)) { Text("Try again") }
                }
                state.items.isEmpty() -> Text(
                    "No notifications yet. Messages from the hostel office appear here.",
                    Modifier.align(Alignment.Center).padding(24.dp), color = tokens.subtitleInk
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.items, key = { it.id }) { item ->
                        InboxCard(
                            item = item,
                            expanded = expanded == item.id,
                            onClick = {
                                expanded = if (expanded == item.id) null else item.id
                                viewModel.markRead(item)
                            },
                            onOpenLink = onOpenLink
                        )
                    }
                    if (state.hasNext) item {
                        LaunchedEffect(state.items.size) { viewModel.loadMore() }
                        Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(24.dp), color = tokens.brandPrimary, strokeWidth = 2.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InboxCard(item: InboxItemDto, expanded: Boolean, onClick: () -> Unit, onOpenLink: (String) -> Unit) {
    val tokens = LocalHostelTokens.current
    val unread = item.readAt == null
    Surface(
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, if (unread) tokens.brandPrimary.copy(alpha = 0.45f) else tokens.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics { contentDescription = (if (unread) "Unread. " else "") + item.title }
            .testTag("inbox_item_${item.id}")
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (unread) {
                    Box(Modifier.size(8.dp).background(tokens.brandPrimary, CircleShape))
                    Spacer(Modifier.width(8.dp))
                }
                Text(categoryLabel(item.category), style = MaterialTheme.typography.labelMedium, color = tokens.subtitleInk, modifier = Modifier.weight(1f))
                Text(dayTimeText(item.createdAt) ?: "", style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
            }
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = if (unread) FontWeight.Bold else FontWeight.SemiBold, color = tokens.headingInk)
            Text(item.body, style = MaterialTheme.typography.bodyMedium, color = tokens.bodyInk, maxLines = if (expanded) Int.MAX_VALUE else 2)
            val link = item.deepLink
            if (expanded && link != null && link != "notifications") {
                TextButton(onClick = { onOpenLink(link) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (link == "room") "Open room details" else "Open")
                }
            }
        }
    }
}
