package com.barath.gceshostel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barath.common.dto.SyncDashboardResponse
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapePill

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
    val tokens = LocalHostelTokens.current
    var showHardConfirm by remember { mutableStateOf<String?>(null) }
    var showRepairConfirm by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder),
        shadowElevation = if (tokens.isDark) 2.dp else 4.dp
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(tokens.tonalWellFill, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Storage,
                            contentDescription = null,
                            tint = tokens.brandPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        "DB Sync Status",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isLoading,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Refresh sync status",
                            tint = tokens.brandPrimary,
                            modifier = if (isLoading) Modifier.rotate(0f) else Modifier
                        )
                    }
                    Button(
                        onClick = onTrigger,
                        enabled = !isTriggering && syncStatus?.enabled == true,
                        shape = ShapePill,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.brandPrimary,
                            contentColor = tokens.onBrandPrimary
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        if (isTriggering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = tokens.onBrandPrimary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Syncing", style = MaterialTheme.typography.labelMedium)
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Push Now", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (syncStatus == null) {
                if (isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = tokens.brandPrimary)
                    Text(
                        "Loading sync status...",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                } else {
                    Text(
                        "No sync data available — tap refresh",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                }
                return@Column
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val (chipBg, chipInk, chipText) = when {
                    !syncStatus.enabled -> Triple(tokens.lockedChipBg, tokens.lockedChipInk, "DISABLED")
                    syncStatus.startupFailed == true -> Triple(tokens.scoreCoralBg, tokens.scoreCoralInk, "FAILED")
                    syncStatus.inSync == true && (syncStatus.lagSeconds ?: 9999) < 600 ->
                        Triple(tokens.successBg, tokens.successInk, "IN SYNC")
                    syncStatus.cloudReachable && syncStatus.inSync == false ->
                        Triple(tokens.warningBg, tokens.warningInk, "DRIFT")
                    !syncStatus.cloudReachable -> Triple(tokens.scoreCoralBg, tokens.scoreCoralInk, "CLOUD UNREACHABLE")
                    else -> Triple(tokens.brandContainerActive, tokens.onBrandContainerActive, "PENDING")
                }
                Surface(color = chipBg, shape = ShapePill) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(8.dp).background(chipInk, CircleShape))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            chipText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = chipInk
                        )
                    }
                }
                if (syncStatus.enabled) {
                    Surface(color = tokens.tonalWellFill, shape = ShapePill) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Sync,
                                contentDescription = null,
                                tint = tokens.subtitleInk,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Every ${syncStatus.intervalMs / 60000} min",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.subtitleInk
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = tokens.dividerHairline)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SyncDetailRow("Local last sync", syncStatus.localSyncState?.lastSyncAt ?: "Unknown")
                SyncDetailRow("Cloud last sync", syncStatus.cloudSyncState?.lastSyncAt ?: "Unreachable")
                SyncDetailRow("Direction", syncStatus.localSyncState?.lastSyncDirection ?: "-")
                SyncDetailRow("Lag", syncStatus.lagSeconds?.let { "${it}s ago" } ?: "-")
                SyncDetailRow(
                    "Startup",
                    when {
                        syncStatus.startupDone == true -> "OK"
                        syncStatus.startupFailed == true -> "FAILED — manual trigger needed"
                        else -> "Pending"
                    }
                )
                syncStatus.lastPeriodicResult?.let { r ->
                    SyncDetailRow("Last push", "${r.pushed} rows in ${r.durationMs}ms${r.error?.let { " err:$it" } ?: ""}")
                }
                if (!syncStatus.enabled) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Error,
                            contentDescription = null,
                            tint = tokens.scoreCoralInk,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "SYNC_ENABLED=false on this node",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.scoreCoralInk
                        )
                    }
                }
            }

            if (syncStatus.enabled) {
                Text(
                    "Internal schedule: @Scheduled(fixedDelay=${syncStatus.intervalMs}ms) + startup recovery",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showRepairConfirm = true },
                        enabled = !isTriggering && syncStatus.enabled,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Repair", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { showHardConfirm = "push" },
                        enabled = !isTriggering && syncStatus.enabled,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.scoreCoralInk),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Hard Push", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { showHardConfirm = "pull" },
                        enabled = !isTriggering && syncStatus.enabled,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.scoreCoralInk),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Hard Pull", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Text(
                    "Repair fixes drift via upsert. Hard Push/Pull copies all tables safely with zero deletions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk
                )
            }
        }
    }

    if (showHardConfirm != null) {
        val dir = showHardConfirm!!
        AlertDialog(
            containerColor = tokens.cardSurface,
            onDismissRequest = { showHardConfirm = null },
            title = { Text("Hard $dir", color = tokens.headingInk) },
            text = {
                Text(
                    if (dir == "push") "All local records across all tables will be upserted into Cloud DB (additive only, zero deletions). Continue?"
                    else "All Cloud records across all tables will be upserted into Local DB (additive only, zero deletions). Continue?",
                    color = tokens.bodyInk
                )
            },
            confirmButton = {
                Button(
                    onClick = { onHardSync(dir); showHardConfirm = null },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary, contentColor = tokens.onBrandPrimary)
                ) { Text("Sync Now") }
            },
            dismissButton = { TextButton(onClick = { showHardConfirm = null }) { Text("Cancel") } }
        )
    }

    if (showRepairConfirm) {
        AlertDialog(
            containerColor = tokens.cardSurface,
            onDismissRequest = { showRepairConfirm = false },
            title = { Text("Run repair?", color = tokens.headingInk) },
            text = {
                Text(
                    "Scans all tables (count + max updated_at) and upserts drifted rows. Can take minutes and blocks periodic push. Continue?",
                    color = tokens.bodyInk
                )
            },
            confirmButton = {
                Button(
                    onClick = { onRepair(); showRepairConfirm = false },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary, contentColor = tokens.onBrandPrimary)
                ) { Text("Repair") }
            },
            dismissButton = { TextButton(onClick = { showRepairConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SyncDetailRow(label: String, value: String) {
    val tokens = LocalHostelTokens.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = tokens.subtitleInk, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, color = tokens.headingInk, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
