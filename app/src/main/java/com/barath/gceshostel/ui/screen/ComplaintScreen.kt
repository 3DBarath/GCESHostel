package com.barath.gceshostel.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.ComplaintType
import com.barath.common.dto.ComplaintDTO
import com.barath.gceshostel.ui.components.ExpressiveCard
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.StudentDetailsDialog
import com.barath.gceshostel.ui.theme.Haptics
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.util.formatDisplayId
import com.barath.gceshostel.ui.viewmodel.ComplaintTab
import com.barath.gceshostel.ui.viewmodel.ComplaintUiState
import com.barath.gceshostel.ui.viewmodel.ComplaintViewModel
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val COMPLAINT_FILTERS = listOf("ALL", "PENDING", "IN_PROGRESS", "RESOLVED", "REJECTED")
private val COMPLAINT_FORMAT_IN = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
private val COMPLAINT_FORMAT_OUT = DateTimeFormatter.ofPattern("MMM dd, yyyy • HH:mm", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComplaintScreen(
    onNavigateBack: () -> Unit,
    viewModel: ComplaintViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val view = LocalView.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val roleData by viewModel.userRoleData.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val isUpdating by viewModel.isUpdating.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedTypeFilter by viewModel.selectedTypeFilter.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedStatusFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val statusCounts by viewModel.statusCounts.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showCreateSheet by rememberSaveable { mutableStateOf(false) }
    var updateComplaintId by rememberSaveable { mutableStateOf<Long?>(null) }
    var withdrawComplaintId by rememberSaveable { mutableStateOf<Long?>(null) }
    var viewStudentId by rememberSaveable { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        HostelAmbientBackdrop(tokens = tokens)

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
                                viewModel.selectTab(it)
                            }
                        )
                    }

                    if (statusCounts.isNotEmpty()) {
                        ComplaintSummaryRow(
                            statusCounts = statusCounts,
                            selectedStatus = selectedFilter,
                            onStatusClick = { status ->
                                Haptics.clockTick(view)
                                viewModel.selectStatusFilter(
                                    if (selectedFilter == status) "ALL" else status
                                )
                            }
                        )
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.updateSearchQuery(it) },
                        placeholder = { Text("Search description, location, or student...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = ShapePill,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = tokens.brandPrimary,
                            unfocusedBorderColor = tokens.cardBorder,
                            focusedContainerColor = tokens.cardSurface,
                            unfocusedContainerColor = tokens.cardSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp)
                            .testTag("complaint_search_input")
                    )

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = COMPLAINT_FILTERS,
                            key = { it },
                            contentType = { "complaint_filter" }
                        ) { filter ->
                            val isSelected = selectedFilter == filter
                            Surface(
                                shape = ShapePill,
                                color = if (isSelected) tokens.brandPrimary else tokens.cardSurface,
                                border = if (!isSelected) BorderStroke(1.dp, tokens.cardBorder) else null,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .clip(ShapePill)
                                    .selectable(
                                        selected = isSelected,
                                        role = Role.Tab,
                                        onClick = {
                                            Haptics.clockTick(view)
                                            viewModel.selectStatusFilter(filter)
                                        }
                                    )
                                    .testTag("complaint_filter_${filter.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = filter.replace("_", " "),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) tokens.onBrandPrimary else tokens.subtitleInk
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
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = availableTypes,
                                key = { it?.name ?: "ALL_TYPES" },
                                contentType = { "complaint_type_filter" }
                            ) { type ->
                                val isSelected = selectedTypeFilter == type
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        Haptics.clockTick(view)
                                        viewModel.selectTypeFilter(type)
                                    },
                                    label = {
                                        Text(
                                            text = if (type == null) "All Types" else formatComplaintTypeName(type),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    shape = ShapePill
                                )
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
                                        onClick = { viewModel.loadComplaints() },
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
                                val filteredComplaints = remember(state.complaints, searchQuery) {
                                    val q = searchQuery.trim()
                                    if (q.isEmpty()) {
                                        state.complaints
                                    } else {
                                        state.complaints.filter {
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
                                            border = BorderStroke(1.dp, tokens.cardBorder),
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
                                        onRefresh = { viewModel.loadComplaints() },
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        LazyColumn(
                                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            items(
                                                items = filteredComplaints,
                                                key = { it.id },
                                                contentType = { "complaint_card" }
                                            ) { complaint ->
                                                val isAdmin = roleData?.isAdminOrMaintenance == true
                                                val isOwner = complaint.senderId == roleData?.userId
                                                ComplaintCard(
                                                    complaint = complaint,
                                                    isAdmin = isAdmin,
                                                    isOwner = isOwner,
                                                    showReporterInfo = isAdmin || selectedTab == ComplaintTab.PEER_FEED,
                                                    isActionLoading = isUpdating,
                                                    modifier = Modifier.animateItem(),
                                                    onUpdateClick = {
                                                        updateComplaintId = complaint.id
                                                    },
                                                    onResolveClick = {
                                                        viewModel.resolveOwnComplaint(complaint.id) { _, msg ->
                                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                                        }
                                                    },
                                                    onWithdrawClick = {
                                                        withdrawComplaintId = complaint.id
                                                    },
                                                    onStudentClick = { studentId ->
                                                        viewStudentId = studentId
                                                    }
                                                )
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
                                                            onClick = { viewModel.loadMore() },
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
                                viewModel.submitComplaint(type, location, desc) { success, msg ->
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
                                    viewModel.updateComplaintStatus(cid, newStatus, remarks) { success, msg ->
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
                                viewModel.withdrawComplaint(cid) { _, msg ->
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
}

@Composable
private fun ComplaintTabRow(
    selectedTab: ComplaintTab,
    onSelectTab: (ComplaintTab) -> Unit
) {
    val tokens = LocalHostelTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(
            ComplaintTab.MY_COMPLAINTS to "My Complaints",
            ComplaintTab.PEER_FEED to "Hostel Feed"
        ).forEach { (tab, label) ->
            val isSelected = selectedTab == tab
            Surface(
                shape = ShapePill,
                color = if (isSelected) tokens.brandContainerActive else tokens.cardSurface,
                border = BorderStroke(1.dp, if (isSelected) tokens.brandPrimary else tokens.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 42.dp)
                    .clip(ShapePill)
                    .selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = { onSelectTab(tab) }
                    )
                    .testTag("complaint_tab_${tab.name.lowercase()}")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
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

@Composable
private fun ComplaintSummaryRow(
    statusCounts: Map<String, Long>,
    selectedStatus: String,
    onStatusClick: (String) -> Unit
) {
    val tokens = LocalHostelTokens.current
    val items = listOf(
        Triple("PENDING", "Pending", tokens.warningBg to tokens.warningInk),
        Triple("IN_PROGRESS", "In Progress", tokens.brandContainerActive to tokens.onBrandContainerActive),
        Triple("RESOLVED", "Resolved", tokens.successBg to tokens.successInk)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (status, label, colors) ->
            val (bg, ink) = colors
            val count = statusCounts[status] ?: 0L
            val isSelected = selectedStatus == status
            Surface(
                shape = ShapeInnerSlot,
                color = if (isSelected) bg else tokens.cardSurface,
                border = BorderStroke(1.dp, if (isSelected) ink.copy(alpha = 0.5f) else tokens.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .clip(ShapeInnerSlot)
                    .clickable { onStatusClick(status) }
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) ink else tokens.headingInk
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) ink else tokens.subtitleInk
                    )
                }
            }
        }
    }
}

@Composable
fun ComplaintCard(
    complaint: ComplaintDTO,
    isAdmin: Boolean,
    isOwner: Boolean = false,
    showReporterInfo: Boolean = isAdmin,
    isActionLoading: Boolean = false,
    onUpdateClick: () -> Unit,
    onResolveClick: () -> Unit = {},
    onWithdrawClick: () -> Unit = {},
    onStudentClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    val view = LocalView.current
    var expanded by rememberSaveable(complaint.id) { mutableStateOf(false) }

    ExpressiveCard(
        onClick = {
            Haptics.clockTick(view)
            expanded = !expanded
        },
        containerColor = tokens.cardSurface,
        shape = ShapeBentoTile,
        modifier = modifier.testTag("complaint_card_${complaint.id}")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        style = MaterialTheme.typography.titleMedium,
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
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = tokens.subtitleInk
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        Icons.Outlined.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = tokens.subtitleInk
                    )
                    val formattedCreatedAt = remember(complaint.createdAt) { formatDate(complaint.createdAt) }
                    Text(
                        text = formattedCreatedAt,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.subtitleInk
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
                            tint = tokens.brandPrimary
                        )
                        Text(
                            text = complaint.location!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.brandPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = tokens.dividerHairline)

                    Text(
                        text = complaint.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.bodyInk
                    )

                    if (!complaint.resolvedAt.isNullOrBlank()) {
                        val formattedResolvedAt = remember(complaint.resolvedAt) { formatDate(complaint.resolvedAt!!) }
                        val resolvedLabel = if (complaint.status == "REJECTED") "Rejected" else "Resolved"
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = if (complaint.status == "REJECTED") tokens.errorSoftInk else tokens.successInk
                            )
                            Text(
                                text = "$resolvedLabel • $formattedResolvedAt",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (complaint.status == "REJECTED") tokens.errorSoftInk else tokens.successInk,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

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
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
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
                                color = tokens.tonalWellFill,
                                border = BorderStroke(1.dp, tokens.cardBorder)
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

                    if (!complaint.adminRemarks.isNullOrBlank()) {
                        Surface(
                            color = tokens.tonalWellFill,
                            shape = ShapeInnerSlot,
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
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
                                .padding(top = 2.dp),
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
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (complaint.status == "PENDING") {
                                OutlinedButton(
                                    onClick = onWithdrawClick,
                                    enabled = !isActionLoading,
                                    shape = ShapeInnerSlot,
                                    border = BorderStroke(1.dp, tokens.errorSoftInk.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 44.dp)
                                ) {
                                    Text("Withdraw", color = tokens.errorSoftInk, fontWeight = FontWeight.SemiBold)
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
