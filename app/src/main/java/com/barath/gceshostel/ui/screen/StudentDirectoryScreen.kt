package com.barath.gceshostel.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.ManagedStudentDTO
import com.barath.gceshostel.ui.components.ExpressiveScaffold
import com.barath.gceshostel.ui.util.InputValidator
import com.barath.gceshostel.ui.viewmodel.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDirectoryScreen(
    onNavigateBack: () -> Unit,
    onNavigateToEdit: (String) -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: ManageUsersViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isHead = uiState.userRole == "HEAD"
    val selectionMode = uiState.isSelectionMode
    val isViewingList = uiState.isViewingList
    val selectedCount = uiState.selectedStudents.size

    val scope = rememberCoroutineScope()

    val effectiveIsViewingList = isViewingList || uiState.searchQuery.isNotEmpty()

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            onShowToast(it)
            viewModel.clearMessages()
        }
    }
    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            onShowToast(it)
            viewModel.clearMessages()
        }
    }
    LaunchedEffect(Unit) {
        viewModel.loadStudents()
    }

    ExpressiveScaffold(
        topBar = {
            if (selectionMode) {
                ContextualTopBar(
                    count = selectedCount,
                    onClear = { viewModel.clearSelection() },
                    onSelectAll = { viewModel.selectAll() }
                )
            } else {
                DirectoryTopBar(
                    onBack = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            viewModel.onSearchQueryChanged("")
                        } else if (effectiveIsViewingList && !selectionMode) {
                            // Return to Dashboard if in list view and not selecting
                            viewModel.setIsViewingList(false)
                        } else {
                            onNavigateBack()
                        }
                    },
                    searchQuery = uiState.searchQuery,
                    onSearchChange = viewModel::onSearchQueryChanged,
                    isHead = isHead,
                    viewScope = uiState.viewScope,
                    onScopeChange = viewModel::setScope,
                    onFilterClick = viewModel::toggleFilterExpanded,   // <-- Changed to expand inline
                    hasActiveFilters = uiState.filterDept != null || uiState.filterYear != null || uiState.filterStatus != null || uiState.filterAttendance != null,
                    viewModel = viewModel,
                    isViewingList = effectiveIsViewingList,
                    onToggleView = { viewModel.setIsViewingList(!isViewingList) }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            if (uiState.isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                // Dashboard view
                AnimatedVisibility(
                    visible = !effectiveIsViewingList,
                    enter = androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.fadeOut()
                ) {
                    DashboardContent(
                        students = uiState.students,
                        isHead = isHead,
                        onViewAllClick = { viewModel.setIsViewingList(true) },
                        onBulkDisableClick = { viewModel.showBulkDisableClassDialog(true) },
                        onFilterClick = viewModel::toggleFilterExpanded
                    )
                }

                // List view
                AnimatedVisibility(
                    visible = effectiveIsViewingList,
                    enter = androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.fadeOut()
                ) {
                    if (uiState.students.isEmpty()) {
                        EmptyState(
                            message = if (uiState.searchQuery.isNotBlank()) "No matches found" else "No students found",
                            icon = Icons.Default.PersonOff
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 340.dp),
                            contentPadding = PaddingValues(
                                bottom = 100.dp,
                                top = 16.dp,
                                start = 16.dp,
                                end = 16.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uiState.students, key = { it.id }) { student ->
                                RichStudentCard(
                                    student = student,
                                    isSelected = uiState.selectedStudents.contains(student.id),
                                    inSelectionMode = selectionMode,
                                    onClick = {
                                        if (selectionMode) {
                                            viewModel.toggleStudentSelection(student.id)
                                        } else {
                                            onNavigateToEdit(student.id)
                                        }
                                    },
                                    onLongClick = {
                                        viewModel.toggleStudentSelection(student.id)
                                    },
                                    onEditClick = { onNavigateToEdit(student.id) }
                                )
                            }

                            item { Spacer(Modifier.height(80.dp)) }
                        }
                    }
                }
            }
        }
    }

    // Filter & Sort Section (expands at top)
    AnimatedVisibility(
        visible = uiState.isFilterExpanded,
        enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
    ) {
        FilterSortSection(
            uiState = uiState,
            onSortChange = viewModel::setSort,
            onOrderToggle = viewModel::toggleSortOrder,
            onFilterChange = { dept, year -> viewModel.loadStudents(filterDept = dept, filterYear = year) },
            onStatusChange = viewModel::setFilterStatus,
            onAttendanceChange = viewModel::setFilterAttendance,
            onClear = {
                viewModel.loadStudents(null, null)
                viewModel.setFilterStatus(null)
                viewModel.setFilterAttendance(null)
            },
            isHead = isHead
        )
    }

    AnimatedVisibility(
        visible = selectionMode,
        enter = androidx.compose.animation.slideInVertically { it },
        exit = androidx.compose.animation.slideOutVertically { it }
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter
        ) {
            SelectionBottomBar(
                count = selectedCount,
                onDisable = { viewModel.showBulkDisableClassDialog(true) },
                onDelete = { viewModel.showBulkDeleteDialog(true) },
                onClear = { viewModel.clearSelection() }
            )
        }
    }

    // Dialogs
    if (uiState.showBulkDeleteDialog) {
        val deleteCount = if (selectionMode) selectedCount else uiState.students.size
        BulkDeleteDialog(
            count = deleteCount,
            isFilterMode = !selectionMode,
            onDismiss = { viewModel.showBulkDeleteDialog(false) },
            onConfirm = {
                if (selectionMode) {
                    viewModel.deleteSelected()
                } else {
                    viewModel.bulkDeleteByFilter(uiState.filterYear, uiState.filterDept)
                }
            }
        )
    }

    if (uiState.showBulkDisableClassDialog) {
        com.barath.gceshostel.ui.components.BulkDisableClassDialog(
            onDismiss = { viewModel.showBulkDisableClassDialog(false) },
            onConfirm = { dept, year, enabled, option, date, reason ->
                viewModel.disableClass(dept, year, enabled, option, date, reason)
                viewModel.showBulkDisableClassDialog(false)
            }
        )
    }
}

