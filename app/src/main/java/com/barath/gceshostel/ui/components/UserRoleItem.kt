package com.barath.gceshostel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.barath.common.data.AdminLevel
import com.barath.common.data.canChangeStudentRole
import com.barath.common.dto.ManagedStudentDTO
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.util.formatDisplayId

@Composable
fun UserRoleItem(
    student: ManagedStudentDTO,
    currentUserRole: AdminLevel,
    currentUserDept: String? = null,
    currentUserYear: Int? = null,
    currentUserGender: String? = null,
    onRoleChange: (AdminLevel) -> Unit
) {
    val tokens = LocalHostelTokens.current
    var expanded by remember { mutableStateOf(false) }
    val currentRole = try {
        AdminLevel.valueOf(student.adminLevel ?: "NONE")
    } catch (_: Exception) {
        AdminLevel.NONE
    }

    val (chipBg, chipFg) = when (currentRole) {
        AdminLevel.DEV_ADMIN -> tokens.errorSoftBg to tokens.errorSoftInk
        AdminLevel.HEAD -> tokens.committeeGoldBg to tokens.committeeGoldInk
        AdminLevel.HEAD_DEPT -> tokens.brandContainerActive to tokens.onBrandContainerActive
        AdminLevel.NORMAL -> tokens.successBg to tokens.successInk
        AdminLevel.NONE -> tokens.lockedChipBg to tokens.lockedChipInk
    }

    val canEdit = AdminLevel.entries.any { role ->
        role != currentRole && canChangeStudentRole(
            currentUserRole, currentUserDept, currentUserYear, currentUserGender,
            currentRole, student.dept, student.year, student.gender, role
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = student.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val displayId = formatDisplayId(student.registerNumber, student.id)
                Text(
                    text = if (displayId.isNotBlank()) "$displayId • ${student.dept}" else student.dept,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(12.dp))

            Box {
                Surface(
                    shape = ShapePill,
                    color = chipBg,
                    border = BorderStroke(1.dp, chipFg.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .clip(ShapePill)
                        .minimumInteractiveComponentSize()
                        .testTag("user_role_selector_${student.id}")
                        .clickable(enabled = canEdit) { expanded = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentRole.displayName,
                            color = chipFg,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (canEdit) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = "Edit role for ${student.name}",
                                tint = chipFg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.background(tokens.cardSurface)
                ) {
                    val selectableRoles = AdminLevel.entries.filter { role ->
                        role != currentRole && canChangeStudentRole(
                            currentUserRole, currentUserDept, currentUserYear, currentUserGender,
                            currentRole, student.dept, student.year, student.gender, role
                        )
                    }
                    selectableRoles.forEach { role ->
                        val roleFg = when (role) {
                            AdminLevel.DEV_ADMIN -> tokens.errorSoftInk
                            AdminLevel.HEAD -> tokens.committeeGoldInk
                            AdminLevel.HEAD_DEPT -> tokens.brandPrimary
                            AdminLevel.NORMAL -> tokens.successInk
                            AdminLevel.NONE -> tokens.headingInk
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = role.displayName,
                                    fontWeight = if (role == AdminLevel.HEAD) FontWeight.Bold else FontWeight.Medium,
                                    color = roleFg
                                )
                            },
                            onClick = {
                                onRoleChange(role)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}
