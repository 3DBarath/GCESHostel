package com.barath.gceshostel.ui.screen.token

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.Student
import com.barath.common.data.User
import com.barath.gceshostel.data.cloud.ApiService
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.data.usecase.GetUserUseCase
import com.barath.gceshostel.data.usecase.UpdateTokenUseCase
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
    private val apiService: ApiService,
    private val updateTokenUseCase: UpdateTokenUseCase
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
            startLoading(id = id)
            val response = updateTokenUseCase(
                uiState.value.user?.id ?: "",
                isToken = isEgg,
                isAlwaysToken = isAlwaysEgg,
                updateEgg = true
            )
            onResult(response)
            stopLoading(id)
        }
    }

    fun onChickenUpdate(isChicken: Boolean, isAlwaysChicken: Boolean, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val user = uiState.value.user as Student
            val id = if (user.is_chicken == isChicken) "chickenAlways" else "chicken"
            startLoading(id = id)
            val response = updateTokenUseCase(
                uiState.value.user?.id ?: "",
                isToken = isChicken,
                isAlwaysToken = isAlwaysChicken,
                updateEgg = false
            )
            onResult(response)
            stopLoading(id)
        }
    }

    private fun startLoading(id: String) {
        _loadingIds.update { it + id }
    }

    private fun stopLoading(id: String) {
        _loadingIds.update { it - id }
    }
}