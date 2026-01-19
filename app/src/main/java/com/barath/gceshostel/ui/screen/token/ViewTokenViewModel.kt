package com.barath.gceshostel.ui.screen.token

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.common.data.User
import com.barath.common.dto.SQLToken
import com.barath.gceshostel.data.usecase.GetTokenUseCase
import com.barath.gceshostel.data.usecase.GetUserUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ViewTokenUiState(
    var nameList: List<SQLToken> = emptyList(),
    val user: User? = null,
    val loading: Boolean = false
)

@HiltViewModel
class ViewTokenViewModel @Inject constructor(
    private val getTokenUseCase: GetTokenUseCase,
    private val getUserUseCase: GetUserUseCase
) : ViewModel() {

    private val _nameList = MutableStateFlow<List<SQLToken>>(emptyList())
    private val _loading = MutableStateFlow(false)
    val uiState: StateFlow<ViewTokenUiState> =
        combine(getUserUseCase(), _loading, _nameList) { users, loading, nameList ->
            ViewTokenUiState(
                user = users,
                loading = loading,
                nameList = nameList
            )
        }.stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), ViewTokenUiState(loading = true))

    fun getTokenByYearDeptGender(year: Int, dept: String, gender: String, onShowToast: (String) -> Unit) {
        _loading.value = true
        viewModelScope.launch {
            val response = getTokenUseCase(year = year, dept = dept, gender = gender)

            response.onSuccess { tokenResponse ->
                if (tokenResponse.success) {
                    _nameList.value = tokenResponse.data ?: emptyList()
                }
                onShowToast(tokenResponse.message)
            }.onFailure { exception ->
                onShowToast(exception.message ?: "Error")
            }
            _loading.value = false
        }
    }
}