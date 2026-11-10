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
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.common.UiEvent
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.viewmodel.ForgotPasswordEvent
import com.barath.gceshostel.ui.viewmodel.ForgotPasswordFormState
import com.barath.gceshostel.ui.viewmodel.ForgotPasswordViewModel

private val BentoCardShape = RoundedCornerShape(28.dp)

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForgotPasswordScreen(
    formState: ForgotPasswordFormState,
    isLoading: Boolean,
    onEvent: (ForgotPasswordEvent) -> Unit,
    onNavigateBack: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val tokens = LocalHostelTokens.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Recovery",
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
            // Reusing Expressive Daylight Backdrop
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
                // Crest/Key Medallion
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
                        imageVector = Icons.Default.LockReset,
                        contentDescription = null,
                        tint = tokens.brandPrimary,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Reset Your Password",
                    style = TextStyle(
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.02).sp,
                        color = tokens.headingInk
                    )
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Enter your student/staff email to receive a secure 6-character OTP code.",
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
                        // Borderless Tonal Input Well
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

                        Spacer(modifier = Modifier.height(24.dp))

                        TactilePrimaryLoginButton(
                            text = "SEND OTP CODE",
                            isLoading = isLoading,
                            onClick = {
                                focusManager.clearFocus()
                                onEvent(ForgotPasswordEvent.OnSubmit)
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
