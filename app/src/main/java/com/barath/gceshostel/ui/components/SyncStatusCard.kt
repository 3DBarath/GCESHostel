package com.barath.gceshostel.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barath.common.dto.SyncDashboardResponse

@Composable
fun SyncStatusCard(
    syncStatus: SyncDashboardResponse?,
    isLoading: Boolean,
    isTriggering: Boolean,
    onRefresh: () -> Unit,
    onTrigger: () -> Unit,
    onRepair: () -> Unit = {},
    onHardSync: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showHardConfirm by remember { mutableStateOf<String?>(null) }
    var showRepairConfirm by remember { mutableStateOf(false) }
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("DB Sync Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = onRefresh, enabled = !isLoading) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Refresh sync status",
                            modifier = if (isLoading) Modifier.rotate(0f) else Modifier
                        )
                    }
                    Button(
                        onClick = onTrigger,
                        enabled = !isTriggering && syncStatus?.enabled == true,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        if (isTriggering) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("Syncing", fontSize = 12.sp)
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Push Now", fontSize = 12.sp)
                        }
                    }
                }
            }

            if (syncStatus == null) {
                if (isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text("Loading sync status...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text("No sync data - tap refresh", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                }
                return@Column
            }

            // Status chip row
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val (chipColor, chipText) = when {
                    !syncStatus.enabled -> MaterialTheme.colorScheme.outline to "DISABLED"
                    syncStatus.startupFailed == true -> MaterialTheme.colorScheme.error to "FAILED"
                    syncStatus.inSync == true && (syncStatus.lagSeconds ?: 9999) < 600 -> Color(0xFF2E7D32) to "IN SYNC"
                    syncStatus.cloudReachable && syncStatus.inSync == false -> Color(0xFFF57F17) to "DRIFT"
                    !syncStatus.cloudReachable -> MaterialTheme.colorScheme.error to "CLOUD UNREACHABLE"
                    else -> MaterialTheme.colorScheme.secondary to "PENDING"
                }
                Surface(color = chipColor.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(chipColor, CircleShape))
                        Spacer(Modifier.width(6.dp))
                        Text(chipText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, color = chipColor, fontSize = 10.sp)
                    }
                }
                if (syncStatus.enabled) {
                    AssistChip(
                        onClick = {},
                        label = { Text("Every ${syncStatus.intervalMs / 60000} min", fontSize = 10.sp) },
                        leadingIcon = { Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(12.dp)) }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

            // Details grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SyncDetailRow("Local last sync", syncStatus.localSyncState?.lastSyncAt ?: "unknown")
                SyncDetailRow("Cloud last sync", syncStatus.cloudSyncState?.lastSyncAt ?: "unreachable")
                SyncDetailRow("Direction", syncStatus.localSyncState?.lastSyncDirection ?: "-")
                SyncDetailRow("Lag", syncStatus.lagSeconds?.let { "${it}s ago" } ?: "-")
                SyncDetailRow("Startup", when {
                    syncStatus.startupDone == true -> "OK"
                    syncStatus.startupFailed == true -> "FAILED - manual trigger needed"
                    else -> "pending"
                })
                syncStatus.lastPeriodicResult?.let { r ->
                    SyncDetailRow("Last push", "${r.pushed} rows in ${r.durationMs}ms${r.error?.let { " err:$it" } ?: ""}")
                }
                if (!syncStatus.enabled) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SYNC_ENABLED=false on this node - check local server", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (syncStatus.enabled) {
                Text(
                    "Internal cron: IncrementalSyncService @Scheduled(fixedDelay=${syncStatus.intervalMs}ms) + startup recovery",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp
                )
            }

            // Repair + Hard sync (destructive) - DEV_ADMIN only, same guard as Push Now
            if (syncStatus.enabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showRepairConfirm = true },
                        enabled = !isTriggering && syncStatus.enabled,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Repair", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { showHardConfirm = "push" },
                        enabled = !isTriggering && syncStatus.enabled,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Hard Push", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { showHardConfirm = "pull" },
                        enabled = !isTriggering && syncStatus.enabled,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Hard Pull", fontSize = 12.sp)
                    }
                }
                Text(
                    "Repair = full upsert fix. Hard Push overwrites cloud with local, Hard Pull overwrites local with cloud (deletes propagate).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                    fontSize = 10.sp
                )
            }
        }
    }

    if (showHardConfirm != null) {
        val dir = showHardConfirm!!
        AlertDialog(
            onDismissRequest = { showHardConfirm = null },
            title = { Text("Hard $dir? Destructive") },
            text = {
                Text(
                    if (dir == "push") "Cloud DB will be overwritten to exactly mirror local (extra cloud rows deleted). Continue?"
                    else "Local DB will be overwritten to exactly mirror cloud (extra local rows deleted). Continue?"
                )
            },
            confirmButton = {
                Button(
                    onClick = { onHardSync(dir); showHardConfirm = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Overwrite") }
            },
            dismissButton = { TextButton(onClick = { showHardConfirm = null }) { Text("Cancel") } }
        )
    }

    if (showRepairConfirm) {
        AlertDialog(
            onDismissRequest = { showRepairConfirm = false },
            title = { Text("Run repair?") },
            text = { Text("Scans all tables (count + max updated_at) and upserts drifted rows. Can take minutes and blocks periodic push. Continue?") },
            confirmButton = {
                Button(onClick = { onRepair(); showRepairConfirm = false }) { Text("Repair") }
            },
            dismissButton = { TextButton(onClick = { showRepairConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SyncDetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
        Text(value, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
