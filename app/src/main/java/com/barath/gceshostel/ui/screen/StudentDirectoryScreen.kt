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
import com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel
import com.barath.gceshostel.ui.viewmodel.ViewScope
import kotlinx.coroutines.launch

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
    val selectedCount = uiState.selectedStudents.size

    val sheetState = rememberModalBottomSheetState()
    var showFilterSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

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
                    onBack = onNavigateBack,
                    searchQuery = uiState.searchQuery,
                    onSearchChange = { viewModel.onSearchQueryChanged(it) },
                    isHead = isHead,
                    viewScope = uiState.viewScope,
                    onScopeChange = { viewModel.setScope(it) },
                    onFilterClick = { showFilterSheet = true },
                    hasActiveFilters = uiState.filterDept != null || uiState.filterYear != null,
                    viewModel = viewModel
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
            } else if (uiState.students.isEmpty()) {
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

    // Filter Sheet
    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState
        ) {
            FilterSheetContent(
                currentDept = uiState.filterDept,
                currentYear = uiState.filterYear,
                onApply = { dept, year ->
                    viewModel.loadStudents(filterDept = dept, filterYear = year)
                    scope.launch { sheetState.hide() }.invokeOnCompletion { showFilterSheet = false }
                },
                onClear = {
                    viewModel.loadStudents(null, null)
                    scope.launch { sheetState.hide() }.invokeOnCompletion { showFilterSheet = false }
                },
                isHead = isHead
            )
        }
    }

    if (uiState.showPromoteDialog) {
        PromoteYearDialog(
            onDismiss = { viewModel.showPromoteDialog(false) },
            onConfirm = { from, to, dept -> viewModel.promoteYear(from, to, dept) },
            isHead = isHead
        )
    }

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

                // 3. Quick Action
                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Edit",
                        tint = MaterialTheme.colorScheme.primary
                    )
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
    viewModel: ManageUsersViewModel
) {
    Column(
        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
    ) {
        TopAppBar(
            title = {
                if (isHead) {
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
                } else {
                    Text("Student Directory", style = MaterialTheme.typography.titleMedium)
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
            },
            actions = {
                if (isHead) {
                    IconButton(onClick = { viewModel.showBulkDisableClassDialog(true) }) {
                        Icon(Icons.Default.Block, "Bulk Disable")
                    }
                }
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
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search name or register number") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                { IconButton(onClick = { onSearchChange("") }) { Icon(Icons.Default.Close, null) } }
            } else null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 0.dp)
                .padding(bottom = 12.dp),
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent
            ),
            singleLine = true
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically // <-- Added for the divider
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
private fun PromoteYearDialog(
    onDismiss: () -> Unit,
    onConfirm: (Int, Int, String?) -> Unit,
    isHead: Boolean
) {
    var fromYear by remember { mutableStateOf("") }
    var toYear by remember { mutableStateOf("") }
    var dept by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Promote Students") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val fromYearValidation =
                    if (fromYear.isNotBlank()) InputValidator.validateYear(fromYear) else InputValidator.ValidationResult.Valid
                val isFromYearError =
                    fromYear.isNotBlank() && fromYearValidation is InputValidator.ValidationResult.Invalid

                OutlinedTextField(
                    value = fromYear,
                    onValueChange = { if (it.all { c -> c.isDigit() }) fromYear = it },
                    label = { Text("From Year") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = isFromYearError,
                    supportingText = {
                        if (isFromYearError) {
                            Text(
                                (fromYearValidation as InputValidator.ValidationResult.Invalid).reason,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                )

                val toYearValidation =
                    if (toYear.isNotBlank()) InputValidator.validateYear(toYear) else InputValidator.ValidationResult.Valid
                val isToYearError =
                    toYear.isNotBlank() && toYearValidation is InputValidator.ValidationResult.Invalid

                OutlinedTextField(
                    value = toYear,
                    onValueChange = { if (it.all { c -> c.isDigit() }) toYear = it },
                    label = { Text("To Year") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = isToYearError,
                    supportingText = {
                        if (isToYearError) {
                            Text(
                                (toYearValidation as InputValidator.ValidationResult.Invalid).reason,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                )

                if (isHead) {
                    val deptValidation =
                        if (dept.isNotBlank()) InputValidator.validateDept(dept) else InputValidator.ValidationResult.Valid
                    val isDeptError =
                        dept.isNotBlank() && deptValidation is InputValidator.ValidationResult.Invalid

                    OutlinedTextField(
                        value = dept,
                        onValueChange = { dept = it.uppercase() },
                        label = { Text("Dept (Optional)") },
                        singleLine = true,
                        isError = isDeptError,
                        supportingText = {
                            if (isDeptError) {
                                Text(
                                    (deptValidation as InputValidator.ValidationResult.Invalid).reason,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {
            val isFormValid = fromYear.isNotBlank() &&
                    toYear.isNotBlank() &&
                    InputValidator.validateYear(fromYear) is InputValidator.ValidationResult.Valid &&
                    InputValidator.validateYear(toYear) is InputValidator.ValidationResult.Valid &&
                    (dept.isBlank() || InputValidator.validateDept(dept) is InputValidator.ValidationResult.Valid)

            Button(
                onClick = {
                    onConfirm(fromYear.toIntOrNull() ?: 0, toYear.toIntOrNull() ?: 0, dept.ifBlank { null })
                },
                enabled = isFormValid
            ) {
                Text("Promote")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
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