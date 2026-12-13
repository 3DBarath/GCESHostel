package com.barath.gceshostel.ui.screen

import com.barath.gceshostel.domain.model.ExitInput
import com.barath.gceshostel.ui.components.EXIT_REASONS
import com.barath.gceshostel.ui.components.ExitDetailsFields
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.YearCountDTO
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.SectionTitle
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.viewmodel.PromotionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromotionScreen(
    onNavigateBack: () -> Unit,
    viewModel: PromotionViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var targetDept by rememberSaveable { mutableStateOf("") }
    var academicYear by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(targetDept) {
        viewModel.loadStudentCounts(targetDept.ifBlank { null })
    }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }
    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg)
    ) {
        HostelAmbientBackdrop(tokens = tokens)

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = NavBackTopBar(
                title = "Annual Promotion",
                onNavBack = {
                    if (!uiState.isLoading) onNavigateBack()
                }
            )
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .imePadding(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 12.dp,
                        end = 16.dp,
                        bottom = 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        StudentCountsCard(
                            counts = uiState.studentCounts,
                            total = uiState.totalStudentCount,
                            scope = uiState.countScope,
                            onRefresh = { viewModel.loadStudentCounts(targetDept.ifBlank { null }) }
                        )
                    }

                    item {
                        SectionTitle(title = "Operation Scope")
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = ShapeBentoTile,
                            color = tokens.cardSurface,
                            border = BorderStroke(1.dp, tokens.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(18.dp)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = targetDept,
                                    onValueChange = { targetDept = it.uppercase() },
                                    label = { Text("Department Filter") },
                                    placeholder = { Text("Leave empty for ALL") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("promotion_dept_filter_input"),
                                    shape = ShapeInnerSlot,
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = tokens.brandPrimary,
                                        unfocusedBorderColor = tokens.cardBorder,
                                        focusedLabelColor = tokens.brandPrimary,
                                        unfocusedLabelColor = tokens.subtitleInk,
                                        focusedTextColor = tokens.headingInk,
                                        unfocusedTextColor = tokens.headingInk,
                                        cursorColor = tokens.brandPrimary
                                    ),
                                    trailingIcon = {
                                        if (targetDept.isNotEmpty()) {
                                            IconButton(
                                                onClick = { targetDept = "" },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("promotion_dept_clear_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Clear,
                                                    contentDescription = "Clear department filter",
                                                    tint = tokens.subtitleInk
                                                )
                                            }
                                        }
                                    }
                                )
                                OutlinedTextField(
                                    value = academicYear,
                                    onValueChange = { academicYear = it.take(40) },
                                    label = { Text("New academic year (optional)") },
                                    placeholder = { Text("For example 2027-28") },
                                    supportingText = { Text("Names the new room period. Used only when promoting all departments.") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("promotion_academic_year_input"),
                                    shape = ShapeInnerSlot,
                                    singleLine = true,
                                    enabled = targetDept.isBlank(),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = tokens.brandPrimary,
                                        unfocusedBorderColor = tokens.cardBorder,
                                        focusedLabelColor = tokens.brandPrimary,
                                        unfocusedLabelColor = tokens.subtitleInk,
                                        focusedTextColor = tokens.headingInk,
                                        unfocusedTextColor = tokens.headingInk,
                                        cursorColor = tokens.brandPrimary
                                    )
                                )
                                Text(
                                    text = "Operations below will apply to: ${targetDept.ifBlank { "ALL Departments" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.subtitleInk
                                )
                            }
                        }
                    }

                    item {
                        SectionTitle(title = "Batch Actions")
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { viewModel.toggleCascadePromoteDialog(true) },
                                enabled = !uiState.isLoading,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 50.dp)
                                    .testTag("promotion_promote_all_button"),
                                shape = ShapePill,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.brandPrimary,
                                    contentColor = tokens.onBrandPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TrendingUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Promote All",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            OutlinedButton(
                                onClick = { viewModel.toggleDeleteFinalYearDialog(true) },
                                enabled = !uiState.isLoading,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 50.dp)
                                    .testTag("promotion_delete_year4_button"),
                                shape = ShapePill,
                                border = BorderStroke(1.dp, tokens.errorSoftInk.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = tokens.errorSoftInk
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Delete Year 4",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    item {
                        SectionTitle(title = "Individual Batch Promotion")
                    }

                    val batches = listOf(
                        PromotionBatch(1, 2, "1st Year", "2nd Year"),
                        PromotionBatch(2, 3, "2nd Year", "3rd Year"),
                        PromotionBatch(3, 4, "3rd Year", "4th Year")
                    )

                    items(batches, key = { it.fromYear }) { batch ->
                        val count = uiState.studentCounts.find { it.year == batch.fromYear }?.count ?: 0

                        PromotionCard(
                            batch = batch,
                            studentCount = count,
                            targetDept = targetDept,
                            isLoading = uiState.isLoading,
                            modifier = Modifier.animateItem(),
                            onPromote = {
                                viewModel.promoteYear(
                                    batch.fromYear,
                                    batch.toYear,
                                    targetDept.ifBlank { null }
                                )
                            }
                        )
                    }

                    item {
                        Spacer(Modifier.navigationBarsPadding())
                    }
                }
            }
        }

        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.headingInk.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.padding(32.dp),
                    shape = ShapeBentoTile,
                    color = tokens.cardSurface,
                    border = BorderStroke(1.dp, tokens.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(44.dp),
                            color = tokens.brandPrimary,
                            strokeWidth = 3.5.dp
                        )
                        Text(
                            text = "Processing...",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.headingInk
                        )
                    }
                }
            }
        }

        if (uiState.showDeleteFinalYearDialog) {
            DeleteConfirmationDialog(
                title = "Delete Final Year Students?",
                description = "This action will permanently delete all 4th year students in the current scope (${if (targetDept.isBlank()) "ALL" else targetDept}).\n\nThis cannot be undone.",
                confirmString = "DELETE YEAR 4",
                confirmButtonLabel = "Delete Year 4",
                onConfirm = { confirmation, lastDay ->
                    viewModel.deleteFinalYear(targetDept.ifBlank { null }, confirmation, lastDay)
                },
                onDismiss = { viewModel.toggleDeleteFinalYearDialog(false) },
                isLoading = uiState.isLoading,
                askGraduatesLastDay = true
            )
        }

        if (uiState.showCascadePromoteDialog) {
            DeleteConfirmationDialog(
                title = "Start New Academic Year?",
                description = "Cascade promotion (Promote All):\n\n" +
                    "1. Delete all 4th Year students\n" +
                    "2. Promote 3rd -> 4th Year\n" +
                    "3. Promote 2nd -> 3rd Year\n" +
                    "4. Promote 1st -> 2nd Year\n\n" +
                    "Scope: ${targetDept.ifBlank { "ALL" }}\n\n" +
                    (if (targetDept.isBlank()) "New academic year: ${academicYear.trim().ifBlank { "named by today's date" }}\n" +
                        "Every student of your hostel confirms their room number for the new year.\n\n"
                    else "The promoted students confirm their room number again.\n\n") +
                    "Type 'DELETE YEAR 4' to confirm (as Year 4 will be deleted).",
                confirmString = "DELETE YEAR 4",
                confirmButtonLabel = "Promote all batches",
                onConfirm = { confirmation, lastDay ->
                    viewModel.promoteCascade(targetDept.ifBlank { null }, confirmation, academicYear.trim().ifBlank { null }, lastDay)
                },
                askGraduatesLastDay = true,
                onDismiss = { viewModel.toggleCascadePromoteDialog(false) },
                isLoading = uiState.isLoading
            )
        }
    }
}

