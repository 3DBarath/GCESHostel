package com.barath.gceshostel.ui.screen.room

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.data.model.room.RoomStatusDto
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.HostelCircleIconButton
import com.barath.gceshostel.ui.components.HostelSegmentedTabBar
import com.barath.gceshostel.ui.components.HostelSegmentedTabItem
import com.barath.gceshostel.ui.components.HostelSubScreenScaffold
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

private fun dayText(iso: String?): String? = iso?.let {
    runCatching { LocalDate.parse(it).format(DAY) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(it).atZoneSameInstant(ZoneId.systemDefault()).format(DAY) }.getOrNull()
}

@Composable
fun RoomGateHost(onLogout: () -> Unit) {
    var showInbox by rememberSaveable { mutableStateOf(false) }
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

    val contentBody: @Composable (PaddingValues) -> Unit = { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("room_screen"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when {
                    state.loading && state.status == null -> {
                        Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = tokens.brandPrimary)
                        }
                    }
                    state.status == null -> {
                        RoomErrorPanel(
                            message = state.loadError ?: "Could not load room details.",
                            onRetry = viewModel::load
                        )
                    }
                    else -> {
                        val s = state.status!!
                        StatusContextBanner(s)
                        RoomForm(
                            state = state,
                            status = s,
                            onRoomInput = viewModel::onRoomInput,
                            onChoice = viewModel::onChoice,
                            onChange = viewModel::onChange,
                            onPickDate = { pickDate = true },
                            onKeepPrevious = viewModel::keepPrevious,
                            onSubmit = { focus.clearFocus(); viewModel.submit() }
                        )
                    }
                }
            }
        }
    }

    if (!gate && onBack != null) {
        HostelSubScreenScaffold(
            title = "Room",
            onNavBack = onBack,
            content = contentBody
        )
    } else {
        Box(Modifier.fillMaxSize().background(tokens.canvasBg)) {
            HostelAmbientBackdrop(tokens = tokens)
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = "Room",
                                style = MaterialTheme.typography.titleLarge,
                                color = tokens.headingInk,
                                modifier = Modifier.semantics { heading() }
                            )
                        },
                        actions = {
                            HostelCircleIconButton(
                                icon = Icons.Rounded.Notifications,
                                contentDescription = "Notifications",
                                onClick = onOpenInbox,
                                modifier = Modifier.testTag("room_gate_inbox")
                            )
                            if (onLogout != null) {
                                HostelCircleIconButton(
                                    icon = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = "Log out",
                                    onClick = { confirmLogout = true },
                                    modifier = Modifier.padding(end = 4.dp).testTag("room_gate_logout")
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                    )
                },
                content = contentBody
            )
        }
    }

    if (confirmLogout && onLogout != null) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log out?") },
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
                    picker.selectedDateMillis?.let {
                        viewModel.onMovedOn(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    pickDate = false
                }) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } }
        ) { DatePicker(state = picker) }
    }
}

@Composable
private fun StatusContextBanner(status: RoomStatusDto) {
    val tokens = LocalHostelTokens.current
    val (bg, ink, text) = when (status.state) {
        "CORRECTION_REQUESTED" -> Triple(
            tokens.errorSoftBg,
            tokens.errorSoftInk,
            status.correctionReason?.trim()?.takeIf { it.isNotEmpty() } ?: "Office requested a room correction."
        )
        "NOT_ALLOTTED" -> Triple(
            tokens.tonalWellFill,
            tokens.bodyInk,
            dayText(status.notAllottedUntil)?.let { "Not allotted until $it" } ?: "Not allotted"
        )
        "NO_PERIOD" -> Triple(tokens.tonalWellFill, tokens.subtitleInk, "Room collection is currently closed.")
        "NO_HOSTEL" -> Triple(tokens.errorSoftBg, tokens.errorSoftInk, "No hostel assigned to your profile.")
        else -> return
    }
    Surface(shape = ShapeInnerSlot, color = bg, modifier = Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = ink, modifier = Modifier.padding(14.dp))
    }
}

