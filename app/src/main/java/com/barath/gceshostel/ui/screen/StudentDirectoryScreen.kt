package com.barath.gceshostel.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AdminLevel
import com.barath.common.dto.ManagedStudentDTO
import androidx.compose.material3.Scaffold
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.viewmodel.StudentDirectoryViewModel
import com.barath.gceshostel.ui.viewmodel.ViewScope
import com.barath.gceshostel.ui.screen.token.FoodTile

private val StudentCardShape = RoundedCornerShape(22.dp)
private val MetadataSlotShape = RoundedCornerShape(12.dp)
private val FloatingBarShape = RoundedCornerShape(100.dp)
private val DirectoryTiltedSquircle = RoundedCornerShape(24.dp)

private val DirectoryScallopedPolygon = RoundedPolygon.star(
    numVerticesPerRadius = 12,
    innerRadius = 0.75f,
    rounding = CornerRounding(radius = 0.45f)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDirectoryScreen(
    onNavigateBack: () -> Unit,
    onNavigateToEdit: (String) -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: StudentDirectoryViewModel = hiltViewModel(),
    windowSizeClass: WindowSizeClass
) {
    val tokens = LocalHostelTokens.current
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
        containerColor = tokens.canvasBg,
        topBar = {
            if (selectionMode) {
                ContextualTopBar(
                    count = selectedCount,
                    allActive = allActive,
                    allDisabled = allDisabled,
                    onClear = { viewModel.clearSelection() },
                    onSelectAll = { viewModel.selectAll() },
                    onTokens = { viewModel.openBulkTokenDialog() },
                    onToggleStatus = { viewModel.showBulkDisableSelectDialog(true) },
                    onDelete = { viewModel.showBulkDeleteDialog(true) },
                    showDeleteOption = uiState.userRole == "DEV_ADMIN" || uiState.userRole == "STAFF",
                    // ponytail: server allows token edits by DEV_ADMIN/HEAD/HEAD_DEPT only —
                    // don't offer staff a button that 403s on every toggle
                    showTokensOption = uiState.userRole == "DEV_ADMIN"
                            || uiState.userRole == "HEAD"
                            || uiState.userRole == "HEAD_DEPT"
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
                            columns = GridCells.Adaptive(minSize = 320.dp),
                            contentPadding = PaddingValues(
                                bottom = 120.dp,
                                top = 16.dp,
                                start = 16.dp,
                                end = 16.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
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
fun StudentCard(
    student: ManagedStudentDTO,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onEditClick: () -> Unit,
    tokens: HostelPaletteTokens = LocalHostelTokens.current
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pressScale"
    )

    val cardBackground = if (isSelected) tokens.brandContainerActive else tokens.cardSurface

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .shadow(
                elevation = if (isSelected) 8.dp else 3.dp,
                shape = StudentCardShape,
                ambientColor = tokens.brandPrimary.copy(alpha = if (isSelected) 0.12f else 0.04f),
                spotColor = tokens.brandPrimary.copy(alpha = if (isSelected) 0.18f else 0.08f)
            )
            .clip(StudentCardShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = StudentCardShape,
        color = cardBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val initial = if (student.name.isNotBlank()) student.name.first().uppercaseChar() else 'S'
                    val isAdmin = student.adminLevel != null && student.adminLevel != "NONE"
                    val haloColor = if (isAdmin) tokens.crestGoldHalo else tokens.blobAccentPrimary
                    val containerColor = if (isAdmin) tokens.committeeGoldBg else tokens.tonalWellFill
                    val inkColor = if (isAdmin) tokens.committeeGoldInk else tokens.brandPrimary

                    Surface(
                        shape = CircleShape,
                        color = haloColor,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(containerColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initial.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = inkColor
                            )
                        }
                    }

                    if (inSelectionMode) {
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) tokens.brandPrimary else tokens.tonalWellFill,
                            modifier = Modifier
                                .size(22.dp)
                                .align(Alignment.BottomEnd)
                                .offset(x = 3.dp, y = 3.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSelected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        val attendanceDotColor = if (student.attendance) Color(0xFF027A48) else Color(0xFFBA1A1A)
                        Surface(
                            shape = CircleShape,
                            color = attendanceDotColor,
                            modifier = Modifier
                                .size(12.dp)
                                .align(Alignment.BottomEnd)
                                .offset(x = 2.dp, y = 2.dp)
                        ) {}
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (student.isProfileComplete) student.name else "Student",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = tokens.headingInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        if (student.adminLevel != null && student.adminLevel != "NONE") {
                            Surface(
                                shape = FloatingBarShape,
                                color = tokens.committeeGoldBg
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        Icons.Default.VerifiedUser,
                                        contentDescription = "Admin",
                                        tint = tokens.committeeGoldInk,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = student.adminLevel ?: "LEAD",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.committeeGoldInk
                                    )
                                }
                            }
                        }
                    }

                    val displayId = com.barath.gceshostel.ui.util.formatDisplayId(student.registerNumber, student.id)
                    if (displayId.isNotBlank()) {
                        Text(
                            text = displayId,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.Medium,
                            color = tokens.subtitleInk
                        )
                    }
                }

                val (pillBg, pillInk, label) = when {
                    !student.isEnabled -> Triple(Color(0xFFEAECF0), Color(0xFF475467), "Disabled")
                    student.attendance -> Triple(Color(0xFFD1FADF), Color(0xFF027A48), "Present")
                    else -> Triple(Color(0xFFFFE4E1), Color(0xFFC92A2A), "Absent")
                }

                Surface(
                    shape = FloatingBarShape,
                    color = pillBg
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.Bold,
                        color = pillInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                shape = MetadataSlotShape,
                color = tokens.tonalWellFill.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text("DEPT", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), fontWeight = FontWeight.Bold, color = tokens.subtitleInk.copy(alpha = 0.7f))
                        Text(student.dept.ifBlank { "GEN" }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = tokens.headingInk)
                    }
                    Box(modifier = Modifier.width(1.dp).height(20.dp).background(tokens.subtitleInk.copy(alpha = 0.15f)))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text("YEAR", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), fontWeight = FontWeight.Bold, color = tokens.subtitleInk.copy(alpha = 0.7f))
                        Text("${student.year} Yr", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = tokens.headingInk)
                    }
                    Box(modifier = Modifier.width(1.dp).height(20.dp).background(tokens.subtitleInk.copy(alpha = 0.15f)))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text("GENDER", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), fontWeight = FontWeight.Bold, color = tokens.subtitleInk.copy(alpha = 0.7f))
                        Text(student.gender.take(6).uppercase(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = tokens.headingInk)
                    }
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
    StudentCard(
        student = student,
        isSelected = isSelected,
        inSelectionMode = inSelectionMode,
        onClick = onClick,
        onLongClick = onLongClick,
        onEditClick = onEditClick
    )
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
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(Modifier.fillMaxWidth().widthIn(max = 170.dp)) {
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
    val tokens = LocalHostelTokens.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(tokens.canvasBg)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Floating 24dp elevated capsule dock with borderless TonalSurface background
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = FloatingBarShape,
                    ambientColor = tokens.brandPrimary.copy(alpha = 0.06f),
                    spotColor = tokens.brandPrimary.copy(alpha = 0.12f)
                ),
            shape = FloatingBarShape,
            color = tokens.tonalWellFill
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = tokens.brandPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                TextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = {
                        Text(
                            text = "Search students, register no...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.subtitleInk.copy(alpha = 0.65f)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        cursorColor = tokens.brandPrimary,
                        focusedTextColor = tokens.headingInk,
                        unfocusedTextColor = tokens.headingInk
                    ),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    singleLine = true,
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Default.Close, "Clear", tint = tokens.subtitleInk, modifier = Modifier.size(18.dp))
                            }
                        }
                    } else null
                )

                IconButton(
                    onClick = onToggleView,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (isViewingList) Icons.Default.Dashboard else Icons.AutoMirrored.Filled.ViewList,
                        contentDescription = "Toggle View",
                        tint = tokens.brandPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (isViewingList) {
                    IconButton(
                        onClick = onFilterClick,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.FilterList,
                                contentDescription = "Filter",
                                tint = if (hasActiveFilters) tokens.brandPrimary else tokens.subtitleInk,
                                modifier = Modifier.size(20.dp)
                            )
                            if (hasActiveFilters) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(8.dp)
                                        .background(tokens.brandPrimary, CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isHead) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = FloatingBarShape,
                    color = tokens.tonalWellFill,
                    modifier = Modifier.height(34.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ScopeOption("My Class", viewScope == ViewScope.MY_CLASS) { onScopeChange(ViewScope.MY_CLASS) }
                        ScopeOption("All Students", viewScope == ViewScope.GLOBAL) { onScopeChange(ViewScope.GLOBAL) }
                    }
                }
            }
        }
    }
}

