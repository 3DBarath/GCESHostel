package com.barath.gceshostel.ui.screen

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AnnouncementLevel
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.SkeletonCard
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnouncementScreen(
    viewModel: AnnouncementViewModel = hiltViewModel(),
    onShowToast: (String) -> Unit
) {
    val tokens = LocalHostelTokens.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            Log.d("Announcement Error", it)
            onShowToast(it)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg)
    ) {
        HostelAmbientBackdrop(tokens = tokens)

        Scaffold(
            topBar = NavBackTopBar("Announcements", onNavBack = LocalOnBack.current),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = Color.Transparent,
            floatingActionButton = {
                if (uiState.userCapabilities?.canSend == true) {
                    FloatingActionButton(
                        onClick = { showCreateDialog = true },
                        containerColor = tokens.brandPrimary,
                        contentColor = tokens.onBrandPrimary,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("announcement_add_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Create Announcement")
                    }
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize()
                ) {
                    if (uiState.isLoading && uiState.announcements.isEmpty()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            repeat(4) { SkeletonCard(lines = 3) }
                        }
                    } else if (uiState.announcements.isEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.Notifications,
                                contentDescription = "No Announcements",
                                modifier = Modifier.size(56.dp),
                                tint = tokens.subtitleInk
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                "No announcements yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.subtitleInk
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp)
                        ) {
                            itemsIndexed(
                                items = uiState.announcements,
                                key = { _, it -> it.id },
                                contentType = { _, _ -> "announcement_card" }
                            ) { index, announcement ->
                                AnnouncementCard(
                                    announcement = announcement,
                                    modifier = Modifier.animateItem()
                                )
                                if (index < uiState.announcements.lastIndex) {
                                    HorizontalDivider(
                                        color = tokens.dividerHairline,
                                        modifier = Modifier.padding(horizontal = 20.dp)
                                    )
                                }
                            }

                            if (uiState.hasMore) {
                                item(key = "load_more", contentType = "load_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        LoadingButton(
                                            onClick = { viewModel.loadMore() },
                                            shape = ShapeInnerSlot,
                                            loading = uiState.isLoadingMore
                                        ) {
                                            Text("Load More", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateAnnouncementDialog(
            uiState = uiState,
            viewModel = viewModel,
            onDismiss = { showCreateDialog = false },
            onSendSuccess = {
                showCreateDialog = false
                scope.launch {
                    snackbarHostState.showSnackbar("Announcement sent")
                }
            }
        )
    }
}

@Composable
fun AnnouncementCard(
    announcement: com.barath.common.dto.AnnouncementResponse,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    val isAll = announcement.level == AnnouncementLevel.ALL
    val accentBg = if (isAll) tokens.brandContainerActive else tokens.tonalWellFill
    val accentInk = if (isAll) tokens.onBrandContainerActive else tokens.brandPrimary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .semantics(mergeDescendants = true) {}
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(ShapePill)
                .background(accentInk)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = announcement.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = ShapePill,
                    color = accentBg
                ) {
                    Text(
                        text = announcement.level.name,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = announcement.message,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.bodyInk
            )

            Spacer(modifier = Modifier.height(8.dp))

            val formattedDate = remember(announcement.date) { formatAnnouncementDate(announcement.date) }
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.subtitleInk
            )
        }
    }
}

private val dateFormat = ThreadLocal.withInitial { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
private val displayFormat = ThreadLocal.withInitial { SimpleDateFormat("d MMM", Locale.getDefault()) }

fun formatAnnouncementDate(rawDate: String): String {
    return try {
        val date = dateFormat.get().parse(rawDate) ?: return rawDate
        val today = Calendar.getInstance()
        val cal = Calendar.getInstance().apply { time = date }
        when {
            today.get(Calendar.DATE) == cal.get(Calendar.DATE) &&
                    today.get(Calendar.MONTH) == cal.get(Calendar.MONTH) &&
                    today.get(Calendar.YEAR) == cal.get(Calendar.YEAR) -> "Today"

            today.get(Calendar.DATE) - cal.get(Calendar.DATE) == 1 &&
                    today.get(Calendar.MONTH) == cal.get(Calendar.MONTH) &&
                    today.get(Calendar.YEAR) == cal.get(Calendar.YEAR) -> "Yesterday"

            else -> displayFormat.get().format(date)
        }
    } catch (e: Exception) {
        rawDate
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateAnnouncementDialog(
    uiState: AnnouncementUiState,
    viewModel: AnnouncementViewModel,
    onDismiss: () -> Unit,
    onSendSuccess: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    val focusManager = LocalFocusManager.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
            shape = ShapeHeroCard,
            color = tokens.cardSurface,
            border = BorderStroke(1.dp, tokens.cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
                    .imeNestedScroll(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "New Announcement",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk,
                    modifier = Modifier.semantics { heading() }
                )

                OutlinedTextField(
                    value = uiState.title,
                    onValueChange = viewModel::onTitleChange,
                    label = { Text("Title") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    singleLine = true,
                    shape = ShapeInnerSlot,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = uiState.message,
                    onValueChange = viewModel::onMessageChange,
                    label = { Text("Message") },
                    shape = ShapeInnerSlot,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                )

                val userCaps = uiState.userCapabilities
                val canSendFull = userCaps?.sendAccessControl == AnnouncementLevel.FULL
                var showLevelDropdown by remember { mutableStateOf(false) }

                ExposedDropdownMenuBox(
                    expanded = showLevelDropdown && canSendFull,
                    onExpandedChange = { if (canSendFull) showLevelDropdown = !showLevelDropdown }
                ) {
                    OutlinedTextField(
                        value = uiState.level.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Target Level") },
                        trailingIcon = {
                            if (canSendFull) ExposedDropdownMenuDefaults.TrailingIcon(expanded = showLevelDropdown)
                        },
                        shape = ShapeInnerSlot,
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth(),
                        enabled = canSendFull
                    )
                    if (canSendFull) {
                        ExposedDropdownMenu(
                            expanded = showLevelDropdown,
                            onDismissRequest = { showLevelDropdown = false }
                        ) {
                            AnnouncementLevel.entries.forEach { level ->
                                DropdownMenuItem(
                                    text = { Text(level.name) },
                                    onClick = {
                                        viewModel.onLevelChange(level)
                                        showLevelDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (uiState.level == AnnouncementLevel.FULL) {
                    Text(
                        "Targeting Filters",
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.brandPrimary
                    )

                    OutlinedTextField(
                        value = uiState.dept ?: "",
                        onValueChange = viewModel::onDeptChange,
                        label = { Text("Department") },
                        placeholder = { Text("e.g., CSE") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                        singleLine = true,
                        shape = ShapeInnerSlot,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = uiState.year ?: "",
                        onValueChange = viewModel::onYearChange,
                        label = { Text("Year") },
                        placeholder = { Text("1–4") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                        singleLine = true,
                        shape = ShapeInnerSlot,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = uiState.gender ?: "",
                        onValueChange = viewModel::onGenderChange,
                        label = { Text("Gender") },
                        placeholder = { Text("Male / Female") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        singleLine = true,
                        shape = ShapeInnerSlot,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = ShapeInnerSlot,
                        border = BorderStroke(1.dp, tokens.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Cancel", color = tokens.headingInk)
                    }
                    LoadingButton(
                        onClick = {
                            viewModel.sendAnnouncement(onSuccess = onSendSuccess)
                        },
                        loading = uiState.isLoading,
                        enabled = uiState.title.isNotBlank() && uiState.message.isNotBlank(),
                        shape = ShapeInnerSlot,
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Text("Send")
                    }
                }
            }
        }
    }
}