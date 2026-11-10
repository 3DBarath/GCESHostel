package com.barath.gceshostel.ui.screen

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AnnouncementLevel
import com.barath.gceshostel.ui.components.SkeletonCard
import com.barath.gceshostel.ui.components.LoadingButton
import java.text.SimpleDateFormat
import java.util.*

import androidx.compose.ui.unit.sp
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnouncementScreen(
    viewModel: AnnouncementViewModel = hiltViewModel(),
    onShowToast: (String) -> Unit
) {
    val tokens = LocalHostelTokens.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            Log.d("Announcement Error", it)
            onShowToast(it)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Announcements",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = tokens.headingInk
                        )
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = tokens.canvasBg
                )
            )
        },
        containerColor = tokens.canvasBg,
        floatingActionButton = {
            if (uiState.userCapabilities?.canSend == true) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = tokens.brandPrimary,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Create Announcement")
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
                        modifier = Modifier.size(64.dp),
                        tint = tokens.subtitleInk
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "No announcements yet",
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.subtitleInk
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.announcements, key = { it.id }) { announcement ->
                        AnnouncementCard(announcement = announcement)
                    }
                    
                    if (uiState.hasMore) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                LoadingButton(
                                    onClick = { viewModel.loadMore() },
                                    shape = RoundedCornerShape(12.dp),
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

    if (showCreateDialog) {
        CreateAnnouncementDialog(
            uiState = uiState,
            viewModel = viewModel,
            onDismiss = { showCreateDialog = false },
            onSendSuccess = {
                showCreateDialog = false
                Toast.makeText(context, "Announcement Sent!", Toast.LENGTH_LONG).show()
            }
        )
    }
}

@Composable
fun AnnouncementCard(announcement: com.barath.common.dto.AnnouncementResponse) {
    val accentColor = when (announcement.level) {
        AnnouncementLevel.ALL -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.secondary
    }
    val accent = accentColor

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(
                    color = accent,
                    topLeft = Offset(0f, 0f),
                    size = androidx.compose.ui.geometry.Size(6.dp.toPx(), size.height)
                )
            },
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 12.dp, bottomStart = 4.dp, bottomEnd = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = announcement.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                SuggestionChip(
                    onClick = {},
                    label = {
                        Text(
                            text = announcement.level.name,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )
                    },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = accentColor.copy(alpha = 0.15f),
                        labelColor = accentColor
                    ),
                    border = null
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = announcement.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = formatAnnouncementDate(announcement.date),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

// Cached formatters to avoid re-allocation on every call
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateAnnouncementDialog(
    uiState: AnnouncementUiState,
    viewModel: AnnouncementViewModel,
    onDismiss: () -> Unit,
    onSendSuccess: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "New Announcement",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )


                OutlinedTextField(
                    value = uiState.title,
                    onValueChange = viewModel::onTitleChange,
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth()
                )


                OutlinedTextField(
                    value = uiState.message,
                    onValueChange = viewModel::onMessageChange,
                    label = { Text("Message") },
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
                        style = MaterialTheme.typography.bodySmall
                    )

                    OutlinedTextField(
                        value = uiState.dept ?: "",
                        onValueChange = viewModel::onDeptChange,
                        label = { Text("Department (e.g., CSE)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = uiState.year ?: "",
                        onValueChange = viewModel::onYearChange,
                        label = { Text("Year (1-4)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = uiState.gender ?: "",
                        onValueChange = viewModel::onGenderChange,
                        label = { Text("Gender (Male/Female)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LoadingButton(
                        onClick = {
                            viewModel.sendAnnouncement(onSuccess = onSendSuccess)
                        },
                        loading = uiState.isLoading,
                        enabled = uiState.title.isNotBlank() && uiState.message.isNotBlank()
                    ) {
                        Text("Send")
                    }
                }
            }
        }
    }
}