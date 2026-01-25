package com.barath.gceshostel.ui.screen.token

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.User
import com.barath.gceshostel.data.usecase.GetUserUseCase
import com.barath.gceshostel.data.usecase.UpdateTokenUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch


data class TokenUiState(
    val user: User? = null,
    val loadingTokens: Set<String> = emptySet(),
    val availableTokens: List<TokenItem> = listOf(
        TokenItem("egg", "Egg"),
        TokenItem("chicken", "Chicken"),
        TokenItem("paneer", "Paneer"),
        TokenItem("fish", "Fish")
    )
)

data class TokenItem(val key: String, val label: String)

@HiltViewModel
class TokenViewModel @Inject constructor(
    private val getUserUseCase: GetUserUseCase,
    private val updateTokenUseCase: UpdateTokenUseCase,
) : ViewModel() {

    private val _loadingTokens = MutableStateFlow<Set<String>>(emptySet())

    val uiState: StateFlow<TokenUiState> = combine(getUserUseCase(), _loadingTokens) { user, loadingIds ->
        TokenUiState(user = user, loadingTokens = loadingIds)
    }.stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), TokenUiState())

    fun onTokenToggle(
        tokenKey: String,
        isTaken: Boolean,
        isAlways: Boolean,
        onResult: (String) -> Unit
    ) {
        val user = uiState.value.user ?: return

        viewModelScope.launch {
            _loadingTokens.update { it + tokenKey }

            val result = updateTokenUseCase(
                id = user.id,
                tokenName = tokenKey,
                isToken = isTaken,
                isAlwaysToken = isAlways
            )

            result.onSuccess {
                onResult(it)
            }
                .onFailure { onResult(it.message ?: "Update failed") }

            _loadingTokens.update { it - tokenKey }
        }
    }
}