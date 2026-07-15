package com.barath.gceshostel.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.barath.gceshostel.ui.components.ExpressiveCard
import com.barath.gceshostel.ui.components.ExpressiveScaffold
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.StudentDetailsDialog
import com.barath.gceshostel.ui.viewmodel.ComplaintUiState
import com.barath.gceshostel.ui.viewmodel.ComplaintViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComplaintScreen(
    onNavigateBack: () -> Unit,
    viewModel: ComplaintViewModel = hiltViewModel()
) {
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

    ExpressiveScaffold(
        topBar = {
            TopAppBar(
                title = { Text("Complaints", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        floatingActionButton = {
            if (roleData?.canPost == true) {
                ExtendedFloatingActionButton(
                    onClick = { showCreateSheet = true },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    icon = { Icon(Icons.Default.Add, contentDescription = "New Complaint") },
                    text = { Text("New") }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = Modifier.fillMaxSize()
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filters) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.replace("_", " ")) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            Box(modifier = Modifier.fillMaxSize().weight(1f)) {
                when (val state = uiState) {
                    is ComplaintUiState.Loading -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    is ComplaintUiState.Error -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Outlined.Warning, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.height(8.dp))
                            Text(text = state.message, color = MaterialTheme.colorScheme.error)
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
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle, 
                                    contentDescription = "No complaints",
                                    modifier = Modifier.size(64.dp),
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = if (selectedFilter == "ALL") "No complaints found!" else "No $selectedFilter complaints.",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            val successState = state
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(filteredComplaints, key = { it.id }) { complaint ->
                                    ComplaintCard(
                                        complaint = complaint,
                                        isAdmin = roleData?.isAdminOrMaintenance == true,
                                        onUpdateClick = { 
                                            updateComplaintId = complaint.id 
                                        },
                                        onStudentClick = { rollNo ->
                                            viewStudentId = rollNo
                                        }
                                    )
                                }
                                
                                if (successState.hasMore) {
                                    item {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (successState.isLoadingMore) {
                                                CircularProgressIndicator(modifier = Modifier.size(32.dp))
                                            } else {
                                                OutlinedButton(
                                                    onClick = { viewModel.loadMore() },
                                                    shape = RoundedCornerShape(12.dp)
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
        }

        if (showCreateSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showCreateSheet = false },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface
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
                    containerColor = MaterialTheme.colorScheme.surface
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
                rollNumber = studentId,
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
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        elevation = 0.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Type and Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Info, 
                        contentDescription = null, 
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = complaint.type.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = getStatusColor(complaint.status).copy(alpha = 0.15f),
                        contentColor = getStatusColor(complaint.status)
                    ) {
                        Text(
                            text = complaint.status,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            // SubHeader: Date always visible
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Outlined.DateRange, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = formatDate(complaint.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    
                    if (!complaint.location.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Outlined.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = complaint.location!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    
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
                                modifier = Modifier.clickable { onStudentClick(complaint.senderId) },
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Outlined.Person, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "${complaint.senderName} (${complaint.senderId})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (complaint.senderDept != null && complaint.senderYear != null) {
                                    Text(
                                        text = "${complaint.senderDept} - Year ${complaint.senderYear}",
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
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.tertiary)
                                Text(
                                    text = complaint.assignedStaffName!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                    
                    // Admin Remarks
                    if (!complaint.adminRemarks.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "${complaint.adminRemarks}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    if (isAdmin) {
                        Button(
                            onClick = onUpdateClick,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Edit Status")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun getStatusColor(status: String): Color = when (status) {
    "PENDING" -> Color(0xFFF59E0B)
    "IN_PROGRESS" -> Color(0xFF3B82F6)
    "RESOLVED" -> Color(0xFF10B981)
    "REJECTED" -> Color(0xFFEF4444)
    else -> Color.Gray
}

private val formatIn = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
private val formatOut = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())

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
            .padding(24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("New Complaint", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            OutlinedTextField(
                value = if (selectedType == ComplaintType.GENERAL) "GENERAL / COMMON (Mess, Auditorium, Generic)" else selectedType.name,
                onValueChange = {},
                readOnly = true,
                label = { Text("Category") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                ComplaintType.values().filter { it != ComplaintType.ALL && it != ComplaintType.NONE }.forEach { type ->
                    DropdownMenuItem(
                        text = {
                            val displayText = if (type == ComplaintType.GENERAL) "GENERAL / COMMON (Mess, Auditorium, Generic)" else type.name
                            Text(displayText)
                        },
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
            label = { Text("Location (e.g. Room 101, Washroom C)") },
            leadingIcon = { Icon(Icons.Outlined.LocationOn, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description") },
            placeholder = {
                val placeholderText = when (selectedType) {
                    ComplaintType.FLOOR -> "Please describe the floor issue (e.g. Restroom, Wifi, Hall)..."
                    else -> "Please describe the issue..."
                }
                Text(placeholderText)
            },
            modifier = Modifier.fillMaxWidth().height(120.dp),
            maxLines = 5,
            shape = RoundedCornerShape(12.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
            Spacer(Modifier.width(8.dp))
            LoadingButton(
                onClick = { onSubmit(selectedType, location.takeIf { it.isNotBlank() }, description) },
                enabled = description.isNotBlank(),
                loading = isLoading,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Submit Complaint")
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
            .padding(24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Update Status", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            OutlinedTextField(
                value = selectedStatus,
                onValueChange = {},
                readOnly = true,
                label = { Text("Status") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                statuses.forEach { status ->
                    DropdownMenuItem(
                        text = { Text(status) },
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
            label = { Text("Admin Remarks (Optional)") },
            placeholder = { Text("Add any notes for the user...") },
            modifier = Modifier.fillMaxWidth().height(120.dp),
            maxLines = 5,
            shape = RoundedCornerShape(12.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
            Spacer(Modifier.width(8.dp))
            LoadingButton(
                onClick = { onSubmit(selectedStatus, remarks.takeIf { it.isNotBlank() }) },
                loading = isLoading,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Update")
            }
        }
    }
}