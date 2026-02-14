package com.barath.gceshostel.ui.screen

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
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

    // Event Handling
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
                    onSelectAll = { viewModel.selectAll() },
                    onDelete = { viewModel.showBulkDeleteDialog(true) }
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
                    columns = GridCells.Adaptive(minSize = 300.dp), // Wide cards for contact style
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(uiState.students, key = { it.id }) { student ->
                        ContactStudentCard(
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
                            }
                        )
                    }

                    // Bottom padding for FAB or bottom nav
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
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

    // Dialogs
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
fun ContactStudentCard(
    student: ManagedStudentDTO,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val containerColor = if (isSelected)
        MaterialTheme.colorScheme.primaryContainer
    else
        MaterialTheme.colorScheme.surfaceContainerLow

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp) // Compact Contact Height
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Avatar / Selection Check
            Box(contentAlignment = Alignment.Center) {
                // Normal Avatar
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isSelected,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    InitialsAvatar(student.name, student.id, size = 40.dp)
                }

                // Checkmark when selected
                androidx.compose.animation.AnimatedVisibility(
                    visible = isSelected,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }

            // 2. Name & RegNo
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (student.isProfileComplete) student.name else "Student",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    // Admin Icon inline
                    if (student.adminLevel != "NONE" && student.adminLevel != null) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Default.VerifiedUser,
                            contentDescription = "Admin",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = student.id,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 3. Right Side Info (Class/Dept)
            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "${student.dept}-${student.year}",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                if (!student.isProfileComplete) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "New",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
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
    viewModel: ManageUsersViewModel // Pass ViewModel to handle new action
) {
    Column(
        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
    ) {
        TopAppBar(
            title = {
                if (isHead) {
                    // Custom pill switcher for Head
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
                    Icon(Icons.Default.ArrowBack, "Back")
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

        // Search Bar (Integrated)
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
    count: Int,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
    onDelete: () -> Unit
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
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, "Delete")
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
    // Random-ish pastel color based on first char code
    val colorIndex = displayChar.code % 5
    val bgColor = when (colorIndex) {
        0 -> Color(0xFFE1BEE7) // Purple
        1 -> Color(0xFFC5CAE9) // Indigo
        2 -> Color(0xFFB2DFDB) // Teal
        3 -> Color(0xFFFFCCBC) // Orange
        else -> Color(0xFFF0F4C3) // Lime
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
            val deptValidation = if (dept.isNotBlank()) InputValidator.validateDept(dept) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
            val isDeptError = dept.isNotBlank() && deptValidation is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid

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
                         val errorMsg = (deptValidation as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason ?: ""
                         Text(errorMsg, color = MaterialTheme.colorScheme.error)
                    }
                }
            )
            
            val yearValidation = if (year.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateYear(year) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
            val isYearError = year.isNotBlank() && yearValidation is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid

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
                         val errorMsg = (yearValidation as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason ?: ""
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
                        if (dept.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateDept(dept) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                    val yearValidation =
                        if (year.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateYear(year) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid

                    if (deptValidation is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid ||
                        yearValidation is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid
                    ) {
                        // Invalid, do nothing (Button should be disabled anyway)
                        return@Button
                    }

                    onApply(
                        if (dept.isBlank()) null else dept,
                        year.toIntOrNull()
                    )
                },
                modifier = Modifier.weight(1f),
                enabled = (dept.isBlank() || com.barath.gceshostel.ui.util.InputValidator.validateDept(dept) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid) &&
                        (year.isBlank() || com.barath.gceshostel.ui.util.InputValidator.validateYear(year) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid)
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
                OutlinedTextField(
                    value = fromYear,
                    onValueChange = { fromYear = it },
                    label = { Text("From Year") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = toYear,
                    onValueChange = { toYear = it },
                    label = { Text("To Year") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                if (isHead) {
                    OutlinedTextField(
                        value = dept,
                        onValueChange = { dept = it.uppercase() },
                        label = { Text("Dept (Optional)") },
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(fromYear.toIntOrNull() ?: 0, toYear.toIntOrNull() ?: 0, dept.ifBlank { null })
                },
                enabled = fromYear.isNotBlank() && toYear.isNotBlank()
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