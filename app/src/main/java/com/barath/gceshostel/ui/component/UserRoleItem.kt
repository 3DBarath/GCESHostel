package com.barath.gceshostel.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.barath.common.data.AdminLevel
import com.barath.common.data.canChangeStudentRole
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.util.formatDisplayId

@Composable
fun UserRoleItem(
    userId: String,
    userName: String,
    userRole: AdminLevel,
    currentUserRole: AdminLevel,
    currentUserDept: String? = null,
    currentUserYear: Int? = null,
    currentUserGender: String? = null,
    targetDept: String? = null,
    targetYear: Int? = null,
    targetGender: String? = null,
    isLoading: Boolean = false,
    onRoleChange: (AdminLevel) -> Unit
) {
    val tokens = LocalHostelTokens.current
    var expanded by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf<AdminLevel?>(null) }

    val roleColor = when (userRole) {
        AdminLevel.DEV_ADMIN -> tokens.scoreCoralInk
        AdminLevel.HEAD -> tokens.committeeGoldInk
        AdminLevel.HEAD_DEPT -> tokens.brandPrimary
        AdminLevel.NORMAL -> tokens.successInk
        AdminLevel.NONE -> tokens.subtitleInk
    }

    val canEdit = AdminLevel.entries.any { role ->
        role != userRole && canChangeStudentRole(
            currentUserRole, currentUserDept, currentUserYear, currentUserGender,
            userRole, targetDept, targetYear, targetGender, role
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = userName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val displayId = formatDisplayId(null, userId)
                if (displayId.isNotBlank()) {
                    Text(
                        text = "ID: $displayId",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Box {
                AssistChip(
                    onClick = {
                        if (canEdit) {
                            expanded = true
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("role_chip_$userId"),
                    shape = ShapePill,
                    label = {
                        Text(
                            text = userRole.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.headingInk
                        )
                    },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(roleColor, CircleShape)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (canEdit) tokens.tonalWellFill else tokens.cardSurface
                    ),
                    border = BorderStroke(1.dp, tokens.cardBorder)
                )

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.background(tokens.cardSurface)
                ) {
                    AdminLevel.entries.filter { level ->
                        level != userRole && canChangeStudentRole(
                            currentUserRole, currentUserDept, currentUserYear, currentUserGender,
                            userRole, targetDept, targetYear, targetGender, level
                        )
                    }.forEach { level ->
                        DropdownMenuItem(
                            text = { Text(level.displayName, color = tokens.headingInk) },
                            onClick = {
                                expanded = false
                                showConfirmDialog = level
                            }
                        )
                    }
                }
            }
        }
    }

    if (showConfirmDialog != null) {
        AlertDialog(
            containerColor = tokens.cardSurface,
            shape = ShapeBentoTile,
            onDismissRequest = { showConfirmDialog = null },
            title = {
                Text(
                    text = "Confirm Role Change",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to change $userName's role to ${showConfirmDialog?.displayName}? This updates administrative access.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.bodyInk
                )
            },
            confirmButton = {
                LoadingButton(
                    onClick = {
                        showConfirmDialog?.let { onRoleChange(it) }
                        showConfirmDialog = null
                    },
                    loading = isLoading,
                    shape = ShapePill,
                    modifier = Modifier.height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.brandPrimary,
                        contentColor = tokens.onBrandPrimary
                    )
                ) {
                    Text("Confirm", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDialog = null },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Cancel", color = tokens.subtitleInk)
                }
            }
        )
    }
}