@Composable
fun ScopeOption(text: String, isSelected: Boolean, onClick: () -> Unit) {
    val tokens = LocalHostelTokens.current
    val bgColor = if (isSelected) tokens.brandPrimary else Color.Transparent
    val textColor = if (isSelected) Color.White else tokens.subtitleInk

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .clip(FloatingBarShape)
            .background(bgColor)
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContextualTopBar(
    count: Int,
    allActive: Boolean,
    allDisabled: Boolean,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
    onTokens: () -> Unit,
    onToggleStatus: () -> Unit,
    onDelete: () -> Unit,
    showDeleteOption: Boolean,
    showTokensOption: Boolean
) {
    val tokens = LocalHostelTokens.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .shadow(
                elevation = 12.dp,
                shape = FloatingBarShape,
                ambientColor = tokens.brandPrimary.copy(alpha = 0.12f),
                spotColor = tokens.brandPrimary.copy(alpha = 0.20f)
            ),
        shape = FloatingBarShape,
        color = tokens.cardSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onClear,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tokens.tonalWellFill)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Clear",
                    tint = tokens.subtitleInk,
                    modifier = Modifier.size(18.dp)
                )
            }

            Surface(
                shape = FloatingBarShape,
                color = tokens.brandPrimary,
                modifier = Modifier.height(32.dp)
            ) {
                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "$count Selected",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            IconButton(
                onClick = onSelectAll,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tokens.tonalWellFill)
            ) {
                Icon(Icons.Default.SelectAll, contentDescription = "Select All", tint = tokens.brandPrimary, modifier = Modifier.size(18.dp))
            }

            if (showTokensOption) {
                IconButton(
                    onClick = onTokens,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(tokens.tonalWellFill)
                ) {
                    Icon(Icons.Default.Receipt, contentDescription = "Edit Tokens", tint = tokens.brandPrimary, modifier = Modifier.size(18.dp))
                }
            }

            IconButton(
                onClick = onToggleStatus,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tokens.tonalWellFill)
            ) {
                Icon(
                    if (allDisabled) Icons.Default.CheckCircle else Icons.Default.Block,
                    contentDescription = if (allDisabled) "Enable" else "Disable",
                    tint = tokens.brandPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (showDeleteOption) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFE4E1))
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFC92A2A), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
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
            