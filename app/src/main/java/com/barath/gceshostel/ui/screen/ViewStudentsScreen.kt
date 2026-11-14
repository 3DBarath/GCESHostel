package com.barath.gceshostel.ui.screen

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AdminLevel
import com.barath.common.dto.ManagedStudentDTO
import com.barath.gceshostel.ui.components.ExpressiveCard
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.PolygonLoader
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.util.formatDisplayId
import com.barath.gceshostel.ui.viewmodel.StudentDirectoryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewStudentsScreen(
    userId: String,
    onNavigateBack: () -> Unit,
    onNavigateToAdd: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: StudentDirectoryViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf<ManagedStudentDTO?>(null) }

    LaunchedEffect(userId) {
        viewModel.loadStudents()
    }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            onShowToast(it)
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            onShowToast(it)
            Log.d("Error", it)
            viewModel.clearMessages()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HostelAmbientBackdrop(tokens = tokens)

        Scaffold(
            topBar = NavBackTopBar(
                title = "View Students",
                onNavBack = onNavigateBack
            ),
            floatingActionButton = {
                val showAddOption = uiState.userRole == "DEV_ADMIN" || uiState.userRole == "STAFF"
                if (showAddOption) {
                    FloatingActionButton(
                        onClick = onNavigateToAdd,
                        containerColor = tokens.brandPrimary,
                        contentColor = tokens.onBrandPrimary,
                        shape = ShapeBentoTile,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .testTag("view_students_add_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Student")
                    }
                }
            },
            containerColor = Color.Transparent
        ) { padding ->
            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .imePadding(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (uiState.classInfo.isNotBlank()) {
                        Surface(
                            color = tokens.tonalWellFill,
                            shape = ShapePill,
                            border = BorderStroke(1.dp, tokens.cardBorder)
                        ) {
                            Text(
                                text = uiState.classInfo,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = tokens.brandPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    ExpressiveCard(
                        onClick = null,
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = tokens.cardSurface
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Filters (HEAD Only)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.brandPrimary
                                )
                                if (uiState.filterDept != null || uiState.filterYear != null) {
                                    TextButton(
                                        onClick = { viewModel.updateFilters(null, null) },
                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Text(
                                            "Clear Filters",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.scoreCoralInk
                                        )
                                    }
                                }
                            }

                            var filterDeptInput by remember { mutableStateOf("") }
                            var filterYearInput by remember { mutableStateOf("") }
                            val focusManager = LocalFocusManager.current

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = filterDeptInput,
                                    onValueChange = { filterDeptInput = it.uppercase() },
                                    label = { Text("Dept") },
                                    placeholder = { Text("CS") },
                                    shape = ShapeInnerSlot,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = tokens.brandPrimary,
                                        unfocusedBorderColor = tokens.cardBorder,
                                        focusedLabelColor = tokens.brandPrimary,
                                        unfocusedLabelColor = tokens.subtitleInk
                                    ),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    enabled = !uiState.isLoading,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) })
                                )
                                OutlinedTextField(
                                    value = filterYearInput,
                                    onValueChange = { filterYearInput = it },
                                    label = { Text("Year") },
                                    placeholder = { Text("1") },
                                    shape = ShapeInnerSlot,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = tokens.brandPrimary,
                                        unfocusedBorderColor = tokens.cardBorder,
                                        focusedLabelColor = tokens.brandPrimary,
                                        unfocusedLabelColor = tokens.subtitleInk
                                    ),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    enabled = !uiState.isLoading,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = {
                                        focusManager.clearFocus()
                                        val y = filterYearInput.toIntOrNull()
                                        val d = if (filterDeptInput.isBlank()) null else filterDeptInput
                                        viewModel.updateFilters(d, y)
                                    })
                                )
                                LoadingButton(
                                    onClick = {
                                        val y = filterYearInput.toIntOrNull()
                                        val d = if (filterDeptInput.isBlank()) null else filterDeptInput
                                        viewModel.updateFilters(d, y)
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 52.dp),
                                    shape = ShapeInnerSlot,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.brandPrimary,
                                        contentColor = tokens.onBrandPrimary
                                    ),
                                    enabled = !uiState.isLoading,
                                    loading = uiState.isLoading
                                ) {
                                    Text("Apply", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = uiState.filterVerified == null,
                            onClick = { viewModel.updateFilters(uiState.filterDept, uiState.filterYear, null) },
                            shape = ShapePill,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = tokens.cardSurface,
                                labelColor = tokens.bodyInk,
                                selectedContainerColor = tokens.brandContainerActive,
                                selectedLabelColor = tokens.onBrandContainerActive
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = uiState.filterVerified == null,
                                borderColor = tokens.cardBorder
                            ),
                            label = { Text("All", fontWeight = FontWeight.SemiBold) }
                        )
                        FilterChip(
                            selected = uiState.filterVerified == true,
                            onClick = { viewModel.updateFilters(uiState.filterDept, uiState.filterYear, true) },
                            shape = ShapePill,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = tokens.cardSurface,
                                labelColor = tokens.bodyInk,
                                selectedContainerColor = tokens.successBg,
                                selectedLabelColor = tokens.successInk
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = uiState.filterVerified == true,
                                borderColor = tokens.cardBorder
                            ),
                            label = { Text("Confirmed", fontWeight = FontWeight.SemiBold) }
                        )
                        FilterChip(
                            selected = uiState.filterVerified == false,
                            onClick = { viewModel.updateFilters(uiState.filterDept, uiState.filterYear, false) },
                            shape = ShapePill,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = tokens.cardSurface,
                                labelColor = tokens.bodyInk,
                                selectedContainerColor = tokens.scoreCoralBg,
                                selectedLabelColor = tokens.scoreCoralInk
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = uiState.filterVerified == false,
                                borderColor = tokens.cardBorder
                            ),
                            label = { Text("Pending", fontWeight = FontWeight.SemiBold) }
                        )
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
                    }

                    if (uiState.students.isEmpty() && !uiState.isLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(tokens.tonalWellFill),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.PersonOff,
                                        contentDescription = null,
                                        tint = tokens.brandPrimary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Text(
                                    "No students found. Use the + button to add students.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.subtitleInk
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 96.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            items(
                                items = uiState.students,
                                key = { it.id },
                                contentType = { "student_item" }
                            ) { student ->
                                val showDeleteOption = uiState.userRole == "DEV_ADMIN" || uiState.userRole == "STAFF"
                                StudentItem(
                                    student = student,
                                    onDelete = remember(student.id) { { showDeleteDialog = student } },
                                    enabled = !uiState.isLoading,
                                    showDeleteOption = showDeleteOption
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.canvasBg.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                PolygonLoader(color = tokens.brandPrimary)
            }
        }
    }

    showDeleteDialog?.let { targetStudent ->
        val displayIdentifier = formatDisplayId(targetStudent.registerNumber, targetStudent.id).ifBlank { targetStudent.name }
        AlertDialog(
            containerColor = tokens.cardSurface,
            shape = ShapeBentoTile,
            onDismissRequest = { showDeleteDialog = null },
            title = {
                Text(
                    "Remove Student",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
            },
            text = {
                Text(
                    "Are you sure you want to remove student $displayIdentifier? They will be logged out immediately.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.bodyInk
                )
            },
            confirmButton = {
                LoadingButton(
                    onClick = {
                        viewModel.removeStudent(targetStudent.id)
                        showDeleteDialog = null
                    },
                    loading = uiState.isLoading,
                    shape = ShapePill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.scoreCoralInk,
                        contentColor = tokens.onBrandPrimary
                    )
                ) {
                    Text("Remove", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = null }) {
                    Text("Cancel", color = tokens.subtitleInk)
                }
            }
        )
    }
}

