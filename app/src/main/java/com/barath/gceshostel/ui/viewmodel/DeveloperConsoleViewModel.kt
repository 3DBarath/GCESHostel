package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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

    init {
        // Collect current settings from SessionManager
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
            
            // Set all to checking initially
            val initial = allServers.associateWith { com.barath.gceshostel.domain.usecase.developer.ServerHealthStatus.Checking }
            _serverHealthMap.value = initial

            // Launch individual checks to update the map incrementally
            val jobs = allServers.map { url ->
                launch(kotlinx.coroutines.Dispatchers.IO) {
                    val status = healthCheckUseCase.checkServer(url)
                    // Update only the specific server in the map
                    val currentMap = _serverHealthMap.value.toMutableMap()
                    currentMap[url] = status
                    _serverHealthMap.value = currentMap
                }
            }
            
            // Wait for all checks to complete (or time out)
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

    fun resetState() {
        _uiState.value = DeveloperConsoleUiState.Idle
    }
}
