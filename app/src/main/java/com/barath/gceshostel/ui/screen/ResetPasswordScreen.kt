package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.common.UiEvent
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.viewmodel.ResetPasswordEvent
import com.barath.gceshostel.ui.viewmodel.ResetPasswordFormState
import com.barath.gceshostel.ui.viewmodel.ResetPasswordViewModel

private val BentoCardShape = RoundedCornerShape(28.dp)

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResetPasswordScreen(
    formState: ResetPasswordFormState,
    isLoading: Boolean,
    onEvent: (ResetPasswordEvent) -> Unit,
    onNavigateBack: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val tokens = LocalHostelTokens.current
    var newPasswordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Set New Password",
                        style = TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = tokens.headingInk
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = tokens.brandPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = tokens.canvasBg
                )
            )
        },
        containerColor = tokens.canvasBg
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            ExpressiveDaylightBackdrop(
                tokens = tokens,
                modifier = Modifier.fillMaxSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Crest / Key Medallion
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .shadow(
                            elevation = 12.dp,
                            shape = CircleShape,
                            ambientColor = tokens.brandPrimary.copy(alpha = 0.08f),
                            spotColor = tokens.crestGoldHalo.copy(alpha = 0.35f)
                        )
                        .border(
                            width = 2.5.dp,
                            color = tokens.crestGoldHalo,
                            shape = CircleShape
                        )
                        .clip(CircleShape)
                        .background(tokens.cardSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = tokens.brandPrimary,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Create New Password",
                    style = TextStyle(
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.02).sp,
                        color = tokens.headingInk
                    )
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Enter the 6-character OTP from your email and chosen password",
                    style = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                        color = tokens.subtitleInk
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                Spacer(modifier = Modifier.height(28.dp))

                // Floating Bento Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 14.dp,
                            shape = BentoCardShape,
                            ambientColor = tokens.brandPrimary.copy(alpha = 0.06f),
                            spotColor = tokens.brandPrimary.copy(alpha = 0.10f)
                        )
                        .border(
                            width = 1.5.dp,
                            color = Color.White.copy(alpha = 0.9f),
                            shape = BentoCardShape
                        ),
                    shape = BentoCardShape,
                    color = tokens.cardSurface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // OTP Input Well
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

                        Spacer(modifier = Modifier.height(16.dp))

                        // New Password Well
                        BorderlessTonalInputWell(
                            value = formState.newPassword,
                            onValueChange = { onEvent(ResetPasswordEvent.OnNewPasswordChange(it)) },
                            label = "New Password",
                            placeholder = "New Password",
                            leadingIcon = Icons.Default.Lock,
                            errorMessage = formState.newPasswordError,
                            enabled = !isLoading,
                            tokens = tokens,
                            visualTransformation = if (newPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingContent = {
                                val image = if (newPasswordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                                IconButton(onClick = { newPasswordVisible = !newPasswordVisible }) {
                                    Icon(
                                        imageVector = image,
                                        contentDescription = if (newPasswordVisible) "Hide password" else "Show password",
                                        tint = tokens.subtitleInk.copy(alpha = 0.8f)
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

                        Spacer(modifier = Modifier.height(16.dp))

                        // Confirm Password Well
                        BorderlessTonalInputWell(
                            value = formState.confirmPassword,
                            onValueChange = { onEvent(ResetPasswordEvent.OnConfirmPasswordChange(it)) },
                            label = "Confirm Password",
                            placeholder = "Confirm Password",
                            leadingIcon = Icons.Default.Lock,
                            errorMessage = formState.confirmPasswordError,
                            enabled = !isLoading,
                            tokens = tokens,
                            visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingContent = {
                                val image = if (confirmPasswordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                                IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                    Icon(
                                        imageVector = image,
                                        contentDescription = if (confirmPasswordVisible) "Hide password" else "Show password",
                                        tint = tokens.subtitleInk.copy(alpha = 0.8f)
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

                        Spacer(modifier = Modifier.height(24.dp))

                        TactilePrimaryLoginButton(
                            text = "RESET PASSWORD",
                            isLoading = isLoading,
                            onClick = {
                                focusManager.clearFocus()
                                onEvent(ResetPasswordEvent.OnSubmit)
                            },
                            tokens = tokens,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                        )
                    }
                }
            }
        }
    }
}
