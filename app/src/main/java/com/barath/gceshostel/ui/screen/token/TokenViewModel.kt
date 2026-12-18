package com.barath.gceshostel.ui.screen.token

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.Student
import com.barath.common.data.User
import com.barath.gceshostel.domain.usecase.GetUserUseCase
import com.barath.gceshostel.domain.usecase.UpdateTokenUseCase
import com.barath.gceshostel.data.cloud.SseEventHub
import com.barath.gceshostel.data.local.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch


data class TokenUiState(
    val user: User? = null,
    val loadingTokens: Set<String> = emptySet(),
    val loadingAlwaysTokens: Set<String> = emptySet(),
    val loadingHaltTokens: Set<String> = emptySet(),
    val loadingClosingTokens: Set<String> = emptySet(),
    val availableTokens: List<TokenItem> = emptyList(),
    val isLoadingAvailableTokens: Boolean = true
)

data class TokenItem(
    val key: String,
    val label: String,
    val day: String = "",
    val isHalted: Boolean = false,
    val isLocked: Boolean = false,
    val closingDay: String? = null,
    val closingTime: String? = null
)

@HiltViewModel
class TokenViewModel @Inject constructor(
    private val getUserUseCase: GetUserUseCase,
    private val updateTokenUseCase: UpdateTokenUseCase,
    private val getAvailableTokensUseCase: com.barath.gceshostel.domain.usecase.GetAvailableTokensUseCase,
    private val authRepository: com.barath.gceshostel.domain.repository.AuthRepository,
    private val tokenRepository: com.barath.gceshostel.data.repository.TokenRepository,
    private val sseEventHub: SseEventHub,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _loadingTokens = MutableStateFlow<Set<String>>(emptySet())
    private val _loadingAlwaysTokens = MutableStateFlow<Set<String>>(emptySet())
    private val _loadingHaltTokens = MutableStateFlow<Set<String>>(emptySet())
    private val _loadingClosingTokens = MutableStateFlow<Set<String>>(emptySet())

    private val _availableTokens = MutableStateFlow<List<TokenItem>?>(null)

    /** Set while the student is away on an approved mess reduction; booking is closed then. */
    private val _awayLock = MutableStateFlow<com.barath.common.dto.MessReductionLock?>(null)
    val awayLock: StateFlow<com.barath.common.dto.MessReductionLock?> = _awayLock

    val uiState: StateFlow<TokenUiState> = combine(
        getUserUseCase(),
        _loadingTokens,
        _loadingAlwaysTokens,
        _loadingHaltTokens,
        _availableTokens
    ) { user, loadingIds, loadingAlwaysId, loadingHaltIds, available ->
        TokenUiState(
            user = user,
            loadingTokens = loadingIds,
            loadingAlwaysTokens = loadingAlwaysId,
            loadingHaltTokens = loadingHaltIds,
            loadingClosingTokens = _loadingClosingTokens.value,
            availableTokens = available ?: emptyList(),
            isLoadingAvailableTokens = available == null
        )
    }.combine(_loadingClosingTokens) { state, closing ->
        state.copy(loadingClosingTokens = closing)
    }.stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), TokenUiState(isLoadingAvailableTokens = true))

    init {
        fetchAvailableTokens()
        refreshAwayLock()
        // Refresh near real time when the HEAD changes a token's closing time / halt state
        viewModelScope.launch {
            sseEventHub.events("token_version").collect {
                sessionManager.invalidateCachesByPrefix("tokens_")
                refreshAvailableTokens()
            }
        }
    }

    private fun fetchAvailableTokens() {
        _availableTokens.value = null
        viewModelScope.launch {
            authRepository.getProfile()
        }
        viewModelScope.launch {
            val items = getAvailableTokensUseCase()
            _availableTokens.value = items
        }
    }

    fun refreshAwayLock() {
        viewModelScope.launch {
            if (getUserUseCase().first() !is Student) return@launch
            tokenRepository.getMessReductionLock()
                .onSuccess { _awayLock.value = it.takeIf { lock -> lock.locked } }
        }
    }

    fun refreshAvailableTokens() {
        _availableTokens.value = null
        viewModelScope.launch {
            val items = getAvailableTokensUseCase()
            _availableTokens.value = items
        }
    }

    fun onToggleDailyToken(
        tokenKey: String,
        isTaken: Boolean,
        onResult: (String) -> Unit
    ) {
        val user = uiState.value.user as? Student ?: return
        if (uiState.value.loadingTokens.contains(tokenKey)) return
        val isAlways = user.permanent_tokens.contains(tokenKey)

        _loadingTokens.update { it + tokenKey }
        viewModelScope.launch {
            val result = updateTokenUseCase(
                id = user.id,
                tokenName = tokenKey,
                isToken = isTaken,
                tokenId = tokenKey.toLongOrNull() ?: -1L,
                isAlwaysToken = isAlways
            )

            result.onSuccess {
                // UpdateTokenUseCase already calls sessionManager.updateTokenSubscription()
                // which persists to DataStore and triggers getUser() flow → UI recomposition.
                authRepository.getProfile(forceRefresh = true)
                val msg = if (isTaken) "Token taken" else "Token removed"
                onResult(it.ifEmpty { msg })
            }
                .onFailure { onResult(it.message ?: "Update failed") }

            _loadingTokens.update { it - tokenKey }
        }
    }

    fun onToggleSubscription(
        tokenKey: String,
        isAlways: Boolean,
        onResult: (String) -> Unit
    ) {
        val user = uiState.value.user as? Student ?: return
        if (uiState.value.loadingAlwaysTokens.contains(tokenKey)) return
        val isTaken = user.active_tokens.contains(tokenKey)

        _loadingAlwaysTokens.update { it + tokenKey }
        viewModelScope.launch {
            val result = updateTokenUseCase(
                id = user.id,
                tokenName = tokenKey,
                isToken = isTaken,
                tokenId = tokenKey.toLongOrNull() ?: -1L,
                isAlwaysToken = isAlways
            )

            result.onSuccess {
                // UpdateTokenUseCase already calls sessionManager.updateTokenSubscription()
                // which persists to DataStore and triggers getUser() flow → UI recomposition.
                authRepository.getProfile(forceRefresh = true)
                val msg = if (isAlways) "Auto-subscribed" else "Subscription removed"
                onResult(it.ifEmpty { msg })
            }
                .onFailure { onResult(it.message ?: "Update failed") }

            _loadingAlwaysTokens.update { it - tokenKey }
        }
    }

    fun onToggleHalt(
        tokenKey: String,
        halted: Boolean,
        onResult: (String) -> Unit
    ) {
        val tokenId = tokenKey.toLongOrNull() ?: return
        _loadingHaltTokens.update { it + tokenKey }
        viewModelScope.launch {
            val result = tokenRepository.toggleHaltToken(tokenId, halted)
            result.onSuccess {
                // Update local state directly for instant UI response
                _availableTokens.update { list ->
                    list?.map { item ->
                        if (item.key == tokenKey) {
                            item.copy(isHalted = halted)
                        } else {
                            item
                        }
                    }
                }
                // Show specific toast based on action
                val toastMsg = if (halted) "Token halted" else "Token continued"
                onResult(toastMsg)

                // Token version was incremented on the server; next screen visit
                // will detect the version change via TokenRepository and refetch
            }.onFailure {
                onResult(it.message ?: "Failed to update token status")
            }
            _loadingHaltTokens.update { it - tokenKey }
        }
    }

    fun onSetClosingTime(
        tokenKey: String,
        closingDay: String?,
        closingTime: String?,
        onResult: (String) -> Unit
    ) {
        val tokenId = tokenKey.toLongOrNull() ?: return
        if (uiState.value.loadingClosingTokens.contains(tokenKey)) return

        _loadingClosingTokens.update { it + tokenKey }
        viewModelScope.launch {
            val result = tokenRepository.updateTokenClosingTime(tokenId, closingDay, closingTime)
            result.onSuccess {
                _availableTokens.update { list ->
                    list?.map { item ->
                        if (item.key == tokenKey) {
                            item.copy(closingDay = closingDay, closingTime = closingTime)
                        } else {
                            item
                        }
                    }
                }
                onResult(it.message ?: "Closing time updated")
            }.onFailure {
                onResult(it.message ?: "Failed to update closing time")
            }
            _loadingClosingTokens.update { it - tokenKey }
        }
    }
}