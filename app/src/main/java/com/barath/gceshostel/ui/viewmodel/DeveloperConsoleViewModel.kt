package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.domain.repository.AdminRepository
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
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val initial = allServers.associateWith { com.barath.gceshostel.domain.usecase.developer.ServerHealthStatus.Checking }
            _serverHealthMap.value = initial

            val results = allServers.associateWith { url ->
                val isUp = healthCheckUseCase.checkServer(url)
                if (isUp) com.barath.gceshostel.domain.usecase.developer.ServerHealthStatus.Up 
                else com.barath.gceshostel.domain.usecase.developer.ServerHealthStatus.Down
            }
            _serverHealthMap.value = results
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
    
    fun resetState() {
        _uiState.value = DeveloperConsoleUiState.Idle
    }
}