@Composable
private fun RoomForm(
    state: RoomUiState,
    status: RoomStatusDto,
    onRoomInput: (String) -> Unit,
    onChoice: (RoomChoice) -> Unit,
    onChange: (ChangeKind) -> Unit,
    onPickDate: () -> Unit,
    onKeepPrevious: () -> Unit,
    onSubmit: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    val current = status.current

    if (current != null && current.status == "ROOM" && status.state != "CORRECTION_REQUESTED") {
        Surface(
            shape = ShapeBentoTile,
            color = tokens.cardSurface,
            border = BorderStroke(1.dp, tokens.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Current room", style = MaterialTheme.typography.labelMedium, color = tokens.subtitleInk)
                    dayText(current.effectiveFrom)?.let {
                        Text("Since $it", style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk)
                    }
                }
                Text(
                    text = current.roomNumber.orEmpty(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
            }
        }
    }

    if (status.period == null) {
        status.previousRoom?.let { prev ->
            Surface(
                shape = ShapeBentoTile,
                color = tokens.cardSurface,
                border = BorderStroke(1.dp, tokens.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Last room", style = MaterialTheme.typography.labelMedium, color = tokens.subtitleInk, modifier = Modifier.weight(1f))
                    Text(prev, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, color = tokens.headingInk)
                }
            }
        }
        return
    }

    if (status.state == "PENDING_AFTER_PROMOTION" && status.previousRoom != null) {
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
                Column(Modifier.weight(1f)) {
                    Text("Previous room", style = MaterialTheme.typography.labelMedium, color = tokens.subtitleInk)
                    Text(
                        text = status.previousRoom!!,
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk
                    )
                }
                LoadingButton(
                    onClick = onKeepPrevious,
                    loading = state.saving,
                    enabled = !state.saving,
                    modifier = Modifier.heightIn(min = 44.dp).testTag("room_keep_previous"),
                    shape = ShapeSmall,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary, contentColor = tokens.onBrandPrimary)
                ) { Text("Confirm") }
            }
        }
    }

    Surface(
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val canDeclareNone = current == null || current.status == "NOT_ALLOTTED" || status.state == "CORRECTION_REQUESTED"
            if (canDeclareNone) {
                HostelSegmentedTabBar(
                    tabs = listOf(
                        HostelSegmentedTabItem("Room", testTag = "room_choice_room"),
                        HostelSegmentedTabItem("Not allotted", testTag = "room_choice_none")
                    ),
                    selectedIndex = if (state.choice == RoomChoice.ROOM) 0 else 1,
                    onTabSelected = { onChoice(if (it == 0) RoomChoice.ROOM else RoomChoice.NOT_ALLOTTED) },
                    height = 44.dp
                )
            }

            if (state.choice == RoomChoice.ROOM) {
                OutlinedTextField(
                    value = state.roomInput,
                    onValueChange = onRoomInput,
                    label = { Text("Room number") },
                    placeholder = { Text("B-12") },
                    singleLine = true,
                    isError = state.inputError != null,
                    supportingText = state.inputError?.let { err -> { Text(err) } },
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    shape = ShapeSmall,
                    modifier = Modifier.fillMaxWidth().testTag("room_input")
                )

                if (state.needsChangeKind) {
                    HostelSegmentedTabBar(
                        tabs = listOf(
                            HostelSegmentedTabItem("Moved", testTag = "room_change_moved"),
                            HostelSegmentedTabItem("Correction", testTag = "room_change_correction")
                        ),
                        selectedIndex = if (state.change == ChangeKind.MOVED) 0 else 1,
                        onTabSelected = { onChange(if (it == 0) ChangeKind.MOVED else ChangeKind.CORRECTION) },
                        height = 42.dp
                    )

                    if (state.change == ChangeKind.MOVED) {
                        Surface(
                            shape = ShapeInnerSlot,
                            color = tokens.tonalWellFill,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(onClick = onPickDate)
                                .testTag("room_moved_on")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    tint = tokens.subtitleInk,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Move date", style = MaterialTheme.typography.bodyMedium, color = tokens.subtitleInk, modifier = Modifier.weight(1f))
                                Text(state.movedOn.format(DAY), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tokens.headingInk)
                            }
                        }
                    }
                }
            }

            state.saveError?.let { err ->
                Surface(shape = ShapeInnerSlot, color = tokens.errorSoftBg, modifier = Modifier.fillMaxWidth()) {
                    Text(err, Modifier.padding(12.dp).testTag("room_save_error"), color = tokens.errorSoftInk, style = MaterialTheme.typography.bodySmall)
                }
            }

            LoadingButton(
                onClick = onSubmit,
                loading = state.saving,
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("room_submit"),
                shape = ShapeSmall,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary, contentColor = tokens.onBrandPrimary)
            ) { Text("Save") }
        }
    }
}

@Composable
private fun RoomErrorPanel(message: String, onRetry: () -> Unit) {
    val tokens = LocalHostelTokens.current
    Surface(shape = ShapeBentoTile, color = tokens.errorSoftBg, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(message, color = tokens.errorSoftInk, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("room_load_error"))
            OutlinedButton(onClick = onRetry, shape = ShapeSmall, modifier = Modifier.heightIn(min = 44.dp).testTag("room_retry")) {
                Text("Retry")
            }
        }
    }
}
