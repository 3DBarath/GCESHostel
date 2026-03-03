package com.barath.gceshostel.ui.screen.token

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.Student
import com.barath.common.data.User
import com.barath.common.dto.SQLToken
import com.barath.gceshostel.domain.usecase.GetTokenUseCase
import com.barath.gceshostel.domain.usecase.GetUserUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ViewTokenUiState(
    var nameList: List<SQLToken> = emptyList(),
    val user: User? = null,
    val loading: Boolean = false,
    val selectedToken: String = "Egg",
    val availableTokens: List<String> = listOf("Egg", "Chicken", "Paneer")
)

@HiltViewModel
class ViewTokenViewModel @Inject constructor(
    private val getTokenUseCase: GetTokenUseCase,
    private val getUserUseCase: GetUserUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ViewTokenUiState())
    val uiState = _uiState.asStateFlow()

    init {
        getUserUseCase().onEach { user ->
            _uiState.update { it.copy(user = user) }
        }.launchIn(viewModelScope)
    }

    fun onTokenTabSelected(tokenName: String, onShowToast: (String) -> Unit) {
        _uiState.update { it.copy(selectedToken = tokenName) }
        fetchData(tokenName, onShowToast)
    }

    fun fetchData(tokenName: String, onShowToast: (String) -> Unit) {
        val user = _uiState.value.user ?: return
        if (user is Student) {
            _uiState.update { it.copy(loading = true) }
            viewModelScope.launch {
                val response = getTokenUseCase(
                    year = user.year,
                    dept = user.dept,
                    gender = user.gender.name,
                    tokenName = tokenName
                )

                response.onSuccess { res ->
                    _uiState.update { it.copy(nameList = res.data ?: emptyList(), loading = false) }
                    onShowToast(res.message)
                }.onFailure { ex ->
                    _uiState.update { it.copy(loading = false, nameList = emptyList()) }
                    onShowToast(ex.message ?: "Error")
                }
            }
        }
    }
}