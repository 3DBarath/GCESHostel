package com.barath.gceshostel.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AdminLevel
import com.barath.common.dto.ManagedStudentDTO
import androidx.compose.material3.Scaffold
import com.barath.gceshostel.ui.viewmodel.StudentDirectoryViewModel
import com.barath.gceshostel.ui.viewmodel.ViewScope
import com.barath.gceshostel.ui.screen.token.FoodTile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDirectoryScreen(
    onNavigateBack: () -> Unit,
    onNavigateToEdit: (String) -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: StudentDirectoryViewModel = hiltViewModel(),
    windowSizeClass: WindowSizeClass
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isHead = uiState.userRole == "HEAD" || uiState.userRole == "DEV_ADMIN"
    val selectionMode = uiState.isSelectionMode
    val isViewingList = uiState.isViewingList
    val selectedCount = uiState.selectedStudents.size

    val selectedStudentsList = remember(uiState.students, uiState.selectedStudents) {
        uiState.students.filter { it.id in uiState.selectedStudents }
    }
    val allActive = remember(selectedStudentsList) {
        selectedStudentsList.isNotEmpty() && selectedStudentsList.all { it.isEnabled }
    }
    val allDisabled = remember(selectedStudentsList) {
        selectedStudentsList.isNotEmpty() && selectedStudentsList.all { !it.isEnabled }
    }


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

    Scaffold(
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
                    onFilterClick = viewModel::toggleFilterExpanded,
                    hasActiveFilters = uiState.filterDept != null || uiState.filterYear != null || uiState.filterStatus != null || uiState.filterAttendance != null,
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
                AnimatedVisibility(
                    visible = !effectiveIsViewingList,
                    enter = androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.fadeOut()
                ) {
                    DashboardContent(
                        students = uiState.students,
                        isHead = isHead,
                        windowSizeClass = windowSizeClass
                    )
                }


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
                                bottom = 120.dp,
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

                AnimatedVisibility(
                    visible = effectiveIsViewingList && !selectionMode && uiState.students.isNotEmpty() && uiState.searchQuery.isEmpty() && uiState.totalCount > uiState.pageSize,
                    enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp, start = 16.dp, end = 16.dp)
                ) {
                    val currentPage = uiState.currentPage
                    val pageSize = uiState.pageSize
                    val totalCount = uiState.totalCount

                    val startItem = (currentPage * pageSize) + 1
                    val endItem = minOf((currentPage + 1) * pageSize, totalCount)

                    Surface(
                        tonalElevation = 8.dp,
                        shadowElevation = 8.dp,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Showing $startItem-$endItem of $totalCount",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { viewModel.prevPage() },
                                    enabled = currentPage > 0
                                ) {
                                    Icon(Icons.Default.ChevronLeft, contentDescription = "Prev")
                                }

                                Text(
                                    text = "Pg ${currentPage + 1}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                IconButton(
                                    onClick = { viewModel.nextPage() },
                                    enabled = (currentPage + 1) * pageSize < totalCount
                                ) {
                                    Icon(Icons.Default.ChevronRight, contentDescription = "Next")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    AnimatedVisibility(
        visible = uiState.isFilterExpanded,
        enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
    ) {
        FilterSortSection(
            uiState = uiState,
            isHead = isHead,
            hasIncompleteProfiles = uiState.hasIncompleteProfiles,
            filterIncomplete = uiState.filterIncomplete,
            onClose = viewModel::toggleFilterExpanded,
            onApply = { sortBy, sortOrder, dept, year, role, status, attendance, incomplete ->
                viewModel.setSort(sortBy)
                viewModel.applyFilterSort(sortBy, sortOrder, dept, year, role, status, attendance, incomplete)
                viewModel.toggleFilterExpanded()
            }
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
            val showDeleteOption = uiState.userRole == "DEV_ADMIN" || uiState.userRole == "STAFF"
            SelectionBottomBar(
                count = selectedCount,
                allActive = allActive,
                allDisabled = allDisabled,
                onDisable = { viewModel.showBulkDisableSelectDialog(true) },
                onEnable = { viewModel.showBulkDisableSelectDialog(true) },
                onDelete = { viewModel.showBulkDeleteDialog(true) },
                onClear = { viewModel.clearSelection() },
                onTokens = { viewModel.openBulkTokenDialog() },
                showDeleteOption = showDeleteOption
            )
        }
    }


    if (uiState.showBulkDeleteDialog) {
        val deleteCount = if (selectionMode) selectedCount else uiState.students.size
        BulkDeleteDialog(
            count = deleteCount,
            isFilterMode = !selectionMode,
            isLoading = uiState.isLoading,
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
            isLoading = uiState.isLoading,
            availableDepartments = uiState.availableDepartments,
            onDismiss = { viewModel.showBulkDisableClassDialog(false) },
            onConfirm = { dept, year, enabled, option, date, reason ->
                viewModel.disableClass(dept, year, enabled, option, date, reason)
                viewModel.showBulkDisableClassDialog(false)
            }
        )
    }

    if (uiState.showBulkDisableSelectDialog) {
        com.barath.gceshostel.ui.components.BulkDisableSelectionDialog(
            count = selectedCount,
            initialEnabled = allDisabled, // If they are all disabled, we are opening dialog to Enable them
            isLoading = uiState.isLoading,
            onDismiss = { viewModel.showBulkDisableSelectDialog(false) },
            onConfirm = { enabled, option, date, reason ->
                viewModel.disableSelectedStudents(enabled, option, date, reason)
            }
        )
    }

    if (uiState.showBulkTokenDialog) {
        BulkTokenDialog(
            count = selectedCount,
            tokens = uiState.availableTokens,
            details = uiState.bulkTokenDetails,
            isLoading = uiState.bulkTokenLoading,
            togglingKeys = uiState.bulkTokenToggling,
            onDismiss = { viewModel.closeBulkTokenDialog() },
            onToggle = { key, isTaken, isAlways, isAlwaysToggle ->
                viewModel.toggleBulkToken(key, isTaken, isAlways, isAlwaysToggle)
            }
        )
    }

    if (uiState.showGlobalFilterDialog) {
        GlobalFilterDialog(
            initialDept = uiState.filterDept ?: "",
            initialYear = uiState.filterYear,
            availableDepartments = uiState.availableDepartments,
            onDismiss = { viewModel.closeGlobalFilterDialog() },
            onConfirm = { dept, year ->
                viewModel.applyGlobalFilter(dept, year)
            }
        )
    }
}

@Composable
fun DashboardContent(
    students: List<ManagedStudentDTO>,
    isHead: Boolean,
    windowSizeClass: WindowSizeClass
) {
    val isExpanded = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        SummaryMetrics(students, isExpanded)
    }
}

@Composable
fun SummaryMetrics(students: List<ManagedStudentDTO>, isExpanded: Boolean) {
    val totalStudents = students.size
    val activeStudents = students.count { it.isEnabled }
    val disabledStudents = totalStudents - activeStudents
    val presentStudents = students.count { it.attendance }
    val absentStudents = totalStudents - presentStudents
    val verifiedStudents = students.count { it.isVerified }
    val unverifiedStudents = totalStudents - verifiedStudents

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = "Dashboard",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (isExpanded) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ElevatedCard(
                    modifier = Modifier.weight(1f),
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

                ElevatedCard(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .padding(16.dp)
                                .align(Alignment.CenterStart)
                        ) {
                            Text(
                                "Verification",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("Verified: $verifiedStudents", style = MaterialTheme.typography.bodyMedium)
                            Text("Pending: $unverifiedStudents", style = MaterialTheme.typography.bodyMedium)
                        }
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(64.dp)
                                .offset(x = 8.dp, y = 8.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f)
                        )
                    }
                }
            }
        } else {
            // Original Column-based layout for Compact screens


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

            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .padding(16.dp)
                            .align(Alignment.CenterStart)
                    ) {
                        Text(
                            "Verification Status",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            Text("Verified: $verifiedStudents", style = MaterialTheme.typography.bodyMedium)
                            Text("Pending: $unverifiedStudents", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(64.dp)
                            .offset(x = 8.dp, y = 8.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f)
                    )
                }
            }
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

    val statusColor = if (student.attendance) Color(0xFF10B981) else MaterialTheme.colorScheme.error
    val statusText = if (student.attendance) "Present" else "Absent"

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
                    InitialsAvatar(student.name, size = 48.dp)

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
                    val displayId = com.barath.gceshostel.ui.util.formatDisplayId(student.registerNumber, student.id)
                    if (displayId.isNotBlank()) {
                        Text(
                            text = displayId,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }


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

                    if (student.attendance) {
                        Badge(
                            text = "Present",
                            color = Color(0xFF10B981).copy(alpha = 0.15f),
                            textColor = Color(0xFF10B981)
                        )
                    } else {
                        Badge(
                            text = "Absent",
                            color = MaterialTheme.colorScheme.errorContainer,
                            textColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }

                    if (!student.isEnabled) {
                        Badge(
                            text = "Disabled",
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            textColor = MaterialTheme.colorScheme.onSurfaceVariant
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
    allActive: Boolean,
    allDisabled: Boolean,
    onDisable: () -> Unit,
    onEnable: () -> Unit,
    onDelete: () -> Unit,
    onClear: () -> Unit,
    onTokens: () -> Unit,
    showDeleteOption: Boolean = true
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
                    onClick = onTokens,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                ) {
                    Text("Tokens")
                }
                if (allActive) {
                    Button(
                        onClick = onDisable,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Text("Disable")
                    }
                } else if (allDisabled) {
                    Button(
                        onClick = onEnable,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Enable")
                    }
                }

                if (showDeleteOption) {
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkTokenDialog(
    count: Int,
    tokens: List<com.barath.gceshostel.ui.screen.token.TokenItem>,
    details: Map<String, com.barath.common.dto.StudentDetailsDTO>,
    isLoading: Boolean,
    togglingKeys: Set<String>,
    onDismiss: () -> Unit,
    onToggle: (key: String, isTaken: Boolean, isAlways: Boolean, isAlwaysToggle: Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tokens ($count selected)") },
        text = {
            when {
                isLoading -> Box(
                    Modifier.fillMaxWidth().height(120.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
                tokens.isEmpty() -> Text("No tokens available in the system.")
                else -> Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "A toggle applies to all $count students. Highlighted = all have it.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    tokens.chunked(2).forEach { rowTokens ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowTokens.forEach { token ->
                                // ponytail: intersection state — highlighted only when every selected student has it
                                val isTaken = details.values.all { it.active_tokens.contains(token.key) }
                                val isAlways = details.values.all { it.permanent_tokens.contains(token.key) }
                                Box(modifier = Modifier.weight(1f)) {
                                    FoodTile(
                                        label = token.label,
                                        day = token.day,
                                        isTaken = isTaken,
                                        isAlways = isAlways,
                                        isLoading = togglingKeys.contains(token.key),
                                        isBadgeLoading = togglingKeys.contains(token.key),
                                        isHalted = token.isHalted,
                                        isLocked = token.isLocked,
                                        primaryColor = MaterialTheme.colorScheme.tertiary,
                                        icon = Icons.Default.Fastfood,
                                        onToggleTaken = { take -> onToggle(token.key, take, isAlways, false) },
                                        onToggleAlways = { always -> onToggle(token.key, isTaken, always, true) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectoryTopBar(
    onBack: () -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    isHead: Boolean,
    viewScope: ViewScope,
    onScopeChange: (ViewScope) -> Unit,
    onFilterClick: () -> Unit,
    hasActiveFilters: Boolean,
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

    }
}

@Composable
fun ScopeOption(text: String, isSelected: Boolean, onClick: () -> Unit) {
    val bgColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
    val textColor =
        if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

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
fun ContextualTopBar(
    count: Int,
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
fun InitialsAvatar(
    name: String,
    size: androidx.compose.ui.unit.Dp = 40.dp,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium
) {
    val displayChar = if (name.isNotBlank()) name.first().uppercaseChar() else '0'
    val colorIndex = displayChar.code % 5
    
    val bgColor = when (colorIndex) {
        0 -> MaterialTheme.colorScheme.primaryContainer
        1 -> MaterialTheme.colorScheme.secondaryContainer
        2 -> MaterialTheme.colorScheme.tertiaryContainer
        3 -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    
    val textColor = when (colorIndex) {
        0 -> MaterialTheme.colorScheme.onPrimaryContainer
        1 -> MaterialTheme.colorScheme.onSecondaryContainer
        2 -> MaterialTheme.colorScheme.onTertiaryContainer
        3 -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = CircleShape,
        color = bgColor,
        modifier = Modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = displayChar.toString(),
                style = style,
                color = textColor,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun EmptyState(message: String, icon: ImageVector) {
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
    uiState: com.barath.gceshostel.ui.viewmodel.StudentDirectoryUiState,
    isHead: Boolean,
    hasIncompleteProfiles: Boolean,
    filterIncomplete: Boolean?,
    onApply: (com.barath.gceshostel.ui.viewmodel.SortBy, com.barath.gceshostel.ui.viewmodel.SortOrder, String?, Int?, String?, String?, Boolean?, Boolean?) -> Unit,
    onClose: () -> Unit
) {

    var sortBy by remember(uiState.sortBy) { mutableStateOf(uiState.sortBy) }
    var sortOrder by remember(uiState.sortOrder) { mutableStateOf(uiState.sortOrder) }
    var filterDept by remember(uiState.filterDept) { mutableStateOf(uiState.filterDept) }
    var filterYear by remember(uiState.filterYear) { mutableStateOf(uiState.filterYear) }
    var filterRole by remember(uiState.filterRole) { mutableStateOf(uiState.filterRole) }
    var filterStatus by remember(uiState.filterStatus) { mutableStateOf(uiState.filterStatus) }
    var filterAttendance by remember(uiState.filterAttendance) { mutableStateOf(uiState.filterAttendance) }
    var filterIncomplete by remember(filterIncomplete) { mutableStateOf(filterIncomplete) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 8.dp,

        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Filter & Sort", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, "Close")
                }
            }

            HorizontalDivider()


            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sort By", style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = {
                        sortOrder = if (sortOrder == com.barath.gceshostel.ui.viewmodel.SortOrder.ASCENDING)
                            com.barath.gceshostel.ui.viewmodel.SortOrder.DESCENDING
                        else
                            com.barath.gceshostel.ui.viewmodel.SortOrder.ASCENDING
                    }) {
                        Icon(
                            imageVector = if (sortOrder == com.barath.gceshostel.ui.viewmodel.SortOrder.ASCENDING) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                            contentDescription = "Toggle Order"
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.barath.gceshostel.ui.viewmodel.SortBy.entries.forEach { item ->
                        FilterChip(
                            selected = sortBy == item,
                            onClick = { sortBy = item },
                            label = { Text(item.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            leadingIcon = if (sortBy == item) {
                                { Icon(Icons.Default.Check, null) }
                            } else null
                        )
                    }
                }
            }

            HorizontalDivider()


            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Filters", style = MaterialTheme.typography.labelLarge)

                if (isHead) {

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {


                        var deptExpanded by remember { mutableStateOf(false) }
                        val depts = uiState.availableDepartments.ifEmpty { listOf("CSE", "CIVIL", "MECH", "ECE", "EEE") }
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { deptExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (filterDept != null) filterDept!! else "Department")
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Default.ArrowDropDown, null)
                            }
                            DropdownMenu(
                                expanded = deptExpanded,
                                onDismissRequest = { deptExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All Depts") },
                                    onClick = { filterDept = null; deptExpanded = false }
                                )
                                depts.forEach { d ->
                                    DropdownMenuItem(
                                        text = { Text(d) },
                                        onClick = { filterDept = d; deptExpanded = false }
                                    )
                                }
                            }
                        }


                        var yearExpanded by remember { mutableStateOf(false) }
                        val years = listOf(1, 2, 3, 4)
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { yearExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (filterYear != null) "$filterYear Year" else "Year")
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Default.ArrowDropDown, null)
                            }
                            DropdownMenu(
                                expanded = yearExpanded,
                                onDismissRequest = { yearExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text("All") },
                                    onClick = { filterYear = null; yearExpanded = false }
                                )
                                years.forEach { year ->
                                    DropdownMenuItem(
                                        text = { Text("$year Year") },
                                        onClick = { filterYear = year; yearExpanded = false }
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        var roleExpanded by remember { mutableStateOf(false) }
                        val roles = listOf(
                            AdminLevel.HEAD,
                            AdminLevel.HEAD_DEPT,
                            AdminLevel.NORMAL,
                            AdminLevel.NONE
                        )
                        val selectedRoleDisplay = remember(filterRole) {
                            if (filterRole != null) {
                                try {
                                    AdminLevel.valueOf(filterRole!!).displayName
                                } catch (e: Exception) {
                                    filterRole!!
                                }
                            } else "Role"
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { roleExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(selectedRoleDisplay)
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Default.ArrowDropDown, null)
                            }
                            DropdownMenu(
                                expanded = roleExpanded,
                                onDismissRequest = { roleExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text("All Roles") },
                                    onClick = { filterRole = null; roleExpanded = false }
                                )
                                roles.forEach { level ->
                                    DropdownMenuItem(
                                        text = { Text(level.displayName) },
                                        onClick = { filterRole = level.name; roleExpanded = false }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }


                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filterStatus == "ACTIVE",
                        onClick = { filterStatus = if (filterStatus == "ACTIVE") null else "ACTIVE" },
                        label = { Text("Active") }
                    )
                    FilterChip(
                        selected = filterStatus == "DISABLED",
                        onClick = { filterStatus = if (filterStatus == "DISABLED") null else "DISABLED" },
                        label = { Text("Disabled") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.errorContainer)
                    )
                    FilterChip(
                        selected = filterAttendance == true,
                        onClick = { filterAttendance = if (filterAttendance == true) null else true },
                        label = { Text("Present") }
                    )
                    FilterChip(
                        selected = filterAttendance == false,
                        onClick = { filterAttendance = if (filterAttendance == false) null else false },
                        label = { Text("Absent") }
                    )

                    if (hasIncompleteProfiles) {
                        FilterChip(
                            selected = filterIncomplete == true,
                            onClick = { filterIncomplete = if (filterIncomplete == true) null else true },
                            label = { Text("Incomplete Profiles") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        )
                    }
                }
            }


            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedButton(
                    onClick = {

                        filterDept = null
                        filterYear = null
                        filterRole = null
                        filterStatus = null
                        filterAttendance = null
                        filterIncomplete = null
                        sortBy = com.barath.gceshostel.ui.viewmodel.SortBy.NAME
                        sortOrder = com.barath.gceshostel.ui.viewmodel.SortOrder.ASCENDING
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Clear")
                }

                com.barath.gceshostel.ui.components.LoadingButton(
                    onClick = {
                        onApply(
                            sortBy,
                            sortOrder,
                            filterDept,
                            filterYear,
                            filterRole,
                            filterStatus,
                            filterAttendance,
                            filterIncomplete
                        )
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    enabled = (filterDept.isNullOrBlank() || com.barath.gceshostel.ui.util.InputValidator.validateDept(
                        filterDept!!
                    ).let { it is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid }),
                    loading = uiState.isLoading
                ) {
                    Text("Apply")
                }
            }
        }
    }
}


@Composable
private fun BulkDeleteDialog(
    count: Int,
    isFilterMode: Boolean = false,
    isLoading: Boolean = false,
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
            com.barath.gceshostel.ui.components.LoadingButton(
                onClick = { onConfirm(); onDismiss() },
                loading = isLoading,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalFilterDialog(
    initialDept: String = "",
    initialYear: Int? = null,
    availableDepartments: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (String, Int) -> Unit
) {
    var dept by remember(initialDept) { mutableStateOf(initialDept) }
    var year by remember(initialYear) { mutableStateOf(initialYear?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Class") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "Please select the department and year to load students.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                var deptExpanded by remember { mutableStateOf(false) }
                val depts = availableDepartments.ifEmpty { listOf("CSE", "CIVIL", "MECH", "ECE", "EEE") }
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { deptExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(if (dept.isNotEmpty()) "$dept Dept" else "Select Department")
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Default.ArrowDropDown, null)
                    }
                    DropdownMenu(
                        expanded = deptExpanded,
                        onDismissRequest = { deptExpanded = false }
                    ) {
                        depts.forEach { d ->
                            DropdownMenuItem(
                                text = { Text(d) },
                                onClick = {
                                    dept = d
                                    deptExpanded = false
                                }
                            )
                        }
                    }
                }

                var yearExpanded by remember { mutableStateOf(false) }
                val years = listOf(1, 2, 3, 4)
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { yearExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(if (year.isNotEmpty()) "$year Year" else "Select Year")
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Default.ArrowDropDown, null)
                    }
                    DropdownMenu(
                        expanded = yearExpanded,
                        onDismissRequest = { yearExpanded = false }
                    ) {
                        years.forEach { y ->
                            DropdownMenuItem(
                                text = { Text("$y Year") },
                                onClick = { 
                                    year = y.toString()
                                    yearExpanded = false 
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val isValid = dept.isNotBlank() &&
                         year.isNotBlank() &&
                         com.barath.gceshostel.ui.util.InputValidator.validateDept(dept) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid

            com.barath.gceshostel.ui.components.LoadingButton(
                onClick = {
                    onConfirm(dept, year.toInt())
                    onDismiss()
                },
                enabled = isValid
            ) {
                Text("Load Students")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
            