package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.barath.common.data.AdminLevel
import com.barath.common.dto.ManagedStudentDTO
import com.barath.gceshostel.ui.components.BulkDisableClassDialog
import com.barath.gceshostel.ui.components.ExpressiveCard
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.util.formatDisplayId
import com.barath.gceshostel.ui.viewmodel.StudentDirectoryUiState
import com.barath.gceshostel.ui.viewmodel.StudentDirectoryViewModel
import com.barath.gceshostel.ui.viewmodel.ViewScope

@Composable
fun StudentsTab(
    userId: String,
    uiState: StudentDirectoryUiState,
    viewModel: StudentDirectoryViewModel,
    isHead: Boolean,
    onEditStudent: (String) -> Unit
) {
    val tokens = LocalHostelTokens.current
    var deptInput by remember { mutableStateOf("") }
    var yearInput by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExpressiveCard(
                onClick = null,
                modifier = Modifier.fillMaxWidth(),
                containerColor = tokens.cardSurface
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = deptInput,
                            onValueChange = { deptInput = it.uppercase() },
                            label = { Text("Dept") },
                            shape = ShapeInnerSlot,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = tokens.brandPrimary,
                                unfocusedBorderColor = tokens.cardBorder,
                                focusedLabelColor = tokens.brandPrimary,
                                unfocusedLabelColor = tokens.subtitleInk
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("students_tab_dept_input"),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = yearInput,
                            onValueChange = { yearInput = it },
                            label = { Text("Year") },
                            shape = ShapeInnerSlot,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = tokens.brandPrimary,
                                unfocusedBorderColor = tokens.cardBorder,
                                focusedLabelColor = tokens.brandPrimary,
                                unfocusedLabelColor = tokens.subtitleInk
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("students_tab_year_input"),
                            singleLine = true
                        )
                        LoadingButton(
                            onClick = {
                                viewModel.updateFilters(
                                    if (deptInput.isBlank()) null else deptInput,
                                    yearInput.toIntOrNull()
                                )
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("students_tab_apply_filter"),
                            shape = ShapeInnerSlot,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.brandPrimary,
                                contentColor = tokens.onBrandPrimary
                            ),
                            loading = uiState.isLoading
                        ) {
                            Text("Apply", fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = { viewModel.onSearchQueryChanged(it) },
                        label = { Text("Search RegNo or Name") },
                        shape = ShapePill,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = tokens.brandPrimary,
                            unfocusedBorderColor = tokens.cardBorder,
                            focusedLabelColor = tokens.brandPrimary,
                            unfocusedLabelColor = tokens.subtitleInk
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("students_tab_search_input"),
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = tokens.brandPrimary)
                        },
                        singleLine = true
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Students (${uiState.students.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
                if (isHead) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (uiState.viewScope == ViewScope.GLOBAL) "My Hostel" else "My Class",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = tokens.brandPrimary
                        )
                        Switch(
                            checked = uiState.viewScope == ViewScope.GLOBAL,
                            onCheckedChange = { isGlobal ->
                                viewModel.setScope(if (isGlobal) ViewScope.GLOBAL else ViewScope.MY_CLASS)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = tokens.onBrandPrimary,
                                checkedTrackColor = tokens.brandPrimary
                            ),
                            modifier = Modifier.testTag("students_tab_scope_switch")
                        )
                    }
                }

                if (uiState.students.isNotEmpty() && isHead) {
                    TextButton(
                        onClick = {
                            if (uiState.isSelectionMode) {
                                viewModel.clearSelection()
                            } else {
                                viewModel.selectAll()
                            }
                        },
                        modifier = Modifier.testTag("students_tab_select_all_button")
                    ) {
                        Text(
                            if (uiState.isSelectionMode) "Clear" else "Select All",
                            fontWeight = FontWeight.Bold,
                            color = tokens.brandPrimary
                        )
                    }
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 96.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(
                    items = uiState.students,
                    key = { it.id },
                    contentType = { "student_checkbox_item" }
                ) { student ->
                    StudentItemWithCheckbox(
                        student = student,
                        isSelected = uiState.selectedStudents.contains(student.id),
                        onToggleSelection = {
                            if (isHead) viewModel.toggleStudentSelection(student.id)
                        },
                        onEdit = if (isHead) {
                            { onEditStudent(student.id) }
                        } else null
                    )
                }
            }
        }

        val showDeleteOption = uiState.userRole == "DEV_ADMIN" || uiState.userRole == "STAFF"
        if (uiState.isSelectionMode && uiState.selectedStudents.isNotEmpty() && isHead && showDeleteOption) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp),
                shape = ShapeBentoTile,
                color = tokens.cardSurface,
                border = BorderStroke(1.dp, tokens.cardBorder),
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${uiState.selectedStudents.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk
                    )
                    LoadingButton(
                        onClick = { viewModel.deleteSelected() },
                        loading = uiState.isLoading,
                        shape = ShapePill,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.scoreCoralInk,
                            contentColor = tokens.onBrandPrimary
                        ),
                        modifier = Modifier.testTag("students_tab_delete_selected_button")
                    ) {
                        Icon(Icons.Default.Delete, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete Selected", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (uiState.showBulkDisableClassDialog) {
            BulkDisableClassDialog(
                initialDept = uiState.filterDept,
                initialYear = uiState.filterYear,
                isLoading = uiState.isLoading,
                onDismiss = { viewModel.showBulkDisableClassDialog(false) },
                onConfirm = { dept, year, enabled, option, date, reason ->
                    viewModel.disableClass(dept, year, enabled, option, date, reason)
                    viewModel.showBulkDisableClassDialog(false)
                }
            )
        }
    }
}

@Composable
private fun StudentItemWithCheckbox(
    student: ManagedStudentDTO,
    isSelected: Boolean,
    onToggleSelection: () -> Unit,
    onEdit: (() -> Unit)? = null
) {
    val tokens = LocalHostelTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeBentoTile,
        color = if (isSelected) tokens.brandContainerActive else tokens.cardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) tokens.brandPrimary.copy(alpha = 0.55f) else tokens.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelection() },
                colors = CheckboxDefaults.colors(
                    checkedColor = tokens.brandPrimary,
                    checkmarkColor = tokens.onBrandPrimary
                )
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    student.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) tokens.onBrandContainerActive else tokens.headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val displayId = remember(student.registerNumber, student.id) {
                    formatDisplayId(student.registerNumber, student.id)
                }
                if (displayId.isNotBlank()) {
                    Text(
                        displayId,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = tokens.subtitleInk
                    )
                }
                Text(
                    "${student.dept} · Year ${student.year}",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.subtitleInk
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val level = AdminLevel.fromString(student.adminLevel ?: "")
                if (level != AdminLevel.NONE) {
                    val (badgeBg, badgeInk) = when (level) {
                        AdminLevel.HEAD, AdminLevel.DEV_ADMIN -> tokens.committeeGoldBg to tokens.committeeGoldInk
                        AdminLevel.HEAD_DEPT -> tokens.brandContainerActive to tokens.onBrandContainerActive
                        else -> tokens.tonalWellFill to tokens.brandPrimary
                    }
                    Surface(shape = ShapePill, color = badgeBg) {
                        Text(
                            text = level.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (!student.isProfileComplete) {
                    Surface(shape = ShapePill, color = tokens.scoreCoralBg) {
                        Text(
                            "Incomplete",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.scoreCoralInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                if (onEdit != null) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("students_tab_edit_${student.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(tokens.tonalWellFill),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit student",
                                tint = tokens.brandPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
