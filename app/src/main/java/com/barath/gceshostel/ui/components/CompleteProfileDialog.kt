package com.barath.gceshostel.ui.components

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.domain.repository.AdminRepository
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CompleteProfileViewModel @Inject constructor(
    private val adminRepository: AdminRepository,
    private val sessionManager: SessionManager
) : ViewModel() {
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    fun completeProfile(userId: String, name: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            adminRepository.completeProfile(userId, name)
                .onSuccess {
                    val currentUser = sessionManager.getUser().firstOrNull()
                    if (currentUser is com.barath.common.data.Student) {
                        sessionManager.saveUser(currentUser.copy(name = name, isProfileComplete = true))
                    }
                    onSuccess()
                }
                .onFailure {
                    it.message?.let { msg -> Log.d("error", msg) }
                    onError(it.message ?: "Failed to update profile")
                }
            _isLoading.value = false
        }
    }
}

@Composable
fun CompleteProfileDialog(
    userId: String,
    onComplete: () -> Unit,
    viewModel: CompleteProfileViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    var nameInput by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    val submitProfile = {
        val trimmedName = nameInput.trim()
        if (trimmedName.isNotBlank()) {
            viewModel.completeProfile(
                userId = userId,
                name = trimmedName,
                onSuccess = onComplete,
                onError = { errorMsg ->
                    errorMessage = errorMsg
                }
            )
        } else {
            errorMessage = "Name cannot be empty"
        }
    }

    Dialog(
        onDismissRequest = { },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = ShapeHeroCard,
            color = tokens.cardSurface,
            border = BorderStroke(1.dp, tokens.cardBorder),
            shadowElevation = if (tokens.isDark) 0.dp else 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "Complete Your Profile",
                    style = MaterialTheme.typography.headlineSmall,
                    color = tokens.headingInk
                )

                Text(
                    "Please enter your full name to personalize your hostel portal and continue.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.subtitleInk,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(4.dp))

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        errorMessage = null
                    },
                    label = { Text("Full Name") },
                    placeholder = { Text("Enter your full name") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics {
                            errorMessage?.let { error(it) }
                        },
                    singleLine = true,
                    shape = ShapeInnerSlot,
                    enabled = !isLoading,
                    isError = errorMessage != null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (nameInput.isNotBlank() && !isLoading) submitProfile() }
                    ),
                    supportingText = if (errorMessage != null) {
                        { Text(errorMessage!!, color = tokens.errorSoftInk) }
                    } else null
                )

                LoadingButton(
                    onClick = submitProfile,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = nameInput.isNotBlank(),
                    loading = isLoading,
                    shape = ShapePill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.brandPrimary,
                        contentColor = tokens.onBrandPrimary
                    )
                ) {
                    Text("Continue", style = MaterialTheme.typography.labelLarge)
                }

                Text(
                    "Required before accessing the dashboard.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
