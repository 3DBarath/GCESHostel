package com.barath.gceshostel.ui.screen

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.ComplaintType
import com.barath.common.dto.ComplaintDTO
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.StudentDetailsDialog
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.Haptics
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.util.formatDisplayId
import com.barath.gceshostel.ui.viewmodel.ComplaintTab
import com.barath.gceshostel.ui.viewmodel.ComplaintUiState
import com.barath.gceshostel.ui.viewmodel.ComplaintViewModel
import com.barath.gceshostel.ui.viewmodel.UserRoleData
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val COMPLAINT_FILTERS = listOf("ALL", "PENDING", "IN_PROGRESS", "RESOLVED", "REJECTED")
private val COMPLAINT_FORMAT_IN = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
private val COMPLAINT_FORMAT_OUT = DateTimeFormatter.ofPattern("MMM dd, yyyy • HH:mm", Locale.getDefault())

@Composable
fun ComplaintScreen(
    onNavigateBack: () -> Unit,
    viewModel: ComplaintViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val roleData by viewModel.userRoleData.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val isUpdating by viewModel.isUpdating.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedTypeFilter by viewModel.selectedTypeFilter.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedStatusFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val statusCounts by viewModel.statusCounts.collectAsStateWithLifecycle()

    ComplaintScreenContent(
        uiState = uiState,
        roleData = roleData,
        isSubmitting = isSubmitting,
        isUpdating = isUpdating,
        selectedTab = selectedTab,
        selectedTypeFilter = selectedTypeFilter,
        selectedFilter = selectedFilter,
        searchQuery = searchQuery,
        statusCounts = statusCounts,
        onNavigateBack = onNavigateBack,
        onSelectTab = viewModel::selectTab,
        onSelectStatusFilter = viewModel::selectStatusFilter,
        onSelectTypeFilter = viewModel::selectTypeFilter,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onRefresh = { viewModel.loadComplaints() },
        onLoadMore = viewModel::loadMore,
        onSubmitComplaint = viewModel::submitComplaint,
        onUpdateComplaintStatus = viewModel::updateComplaintStatus,
        onResolveOwnComplaint = viewModel::resolveOwnComplaint,
        onWithdrawComplaint = viewModel::withdrawComplaint
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComplaintScreenContent(
    uiState: ComplaintUiState,
    roleData: UserRoleData?,
    isSubmitting: Boolean,
    isUpdating: Boolean,
    selectedTab: ComplaintTab,
    selectedTypeFilter: ComplaintType?,
    selectedFilter: String,
    searchQuery: String,
    statusCounts: Map<String, Long>,
    onNavigateBack: () -> Unit,
    onSelectTab: (ComplaintTab) -> Unit = {},
    onSelectStatusFilter: (String) -> Unit = {},
    onSelectTypeFilter: (ComplaintType?) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onRefresh: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onSubmitComplaint: (ComplaintType, String?, String, (Boolean, String) -> Unit) -> Unit = { _, _, _, _ -> },
    onUpdateComplaintStatus: (Long, String, String?, (Boolean, String) -> Unit) -> Unit = { _, _, _, _ -> },
    onResolveOwnComplaint: (Long, (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    onWithdrawComplaint: (Long, (Boolean, String) -> Unit) -> Unit = { _, _ -> }
) {
    val tokens = LocalHostelTokens.current
    val view = LocalView.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showCreateSheet by rememberSaveable { mutableStateOf(false) }
    var selectedComplaintId by rememberSaveable { mutableStateOf<Long?>(null) }
    var updateComplaintId by rememberSaveable { mutableStateOf<Long?>(null) }
    var withdrawComplaintId by rememberSaveable { mutableStateOf<Long?>(null) }
    var viewStudentId by rememberSaveable { mutableStateOf<String?>(null) }
    var showTypeFilters by rememberSaveable { mutableStateOf(false) }

    val selectedComplaint = remember(uiState, selectedComplaintId) {
        (uiState as? ComplaintUiState.Success)?.complaints?.find { it.id == selectedComplaintId }
    }

    BackHandler(enabled = selectedComplaint != null) {
        selectedComplaintId = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg)
    ) {
        HostelAmbientBackdrop(tokens = tokens)

        AnimatedContent(
            targetState = selectedComplaint,
            label = "ComplaintDetailTransition"
        ) { detailComplaint ->
            if (detailComplaint != null) {
                val isAdmin = roleData?.isAdminOrMaintenance == true
                val isOwner = detailComplaint.senderId == roleData?.userId
                ComplaintDetailView(
                    complaint = detailComplaint,
                    isAdmin = isAdmin,
                    isOwner = isOwner,
                    showReporterInfo = isAdmin || selectedTab == ComplaintTab.PEER_FEED,
                    isActionLoading = isUpdating,
                    snackbarHostState = snackbarHostState,
                    onBack = { selectedComplaintId = null },
                    onUpdateClick = { updateComplaintId = detailComplaint.id },
                    onResolveClick = {
                        onResolveOwnComplaint(detailComplaint.id) { success, msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                            if (success) selectedComplaintId = null
                        }
                    },
                    onWithdrawClick = { withdrawComplaintId = detailComplaint.id },
                    onStudentClick = { studentId -> viewStudentId = studentId }
                )
            } else {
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
                        contentColor = tokens.onBrandPrimary,
                        shape = ShapePill,
                        modifier = Modifier.testTag("complaint_new_fab"),
                        icon = { Icon(Icons.Default.Add, contentDescription = "New Complaint") },
                        text = {
                            Text(
                                "New",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = Color.Transparent,
            modifier = Modifier.fillMaxSize()
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize()
                ) {
                    if (roleData?.canViewPeerFeed == true) {
                        ComplaintTabRow(
                            selectedTab = selectedTab,
                            onSelectTab = {
                                Haptics.clockTick(view)
                                onSelectTab(it)
                            }
                        )
                    }

                    Surface(
                        shape = ShapePill,
                        color = tokens.tonalWellFill.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp)
                            .height(42.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = tokens.subtitleInk,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search complaints...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.subtitleInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = tokens.bodyInk),
                                    cursorBrush = SolidColor(tokens.brandPrimary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("complaint_search_input")
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear search",
                                        tint = tokens.subtitleInk,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (roleData?.isElectricianOnly != true) {
                                val typeFilterActive = showTypeFilters || selectedTypeFilter != null
                                IconButton(
                                    onClick = {
                                        Haptics.clockTick(view)
                                        showTypeFilters = !showTypeFilters
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FilterList,
                                        contentDescription = "Toggle category filters",
                                        tint = if (typeFilterActive) tokens.brandPrimary else tokens.subtitleInk,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = COMPLAINT_FILTERS,
                            key = { it },
                            contentType = { "complaint_filter" }
                        ) { filter ->
                            val isSelected = selectedFilter == filter
                            val labelBase = filter.lowercase().split("_").joinToString(" ") { word ->
                                word.replaceFirstChar { it.uppercase() }
                            }
                            val count = statusCounts[filter] ?: 0L
                            val pillLabel = if (filter != "ALL" && count > 0L) "$labelBase · $count" else labelBase

                            Surface(
                                shape = ShapePill,
                                color = if (isSelected) tokens.brandPrimary else tokens.tonalWellFill.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 36.dp)
                                    .clip(ShapePill)
                                    .selectable(
                                        selected = isSelected,
                                        role = Role.Tab,
                                        onClick = {
                                            Haptics.clockTick(view)
                                            onSelectStatusFilter(filter)
                                        }
                                    )
                                    .testTag("complaint_filter_${filter.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = pillLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) tokens.onBrandPrimary else tokens.subtitleInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (roleData?.isElectricianOnly != true) {
                        val availableTypes: List<ComplaintType?> = remember(selectedTab, roleData) {
                            if (selectedTab == ComplaintTab.PEER_FEED && roleData?.canViewPeerFeed == true) {
                                listOf(null, ComplaintType.MISSING_ITEM, ComplaintType.FLOOR)
                            } else {
                                listOf(null, ComplaintType.ELECTRIC, ComplaintType.MISSING_ITEM, ComplaintType.FLOOR, ComplaintType.GENERAL)
                            }
                        }
                        AnimatedVisibility(visible = showTypeFilters || selectedTypeFilter != null) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(
                                    items = availableTypes,
                                    key = { it?.name ?: "ALL_TYPES" },
                                    contentType = { "complaint_type_filter" }
                                ) { type ->
                                    val isSelected = selectedTypeFilter == type
                                    Surface(
                                        shape = ShapePill,
                                        color = if (isSelected) tokens.brandContainerActive else tokens.tonalWellFill.copy(alpha = 0.4f),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 34.dp)
                                            .clip(ShapePill)
                                            .selectable(
                                                selected = isSelected,
                                                role = Role.Tab,
                                                onClick = {
                                                    Haptics.clockTick(view)
                                                    onSelectTypeFilter(type)
                                                }
                                            )
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = if (type == null) "All Types" else formatComplaintTypeName(type),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) tokens.onBrandContainerActive else tokens.subtitleInk
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f)
                    ) {
                        when (val state = uiState) {
                            is ComplaintUiState.Loading -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.align(Alignment.Center),
                                    color = tokens.brandPrimary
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
                                        color = tokens.errorSoftBg,
                                        modifier = Modifier.size(72.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Outlined.Warning,
                                                contentDescription = null,
                                                modifier = Modifier.size(34.dp),
                                                tint = tokens.errorSoftInk
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    Text(
                                        text = state.message,
                                        color = tokens.errorSoftInk,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    Button(
                                        onClick = onRefresh,
                                        shape = ShapeInnerSlot,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = tokens.brandContainerActive,
                                            contentColor = tokens.onBrandContainerActive
                                        ),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text("Retry", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                            is ComplaintUiState.Success -> {
                                val filteredComplaints = remember(state.complaints, searchQuery, selectedFilter) {
                                    val baseList = if (selectedFilter == "ALL") {
                                        state.complaints.filter { it.status != "RESOLVED" }
                                    } else {
                                        state.complaints
                                    }
                                    val q = searchQuery.trim()
                                    if (q.isEmpty()) {
                                        baseList
                                    } else {
                                        baseList.filter {
                                            it.description.contains(q, ignoreCase = true) ||
                                                (it.location?.contains(q, ignoreCase = true) == true) ||
                                                it.senderName.contains(q, ignoreCase = true) ||
                                                it.senderId.contains(q, ignoreCase = true) ||
                                                (it.adminRemarks?.contains(q, ignoreCase = true) == true)
                                        }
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
                                            color = tokens.tonalWellFill,
                                            modifier = Modifier.size(72.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Outlined.Assignment,
                                                    contentDescription = "No complaints",
                                                    modifier = Modifier.size(34.dp),
                                                    tint = tokens.subtitleInk
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(
                                            text = if (selectedFilter == "ALL") {
                                                "No complaints reported"
                                            } else {
                                                "No ${selectedFilter.replace("_", " ").lowercase()} complaints"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.headingInk
                                        )
                                    }
                                } else {
                                    val successState = state
                                    PullToRefreshBox(
                                        isRefreshing = uiState is ComplaintUiState.Loading,
                                        onRefresh = onRefresh,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        LazyColumn(
                                            contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            itemsIndexed(
                                                items = filteredComplaints,
                                                key = { _, it -> it.id },
                                                contentType = { _, _ -> "complaint_card" }
                                            ) { index, complaint ->
                                                ComplaintCard(
                                                    complaint = complaint,
                                                    modifier = Modifier.animateItem(),
                                                    onClick = {
                                                        selectedComplaintId = complaint.id
                                                    }
                                                )
                                                if (index < filteredComplaints.lastIndex) {
                                                    HorizontalDivider(
                                                        color = tokens.dividerHairline,
                                                        modifier = Modifier.padding(horizontal = 20.dp)
                                                    )
                                                }
                                            }

                                            if (successState.hasMore) {
                                                item(key = "load_more", contentType = "load_more") {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(vertical = 12.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        LoadingButton(
                                                            onClick = onLoadMore,
                                                            shape = ShapeInnerSlot,
                                                            loading = successState.isLoadingMore
                                                        ) {
                                                            Icon(
                                                                Icons.Default.ExpandMore,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                            Spacer(Modifier.width(6.dp))
                                                            Text("Load More", style = MaterialTheme.typography.labelLarge)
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
            }
        }
            }
        }

        if (showCreateSheet) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                val sheetSnackbarHostState = remember { SnackbarHostState() }
                ModalBottomSheet(
                    onDismissRequest = { showCreateSheet = false },
                    sheetState = sheetState,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    containerColor = tokens.cardSurface
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        CreateComplaintForm(
                            isLoading = isSubmitting,
                            onSubmit = { type, location, desc ->
                                onSubmitComplaint(type, location, desc) { success, msg ->
                                    if (success) {
                                        showCreateSheet = false
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    } else {
                                        scope.launch { sheetSnackbarHostState.showSnackbar(msg) }
                                    }
                                }
                            },
                            onCancel = { showCreateSheet = false }
                        )
                        SnackbarHost(
                            hostState = sheetSnackbarHostState,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }

            updateComplaintId?.let { cid ->
                val complaint = (uiState as? ComplaintUiState.Success)?.complaints?.find { it.id == cid }
                if (complaint != null) {
                    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    val sheetSnackbarHostState = remember { SnackbarHostState() }
                    ModalBottomSheet(
                        onDismissRequest = { updateComplaintId = null },
                        sheetState = sheetState,
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        containerColor = tokens.cardSurface
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            UpdateComplaintForm(
                                complaint = complaint,
                                isLoading = isUpdating,
                                onSubmit = { newStatus, remarks ->
                                    onUpdateComplaintStatus(cid, newStatus, remarks) { success, msg ->
                                        if (success) {
                                            updateComplaintId = null
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        } else {
                                            scope.launch { sheetSnackbarHostState.showSnackbar(msg) }
                                        }
                                    }
                                },
                                onCancel = { updateComplaintId = null }
                            )
                            SnackbarHost(
                                hostState = sheetSnackbarHostState,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }

            viewStudentId?.let { studentId ->
                StudentDetailsDialog(
                    studentId = studentId,
                    onDismiss = { viewStudentId = null }
                )
            }

            withdrawComplaintId?.let { cid ->
                AlertDialog(
                    onDismissRequest = { withdrawComplaintId = null },
                    title = { Text("Withdraw Complaint?") },
                    text = { Text("This will permanently remove your pending complaint.") },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                withdrawComplaintId = null
                                onWithdrawComplaint(cid) { _, msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            }
                        ) {
                            Text("Withdraw", color = tokens.errorSoftInk, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { withdrawComplaintId = null }) {
                            Text("Cancel")
                        }
                    }
                )
            }
    }
}

@Composable
private fun ComplaintTabRow(
    selectedTab: ComplaintTab,
    onSelectTab: (ComplaintTab) -> Unit
) {
    val tokens = LocalHostelTokens.current
    Surface(
        shape = ShapePill,
        color = tokens.tonalWellFill.copy(alpha = 0.7f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                ComplaintTab.MY_COMPLAINTS to "My Complaints",
                ComplaintTab.PEER_FEED to "Hostel Feed"
            ).forEach { (tab, label) ->
                val isSelected = selectedTab == tab
                Surface(
                    shape = ShapePill,
                    color = if (isSelected) tokens.brandContainerActive else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 36.dp)
                        .clip(ShapePill)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onSelectTab(tab) }
                        )
                        .testTag("complaint_tab_${tab.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) tokens.onBrandContainerActive else tokens.subtitleInk
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ComplaintCard(
    complaint: ComplaintDTO,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    val view = LocalView.current
    val metaLine = remember(complaint.location, complaint.createdAt) {
        listOfNotNull(
            complaint.location?.takeIf { it.isNotBlank() },
            formatDate(complaint.createdAt)
        ).joinToString(" · ")
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                Haptics.clockTick(view)
                onClick()
            }
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("complaint_card_${complaint.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                val (typeIcon, typeBg, typeTint) = getComplaintTypeVisuals(complaint.type)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(ShapeInnerSlot)
                        .background(typeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = typeIcon,
                        contentDescription = null,
                        tint = typeTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = formatComplaintTypeName(complaint.type),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusBadge(status = complaint.status)
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "View details",
                    tint = tokens.subtitleInk.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Text(
            text = complaint.description,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
            color = tokens.bodyInk,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (metaLine.isNotBlank()) {
            Text(
                text = metaLine,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.subtitleInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComplaintDetailView(
    complaint: ComplaintDTO,
    isAdmin: Boolean,
    isOwner: Boolean,
    showReporterInfo: Boolean,
    isActionLoading: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onUpdateClick: () -> Unit,
    onResolveClick: () -> Unit,
    onWithdrawClick: () -> Unit,
    onStudentClick: (String) -> Unit
) {
    val tokens = LocalHostelTokens.current

    Scaffold(
        topBar = NavBackTopBar(
            title = formatComplaintTypeName(complaint.type),
            onNavBack = onBack
        ),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent,
        modifier = Modifier.fillMaxSize()
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(status = complaint.status)
                    Text(
                        text = formatDate(complaint.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.subtitleInk
                    )
                }

                if (!complaint.location.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = tokens.brandPrimary
                        )
                        Text(
                            text = complaint.location!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.brandPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (!complaint.resolvedAt.isNullOrBlank()) {
                    val formattedResolvedAt = remember(complaint.resolvedAt) { formatDate(complaint.resolvedAt!!) }
                    val resolvedLabel = if (complaint.status == "REJECTED") "Rejected" else "Resolved"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (complaint.status == "REJECTED") tokens.errorSoftInk else tokens.successInk
                        )
                        Text(
                            text = "$resolvedLabel · $formattedResolvedAt",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (complaint.status == "REJECTED") tokens.errorSoftInk else tokens.successInk,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                HorizontalDivider(color = tokens.dividerHairline)

                Text(
                    text = complaint.description,
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                    color = tokens.headingInk
                )

                if (showReporterInfo || complaint.assignedStaffName != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showReporterInfo) {
                            val displayId = remember(complaint.senderId) {
                                formatDisplayId(null, complaint.senderId)
                            }
                            Column(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(ShapeInnerSlot)
                                    .then(
                                        if (isAdmin) Modifier.clickable { onStudentClick(complaint.senderId) }
                                        else Modifier
                                    )
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Person,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = tokens.brandPrimary
                                    )
                                    Text(
                                        text = if (displayId.isNotBlank()) "${complaint.senderName} ($displayId)" else complaint.senderName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tokens.brandPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (complaint.senderDept != null && complaint.senderYear != null) {
                                    Text(
                                        text = "${complaint.senderDept} • Year ${complaint.senderYear}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.subtitleInk,
                                        modifier = Modifier.padding(start = 21.dp)
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        if (complaint.assignedStaffName != null) {
                            Surface(
                                shape = ShapePill,
                                color = tokens.tonalWellFill
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Build,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp),
                                        tint = tokens.brandPrimary
                                    )
                                    Text(
                                        text = complaint.assignedStaffName!!,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.headingInk,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                if (!complaint.adminRemarks.isNullOrBlank()) {
                    Surface(
                        color = tokens.tonalWellFill.copy(alpha = 0.65f),
                        shape = ShapeInnerSlot,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = null,
                                tint = tokens.brandPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Remarks",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.subtitleInk
                                )
                                Text(
                                    text = complaint.adminRemarks!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.headingInk
                                )
                            }
                        }
                    }
                }

                if (isAdmin) {
                    LoadingButton(
                        onClick = onUpdateClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        shape = ShapeInnerSlot,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.brandPrimary,
                            contentColor = tokens.onBrandPrimary
                        )
                    ) {
                        Text("Update Status", fontWeight = FontWeight.SemiBold)
                    }
                } else if (isOwner && (complaint.status == "PENDING" || complaint.status == "IN_PROGRESS")) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (complaint.status == "PENDING") {
                            Button(
                                onClick = onWithdrawClick,
                                enabled = !isActionLoading,
                                shape = ShapeInnerSlot,
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.errorSoftBg,
                                    contentColor = tokens.errorSoftInk
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 44.dp)
                            ) {
                                Text("Withdraw", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        LoadingButton(
                            onClick = onResolveClick,
                            loading = isActionLoading,
                            shape = ShapeInnerSlot,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.successInk,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.weight(1.3f)
                        ) {
                            Text("Mark Resolved", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatusBadge(status: String) {
    val tokens = LocalHostelTokens.current
    val (bgColor, textColor) = when (status) {
        "PENDING" -> tokens.warningBg to tokens.warningInk
        "IN_PROGRESS" -> tokens.brandContainerActive to tokens.onBrandContainerActive
        "RESOLVED" -> tokens.successBg to tokens.successInk
        "REJECTED" -> tokens.errorSoftBg to tokens.errorSoftInk
        else -> tokens.tonalWellFill to tokens.subtitleInk
    }

    Surface(
        shape = ShapePill,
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
private fun getComplaintTypeVisuals(type: ComplaintType): Triple<ImageVector, Color, Color> {
    val tokens = LocalHostelTokens.current
    return when (type) {
        ComplaintType.ELECTRIC -> Triple(Icons.Default.Bolt, tokens.committeeGoldBg, tokens.committeeGoldInk)
        ComplaintType.MISSING_ITEM -> Triple(Icons.Outlined.Search, tokens.errorSoftBg, tokens.errorSoftInk)
        ComplaintType.FLOOR -> Triple(Icons.Outlined.HomeWork, tokens.brandContainerActive, tokens.onBrandContainerActive)
        ComplaintType.GENERAL -> Triple(Icons.Outlined.Info, tokens.tonalWellFill, tokens.brandPrimary)
        else -> Triple(Icons.Outlined.Info, tokens.tonalWellFill, tokens.brandPrimary)
    }
}

private fun formatDate(isoString: String): String {
    return try {
        val slice = if (isoString.length >= 19) isoString.substring(0, 19) else isoString
        LocalDateTime.parse(slice, COMPLAINT_FORMAT_IN).format(COMPLAINT_FORMAT_OUT)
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
    val tokens = LocalHostelTokens.current
    val focusManager = LocalFocusManager.current
    var selectedType by rememberSaveable { mutableStateOf(ComplaintType.GENERAL) }
    var location by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "New Complaint",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = tokens.headingInk,
            modifier = Modifier.semantics { heading() }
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
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tokens.brandPrimary,
                    unfocusedBorderColor = tokens.cardBorder
                ),
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth(),
                shape = ShapeInnerSlot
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
            label = { Text("Location (optional)") },
            placeholder = { Text("e.g. Room 204, 1st Floor Restroom") },
            leadingIcon = { Icon(Icons.Outlined.LocationOn, contentDescription = null) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = tokens.brandPrimary,
                unfocusedBorderColor = tokens.cardBorder
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = ShapeInnerSlot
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
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = tokens.brandPrimary,
                unfocusedBorderColor = tokens.cardBorder
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            maxLines = 5,
            shape = ShapeInnerSlot
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onCancel,
                shape = ShapeInnerSlot,
                border = BorderStroke(1.dp, tokens.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancel", color = tokens.headingInk)
            }
            LoadingButton(
                onClick = { onSubmit(selectedType, location.takeIf { it.isNotBlank() }, description) },
                enabled = description.isNotBlank(),
                loading = isLoading,
                shape = ShapeInnerSlot,
                modifier = Modifier.weight(1.4f)
            ) {
                Text("Send complaint", fontWeight = FontWeight.SemiBold)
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
    val tokens = LocalHostelTokens.current
    val focusManager = LocalFocusManager.current
    var selectedStatus by rememberSaveable(complaint.id) { mutableStateOf(complaint.status) }
    var remarks by rememberSaveable(complaint.id) { mutableStateOf(complaint.adminRemarks ?: "") }
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "Update Complaint Status",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = tokens.headingInk,
            modifier = Modifier.semantics { heading() }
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
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tokens.brandPrimary,
                    unfocusedBorderColor = tokens.cardBorder
                ),
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth(),
                shape = ShapeInnerSlot
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                COMPLAINT_FILTERS.drop(1).forEach { status ->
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
            label = { Text("Remarks (optional)") },
            placeholder = { Text("Add any notes or resolution details for the student...") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = tokens.brandPrimary,
                unfocusedBorderColor = tokens.cardBorder
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            maxLines = 5,
            shape = ShapeInnerSlot
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onCancel,
                shape = ShapeInnerSlot,
                border = BorderStroke(1.dp, tokens.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Cancel", color = tokens.headingInk)
            }
            LoadingButton(
                onClick = { onSubmit(selectedStatus, remarks.takeIf { it.isNotBlank() }) },
                loading = isLoading,
                shape = ShapeInnerSlot,
                modifier = Modifier.weight(1.4f)
            ) {
                Text("Save status", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Preview(name = "Complaint Screen Light", showBackground = true, widthDp = 390, heightDp = 844)
@Preview(
    name = "Complaint Screen Dark",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ComplaintScreenPreview() {
    GCESHostelTheme(isFemale = false) {
        ComplaintScreenContent(
            uiState = ComplaintUiState.Success(
                complaints = listOf(
                    ComplaintDTO(
                        id = 1L,
                        senderId = "25CS501",
                        senderName = "Barath B",
                        senderDept = "CSE",
                        senderYear = 3,
                        type = ComplaintType.ELECTRIC,
                        description = "Ceiling fan in Room 204 is making loud rattling noise and running very slow since last night.",
                        location = "Room 204, Block B",
                        status = "PENDING",
                        assignedStaffId = null,
                        assignedStaffName = null,
                        createdAt = "2026-11-27T08:45:00",
                        resolvedAt = null,
                        adminRemarks = null
                    ),
                    ComplaintDTO(
                        id = 2L,
                        senderId = "25CS501",
                        senderName = "Barath B",
                        senderDept = "CSE",
                        senderYear = 3,
                        type = ComplaintType.FLOOR,
                        description = "Washroom tap near the east wing stairs is leaking continuously.",
                        location = "2nd Floor East",
                        status = "IN_PROGRESS",
                        assignedStaffId = "STF04",
                        assignedStaffName = "Ramesh (Plumber)",
                        adminRemarks = "Replacement washer ordered; technician scheduled for evening.",
                        createdAt = "2026-11-26T16:20:00",
                        resolvedAt = null
                    ),
                    ComplaintDTO(
                        id = 3L,
                        senderId = "25CS501",
                        senderName = "Barath B",
                        senderDept = "CSE",
                        senderYear = 3,
                        type = ComplaintType.GENERAL,
                        description = "Drinking water cooler filter indicator is blinking red on the ground floor.",
                        location = "Ground Floor Lobby",
                        status = "RESOLVED",
                        assignedStaffId = null,
                        assignedStaffName = null,
                        createdAt = "2026-11-24T10:10:00",
                        resolvedAt = "2026-11-25T11:30:00",
                        adminRemarks = null
                    )
                ),
                hasMore = false
            ),
            roleData = UserRoleData(
                userId = "25CS501",
                canPost = true,
                canView = true,
                receiveLevel = listOf(ComplaintType.FLOOR),
                sendLevel = ComplaintType.GENERAL,
                isAdminOrMaintenance = false,
                canViewPeerFeed = true
            ),
            isSubmitting = false,
            isUpdating = false,
            selectedTab = ComplaintTab.MY_COMPLAINTS,
            selectedTypeFilter = null,
            selectedFilter = "ALL",
            searchQuery = "",
            statusCounts = mapOf(
                "PENDING" to 2L,
                "IN_PROGRESS" to 1L,
                "RESOLVED" to 4L
            ),
            onNavigateBack = {}
        )
    }
}
