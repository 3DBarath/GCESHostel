package com.barath.gceshostel.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.Student
import com.barath.common.data.User
import com.barath.common.dto.TokenRequest
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.data.usecase.GetUserUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class TokenUiState(
    val user: User? = null,
    val loadingIds: Set<String> = emptySet()
)

@HiltViewModel
class TokenViewModel @Inject constructor(
    private val getUserUseCase: GetUserUseCase,
    private val sessionManager: SessionManager,
    private val apiService: ApiService
) : ViewModel() {

    private val _loadingIds = MutableStateFlow<Set<String>>(emptySet())

    val uiState: StateFlow<TokenUiState> =
        combine(
            getUserUseCase(),
            _loadingIds
        ) { user, loadingIds ->
            TokenUiState(
                user = user,
                loadingIds = loadingIds
            )
        }.stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), TokenUiState())

    fun onEggUpdate(isEgg: Boolean, isAlwaysEgg: Boolean, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val user = uiState.value.user as Student
            val id = if (user.is_egg == isEgg) "eggAlways" else "egg"
            try {
                startLoading(id)
                val response = apiService.updateEgg(
                    tokenRequest = TokenRequest(
                        id = uiState.value.user?.id ?: "",
                        isToken = isEgg,
                        isAlwaysToken = isAlwaysEgg
                    )
                )
                if (response.success) {
                    stopLoading(id)
                    onResult(response.message)
                    sessionManager.updateEgg(isEgg = isEgg, isAlwaysEgg = isAlwaysEgg)
                } else {
                    stopLoading(id)
                    onResult(response.message)
                    Log.e("Error", response.message)
                }
            } catch (e: Exception) {
                stopLoading(id)
                onResult(e.message ?: "Error")
            }
        }
    }

    fun onChickenUpdate(isChicken: Boolean, isAlwaysChicken: Boolean, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val user = uiState.value.user as Student
            val id = if (user.is_chicken == isChicken) "chickenAlways" else "chicken"
            try {
                startLoading(id)
                val response = apiService.updateChicken(
                    tokenRequest = TokenRequest(
                        id = uiState.value.user?.id ?: "",
                        isToken = isChicken,
                        isAlwaysToken = isAlwaysChicken
                    )
                )
                if (response.success) {
                    stopLoading(id)
                    onResult(response.message)
                    sessionManager.updateChicken(isChicken = isChicken, isAlwaysChicken = isAlwaysChicken)
                } else {
                    stopLoading(id)
                    onResult(response.message)
                    Log.e("Error", response.message)
                }
            } catch (e: Exception) {
                stopLoading(id)
                onResult(e.message ?: "Error")
            }
        }
    }

    private fun startLoading(id: String) {
        _loadingIds.update { it + id }
    }

    private fun stopLoading(id: String) {
        _loadingIds.update { it - id }
    }
}