package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.dto.MonitorResponse
import com.barath.common.dto.SyncDashboardResponse
import com.barath.common.dto.SyncRunResultDto
import com.barath.common.dto.SystemStatusResponse
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class DeveloperConsoleUiState {
    object Idle : DeveloperConsoleUiState()
    object Loading : DeveloperConsoleUiState()
    data class Success(val message: String) : DeveloperConsoleUiState()
    data class Error(val message: String) : DeveloperConsoleUiState()
}

@HiltViewModel
class DeveloperConsoleViewModel @Inject constructor(
    private val adminRepository: com.barath.gceshostel.domain.repository.AdminRepository,
    private val developerRepository: com.barath.gceshostel.domain.repository.DeveloperRepository,
    private val serverRegistry: com.barath.gceshostel.data.cloud.ServerRegistry,
    private val sessionManager: com.barath.gceshostel.data.local.SessionManager,
    private val healthCheckUseCase: com.barath.gceshostel.domain.usecase.developer.ServerHealthCheckUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow<DeveloperConsoleUiState>(DeveloperConsoleUiState.Idle)
    val uiState: StateFlow<DeveloperConsoleUiState> = _uiState

    // Server Environment Management
    val allServers: List<String> = serverRegistry.allUrls
    
    private val _manualServerUrl = MutableStateFlow<String?>(null)
    val manualServerUrl: StateFlow<String?> = _manualServerUrl

    private val _disabledServers = MutableStateFlow<Set<String>>(emptySet())
    val disabledServers: StateFlow<Set<String>> = _disabledServers

    private val _serverHealthMap = MutableStateFlow<Map<String, com.barath.gceshostel.domain.usecase.developer.ServerHealthStatus>>(emptyMap())
    val serverHealthMap: StateFlow<Map<String, com.barath.gceshostel.domain.usecase.developer.ServerHealthStatus>> = _serverHealthMap

    private val _isCheckingHealth = MutableStateFlow(false)
    val isCheckingHealth: StateFlow<Boolean> = _isCheckingHealth

    // Monitoring State
    private val _monitorResponse = MutableStateFlow<MonitorResponse?>(null)
    val monitorResponse: StateFlow<MonitorResponse?> = _monitorResponse

    private val _isLoadingMetrics = MutableStateFlow(false)
    val isLoadingMetrics: StateFlow<Boolean> = _isLoadingMetrics

    private val _systemStatus = MutableStateFlow<SystemStatusResponse?>(null)
    val systemStatus: StateFlow<SystemStatusResponse?> = _systemStatus

    private val _isLoadingSystemStatus = MutableStateFlow(false)
    val isLoadingSystemStatus: StateFlow<Boolean> = _isLoadingSystemStatus

    // Sync Dashboard State
    private val _syncStatus = MutableStateFlow<SyncDashboardResponse?>(null)
    val syncStatus: StateFlow<SyncDashboardResponse?> = _syncStatus

    private val _isLoadingSync = MutableStateFlow(false)
    val isLoadingSync: StateFlow<Boolean> = _isLoadingSync

    private val _isTriggeringSync = MutableStateFlow(false)
    val isTriggeringSync: StateFlow<Boolean> = _isTriggeringSync

    init {
        viewModelScope.launch {
            launch {
                sessionManager.getManualServerUrl().collect {
                    _manualServerUrl.value = it
                }
            }
            
            launch {
                sessionManager.getDisabledServers().collect {
                    _disabledServers.value = it
                }
            }
        }
    }

    fun toggleServerAllowed(url: String, allowed: Boolean) {
        serverRegistry.setServerAllowed(url, allowed)
    }

    fun selectServer(url: String?) {
        serverRegistry.setManualUrl(url)
        _manualServerUrl.value = url
    }

    fun checkAllServers() {
        if (_isCheckingHealth.value) return
        
        viewModelScope.launch {
            _isCheckingHealth.value = true
            
            val initial = allServers.associateWith { com.barath.gceshostel.domain.usecase.developer.ServerHealthStatus.Checking }
            _serverHealthMap.value = initial

            val jobs = allServers.map { url ->
                launch {
                    val status = healthCheckUseCase.checkServer(url)
                    _serverHealthMap.update { it + (url to status) }
                }
            }
            
            jobs.forEach { it.join() }
            _isCheckingHealth.value = false
        }
    }

    fun updateAppMinVersion(minVersion: String) {
        viewModelScope.launch {
            _uiState.value = DeveloperConsoleUiState.Loading
            val result = adminRepository.updateAppMinVersion(minVersion)
            if (result.isSuccess) {
                _uiState.value = DeveloperConsoleUiState.Success("Successfully updated minimum version to $minVersion on server")
            } else {
                _uiState.value = DeveloperConsoleUiState.Error(result.exceptionOrNull()?.message ?: "Unknown error")
            }
        }
    }

    fun triggerSnapshot() {
        viewModelScope.launch {
            _uiState.value = DeveloperConsoleUiState.Loading
            val result = developerRepository.triggerSnapshot()
            if (result.isSuccess) {
                _uiState.value = DeveloperConsoleUiState.Success(result.getOrDefault("Snapshot triggered successfully"))
            } else {
                _uiState.value = DeveloperConsoleUiState.Error(result.exceptionOrNull()?.message ?: "Failed to trigger snapshot")
            }
        }
    }

    fun triggerReminder(index: Int) {
        viewModelScope.launch {
            _uiState.value = DeveloperConsoleUiState.Loading
            val result = developerRepository.triggerReminder(index)
            if (result.isSuccess) {
                _uiState.value = DeveloperConsoleUiState.Success(result.getOrDefault("Reminder $index triggered successfully"))
            } else {
                _uiState.value = DeveloperConsoleUiState.Error(result.exceptionOrNull()?.message ?: "Failed to trigger reminder $index")
            }
        }
    }

    // ── Monitoring Actions ──────────────────────

    fun fetchMonitorMetrics() {
        if (_isLoadingMetrics.value) return
        viewModelScope.launch {
            _isLoadingMetrics.value = true
            val result = developerRepository.getMonitorMetrics()
            if (result.isSuccess) {
                _monitorResponse.value = result.getOrNull()
            } else {
                _uiState.value = DeveloperConsoleUiState.Error(
                    result.exceptionOrNull()?.message ?: "Failed to fetch metrics"
                )
            }
            _isLoadingMetrics.value = false
        }
    }

    fun resetMonitorMetrics() {
        viewModelScope.launch {
            _uiState.value = DeveloperConsoleUiState.Loading
            val result = developerRepository.resetMonitorMetrics()
            if (result.isSuccess) {
                _monitorResponse.value = null
                _uiState.value = DeveloperConsoleUiState.Success(
                    result.getOrDefault("Metrics reset successfully")
                )
            } else {
                _uiState.value = DeveloperConsoleUiState.Error(
                    result.exceptionOrNull()?.message ?: "Failed to reset metrics"
                )
            }
        }
    }

    fun fetchSystemStatus() {
        if (_isLoadingSystemStatus.value) return
        viewModelScope.launch {
            _isLoadingSystemStatus.value = true
            val result = developerRepository.getSystemStatus()
            if (result.isSuccess) {
                _systemStatus.value = result.getOrNull()
            } else {
                _uiState.value = DeveloperConsoleUiState.Error(
                    result.exceptionOrNull()?.message ?: "Failed to fetch system status"
                )
            }
            _isLoadingSystemStatus.value = false
        }
    }

    fun updateSystemLock(isLocked: Boolean, lockMessage: String? = null) {
        viewModelScope.launch {
            _uiState.value = DeveloperConsoleUiState.Loading
            val result = adminRepository.updateSystemLock(isLocked, lockMessage)
            if (result.isSuccess) {
                _systemStatus.value = result.getOrNull()
                _uiState.value = DeveloperConsoleUiState.Success(
                    if (isLocked) "System locked successfully" else "System unlocked successfully"
                )
            } else {
                _uiState.value = DeveloperConsoleUiState.Error(
                    result.exceptionOrNull()?.message ?: "Failed to update system lock"
                )
            }
        }
    }

    fun resetState() {
        _uiState.value = DeveloperConsoleUiState.Idle
    }

    // -- Sync Dashboard Actions --

    fun fetchSyncStatus() {
        if (_isLoadingSync.value) return
        viewModelScope.launch {
            _isLoadingSync.value = true
            val result = developerRepository.getSyncStatus()
            if (result.isSuccess) {
                _syncStatus.value = result.getOrNull()
            } else {
                _uiState.value = DeveloperConsoleUiState.Error(
                    result.exceptionOrNull()?.message ?: "Failed to fetch sync status"
                )
            }
            _isLoadingSync.value = false
        }
    }

    fun triggerSync() {
        if (_isTriggeringSync.value) return
        viewModelScope.launch {
            _isTriggeringSync.value = true
            _uiState.value = DeveloperConsoleUiState.Loading
            val result = developerRepository.triggerSync()
            if (result.isSuccess) {
                val r = result.getOrNull()
                _uiState.value = DeveloperConsoleUiState.Success(
                    "Sync pushed ${r?.pushed ?: 0} rows in ${r?.durationMs ?: 0}ms"
                )
                fetchSyncStatus()
            } else {
                _uiState.value = DeveloperConsoleUiState.Error(
                    result.exceptionOrNull()?.message ?: "Failed to trigger sync"
                )
            }
            _isTriggeringSync.value = false
        }
    }
}
