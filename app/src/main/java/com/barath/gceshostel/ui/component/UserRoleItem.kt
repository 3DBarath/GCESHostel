package com.barath.gceshostel.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.barath.common.data.AdminLevel

@Composable
fun UserRoleItem(
    userId: String,
    userName: String,
    userRole: AdminLevel,
    currentUserRole: AdminLevel,
    isLoading: Boolean = false,
    onRoleChange: (AdminLevel) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf<AdminLevel?>(null) }


    val roleColor = when (userRole) {
        AdminLevel.DEV_ADMIN -> Color(0xFFFF4500)
        AdminLevel.HEAD -> Color(0xFFFFD700)
        AdminLevel.HEAD_DEPT -> MaterialTheme.colorScheme.primary
        AdminLevel.NORMAL -> MaterialTheme.colorScheme.secondary
        AdminLevel.NONE -> MaterialTheme.colorScheme.surfaceVariant
    }


    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(text = userName, style = MaterialTheme.typography.titleMedium)
                val displayId = com.barath.gceshostel.ui.util.formatDisplayId(null, userId)
                if (displayId.isNotBlank()) {
                    Text(text = "ID: $displayId", style = MaterialTheme.typography.bodySmall)
                }
            }

            Box {
                AssistChip(
                    onClick = {
                        if (currentUserRole == AdminLevel.HEAD || currentUserRole == AdminLevel.DEV_ADMIN) {
                            expanded = true
                        }
                    },
                    label = { Text("Role") },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(roleColor, CircleShape)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (currentUserRole == AdminLevel.HEAD || currentUserRole == AdminLevel.DEV_ADMIN) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent
                    )
                )

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    AdminLevel.values().forEach { level ->
                        DropdownMenuItem(
                            text = { Text(level.displayName) },
                            onClick = {
                                expanded = false
                                if (level != AdminLevel.HEAD) {
                                    showConfirmDialog = level
                                } else {

                                    showConfirmDialog = level
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showConfirmDialog != null) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            onDismissRequest = { showConfirmDialog = null },
            title = { Text("Confirm Role Change") },
            text = { Text("Are you sure you want to change ${userName}'s role to ${showConfirmDialog?.displayName}? This ensures administrative access.") },
            confirmButton = {
                com.barath.gceshostel.ui.components.LoadingButton(
                    onClick = {
                        onRoleChange(showConfirmDialog!!)
                        showConfirmDialog = null
                    },
                    loading = isLoading
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