@Composable
fun DashboardContent(
    students: List<ManagedStudentDTO>,
    isHead: Boolean,
    onViewAllClick: () -> Unit,
    onBulkDisableClick: () -> Unit,
    onFilterClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        SummaryMetrics(students)
        QuickActionsGrid(
            isHead = isHead,
            onViewAllClick = onViewAllClick,
            onBulkDisableClick = onBulkDisableClick,
            onFilterClick = onFilterClick
        )
    }
}

@Composable
fun SummaryMetrics(students: List<ManagedStudentDTO>) {
    val totalStudents = students.size
    val activeStudents = students.count { it.isEnabled }
    val disabledStudents = totalStudents - activeStudents
    val presentStudents = students.count { it.attendance }
    val absentStudents = totalStudents - presentStudents

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = "Dashboard",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        // Total Students Card
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .align(Alignment.CenterStart)
                ) {
                    Text("Total Students", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = totalStudents.toString(),
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(
                    imageVector = Icons.Default.Groups,
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(96.dp)
                        .offset(x = 16.dp, y = 16.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Active vs Disabled
            ElevatedCard(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .padding(16.dp)
                            .align(Alignment.CenterStart)
                    ) {
                        Text(
                            "Status",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Active: $activeStudents", style = MaterialTheme.typography.bodyMedium)
                        Text("Disabled: $disabledStudents", style = MaterialTheme.typography.bodyMedium)
                    }
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(64.dp)
                            .offset(x = 8.dp, y = 8.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.1f)
                    )
                }
            }

            // Attendance
            ElevatedCard(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .padding(16.dp)
                            .align(Alignment.CenterStart)
                    ) {
                        Text(
                            "Attendance",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Present: $presentStudents", style = MaterialTheme.typography.bodyMedium)
                        Text("Absent: $absentStudents", style = MaterialTheme.typography.bodyMedium)
                    }
                    Icon(
                        imageVector = Icons.Default.Event,
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(64.dp)
                            .offset(x = 8.dp, y = 8.dp),
                        tint = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.1f)
                    )
                }
            }
        }
    }
}