@Composable
fun StudentCountsCard(
    counts: List<YearCountDTO>,
    total: Int,
    scope: String,
    onRefresh: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeHeroCard,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(ShapeInnerSlot)
                            .background(tokens.brandContainerActive),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = tokens.onBrandContainerActive,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Student Overview",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = tokens.headingInk
                        )
                        Text(
                            text = scope.ifBlank { "Loading scope…" },
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.subtitleInk
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("promotion_refresh_counts_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(ShapeInnerSlot)
                            .background(tokens.tonalWellFill),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh student counts",
                            tint = tokens.brandPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (1..4).forEach { year ->
                    val count = counts.find { it.year == year }?.count ?: 0
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = ShapeInnerSlot,
                        color = tokens.tonalWellFill,
                        border = BorderStroke(1.dp, tokens.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.brandPrimary
                            )
                            Text(
                                text = "Year $year",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.subtitleInk
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = tokens.dividerHairline)
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total Students",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.subtitleInk
                )
                Surface(
                    shape = ShapePill,
                    color = tokens.brandContainerActive
                ) {
                    Text(
                        text = total.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.onBrandContainerActive,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PromotionCard(
    batch: PromotionBatch,
    studentCount: Int,
    targetDept: String,
    isLoading: Boolean,
    onPromote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${batch.label} → ${batch.nextLabel}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
                Text(
                    text = "$studentCount Students • ${targetDept.ifBlank { "All Departments" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = tokens.brandPrimary
                )
            }
            Spacer(Modifier.width(12.dp))
            LoadingButton(
                onClick = onPromote,
                enabled = studentCount > 0 && !isLoading,
                loading = isLoading,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("promotion_batch_${batch.fromYear}_button"),
                shape = ShapePill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.brandContainerActive,
                    contentColor = tokens.onBrandContainerActive
                )
            ) {
                Text(
                    text = "Promote",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeleteConfirmationDialog(
    title: String,
    description: String,
    confirmString: String,
    confirmButtonLabel: String = "Delete",
    onConfirm: (confirmation: String, lastDay: String?) -> Unit,
    onDismiss: () -> Unit,
    isLoading: Boolean,
    /** Asks for the graduates' last day in the hostel (recorded on their stays; billing uses it). */
    askGraduatesLastDay: Boolean = false
) {
    val tokens = LocalHostelTokens.current
    var text by rememberSaveable { mutableStateOf("") }
    var graduates by remember { mutableStateOf(ExitInput(reason = "GRADUATED")) }

    AlertDialog(
        containerColor = tokens.cardSurface,
        shape = ShapeBentoTile,
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = tokens.errorSoftInk,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = tokens.headingInk
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imeNestedScroll(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.bodyInk
                )
                if (askGraduatesLastDay) {
                    // Graduates leave for one reason; only the last day and a note are asked.
                    ExitDetailsFields(
                        value = graduates,
                        onChange = { graduates = it.copy(reason = "GRADUATED") },
                        reasons = EXIT_REASONS.filter { it.first == "GRADUATED" },
                        showNote = false
                    )
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Type '$confirmString' to confirm") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("promotion_confirm_phrase_input"),
                    shape = ShapeInnerSlot,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tokens.errorSoftInk,
                        unfocusedBorderColor = tokens.cardBorder,
                        focusedLabelColor = tokens.errorSoftInk,
                        unfocusedLabelColor = tokens.subtitleInk,
                        focusedTextColor = tokens.headingInk,
                        unfocusedTextColor = tokens.headingInk,
                        cursorColor = tokens.errorSoftInk
                    ),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            LoadingButton(
                onClick = { onConfirm(text, if (askGraduatesLastDay) graduates.lastDay else null) },
                enabled = text == confirmString,
                loading = isLoading,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("promotion_confirm_action_button"),
                shape = ShapePill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(confirmButtonLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Cancel", color = tokens.subtitleInk)
            }
        }
    )
}

data class PromotionBatch(
    val fromYear: Int,
    val toYear: Int,
    val label: String,
    val nextLabel: String
)
