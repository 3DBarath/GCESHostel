package com.barath.gceshostel.ui.screen

import com.barath.gceshostel.domain.model.ExitInput
import com.barath.gceshostel.ui.components.ExitDetailsFields
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AdminLevel
import com.barath.common.dto.ManagedStudentDTO
import com.barath.common.dto.StudentDetailsDTO
import com.barath.gceshostel.ui.components.BulkDisableClassDialog
import com.barath.gceshostel.ui.components.BulkDisableSelectionDialog
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.HostelCircleIconButton
import com.barath.gceshostel.ui.components.HostelSegmentedTabBar
import com.barath.gceshostel.ui.components.HostelSegmentedTabItem
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.PolygonLoader
import com.barath.gceshostel.ui.screen.token.FoodTile
import com.barath.gceshostel.ui.screen.token.TokenItem
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.Haptics
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.theme.rememberReducedMotion
import com.barath.gceshostel.ui.util.InputValidator
import com.barath.gceshostel.ui.util.formatDisplayId
import com.barath.gceshostel.ui.viewmodel.SortBy
import com.barath.gceshostel.ui.viewmodel.SortOrder
import com.barath.gceshostel.ui.viewmodel.StudentDirectoryUiState
import com.barath.gceshostel.ui.viewmodel.StudentDirectoryViewModel
import com.barath.gceshostel.ui.viewmodel.ViewScope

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

    BackHandler(enabled = uiState.isFilterExpanded) {
        viewModel.toggleFilterExpanded()
    }
    BackHandler(enabled = !uiState.isFilterExpanded && uiState.isSelectionMode) {
        viewModel.clearSelection()
    }

    StudentDirectoryContent(
        uiState = uiState,
        windowSizeClass = windowSizeClass,
        onNavigateBack = onNavigateBack,
        onNavigateToEdit = onNavigateToEdit,
        onLoadStudents = viewModel::loadStudents,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onScopeChange = viewModel::setScope,
        onToggleFilterExpanded = viewModel::toggleFilterExpanded,
        onSetIsViewingList = viewModel::setIsViewingList,
        onClearSelection = viewModel::clearSelection,
        onSelectAll = viewModel::selectAll,
        onToggleStudentSelection = viewModel::toggleStudentSelection,
        onOpenBulkTokenDialog = viewModel::openBulkTokenDialog,
        onCloseBulkTokenDialog = viewModel::closeBulkTokenDialog,
        onToggleBulkToken = viewModel::toggleBulkToken,
        onShowBulkDisableSelectDialog = viewModel::showBulkDisableSelectDialog,
        onShowBulkDisableClassDialog = viewModel::showBulkDisableClassDialog,
        onShowBulkDeleteDialog = viewModel::showBulkDeleteDialog,
        onDeleteSelected = viewModel::deleteSelected,
        onBulkDeleteByFilter = viewModel::bulkDeleteByFilter,
        onDisableClass = viewModel::disableClass,
        onDisableSelectedStudents = viewModel::disableSelectedStudents,
        onCloseGlobalFilterDialog = viewModel::closeGlobalFilterDialog,
        onApplyGlobalFilter = viewModel::applyGlobalFilter,
        onPrevPage = viewModel::prevPage,
        onNextPage = viewModel::nextPage,
        onSetSort = viewModel::setSort,
        onApplyFilterSort = viewModel::applyFilterSort
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDirectoryContent(
    uiState: StudentDirectoryUiState,
    windowSizeClass: WindowSizeClass,
    onNavigateBack: () -> Unit,
    onNavigateToEdit: (String) -> Unit,
    onLoadStudents: () -> Unit = {},
    onSearchQueryChanged: (String) -> Unit = {},
    onScopeChange: (ViewScope) -> Unit = {},
    onToggleFilterExpanded: () -> Unit = {},
    onSetIsViewingList: (Boolean) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onSelectAll: () -> Unit = {},
    onToggleStudentSelection: (String) -> Unit = {},
    onOpenBulkTokenDialog: () -> Unit = {},
    onCloseBulkTokenDialog: () -> Unit = {},
    onToggleBulkToken: (String, Boolean, Boolean, Boolean) -> Unit = { _, _, _, _ -> },
    onShowBulkDisableSelectDialog: (Boolean) -> Unit = {},
    onShowBulkDisableClassDialog: (Boolean) -> Unit = {},
    onShowBulkDeleteDialog: (Boolean) -> Unit = {},
    onDeleteSelected: (ExitInput) -> Unit = {},
    onBulkDeleteByFilter: (Int?, String?, ExitInput) -> Unit = { _, _, _ -> },
    onDisableClass: (String, Int, Boolean, com.barath.common.dto.DisableOption?, String?, String?) -> Unit = { _, _, _, _, _, _ -> },
    onDisableSelectedStudents: (Boolean, com.barath.common.dto.DisableOption?, String?, String?) -> Unit = { _, _, _, _ -> },
    onCloseGlobalFilterDialog: () -> Unit = {},
    onApplyGlobalFilter: (String, Int) -> Unit = { _, _ -> },
    onPrevPage: () -> Unit = {},
    onNextPage: () -> Unit = {},
    onSetSort: (SortBy) -> Unit = {},
    onApplyFilterSort: (SortBy, SortOrder, String?, Int?, String?, String?, Boolean?, Boolean?) -> Unit = { _, _, _, _, _, _, _, _ -> }
) {
    val tokens = LocalHostelTokens.current
    val view = LocalView.current
    val isHead = uiState.userRole == "HEAD" || uiState.userRole == "DEV_ADMIN"
    // Changing students (tokens, account status, removal) is for the hostel office; student
    // representatives see the directory read-only. The server enforces the same rule.
    val canManageStudents = uiState.userRole == "DEV_ADMIN" || uiState.userRole == "STAFF_ADMIN"
    val selectionMode = uiState.isSelectionMode
    val isViewingList = uiState.isViewingList
    val selectedCount = uiState.selectedStudents.size

    val selectedStudentsList = remember(uiState.students, uiState.selectedStudents) {
        uiState.students.filter { it.id in uiState.selectedStudents }
    }
    val (allActive, allDisabled) = remember(selectedStudentsList) {
        if (selectedStudentsList.isEmpty()) {
            false to false
        } else {
            var everyActive = true
            var everyDisabled = true
            for (s in selectedStudentsList) {
                if (s.isEnabled) everyDisabled = false else everyActive = false
                if (!everyActive && !everyDisabled) break
            }
            everyActive to everyDisabled
        }
    }

    val effectiveIsViewingList = isViewingList || uiState.searchQuery.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg)
    ) {
        HostelAmbientBackdrop(tokens = tokens)

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                if (selectionMode) {
                    ContextualTopBar(
                        count = selectedCount,
                        allActive = allActive,
                        allDisabled = allDisabled,
                        onClear = onClearSelection,
                        onSelectAll = onSelectAll,
                        onTokens = onOpenBulkTokenDialog,
                        onToggleStatus = { onShowBulkDisableSelectDialog(true) },
                        onDelete = { onShowBulkDeleteDialog(true) },
                        showDeleteOption = canManageStudents,
                        showTokensOption = canManageStudents
                    )
                } else {
                    DirectoryTopBar(
                        onBack = onNavigateBack,
                        searchQuery = uiState.searchQuery,
                        onSearchChange = onSearchQueryChanged,
                        isHead = isHead,
                        viewScope = uiState.viewScope,
                        onScopeChange = onScopeChange,
                        onFilterClick = onToggleFilterExpanded,
                        hasActiveFilters = uiState.filterDept != null || uiState.filterYear != null || uiState.filterStatus != null || uiState.filterAttendance != null,
                        isViewingList = effectiveIsViewingList,
                        onToggleView = { onSetIsViewingList(!isViewingList) }
                    )
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
            ) {
                if (uiState.isLoading && uiState.students.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        PolygonLoader(color = tokens.brandPrimary)
                    }
                } else {
                    AnimatedVisibility(
                        visible = !effectiveIsViewingList,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        DashboardContent(
                            students = uiState.students,
                            totalCount = uiState.totalCount,
                            isHead = isHead,
                            windowSizeClass = windowSizeClass
                        )
                    }

                    AnimatedVisibility(
                        visible = effectiveIsViewingList,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        val hasActiveFilters = uiState.filterDept != null ||
                            uiState.filterYear != null ||
                            uiState.filterRole != null ||
                            uiState.filterStatus != null ||
                            uiState.filterAttendance != null ||
                            uiState.filterIncomplete != null ||
                            uiState.searchQuery.isNotBlank()

                        if (uiState.students.isEmpty()) {
                            EmptyState(
                                message = if (uiState.searchQuery.isNotBlank()) "No matches found" else "No students found",
                                icon = Icons.Default.PersonOff,
                                onClearFilters = if (hasActiveFilters) {
                                    {
                                        onSearchQueryChanged("")
                                        onApplyFilterSort(
                                            SortBy.NAME,
                                            SortOrder.ASCENDING,
                                            null,
                                            null,
                                            null,
                                            null,
                                            null,
                                            null
                                        )
                                    }
                                } else null
                            )
                        } else {
                            val showClassMetadata = uiState.viewScope == ViewScope.GLOBAL || uiState.userRole == "STAFF"
                            PullToRefreshBox(
                                isRefreshing = uiState.isLoading,
                                onRefresh = onLoadStudents,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 310.dp),
                                    contentPadding = PaddingValues(
                                        bottom = 128.dp,
                                        top = 4.dp,
                                        start = 0.dp,
                                        end = 0.dp
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                                    verticalArrangement = Arrangement.spacedBy(0.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(
                                        items = uiState.students,
                                        key = { it.id },
                                        contentType = { "student_card" }
                                    ) { student ->
                                        RichStudentCard(
                                            student = student,
                                            isSelected = uiState.selectedStudents.contains(student.id),
                                            inSelectionMode = selectionMode,
                                            showClassMetadata = showClassMetadata,
                                            modifier = Modifier.animateItem(),
                                            onClick = {
                                                if (selectionMode) {
                                                    Haptics.clockTick(view)
                                                    onToggleStudentSelection(student.id)
                                                } else {
                                                    onNavigateToEdit(student.id)
                                                }
                                            },
                                            onLongClick = {
                                                if (canManageStudents) {
                                                    Haptics.clockTick(view)
                                                    onToggleStudentSelection(student.id)
                                                }
                                            },
                                            onEditClick = { onNavigateToEdit(student.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = effectiveIsViewingList && !selectionMode && uiState.students.isNotEmpty() && uiState.searchQuery.isEmpty() && uiState.totalCount > uiState.pageSize,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 16.dp, start = 16.dp, end = 16.dp)
                    ) {
                        val currentPage = uiState.currentPage
                        val pageSize = uiState.pageSize
                        val totalCount = uiState.totalCount

                        val startItem = (currentPage * pageSize) + 1
                        val endItem = minOf((currentPage + 1) * pageSize, totalCount)

                        Surface(
                            shadowElevation = 10.dp,
                            shape = ShapePill,
                            color = tokens.cardSurface,
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$startItem–$endItem of $totalCount",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.subtitleInk
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = onPrevPage,
                                        enabled = currentPage > 0,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("directory_prev_page_button")
                                    ) {
                                        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous page")
                                    }

                                    Text(
                                        text = "Page ${currentPage + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.headingInk
                                    )

                                    IconButton(
                                        onClick = onNextPage,
                                        enabled = (currentPage + 1) * pageSize < totalCount,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("directory_next_page_button")
                                    ) {
                                        Icon(Icons.Default.ChevronRight, contentDescription = "Next page")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (uiState.isFilterExpanded) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = onToggleFilterExpanded,
                sheetState = sheetState,
                containerColor = tokens.cardSurface
            ) {
                FilterSortSection(
                    uiState = uiState,
                    isHead = isHead,
                    hasIncompleteProfiles = uiState.hasIncompleteProfiles,
                    filterIncomplete = uiState.filterIncomplete,
                    onClose = onToggleFilterExpanded,
                    onApply = { sortBy, sortOrder, dept, year, role, status, attendance, incomplete ->
                        onSetSort(sortBy)
                        onApplyFilterSort(sortBy, sortOrder, dept, year, role, status, attendance, incomplete)
                        onToggleFilterExpanded()
                    }
                )
            }
        }
    }

    if (uiState.showBulkDeleteDialog) {
        val deleteCount = if (selectionMode) selectedCount else uiState.students.size
        BulkDeleteDialog(
            count = deleteCount,
            isFilterMode = !selectionMode,
            isLoading = uiState.isLoading,
            onDismiss = { onShowBulkDeleteDialog(false) },
            onConfirm = { exit ->
                if (selectionMode) {
                    onDeleteSelected(exit)
                } else {
                    onBulkDeleteByFilter(uiState.filterYear, uiState.filterDept, exit)
                }
            }
        )
    }

    if (uiState.showBulkDisableClassDialog) {
        BulkDisableClassDialog(
            isLoading = uiState.isLoading,
            availableDepartments = uiState.availableDepartments,
            onDismiss = { onShowBulkDisableClassDialog(false) },
            onConfirm = { dept, year, enabled, option, date, reason ->
                onDisableClass(dept, year, enabled, option, date, reason)
                onShowBulkDisableClassDialog(false)
            }
        )
    }

    if (uiState.showBulkDisableSelectDialog) {
        BulkDisableSelectionDialog(
            count = selectedCount,
            initialEnabled = allDisabled,
            isLoading = uiState.isLoading,
            onDismiss = { onShowBulkDisableSelectDialog(false) },
            onConfirm = { enabled, option, date, reason ->
                onDisableSelectedStudents(enabled, option, date, reason)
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
            onDismiss = onCloseBulkTokenDialog,
            onToggle = onToggleBulkToken
        )
    }

    if (uiState.showGlobalFilterDialog) {
        GlobalFilterDialog(
            initialDept = uiState.filterDept ?: "",
            initialYear = uiState.filterYear,
            availableDepartments = uiState.availableDepartments,
            onDismiss = onCloseGlobalFilterDialog,
            onConfirm = onApplyGlobalFilter
        )
    }
}

@Composable
fun DashboardContent(
    students: List<ManagedStudentDTO>,
    isHead: Boolean,
    windowSizeClass: WindowSizeClass,
    totalCount: Int = students.size
) {
    val isExpanded = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 920.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SummaryMetrics(students = students, isExpanded = isExpanded, totalCount = totalCount)
        }
    }
}

@Composable
fun SummaryMetrics(
    students: List<ManagedStudentDTO>,
    isExpanded: Boolean,
    totalCount: Int = students.size
) {
    val tokens = LocalHostelTokens.current
    val totalStudents = if (totalCount > 0) totalCount else students.size
    val pageStudents = students.size
    val (activeStudents, presentStudents, verifiedStudents) = remember(students) {
        var active = 0
        var present = 0
        var verified = 0
        for (s in students) {
            if (s.isEnabled) active++
            if (s.attendance) present++
            if (s.isVerified) verified++
        }
        Triple(active, present, verified)
    }
    val disabledStudents = pageStudents - activeStudents
    val absentStudents = pageStudents - presentStudents
    val unverifiedStudents = pageStudents - verifiedStudents

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = "Directory Overview",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = tokens.headingInk,
            modifier = Modifier.semantics { heading() }
        )

        if (isExpanded) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeBentoTile,
                color = tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.52f else 0.72f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SplitMetricCell(
                        title = "Total Students",
                        primaryValue = totalStudents.toString(),
                        details = listOf("Active $activeStudents" to tokens.successInk, "Disabled $disabledStudents" to tokens.errorSoftInk),
                        icon = Icons.Default.Groups,
                        accentBg = tokens.brandContainerActive,
                        accentInk = tokens.onBrandContainerActive,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .padding(vertical = 6.dp)
                            .background(tokens.dividerHairline)
                    )
                    SplitMetricCell(
                        title = "Presence Today",
                        primaryValue = presentStudents.toString(),
                        details = listOf("Present $presentStudents" to tokens.successInk, "Absent $absentStudents" to tokens.subtitleInk),
                        icon = Icons.Default.Event,
                        accentBg = tokens.tonalWellFill,
                        accentInk = tokens.brandPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .padding(vertical = 6.dp)
                            .background(tokens.dividerHairline)
                    )
                    SplitMetricCell(
                        title = "Verification",
                        primaryValue = verifiedStudents.toString(),
                        details = listOf("Verified $verifiedStudents" to tokens.successInk, "Pending $unverifiedStudents" to tokens.warningInk),
                        icon = Icons.Default.Verified,
                        accentBg = tokens.committeeGoldBg,
                        accentInk = tokens.committeeGoldInk,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeBentoTile,
                color = tokens.cardSurface.copy(alpha = if (tokens.isDark) 0.52f else 0.72f)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "TOTAL STUDENTS",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = tokens.brandPrimary
                            )
                            Text(
                                text = totalStudents.toString(),
                                style = MaterialTheme.typography.displayLarge,
                                fontWeight = FontWeight.Black,
                                color = tokens.headingInk
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(ShapeBentoTile)
                                .background(tokens.tonalWellFill),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                tint = tokens.brandPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = tokens.dividerHairline)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SplitMetricCell(
                            title = "Account Status",
                            primaryValue = activeStudents.toString(),
                            details = listOf("Active $activeStudents" to tokens.successInk, "Disabled $disabledStudents" to tokens.errorSoftInk),
                            icon = Icons.Default.VerifiedUser,
                            accentBg = tokens.successBg,
                            accentInk = tokens.successInk,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .padding(vertical = 4.dp)
                                .background(tokens.dividerHairline)
                        )
                        SplitMetricCell(
                            title = "Attendance",
                            primaryValue = presentStudents.toString(),
                            details = listOf("Present $presentStudents" to tokens.successInk, "Absent $absentStudents" to tokens.subtitleInk),
                            icon = Icons.Default.Event,
                            accentBg = tokens.tonalWellFill,
                            accentInk = tokens.brandPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(color = tokens.dividerHairline)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Verification Status",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.headingInk
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(color = tokens.successBg, shape = ShapePill) {
                                    Text(
                                        "Verified: $verifiedStudents",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.successInk,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(color = tokens.warningBg, shape = ShapePill) {
                                    Text(
                                        "Pending: $unverifiedStudents",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.warningInk,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(ShapeInnerSlot)
                                .background(tokens.tonalWellFill),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = tokens.brandPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(
            color = tokens.dividerHairline,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun SplitMetricCell(
    title: String,
    primaryValue: String,
    details: List<Pair<String, Color>>,
    icon: ImageVector,
    accentBg: Color,
    accentInk: Color,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    Column(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = tokens.headingInk,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(ShapeInnerSlot)
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accentInk, modifier = Modifier.size(16.dp))
            }
        }
        Text(
            text = primaryValue,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            color = tokens.headingInk
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            details.forEach { (text, ink) ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ink
                )
            }
        }
        HorizontalDivider(
            color = tokens.dividerHairline,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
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
    showClassMetadata: Boolean = true,
    tokens: HostelPaletteTokens = LocalHostelTokens.current,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScaleState = animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.97f else 1f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        },
        label = "pressScale"
    )

    val rowBackground = if (isSelected) tokens.brandContainerActive.copy(alpha = 0.55f) else Color.Transparent

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .graphicsLayer {
                val s = pressScaleState.value
                scaleX = s
                scaleY = s
            }
            .background(rowBackground)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("student_card_${student.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            border = BorderStroke(1.dp, tokens.cardSurface),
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
                                        tint = tokens.onBrandPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        val attendanceDotColor = if (student.attendance) tokens.successInk else tokens.errorSoftInk
                        Surface(
                            shape = CircleShape,
                            color = attendanceDotColor,
                            border = BorderStroke(1.5.dp, tokens.canvasBg),
                            modifier = Modifier
                                .size(13.dp)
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
                            color = if (isSelected) tokens.onBrandContainerActive else tokens.headingInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        if (student.adminLevel != null && student.adminLevel != "NONE") {
                            Surface(
                                shape = ShapePill,
                                color = tokens.committeeGoldBg
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = tokens.committeeGoldInk,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = student.adminLevel ?: "LEAD",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.committeeGoldInk
                                    )
                                }
                            }
                        }
                    }

                    val displayId = remember(student.registerNumber, student.id) {
                        formatDisplayId(student.registerNumber, student.id)
                    }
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
                    !student.isEnabled -> Triple(tokens.lockedChipBg, tokens.lockedChipInk, "Disabled")
                    student.attendance -> Triple(tokens.successBg, tokens.successInk, "Present")
                    else -> Triple(tokens.errorSoftBg, tokens.errorSoftInk, "Absent")
                }

                Surface(
                    shape = ShapePill,
                    color = pillBg
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = pillInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (showClassMetadata) {
                Surface(
                    shape = ShapeInnerSlot,
                    color = tokens.tonalWellFill.copy(alpha = 0.55f),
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
                            Text("DEPT", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = tokens.subtitleInk)
                            Text(student.dept.ifBlank { "GEN" }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = tokens.headingInk)
                        }
                        Box(modifier = Modifier.width(1.dp).height(20.dp).background(tokens.dividerHairline))
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text("YEAR", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = tokens.subtitleInk)
                            Text("${student.year} Yr", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = tokens.headingInk)
                        }
                        Box(modifier = Modifier.width(1.dp).height(20.dp).background(tokens.dividerHairline))
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text("GENDER", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = tokens.subtitleInk)
                            Text(student.gender.take(6).uppercase(), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = tokens.headingInk)
                        }
                    }
                }
            }
        }
        HorizontalDivider(
            color = tokens.dividerHairline,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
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
    onEditClick: () -> Unit,
    showClassMetadata: Boolean = true,
    modifier: Modifier = Modifier
) {
    StudentCard(
        student = student,
        isSelected = isSelected,
        inSelectionMode = inSelectionMode,
        onClick = onClick,
        onLongClick = onLongClick,
        onEditClick = onEditClick,
        showClassMetadata = showClassMetadata,
        modifier = modifier
    )
}

@Composable
fun Badge(text: String, color: Color, textColor: Color) {
    Surface(
        color = color,
        shape = RoundedCornerShape(8.dp)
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
    tokens: List<TokenItem>,
    details: Map<String, StudentDetailsDTO>,
    isLoading: Boolean,
    togglingKeys: Set<String>,
    onDismiss: () -> Unit,
    onToggle: (key: String, isTaken: Boolean, isAlways: Boolean, isAlwaysToggle: Boolean) -> Unit
) {
    val themeTokens = LocalHostelTokens.current
    AlertDialog(
        containerColor = themeTokens.cardSurface,
        shape = ShapeBentoTile,
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Tokens ($count selected)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = themeTokens.headingInk
            )
        },
        text = {
            when {
                isLoading -> Box(
                    Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) { PolygonLoader(color = themeTokens.brandPrimary) }

                tokens.isEmpty() -> Text(
                    "No tokens available in the system.",
                    color = themeTokens.subtitleInk
                )

                else -> Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "A toggle applies to all $count students. Highlighted = all have it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = themeTokens.subtitleInk
                    )
                    tokens.chunked(2).forEach { rowTokens ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowTokens.forEach { token ->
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
                                            primaryColor = themeTokens.brandPrimary,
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
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", fontWeight = FontWeight.Bold, color = themeTokens.brandPrimary)
            }
        }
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
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            shape = ShapePill,
            color = tokens.cardSurface,
            tonalElevation = 2.dp,
            shadowElevation = if (tokens.isDark) 0.dp else 4.dp,
            border = BorderStroke(1.dp, tokens.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HostelCircleIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    modifier = Modifier.testTag("directory_back_button")
                )

                TextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = {
                        Text(
                            text = "Search name or register no...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.subtitleInk.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("directory_search_input"),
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
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    tint = tokens.subtitleInk,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else null
                )

                HostelCircleIconButton(
                    icon = if (isViewingList) Icons.Default.Dashboard else Icons.AutoMirrored.Filled.ViewList,
                    contentDescription = "Toggle View",
                    onClick = onToggleView,
                    modifier = Modifier.testTag("directory_toggle_view_button")
                )

                if (isViewingList) {
                    HostelCircleIconButton(
                        icon = Icons.Default.FilterList,
                        contentDescription = "Filter",
                        onClick = onFilterClick,
                        containerColor = if (hasActiveFilters) tokens.brandContainerActive else tokens.tonalWellFill,
                        iconTint = if (hasActiveFilters) tokens.onBrandContainerActive else tokens.brandPrimary,
                        modifier = Modifier.testTag("directory_filter_button")
                    )
                }
            }
        }

        if (isHead) {
            HostelSegmentedTabBar(
                tabs = listOf(
                    HostelSegmentedTabItem(label = "My Class", testTag = "scope_option_my_class"),
                    HostelSegmentedTabItem(label = "All Students", testTag = "scope_option_all_students")
                ),
                selectedIndex = if (viewScope == ViewScope.MY_CLASS) 0 else 1,
                onTabSelected = { index ->
                    onScopeChange(if (index == 0) ViewScope.MY_CLASS else ViewScope.GLOBAL)
                },
                height = 44.dp,
                containerColor = tokens.cardSurface,
                activePillColor = tokens.brandContainerActive,
                activeContentColor = tokens.onBrandContainerActive
            )
        }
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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxWidth(),
            shape = ShapePill,
            color = tokens.cardSurface,
            tonalElevation = 2.dp,
            shadowElevation = if (tokens.isDark) 0.dp else 4.dp,
            border = BorderStroke(1.dp, tokens.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HostelCircleIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Clear selection",
                    onClick = onClear,
                    iconTint = tokens.subtitleInk,
                    circleSize = 36.dp,
                    iconSize = 18.dp,
                    modifier = Modifier.testTag("contextual_clear_button")
                )

                Surface(
                    shape = ShapePill,
                    color = tokens.brandPrimary,
                    modifier = Modifier.height(34.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$count Selected",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = tokens.onBrandPrimary
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                IconButton(
                    onClick = onSelectAll,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("contextual_select_all_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(tokens.tonalWellFill),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.SelectAll,
                            contentDescription = "Select All",
                            tint = tokens.brandPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (showTokensOption) {
                    IconButton(
                        onClick = onTokens,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("contextual_tokens_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(tokens.tonalWellFill),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Receipt,
                                contentDescription = "Edit Tokens",
                                tint = tokens.brandPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onToggleStatus,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("contextual_toggle_status_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(tokens.tonalWellFill),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (allDisabled) Icons.Default.CheckCircle else Icons.Default.Block,
                            contentDescription = if (allDisabled) "Enable selected" else "Disable selected",
                            tint = tokens.brandPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (showDeleteOption) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("contextual_delete_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(tokens.errorSoftBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Delete selected",
                                tint = tokens.errorSoftInk,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(
            color = tokens.dividerHairline,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
fun InitialsAvatar(
    name: String,
    size: Dp = 40.dp,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium
) {
    val tokens = LocalHostelTokens.current
    val displayChar = if (name.isNotBlank()) name.first().uppercaseChar() else 'S'
    val colorIndex = displayChar.code % 4

    val (bgColor, textColor) = when (colorIndex) {
        0 -> tokens.brandContainerActive to tokens.onBrandContainerActive
        1 -> tokens.tonalWellFill to tokens.brandPrimary
        2 -> tokens.committeeGoldBg to tokens.committeeGoldInk
        else -> tokens.successBg to tokens.successInk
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
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun EmptyState(
    message: String,
    icon: ImageVector,
    onClearFilters: (() -> Unit)? = null
) {
    val tokens = LocalHostelTokens.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(tokens.tonalWellFill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(30.dp),
                tint = tokens.brandPrimary
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = tokens.subtitleInk
        )
        if (onClearFilters != null) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onClearFilters,
                shape = ShapePill
            ) {
                Text("Clear filters")
            }
        }
        HorizontalDivider(
            color = tokens.dividerHairline,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSortSection(
    uiState: StudentDirectoryUiState,
    isHead: Boolean,
    hasIncompleteProfiles: Boolean,
    filterIncomplete: Boolean?,
    onApply: (SortBy, SortOrder, String?, Int?, String?, String?, Boolean?, Boolean?) -> Unit,
    onClose: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    var sortBy by remember(uiState.sortBy) { mutableStateOf(uiState.sortBy) }
    var sortOrder by remember(uiState.sortOrder) { mutableStateOf(uiState.sortOrder) }
    var filterDept by remember(uiState.filterDept) { mutableStateOf(uiState.filterDept) }
    var filterYear by remember(uiState.filterYear) { mutableStateOf(uiState.filterYear) }
    var filterRole by remember(uiState.filterRole) { mutableStateOf(uiState.filterRole) }
    var filterStatus by remember(uiState.filterStatus) { mutableStateOf(uiState.filterStatus) }
    var filterAttendance by remember(uiState.filterAttendance) { mutableStateOf(uiState.filterAttendance) }
    var filterIncomplete by remember(filterIncomplete) { mutableStateOf(filterIncomplete) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Filter & Sort",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close filters", tint = tokens.headingInk)
                }
            }

            HorizontalDivider(color = tokens.dividerHairline)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Sort By",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.brandPrimary
                    )
                    IconButton(
                        onClick = {
                            sortOrder = if (sortOrder == SortOrder.ASCENDING) {
                                SortOrder.DESCENDING
                            } else {
                                SortOrder.ASCENDING
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (sortOrder == SortOrder.ASCENDING) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                            contentDescription = "Toggle Sort Order",
                            tint = tokens.brandPrimary
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SortBy.entries.forEach { item ->
                        val selected = sortBy == item
                        FilterChip(
                            selected = selected,
                            onClick = { sortBy = item },
                            shape = ShapePill,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = tokens.tonalWellFill,
                                labelColor = tokens.bodyInk,
                                selectedContainerColor = tokens.brandContainerActive,
                                selectedLabelColor = tokens.onBrandContainerActive
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = tokens.cardBorder
                            ),
                            label = { Text(item.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            HorizontalDivider(color = tokens.dividerHairline)

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Filters",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = tokens.brandPrimary
                )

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
                                shape = ShapeInnerSlot,
                                border = BorderStroke(1.dp, tokens.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(
                                    filterDept ?: "Department",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = tokens.headingInk
                                )
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Default.ArrowDropDown, null, tint = tokens.brandPrimary)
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
                                shape = ShapeInnerSlot,
                                border = BorderStroke(1.dp, tokens.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(
                                    if (filterYear != null) "$filterYear Year" else "Year",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = tokens.headingInk
                                )
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Default.ArrowDropDown, null, tint = tokens.brandPrimary)
                            }
                            DropdownMenu(
                                expanded = yearExpanded,
                                onDismissRequest = { yearExpanded = false }
                            ) {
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
                                shape = ShapeInnerSlot,
                                border = BorderStroke(1.dp, tokens.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(
                                    selectedRoleDisplay,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = tokens.headingInk
                                )
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Default.ArrowDropDown, null, tint = tokens.brandPrimary)
                            }
                            DropdownMenu(
                                expanded = roleExpanded,
                                onDismissRequest = { roleExpanded = false }
                            ) {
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

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterStatus == "ACTIVE",
                        onClick = { filterStatus = if (filterStatus == "ACTIVE") null else "ACTIVE" },
                        shape = ShapePill,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = tokens.tonalWellFill,
                            labelColor = tokens.bodyInk,
                            selectedContainerColor = tokens.successBg,
                            selectedLabelColor = tokens.successInk
                        ),
                        label = { Text("Active") }
                    )
                    FilterChip(
                        selected = filterStatus == "DISABLED",
                        onClick = { filterStatus = if (filterStatus == "DISABLED") null else "DISABLED" },
                        shape = ShapePill,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = tokens.tonalWellFill,
                            labelColor = tokens.bodyInk,
                            selectedContainerColor = tokens.errorSoftBg,
                            selectedLabelColor = tokens.errorSoftInk
                        ),
                        label = { Text("Disabled") }
                    )
                    FilterChip(
                        selected = filterAttendance == true,
                        onClick = { filterAttendance = if (filterAttendance == true) null else true },
                        shape = ShapePill,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = tokens.tonalWellFill,
                            labelColor = tokens.bodyInk,
                            selectedContainerColor = tokens.brandContainerActive,
                            selectedLabelColor = tokens.onBrandContainerActive
                        ),
                        label = { Text("Present") }
                    )
                    FilterChip(
                        selected = filterAttendance == false,
                        onClick = { filterAttendance = if (filterAttendance == false) null else false },
                        shape = ShapePill,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = tokens.tonalWellFill,
                            labelColor = tokens.bodyInk,
                            selectedContainerColor = tokens.brandContainerActive,
                            selectedLabelColor = tokens.onBrandContainerActive
                        ),
                        label = { Text("Absent") }
                    )

                    if (hasIncompleteProfiles) {
                        FilterChip(
                            selected = filterIncomplete == true,
                            onClick = { filterIncomplete = if (filterIncomplete == true) null else true },
                            shape = ShapePill,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = tokens.tonalWellFill,
                                labelColor = tokens.bodyInk,
                                selectedContainerColor = tokens.errorSoftBg,
                                selectedLabelColor = tokens.errorSoftInk
                            ),
                            label = { Text("Incomplete Profiles") }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        filterDept = null
                        filterYear = null
                        filterRole = null
                        filterStatus = null
                        filterAttendance = null
                        filterIncomplete = null
                        sortBy = SortBy.NAME
                        sortOrder = SortOrder.ASCENDING
                    },
                    shape = ShapePill,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Clear", fontWeight = FontWeight.SemiBold, color = tokens.subtitleInk)
                }

                LoadingButton(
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
                    shape = ShapePill,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.brandPrimary,
                        contentColor = tokens.onBrandPrimary
                    ),
                    enabled = (filterDept.isNullOrBlank() || InputValidator.validateDept(filterDept!!).let { it is InputValidator.ValidationResult.Valid }),
                    loading = uiState.isLoading
                ) {
                    Text("Apply", fontWeight = FontWeight.Bold)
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
    onConfirm: (ExitInput) -> Unit
) {
    val tokens = LocalHostelTokens.current
    var exit by remember { mutableStateOf(ExitInput()) }
    AlertDialog(
        containerColor = tokens.cardSurface,
        shape = ShapeBentoTile,
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Delete Students?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = tokens.headingInk
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    if (isFilterMode) {
                        "Delete all filtered students ($count)? This cannot be undone."
                    } else {
                        "Delete $count selected students? This cannot be undone."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.bodyInk
                )
                ExitDetailsFields(value = exit, onChange = { exit = it })
            }
        },
        confirmButton = {
            LoadingButton(
                onClick = { onConfirm(exit); onDismiss() },
                loading = isLoading,
                shape = ShapePill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.errorSoftInk,
                    contentColor = tokens.onBrandPrimary
                )
            ) {
                Text("Delete", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.subtitleInk)
            }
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
    val tokens = LocalHostelTokens.current
    var dept by remember(initialDept) { mutableStateOf(initialDept) }
    var year by remember(initialYear) { mutableStateOf(initialYear?.toString() ?: "") }

    AlertDialog(
        containerColor = tokens.cardSurface,
        shape = ShapeBentoTile,
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Select Class",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = tokens.headingInk
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "Choose the department and year to load students.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.subtitleInk
                )

                var deptExpanded by remember { mutableStateOf(false) }
                val depts = availableDepartments.ifEmpty { listOf("CSE", "CIVIL", "MECH", "ECE", "EEE") }
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { deptExpanded = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        shape = ShapeInnerSlot,
                        border = BorderStroke(1.dp, tokens.cardBorder)
                    ) {
                        Text(
                            if (dept.isNotEmpty()) "$dept Dept" else "Select Department",
                            color = tokens.headingInk
                        )
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Default.ArrowDropDown, null, tint = tokens.brandPrimary)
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        shape = ShapeInnerSlot,
                        border = BorderStroke(1.dp, tokens.cardBorder)
                    ) {
                        Text(
                            if (year.isNotEmpty()) "$year Year" else "Select Year",
                            color = tokens.headingInk
                        )
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Default.ArrowDropDown, null, tint = tokens.brandPrimary)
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
                InputValidator.validateDept(dept) is InputValidator.ValidationResult.Valid

            LoadingButton(
                onClick = {
                    onConfirm(dept, year.toInt())
                    onDismiss()
                },
                shape = ShapePill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.brandPrimary,
                    contentColor = tokens.onBrandPrimary
                ),
                enabled = isValid
            ) {
                Text("Load Students", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.subtitleInk)
            }
        }
    )
}

private val previewStudents = listOf(
    ManagedStudentDTO(
        id = "1",
        name = "Arjun Kumar",
        isProfileComplete = true,
        year = 3,
        dept = "CSE",
        gender = "MALE",
        adminLevel = "HEAD_DEPT",
        isEnabled = true,
        attendance = true,
        isVerified = true,
        registerNumber = "717722104012"
    ),
    ManagedStudentDTO(
        id = "2",
        name = "Priya Dharshini",
        isProfileComplete = true,
        year = 2,
        dept = "ECE",
        gender = "FEMALE",
        adminLevel = "NONE",
        isEnabled = true,
        attendance = false,
        isVerified = true,
        registerNumber = "717723106045"
    ),
    ManagedStudentDTO(
        id = "3",
        name = "Karthik Raja",
        isProfileComplete = true,
        year = 4,
        dept = "MECH",
        gender = "MALE",
        adminLevel = "NONE",
        isEnabled = false,
        attendance = false,
        isVerified = false,
        registerNumber = "717721114008"
    )
)

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Preview(name = "Student Directory - Light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun StudentDirectoryPreviewLight() {
    GCESHostelTheme(darkTheme = false, isFemale = false) {
        StudentDirectoryContent(
            uiState = StudentDirectoryUiState(
                students = previewStudents,
                totalCount = 48,
                userRole = "HEAD",
                isViewingList = true,
                viewScope = ViewScope.GLOBAL
            ),
            windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(390.dp, 844.dp)),
            onNavigateBack = {},
            onNavigateToEdit = {}
        )
    }
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Preview(name = "Student Directory - Dark", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun StudentDirectoryPreviewDark() {
    GCESHostelTheme(darkTheme = true, isFemale = false) {
        StudentDirectoryContent(
            uiState = StudentDirectoryUiState(
                students = previewStudents,
                totalCount = 48,
                userRole = "HEAD",
                isViewingList = true,
                viewScope = ViewScope.GLOBAL
            ),
            windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(390.dp, 844.dp)),
            onNavigateBack = {},
            onNavigateToEdit = {}
        )
    }
}