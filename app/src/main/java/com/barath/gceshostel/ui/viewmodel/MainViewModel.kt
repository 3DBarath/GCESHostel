package com.barath.gceshostel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.Screen
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.data.usecase.GetUserUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val sessionManager: SessionManager,
    private val getUserUseCase: GetUserUseCase
) : ViewModel() {
    val startDestination = sessionManager.isLogged().map {
        if (it) Screen.Home.route else Screen.Login.route
    }.stateIn(viewModelScope, started = SharingStarted.WhileSubscribed(5000), null)

    val user = getUserUseCase().stateIn(viewModelScope, started = SharingStarted.WhileSubscribed((5000)), null)
}