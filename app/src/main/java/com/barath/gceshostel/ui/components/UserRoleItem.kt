package com.barath.gceshostel.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.barath.common.data.AdminLevel
import com.barath.common.dto.ManagedStudentDTO

@Composable
fun UserRoleItem(
    student: ManagedStudentDTO,
    currentUserRole: AdminLevel,
    onRoleChange: (AdminLevel) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val currentRole = try {
        AdminLevel.valueOf(student.adminLevel ?: "NONE")
    } catch (e: Exception) {
        AdminLevel.NONE
    }

    // Color Coding
    val chipColor = when (currentRole) {
        AdminLevel.HEAD -> MaterialTheme.colorScheme.tertiary // Gold-ish
        AdminLevel.HEAD_DEPT -> MaterialTheme.colorScheme.primary // Blue-ish
        AdminLevel.NORMAL -> MaterialTheme.colorScheme.secondary // Teal-ish
        AdminLevel.NONE -> MaterialTheme.colorScheme.surfaceVariant
    }

    val isHead = currentRole == AdminLevel.HEAD
    val fontWeight = if (isHead) FontWeight.Bold else FontWeight.Normal

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: User Info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${student.id} • ${student.dept}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Right: Role Chip with Dropdown
            Box {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = chipColor.copy(alpha = 0.2f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, chipColor),
                    modifier = Modifier
                        .clickable(enabled = currentUserRole == AdminLevel.HEAD) {
                            if (currentUserRole == AdminLevel.HEAD) expanded = true
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentRole.name,
                            color = if (currentRole == AdminLevel.NONE) MaterialTheme.colorScheme.onSurface else chipColor, // Better contrast for Gray
                            fontWeight = fontWeight,
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (currentUserRole == AdminLevel.HEAD) {
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Edit Role",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    AdminLevel.values().forEach { role ->
                        // Defensive UI: Filter options? 
                        // Prompt: "The UI must never show a 'Demote' option for a user who is already NONE"
                        // This implies if current is NONE, we shouldn't show "NONE" again? Or maybe logic "Demote" implies going down.
                        // Actually, if they are NONE, they can only be Promoted.
                        // If they are HEAD, they can be Demoted (but wait, Suicide prevention? UI shouldn't allow if self).
                        // Let's just show all distinct roles for now except maybe current?

                        if (role != currentRole) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = role.name,
                                        fontWeight = if (role == AdminLevel.HEAD) FontWeight.Bold else FontWeight.Normal,
                                        color = when (role) {
                                            AdminLevel.HEAD -> MaterialTheme.colorScheme.tertiary
                                            AdminLevel.HEAD_DEPT -> MaterialTheme.colorScheme.primary
                                            AdminLevel.NORMAL -> MaterialTheme.colorScheme.secondary
                                            AdminLevel.NONE -> MaterialTheme.colorScheme.onSurface
                                        }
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
}
