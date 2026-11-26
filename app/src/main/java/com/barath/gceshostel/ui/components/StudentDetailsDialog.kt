package com.barath.gceshostel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.viewmodel.StudentDetailViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDetailsDialog(
    studentId: String,
    onDismiss: () -> Unit,
    viewModel: StudentDetailViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val student = uiState.selectedStudent

    LaunchedEffect(studentId) {
        viewModel.loadStudentDetails(studentId)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = ShapeHeroCard,
            color = tokens.cardSurface,
            border = BorderStroke(1.dp, tokens.cardBorder),
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Student Profile",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.brandPrimary
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = tokens.subtitleInk)
                    }
                }

                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = tokens.brandPrimary)
                    }
                } else if (uiState.error != null) {
                    Text(
                        text = uiState.error ?: "Couldn't load student profile. Close and try again.",
                        color = tokens.errorSoftInk,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else if (student != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = student.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.headingInk,
                            textAlign = TextAlign.Center
                        )
                        val displayId = com.barath.gceshostel.ui.util.formatDisplayId(student.registerNumber, student.id)
                        if (displayId.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = displayId,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.subtitleInk
                            )
                        }
                    }

                    Surface(
                        shape = ShapeInnerSlot,
                        color = tokens.tonalWellFill,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = "DEPT", style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
                                Spacer(Modifier.height(2.dp))
                                Text(text = student.dept, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = tokens.headingInk)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = "YEAR", style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
                                Spacer(Modifier.height(2.dp))
                                Text(text = "${student.year}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = tokens.headingInk)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = "GENDER", style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
                                Spacer(Modifier.height(2.dp))
                                Text(text = student.gender, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = tokens.headingInk)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hostel Presence",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = tokens.bodyInk
                        )
                        Surface(
                            shape = ShapePill,
                            color = if (student.attendance) tokens.successBg else tokens.errorSoftBg,
                            contentColor = if (student.attendance) tokens.successInk else tokens.errorSoftInk
                        ) {
                            Text(
                                text = if (student.attendance) "PRESENT" else "ABSENT",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Account Status",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = tokens.bodyInk
                        )
                        Surface(
                            shape = ShapePill,
                            color = if (student.isEnabled) tokens.brandContainerActive else tokens.errorSoftBg,
                            contentColor = if (student.isEnabled) tokens.onBrandContainerActive else tokens.errorSoftInk
                        ) {
                            Text(
                                text = if (student.isEnabled) "Active" else "Disabled",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    if (!student.isEnabled) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = tokens.errorSoftBg,
                                    shape = ShapeInnerSlot
                                )
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Disable Details",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.errorSoftInk
                            )
                            if (!student.disableReason.isNullOrBlank()) {
                                Text(
                                    text = "Reason: ${student.disableReason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.errorSoftInk
                                )
                            }
                            if (!student.disabledUntil.isNullOrBlank()) {
                                Text(
                                    text = "Until: ${student.disabledUntil?.take(10)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.errorSoftInk
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = tokens.dividerHairline)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Weekly Meals",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = tokens.bodyInk
                        )
                        Text(
                            text = "${student.weeklyFoodCount} meals",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = tokens.brandPrimary
                        )
                    }
                } else {
                    Text(
                        text = "No details found for the requested student",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.subtitleInk,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = ShapePill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.brandPrimary,
                        contentColor = tokens.onBrandPrimary
                    )
                ) {
                    Text("Dismiss", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
