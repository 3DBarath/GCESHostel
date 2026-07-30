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


    val chipColor = when (currentRole) {
        AdminLevel.DEV_ADMIN -> MaterialTheme.colorScheme.error
        AdminLevel.HEAD -> MaterialTheme.colorScheme.tertiary
        AdminLevel.HEAD_DEPT -> MaterialTheme.colorScheme.primary
        AdminLevel.NORMAL -> MaterialTheme.colorScheme.secondary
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

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                val displayId = com.barath.gceshostel.ui.util.formatDisplayId(student.registerNumber, student.id)
                Text(
                    text = if (displayId.isNotBlank()) "$displayId • ${student.dept}" else student.dept,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }


            Box {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = chipColor.copy(alpha = 0.2f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, chipColor),
                    modifier = Modifier
                        .clickable(enabled = currentUserRole == AdminLevel.HEAD || currentUserRole == AdminLevel.DEV_ADMIN) {
                            if (currentUserRole == AdminLevel.HEAD || currentUserRole == AdminLevel.DEV_ADMIN) expanded = true
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentRole.displayName,
                            color = if (currentRole == AdminLevel.NONE) MaterialTheme.colorScheme.onSurface else chipColor,
                            fontWeight = fontWeight,
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (currentUserRole == AdminLevel.HEAD || currentUserRole == AdminLevel.DEV_ADMIN) {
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
                    val selectableRoles = if (currentUserRole == AdminLevel.DEV_ADMIN) {
                        AdminLevel.entries.filter { it != currentRole }
                    } else {
                        AdminLevel.entries.filter { it != currentRole && it != AdminLevel.HEAD && it != AdminLevel.DEV_ADMIN }
                    }
                    selectableRoles.forEach { role ->
                        DropdownMenuItem(
                                text = {
                                    Text(
                                        text = role.displayName,
                                        fontWeight = if (role == AdminLevel.HEAD) FontWeight.Bold else FontWeight.Normal,
                                        color = when (role) {
                                            AdminLevel.DEV_ADMIN -> MaterialTheme.colorScheme.error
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
