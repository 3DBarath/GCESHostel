package com.barath.common.dto

import kotlinx.serialization.Serializable

@Serializable
data class SyncStateDto(
    val lastSyncAt: String? = null,
    val lastSyncDirection: String? = null,
    val raw: Map<String, String>? = null
)

@Serializable
data class SyncRunResultDto(
    val startedAt: String? = null,
    val finishedAt: String? = null,
    val durationMs: Long = 0,
    val pulled: Int = 0,
    val pushed: Int = 0,
    val error: String? = null
)

@Serializable
data class SyncDashboardResponse(
    val enabled: Boolean = false,
    val syncEnabledFlag: Boolean = false,
    val localSyncState: SyncStateDto? = null,
    val cloudSyncState: SyncStateDto? = null,
    val inSync: Boolean? = null,
    val lagSeconds: Long? = null,
    val cloudReachable: Boolean = false,
    val startupDone: Boolean? = null,
    val startupFailed: Boolean? = null,
    val lastStartupResult: SyncRunResultDto? = null,
    val lastPeriodicResult: SyncRunResultDto? = null,
    val syncedTables: List<String> = emptyList(),
    val intervalMs: Long = 600000,
    val serverTime: String = ""
)
