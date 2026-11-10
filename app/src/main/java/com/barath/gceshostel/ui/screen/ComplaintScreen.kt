package com.barath.gceshostel.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.ComplaintType
import com.barath.common.dto.ComplaintDTO
import com.barath.gceshostel.ui.components.ExpressiveButton
import com.barath.gceshostel.ui.components.ExpressiveCard
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.StudentDetailsDialog
import com.barath.gceshostel.ui.theme.AppShapes
import com.barath.gceshostel.ui.viewmodel.ComplaintUiState
import com.barath.gceshostel.ui.viewmodel.ComplaintViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

import androidx.compose.ui.unit.sp
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComplaintScreen(
    onNavigateBack: () -> Unit,
    viewModel: ComplaintViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val roleData by viewModel.userRoleData.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val isUpdating by viewModel.isUpdating.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showCreateSheet by remember { mutableStateOf(false) }
    var updateComplaintId by remember { mutableStateOf<Long?>(null) }
    var viewStudentId by remember { mutableStateOf<String?>(null) }

    var selectedFilter by remember { mutableStateOf("ALL") }
    val filters = listOf("ALL", "PENDING", "IN_PROGRESS", "RESOLVED", "REJECTED")

    Scaffold(
        topBar = NavBackTopBar(
            title = "Complaints",
            onNavBack = onNavigateBack
        ),
        floatingActionButton = {
            if (roleData?.canPost == true) {
                ExtendedFloatingActionButton(
                    onClick = { showCreateSheet = true },
                    containerColor = tokens.brandPrimary,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(100.dp),
                    icon = { Icon(Icons.Default.Add, contentDescription = "New Complaint") },
                    text = { Text("New", fontWeight = FontWeight.Bold) }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = tokens.canvasBg,
        modifier = Modifier.fillMaxSize()
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filters) { filter ->
                    val isSelected = selectedFilter == filter
                    Surface(
                        onClick = { selectedFilter = filter },
                        shape = RoundedCornerShape(100.dp),
                        color = if (isSelected) tokens.brandPrimary else tokens.cardSurface,
                        border = if (!isSelected) androidx.compose.foundation.BorderStroke(1.dp, tokens.tonalWellFill) else null,
                        modifier = Modifier.height(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(
                                text = filter.replace("_", " "),
                                style = androidx.compose.ui.text.TextStyle(
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else tokens.subtitleInk
                                )
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize().weight(1f)) {
                when (val state = uiState) {
                    is ComplaintUiState.Loading -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    is ComplaintUiState.Error -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                                modifier = Modifier.size(72.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.Warning,
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.height(16.dp))
                            FilledTonalButton(
                                onClick = { viewModel.loadComplaints() },
                                shape = AppShapes.medium
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                    is ComplaintUiState.Success -> {
                        val filteredComplaints = remember(state.complaints, selectedFilter) {
                            state.complaints.filter {
                                selectedFilter == "ALL" || it.status == selectedFilter
                            }
                        }

                        if (filteredComplaints.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
                                    modifier = Modifier.size(72.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.Assignment,
                                            contentDescription = "No complaints",
                                            modifier = Modifier.size(36.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = if (selectedFilter == "ALL") "No complaints reported" else "No ${selectedFilter.replace("_", " ").lowercase()} complaints",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (roleData?.canPost == true) "Tap '+ New' below to lodge a complaint." else "All complaints have been resolved or filtered.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            val successState = state
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(filteredComplaints, key = { it.id }) { complaint ->
                                    ComplaintCard(
                                        complaint = complaint,
                                        isAdmin = roleData?.isAdminOrMaintenance == true,
                                        onUpdateClick = {
                                            updateComplaintId = complaint.id
                                        },
                                        onStudentClick = { studentId ->
                                            viewStudentId = studentId
                                        }
                                    )
                                }

                                if (successState.hasMore) {
                                    item {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            LoadingButton(
                                                onClick = { viewModel.loadMore() },
                                                shape = AppShapes.medium,
                                                loading = successState.isLoadingMore
                                            ) {
                                                Icon(
                                                    Icons.Default.ExpandMore,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Load More")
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

        if (showCreateSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showCreateSheet = false },
                sheetState = sheetState,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                CreateComplaintForm(
                    isLoading = isSubmitting,
                    onSubmit = { type, location, desc ->
                        viewModel.submitComplaint(type, location, desc) { success, msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                            if (success) {
                                showCreateSheet = false
                            }
                        }
                    },
                    onCancel = { showCreateSheet = false }
                )
            }
        }

        updateComplaintId?.let { cid ->
            val complaint = (uiState as? ComplaintUiState.Success)?.complaints?.find { it.id == cid }
            if (complaint != null) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = { updateComplaintId = null },
                    sheetState = sheetState,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    UpdateComplaintForm(
                        complaint = complaint,
                        isLoading = isUpdating,
                        onSubmit = { newStatus, remarks ->
                            viewModel.updateComplaintStatus(cid, newStatus, remarks) { success, msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                if (success) {
                                    updateComplaintId = null
                                }
                            }
                        },
                        onCancel = { updateComplaintId = null }
                    )
                }
            }
        }

        viewStudentId?.let { studentId ->
            StudentDetailsDialog(
                studentId = studentId,
                onDismiss = { viewStudentId = null }
            )
        }
    }
}

@Composable
fun ComplaintCard(
    complaint: ComplaintDTO,
    isAdmin: Boolean,
    onUpdateClick: () -> Unit,
    onStudentClick: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExpressiveCard(
        onClick = { expanded = !expanded },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = AppShapes.large
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Type and Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val (typeIcon, typeColor) = getComplaintTypeVisuals(complaint.type)
                    Surface(
                        shape = CircleShape,
                        color = typeColor.copy(alpha = 0.15f),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = typeIcon,
                                contentDescription = null,
                                tint = typeColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = formatComplaintTypeName(complaint.type),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBadge(status = complaint.status)
                    Icon(
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // SubHeader: Date & Location preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Outlined.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatDate(complaint.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!complaint.location.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Outlined.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = complaint.location!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    // Body: Description
                    Text(
                        text = complaint.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Footer: Sender & Assigned info
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isAdmin) {
                            Column(
                                modifier = Modifier
                                    .clip(AppShapes.small)
                                    .clickable { onStudentClick(complaint.senderId) }
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Person,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${complaint.senderName} (${complaint.senderId})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (complaint.senderDept != null && complaint.senderYear != null) {
                                    Text(
                                        text = "${complaint.senderDept} • Year ${complaint.senderYear}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 20.dp)
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        if (complaint.assignedStaffName != null) {
                            Surface(
                                shape = AppShapes.small,
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Build,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = complaint.assignedStaffName!!,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    // Admin Remarks
                    if (!complaint.adminRemarks.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = AppShapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Remarks",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = complaint.adminRemarks!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    if (isAdmin) {
                        ExpressiveButton(
                            onClick = onUpdateClick,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            shape = AppShapes.medium,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Text("Update Status", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusBadge(status: String) {
    val (bgColor, textColor) = when (status) {
        "PENDING" -> Color(0xFFF59E0B).copy(alpha = 0.15f) to Color(0xFFD97706)
        "IN_PROGRESS" -> Color(0xFF3B82F6).copy(alpha = 0.15f) to Color(0xFF2563EB)
        "RESOLVED" -> Color(0xFF10B981).copy(alpha = 0.15f) to Color(0xFF059669)
        "REJECTED" -> Color(0xFFEF4444).copy(alpha = 0.15f) to Color(0xFFDC2626)
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = AppShapes.medium,
        color = bgColor,
        contentColor = textColor
    ) {
        Text(
            text = status.replace("_", " "),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun formatComplaintTypeName(type: ComplaintType): String = when (type) {
    ComplaintType.ELECTRIC -> "Electrical"
    ComplaintType.MISSING_ITEM -> "Missing Item"
    ComplaintType.FLOOR -> "Floor / Washroom"
    ComplaintType.GENERAL -> "General"
    ComplaintType.ALL -> "All"
    ComplaintType.NONE -> "None"
}

@Composable
private fun getComplaintTypeVisuals(type: ComplaintType): Pair<androidx.compose.ui.graphics.vector.ImageVector, Color> {
    return when (type) {
        ComplaintType.ELECTRIC -> Icons.Default.Bolt to Color(0xFFEAB308)
        ComplaintType.MISSING_ITEM -> Icons.Outlined.Search to Color(0xFF8B5CF6)
        ComplaintType.FLOOR -> Icons.Outlined.HomeWork to Color(0xFF06B6D4)
        ComplaintType.GENERAL -> Icons.Outlined.Info to MaterialTheme.colorScheme.primary
        else -> Icons.Outlined.Info to MaterialTheme.colorScheme.primary
    }
}

private val formatIn = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
private val formatOut = SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.getDefault())

private fun formatDate(isoString: String): String {
    return try {
        synchronized(formatIn) {
            val date = formatIn.parse(isoString) ?: return isoString
            formatOut.format(date)
        }
    } catch (e: Exception) {
        isoString
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateComplaintForm(
    isLoading: Boolean,
    onSubmit: (ComplaintType, String?, String) -> Unit,
    onCancel: () -> Unit
) {
    var selectedType by remember { mutableStateOf(ComplaintType.GENERAL) }
    var location by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "New Complaint",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            OutlinedTextField(
                value = formatComplaintTypeName(selectedType),
                onValueChange = {},
                readOnly = true,
                label = { Text("Category") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                colors = OutlinedTextFieldDefaults.colors(),
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth(),
                shape = AppShapes.medium
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                ComplaintType.values()
                    .filter { it != ComplaintType.ALL && it != ComplaintType.NONE }
                    .forEach { type ->
                        DropdownMenuItem(
                            text = { Text(formatComplaintTypeName(type)) },
                            onClick = {
                                selectedType = type
                                expanded = false
                            }
                        )
                    }
            }
        }

        OutlinedTextField(
            value = location,
            onValueChange = { location = it },
            label = { Text("Location (Optional)") },
            placeholder = { Text("e.g. Room 204, 1st Floor Restroom") },
            leadingIcon = { Icon(Icons.Outlined.LocationOn, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = AppShapes.medium
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description") },
            placeholder = {
                val placeholderText = when (selectedType) {
                    ComplaintType.ELECTRIC -> "Describe the electrical issue (e.g. fan not working, switch damaged)..."
                    ComplaintType.FLOOR -> "Describe the floor/washroom issue (e.g. water tap leak, cleaning needed)..."
                    ComplaintType.MISSING_ITEM -> "Describe the lost item and where it was last seen..."
                    else -> "Please describe the issue..."
                }
                Text(placeholderText)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            maxLines = 5,
            shape = AppShapes.medium
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onCancel,
                shape = AppShapes.medium
            ) {
                Text("Cancel")
            }
            Spacer(Modifier.width(8.dp))
            LoadingButton(
                onClick = { onSubmit(selectedType, location.takeIf { it.isNotBlank() }, description) },
                enabled = description.isNotBlank(),
                loading = isLoading,
                shape = AppShapes.medium
            ) {
                Text("Submit Complaint", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateComplaintForm(
    complaint: ComplaintDTO,
    isLoading: Boolean,
    onSubmit: (String, String?) -> Unit,
    onCancel: () -> Unit
) {
    var selectedStatus by remember { mutableStateOf(complaint.status) }
    var remarks by remember { mutableStateOf(complaint.adminRemarks ?: "") }
    var expanded by remember { mutableStateOf(false) }
    val statuses = listOf("PENDING", "IN_PROGRESS", "RESOLVED", "REJECTED")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Update Complaint Status",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            OutlinedTextField(
                value = selectedStatus.replace("_", " "),
                onValueChange = {},
                readOnly = true,
                label = { Text("Status") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                colors = OutlinedTextFieldDefaults.colors(),
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth(),
                shape = AppShapes.medium
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                statuses.forEach { status ->
                    DropdownMenuItem(
                        text = { Text(status.replace("_", " ")) },
                        onClick = {
                            selectedStatus = status
                            expanded = false
                        }
                    )
                }
            }
        }

        OutlinedTextField(
            value = remarks,
            onValueChange = { remarks = it },
            label = { Text("Staff / Admin Remarks (Optional)") },
            placeholder = { Text("Add any notes or resolution details for the student...") },
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            maxLines = 5,
            shape = AppShapes.medium
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onCancel,
                shape = AppShapes.medium
            ) {
                Text("Cancel")
            }
            Spacer(Modifier.width(8.dp))
            LoadingButton(
                onClick = { onSubmit(selectedStatus, remarks.takeIf { it.isNotBlank() }) },
                loading = isLoading,
                shape = AppShapes.medium
            ) {
                Text("Update", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