@Composable
private fun StudentItem(
    student: ManagedStudentDTO,
    onDelete: () -> Unit,
    enabled: Boolean,
    showDeleteOption: Boolean = true
) {
    val tokens = LocalHostelTokens.current
    ExpressiveCard(
        onClick = null,
        modifier = Modifier.fillMaxWidth(),
        containerColor = tokens.cardSurface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ShapeInnerSlot)
                        .background(tokens.tonalWellFill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = tokens.brandPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val displayId = remember(student.registerNumber, student.id) {
                        formatDisplayId(student.registerNumber, student.id)
                    }
                    if (displayId.isNotBlank()) {
                        Text(
                            displayId,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.Bold,
                            color = tokens.headingInk
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (student.isProfileComplete) student.name else "(Pending Name)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (student.isProfileComplete) tokens.bodyInk else tokens.subtitleInk,
                            fontStyle = if (!student.isProfileComplete) FontStyle.Italic else FontStyle.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        val level = AdminLevel.fromString(student.adminLevel ?: "")
                        if (level != AdminLevel.NONE) {
                            val (bg, ink) = when (level) {
                                AdminLevel.HEAD, AdminLevel.DEV_ADMIN -> tokens.committeeGoldBg to tokens.committeeGoldInk
                                AdminLevel.HEAD_DEPT -> tokens.brandContainerActive to tokens.onBrandContainerActive
                                else -> tokens.tonalWellFill to tokens.brandPrimary
                            }
                            Surface(shape = ShapePill, color = bg) {
                                Text(
                                    text = level.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ink,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    if (student.attendance) {
                        val statusBg = if (student.isVerified) tokens.successBg else tokens.warningBg
                        val statusInk = if (student.isVerified) tokens.successInk else tokens.warningInk
                        Surface(shape = ShapePill, color = statusBg) {
                            Text(
                                text = if (student.isVerified) "Confirmed" else "Pending Verification",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusInk,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    } else {
                        Text(
                            "Off-duty",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.subtitleInk
                        )
                    }
                }
            }

            if (showDeleteOption) {
                IconButton(
                    onClick = onDelete,
                    enabled = enabled,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("view_students_delete_${student.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(tokens.scoreCoralBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete student",
                            tint = tokens.scoreCoralInk,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