@Composable
fun QuickActionsGrid(
    isHead: Boolean,
    onViewAllClick: () -> Unit,
    onBulkDisableClick: () -> Unit,
    onFilterClick: () -> Unit
) {
    // Only show if there are actions available
    if (isHead) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = "Quick Actions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Since we only have one main action here ("Bulk Disable") and maybe others in future,
            // we can just use a Row or simple Column, but Grid is fine if we expect expansion.
            // Requirement was to remove View All and Promote.
            // So Filter is handled in TopBar usually, but user asked to remove "View All" and "Promote".
            // "Filter Directory" was in the list.

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.height(120.dp), // Adjusted height
                userScrollEnabled = false
            ) {
                item {
                    QuickActionCard(
                        icon = Icons.Default.Block,
                        label = "Bulk Disable",
                        onClick = onBulkDisableClick,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun QuickActionCard(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RichStudentCard(
    student: ManagedStudentDTO,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onEditClick: () -> Unit
) {
    val containerColor = if (isSelected)
        MaterialTheme.colorScheme.primaryContainer
    else
        MaterialTheme.colorScheme.surfaceContainer

    val statusColor = if (student.isEnabled) Color(0xFF4CAF50) else MaterialTheme.colorScheme.error
    val statusText = if (student.isEnabled) "Active" else "Disabled"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    InitialsAvatar(student.name, student.id, size = 48.dp)

                    if (inSelectionMode) {
                        if (isSelected) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(24.dp)
                                    .align(Alignment.BottomEnd)
                                    .offset(4.dp, 4.dp),
                                border = BorderStroke(
                                    2.dp,
                                    MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(4.dp)
                                )
                            }
                        }
                    } else {
                        // Status Dot
                        Surface(
                            shape = CircleShape,
                            color = statusColor,
                            modifier = Modifier
                                .size(14.dp)
                                .align(Alignment.BottomEnd)
                                .offset(2.dp, 2.dp),
                            border = BorderStroke(
                                2.dp,
                                MaterialTheme.colorScheme.surface,
                            )
                        ) {}
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (student.isProfileComplete) student.name else "Student",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (student.adminLevel != "NONE" && student.adminLevel != null) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Default.VerifiedUser,
                                contentDescription = "Admin",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = student.id,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }

//                // 3. Quick Action
//                IconButton(
//                    onClick = onEditClick,
//                    modifier = Modifier.size(32.dp)
//                ) {
//                    Icon(
//                        Icons.Default.Edit,
//                        contentDescription = "Edit",
//                        tint = MaterialTheme.colorScheme.primary
//                    )
//                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Badge(
                        text = "${student.dept} - ${student.year}",
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        textColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )

                    if (!student.isEnabled) {
                        Badge(
                            text = "Disabled",
                            color = MaterialTheme.colorScheme.errorContainer,
                            textColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    } else {
                        Badge(
                            text = "Active",
                            color = Color(0xFFE8F5E9), // Soft Green
                            textColor = Color(0xFF2E7D32)
                        )
                    }
                }

                if (!student.isProfileComplete) {
                    Text(
                        text = "Setup Pending",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun Badge(text: String, color: Color, textColor: Color) {
    Surface(
        color = color,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}


@Composable
fun SelectionBottomBar(
    count: Int,
    onDisable: () -> Unit,
    onDelete: () -> Unit,
    onClear: () -> Unit
) {
    Surface(
        tonalElevation = 8.dp,
        shadowElevation = 16.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClear) {
                    Icon(Icons.Default.Close, "Close")
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "$count Selected",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onDisable,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Text("Disable")
                }
                Button(
                    onClick = onDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DirectoryTopBar(
    onBack: () -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    isHead: Boolean,
    viewScope: ViewScope,
    onScopeChange: (ViewScope) -> Unit,
    onFilterClick: () -> Unit,
    hasActiveFilters: Boolean,
    viewModel: ManageUsersViewModel,
    isViewingList: Boolean = false,
    onToggleView: () -> Unit
) {
    Column(
        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
    ) {
        TopAppBar(
            title = {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search Students") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        cursorColor = MaterialTheme.colorScheme.primary
                    ),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    singleLine = true,
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Default.Close, "Clear")
                            }
                        }
                    } else null
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
            },
            actions = {
                IconButton(onClick = onToggleView) {
                    Icon(
                        imageVector = if (isViewingList) Icons.Default.Dashboard else Icons.Default.ViewList,
                        contentDescription = "Toggle View"
                    )
                }
                if (isViewingList) {
                    IconButton(onClick = onFilterClick) {
                        Box {
                            Icon(Icons.Default.FilterList, "Filter")
                            if (hasActiveFilters) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(8.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                                )
                            }
                        }
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
        )

        if (isHead) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier
                        .height(32.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                        .clip(CircleShape),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScopeOption("My Class", viewScope == ViewScope.MY_CLASS) { onScopeChange(ViewScope.MY_CLASS) }
                    ScopeOption("All Students", viewScope == ViewScope.GLOBAL) { onScopeChange(ViewScope.GLOBAL) }
                }
            }
        }

        if (isViewingList) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val uiStateValue = viewModel.uiState.collectAsStateWithLifecycle().value
                val filterStatus = uiStateValue.filterStatus
                val filterAttendance = uiStateValue.filterAttendance

                FilterChip(
                    selected = filterStatus == null,
                    onClick = { viewModel.setFilterStatus(null) },
                    label = { Text("All") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )

                FilterChip(
                    selected = filterStatus == "ACTIVE",
                    onClick = { viewModel.setFilterStatus("ACTIVE") },
                    label = { Text("Active") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )

                FilterChip(
                    selected = filterStatus == "DISABLED",
                    onClick = { viewModel.setFilterStatus("DISABLED") },
                    label = { Text("Disabled") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )

                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .height(24.dp)
                        .width(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                Spacer(Modifier.width(4.dp))

                FilterChip(
                    selected = filterAttendance == true,
                    onClick = { viewModel.setFilterAttendance(if (filterAttendance == true) null else true) },
                    label = { Text("Present") },
                    colors = FilterChipDefaults.filterChipColors( // <-- Added consistency
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
                FilterChip(
                    selected = filterAttendance == false,
                    onClick = { viewModel.setFilterAttendance(if (filterAttendance == false) null else false) },
                    label = { Text("Absent") },
                    colors = FilterChipDefaults.filterChipColors( // <-- Added consistency
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }
    }
}

@Composable
fun ScopeOption(text: String, isSelected: Boolean, onClick: () -> Unit) {
    val bgColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
    val textColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .clickable { onClick() }
            .background(bgColor)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.Bold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContextualTopBar(
    count: Int, // Added back explicitly if it was missing or inferred
    onClear: () -> Unit,
    onSelectAll: () -> Unit
) {
    TopAppBar(
        title = { Text("$count selected", style = MaterialTheme.typography.titleMedium) },
        navigationIcon = {
            IconButton(onClick = onClear) {
                Icon(Icons.Default.Close, "Close")
            }
        },
        actions = {
            TextButton(onClick = onSelectAll) {
                Text("Select All")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    )
}

@Composable
private fun InitialsAvatar(name: String, id: String, size: androidx.compose.ui.unit.Dp = 40.dp) {
    val displayChar = if (name.isNotBlank()) name.first().uppercaseChar() else id.firstOrNull()?.uppercaseChar() ?: '?'
    val colorIndex = displayChar.code % 5
    val bgColor = when (colorIndex) {
        0 -> Color(0xFFE1BEE7)
        1 -> Color(0xFFC5CAE9)
        2 -> Color(0xFFB2DFDB)
        3 -> Color(0xFFFFCCBC)
        else -> Color(0xFFF0F4C3)
    }
    val textColor = Color.Black.copy(alpha = 0.7f)

    Surface(
        shape = CircleShape,
        color = bgColor,
        modifier = Modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = displayChar.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = textColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun EmptyState(message: String, icon: ImageVector) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSortSection(
    uiState: ManageUsersUiState,
    onSortChange: (SortBy) -> Unit,
    onOrderToggle: () -> Unit,
    onFilterChange: (String?, Int?) -> Unit,
    onStatusChange: (String?) -> Unit,
    onAttendanceChange: (Boolean?) -> Unit,
    onClear: () -> Unit,
    isHead: Boolean
) {
    var dept by remember { mutableStateOf(uiState.filterDept ?: "") }
    var year by remember { mutableStateOf(uiState.filterYear?.toString() ?: "") }
    var expandedSort by remember { mutableStateOf(false) }

    val deptValidation = InputValidator.validateDept(dept)
    val yearValidation = InputValidator.validateYear(year)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(16.dp)
            .padding(top = LocalInnerPadding.current.calculateTopPadding())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sort by:", style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExposedDropdownMenuBox(
                    expanded = expandedSort,
                    onExpandedChange = { expandedSort = !expandedSort }
                ) {
                    OutlinedTextField(
                        value = uiState.sortBy.name,
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedSort) },
                        modifier = Modifier.menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = expandedSort,
                        onDismissRequest = { expandedSort = false }
                    ) {
                        SortBy.entries.forEach { sortOption ->
                            DropdownMenuItem(
                                text = { Text(sortOption.name) },
                                onClick = {
                                    onSortChange(sortOption)
                                    expandedSort = false
                                }
                            )
                        }
                    }
                }
                IconButton(onClick = onOrderToggle) {
                    Icon(
                        if (uiState.sortOrder == SortOrder.ASCENDING) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                        contentDescription = "Toggle order"
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Filter by Dept and Year
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = dept,
                onValueChange = { dept = it.uppercase() },
                label = { Text("Department") },
                isError = dept.isNotBlank() && deptValidation is InputValidator.ValidationResult.Invalid,
                supportingText = {
                    if (dept.isNotBlank() && deptValidation is InputValidator.ValidationResult.Invalid) {
                        Text(deptValidation.reason, color = MaterialTheme.colorScheme.error)
                    }
                },
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = year,
                onValueChange = { year = it.filter { char -> char.isDigit() } },
                label = { Text("Year") },
                isError = year.isNotBlank() && yearValidation is InputValidator.ValidationResult.Invalid,
                supportingText = {
                    if (year.isNotBlank() && yearValidation is InputValidator.ValidationResult.Invalid) {
                        Text(yearValidation.reason, color = MaterialTheme.colorScheme.error)
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(16.dp))

        // Status Filter Chips
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = uiState.filterStatus == null,
                onClick = { onStatusChange(null) },
                label = { Text("All") }
            )
            FilterChip(
                selected = uiState.filterStatus == "ACTIVE",
                onClick = { onStatusChange("ACTIVE") },
                label = { Text("Active") }
            )
            FilterChip(
                selected = uiState.filterStatus == "DISABLED",
                onClick = { onStatusChange("DISABLED") },
                label = { Text("Disabled") }
            )
        }

        Spacer(Modifier.height(8.dp))

        // Attendance Filter Chips
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = uiState.filterAttendance == null,
                onClick = { onAttendanceChange(null) },
                label = { Text("Any") }
            )
            FilterChip(
                selected = uiState.filterAttendance == true,
                onClick = { onAttendanceChange(true) },
                label = { Text("Present") }
            )
            FilterChip(
                selected = uiState.filterAttendance == false,
                onClick = { onAttendanceChange(false) },
                label = { Text("Absent") }
            )
        }

        Spacer(Modifier.height(16.dp))

        // Apply and Clear buttons
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onClear,
                modifier = Modifier.weight(1f)
            ) {
                Text("Clear")
            }
            Button(
                onClick = {
                    // Validate before applying
                    val deptValid = dept.isBlank() || deptValidation is InputValidator.ValidationResult.Valid
                    val yearValid = year.isBlank() || yearValidation is InputValidator.ValidationResult.Valid
                    if (deptValid && yearValid) {
                        onFilterChange(dept.ifBlank { null }, year.toIntOrNull())
                    }
                },
                modifier = Modifier.weight(1f),
                enabled = (dept.isBlank() || deptValidation is InputValidator.ValidationResult.Valid) &&
                        (year.isBlank() || yearValidation is InputValidator.ValidationResult.Valid)
            ) {
                Text("Apply")
            }
        }
    }
}

@Composable
fun FilterSheetContent(
    currentDept: String?,
    currentYear: Int?,
    onApply: (String?, Int?) -> Unit,
    onClear: () -> Unit,
    isHead: Boolean
) {
    var dept by remember(currentDept) { mutableStateOf(currentDept ?: "") }
    var year by remember(currentYear) { mutableStateOf(currentYear?.toString() ?: "") }

    Column(
        modifier = Modifier
            .padding(24.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Filter Students", style = MaterialTheme.typography.titleLarge)

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val deptValidation =
                if (dept.isNotBlank()) {
                    InputValidator.validateDept(dept)
                } else InputValidator.ValidationResult.Valid
            val isDeptError =
                dept.isNotBlank() && deptValidation is InputValidator.ValidationResult.Invalid

            OutlinedTextField(
                value = dept,
                onValueChange = { dept = it.uppercase() },
                label = { Text("Department") },
                modifier = Modifier.weight(1f),
                enabled = isHead,
                singleLine = true,
                isError = isDeptError,
                supportingText = {
                    if (isDeptError) {
                        val errorMsg =
                            deptValidation.reason
                        Text(errorMsg, color = MaterialTheme.colorScheme.error)
                    }
                }
            )

            val yearValidation =
                if (year.isNotBlank()) InputValidator.validateYear(year) else InputValidator.ValidationResult.Valid
            val isYearError =
                year.isNotBlank() && yearValidation is InputValidator.ValidationResult.Invalid

            OutlinedTextField(
                value = year,
                onValueChange = { if (it.all { c -> c.isDigit() }) year = it },
                label = { Text("Year") },
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                isError = isYearError,
                supportingText = {
                    if (isYearError) {
                        val errorMsg =
                            yearValidation.reason
                        Text(errorMsg, color = MaterialTheme.colorScheme.error)
                    }
                }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedButton(
                onClick = onClear,
                modifier = Modifier.weight(1f)
            ) {
                Text("Clear")
            }
            Button(
                onClick = {
                    val deptValidation =
                        if (dept.isNotBlank()) InputValidator.validateDept(dept) else InputValidator.ValidationResult.Valid
                    val yearValidation =
                        if (year.isNotBlank()) InputValidator.validateYear(year) else InputValidator.ValidationResult.Valid

                    if (deptValidation is InputValidator.ValidationResult.Invalid ||
                        yearValidation is InputValidator.ValidationResult.Invalid
                    ) {
                        return@Button
                    }

                    onApply(
                        dept.ifBlank { null },
                        year.toIntOrNull()
                    )
                },
                modifier = Modifier.weight(1f),
                enabled = (dept.isBlank() || InputValidator.validateDept(dept) is InputValidator.ValidationResult.Valid) &&
                        (year.isBlank() || InputValidator.validateYear(year) is InputValidator.ValidationResult.Valid)
            ) {
                Text("Apply")
            }
        }
    }
}


@Composable
private fun BulkDeleteDialog(
    count: Int,
    isFilterMode: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Students?") },
        text = {
            Text(
                if (isFilterMode)
                    "Delete all filtered students ($count)? This cannot be undone."
                else
                    "Delete $count selected students? This cannot be undone."
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(); onDismiss() },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}