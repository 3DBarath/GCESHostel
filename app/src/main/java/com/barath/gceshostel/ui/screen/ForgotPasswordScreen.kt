package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
import com.barath.gceshostel.ui.viewmodel.ForgotPasswordEvent
import com.barath.gceshostel.ui.viewmodel.ForgotPasswordFormState
import com.barath.gceshostel.ui.viewmodel.ForgotPasswordViewModel

@Composable
fun ForgotPasswordRoute(
    onShowToast: (String) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToReset: () -> Unit,
    viewModel: ForgotPasswordViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()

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
            onNavigateToReset()
            viewModel.resetState()
        }
    }

    ForgotPasswordScreen(
        formState = formState,
        isLoading = uiState is UiState.Loading,
        onEvent = viewModel::onEvent,
        onNavigateBack = onNavigateBack
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ForgotPasswordScreen(
    formState: ForgotPasswordFormState,
    isLoading: Boolean,
    onEvent: (ForgotPasswordEvent) -> Unit,
    onNavigateBack: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val tokens = LocalHostelTokens.current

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
                title = "Recovery",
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
                        .padding(top = 12.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    HostelEmblemMedallion(
                        backgroundColor = tokens.brandContainerActive,
                        iconTint = tokens.onBrandContainerActive,
                        icon = Icons.Default.LockReset,
                        size = 72.dp,
                        iconSize = 32.dp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = "Reset Your Password",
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
                                value = formState.email,
                                onValueChange = { onEvent(ForgotPasswordEvent.OnEmailChange(it.trim())) },
                                label = "Email Address",
                                placeholder = "example@gcek.ac.in",
                                leadingIcon = Icons.Default.Email,
                                errorMessage = formState.emailError,
                                enabled = !isLoading,
                                tokens = tokens,
                                keyboardOptions = KeyboardOptions(
                                    imeAction = ImeAction.Done,
                                    keyboardType = KeyboardType.Email
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        focusManager.clearFocus()
                                        onEvent(ForgotPasswordEvent.OnSubmit)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("forgot_email")
                            )

                            Spacer(modifier = Modifier.height(22.dp))

                            TactilePrimaryLoginButton(
                                text = "Send OTP Code",
                                isLoading = isLoading,
                                onClick = {
                                    focusManager.clearFocus()
                                    onEvent(ForgotPasswordEvent.OnSubmit)
                                },
                                tokens = tokens,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 54.dp)
                                    .testTag("forgot_submit_button")
                            )
                        }
                    }
                }
            }
        }
    }
}
