package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.common.UiEvent
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.components.HostelEmblemMedallion
import com.barath.gceshostel.ui.theme.DisplayFontFamily
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.viewmodel.ResetPasswordEvent
import com.barath.gceshostel.ui.viewmodel.ResetPasswordFormState
import com.barath.gceshostel.ui.viewmodel.ResetPasswordViewModel

@Composable
fun ResetPasswordRoute(
    token: String?,
    onShowToast: (String) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: ResetPasswordViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val autofillManager = LocalAutofillManager.current

    LaunchedEffect(token) {
        token?.let { viewModel.setToken(it) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowToast -> onShowToast(event.message)
                else -> {}
            }
        }
    }

    LaunchedEffect(uiState) {
        if (uiState is UiState.Success) {
            autofillManager?.commit()
            onNavigateToLogin()
            viewModel.resetState()
        }
    }

    ResetPasswordScreen(
        formState = formState,
        isLoading = uiState is UiState.Loading,
        onEvent = viewModel::onEvent,
        onNavigateBack = onNavigateBack
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResetPasswordScreen(
    formState: ResetPasswordFormState,
    isLoading: Boolean,
    onEvent: (ResetPasswordEvent) -> Unit,
    onNavigateBack: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val tokens = LocalHostelTokens.current
    var newPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmPasswordVisible by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg)
    ) {
        ExpressiveDaylightBackdrop(
            tokens = tokens,
            modifier = Modifier.fillMaxSize()
        )

        Scaffold(
            topBar = NavBackTopBar(
                title = "Set New Password",
                onNavBack = onNavigateBack
            ),
            containerColor = Color.Transparent
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .imeNestedScroll()
                        .imePadding()
                        .padding(horizontal = 20.dp)
                        .padding(top = 8.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    HostelEmblemMedallion(
                        backgroundColor = tokens.brandContainerActive,
                        iconTint = tokens.onBrandContainerActive,
                        icon = Icons.Default.Lock,
                        size = 72.dp,
                        iconSize = 32.dp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Create New Password",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = tokens.headingInk,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeHeroCard,
                        color = tokens.cardSurface,
                        tonalElevation = 1.dp,
                        shadowElevation = if (tokens.isDark) 0.dp else 3.dp,
                        border = BorderStroke(1.dp, tokens.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            BorderlessTonalInputWell(
                                value = formState.token,
                                onValueChange = {
                                    val filtered = it.filter { char -> char.isLetterOrDigit() }
                                    if (filtered.length <= 6) {
                                        onEvent(ResetPasswordEvent.OnTokenChange(filtered))
                                    }
                                },
                                label = "6-Character OTP",
                                placeholder = "A1B2C3",
                                leadingIcon = Icons.Default.Key,
                                errorMessage = formState.tokenError,
                                enabled = !isLoading,
                                tokens = tokens,
                                keyboardOptions = KeyboardOptions(
                                    imeAction = ImeAction.Next,
                                    keyboardType = KeyboardType.Text
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reset_otp")
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            BorderlessTonalInputWell(
                                value = formState.newPassword,
                                onValueChange = { onEvent(ResetPasswordEvent.OnNewPasswordChange(it)) },
                                label = "New Password",
                                placeholder = "Enter new password",
                                leadingIcon = Icons.Default.Lock,
                                errorMessage = formState.newPasswordError,
                                enabled = !isLoading,
                                tokens = tokens,
                                visualTransformation = if (newPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingContent = {
                                    val image = if (newPasswordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                                    IconButton(
                                        onClick = { newPasswordVisible = !newPasswordVisible },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = image,
                                            contentDescription = if (newPasswordVisible) "Hide password" else "Show password",
                                            tint = tokens.subtitleInk
                                        )
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    imeAction = ImeAction.Next,
                                    keyboardType = KeyboardType.Password
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reset_new_password")
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            BorderlessTonalInputWell(
                                value = formState.confirmPassword,
                                onValueChange = { onEvent(ResetPasswordEvent.OnConfirmPasswordChange(it)) },
                                label = "Confirm Password",
                                placeholder = "Re-enter password",
                                leadingIcon = Icons.Default.Lock,
                                errorMessage = formState.confirmPasswordError,
                                enabled = !isLoading,
                                tokens = tokens,
                                visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingContent = {
                                    val image = if (confirmPasswordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                                    IconButton(
                                        onClick = { confirmPasswordVisible = !confirmPasswordVisible },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = image,
                                            contentDescription = if (confirmPasswordVisible) "Hide password" else "Show password",
                                            tint = tokens.subtitleInk
                                        )
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    imeAction = ImeAction.Done,
                                    keyboardType = KeyboardType.Password
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        focusManager.clearFocus()
                                        onEvent(ResetPasswordEvent.OnSubmit)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reset_confirm_password")
                            )

                            Spacer(modifier = Modifier.height(22.dp))

                            TactilePrimaryLoginButton(
                                text = "Reset Password",
                                isLoading = isLoading,
                                onClick = {
                                    focusManager.clearFocus()
                                    onEvent(ResetPasswordEvent.OnSubmit)
                                },
                                tokens = tokens,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 54.dp)
                                    .testTag("reset_submit_button")
                            )
                        }
                    }
                }
            }
        }
    }
}
