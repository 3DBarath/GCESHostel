package com.barath.gceshostel.ui.screen

import android.annotation.SuppressLint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.R
import com.barath.gceshostel.ui.common.UiEvent
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.components.ExpressiveButton
import com.barath.gceshostel.ui.viewmodel.LoginEvent
import com.barath.gceshostel.ui.viewmodel.LoginFormState
import com.barath.gceshostel.ui.viewmodel.LoginViewModel

@Composable
fun LoginRoute(
    onShowToast: (String) -> Unit,
    onNavHome: () -> Unit,
    onNavOnboarding: (String) -> Unit,
    onNavForgotPassword: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val autofillManager = LocalAutofillManager.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowToast -> {
                    onShowToast(event.message)
                }

                else -> {}
            }
        }
    }
    LaunchedEffect(uiState) {
        when (val currentUiState = uiState) {
            is UiState.Success -> {
                autofillManager?.commit()
                when (val result = currentUiState.data) {
                    is com.barath.gceshostel.ui.viewmodel.LoginResult.Success -> {
                        onNavHome()
                        viewModel.resetState()
                    }

                    is com.barath.gceshostel.ui.viewmodel.LoginResult.OnboardingRequired -> {
                        onNavOnboarding(result.token)
                        viewModel.resetState()
                    }
                }
            }

            is UiState.Error -> {
                val errorMsg = currentUiState.message
                if (errorMsg.contains("ONBOARDING_REQUIRED", ignoreCase = true)) {
                    onNavOnboarding("")
                    viewModel.resetState()
                }
            }

            else -> {
                android.util.Log.d("LoginScreen", "UiState: $uiState")
            }
        }
    }

    LoginScreen(
        formState = formState,
        isLoading = uiState is UiState.Loading,
        onEvent = viewModel::onEvent,
        onForgotPassword = onNavForgotPassword
    )
}


@Composable
fun LoginScreen(
    formState: LoginFormState,
    isLoading: Boolean,
    onEvent: (LoginEvent) -> Unit,
    onForgotPassword: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    var passwordVisible by remember { mutableStateOf(false) }
    val primaryColor = MaterialTheme.colorScheme.primary
    // Cache configuration to avoid scope expansion on every recomposition
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp
    val screenHeightDp = configuration.screenHeightDp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .semantics {
                testTagsAsResourceId = true
            }
    ) {
        // Subtle radial gradient: adds depth without redesigning the layout (Option A)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.10f),
                            primaryColor.copy(alpha = 0.0f)
                        ),
                        radius = 900f
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            Box(contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(id = R.drawable.gces),
                    contentDescription = stringResource(R.string.gces_logo_description),
                    modifier = Modifier.size(
                        (screenWidthDp * 0.42f).coerceIn(
                            120f,
                            180f
                        ).dp
                    ),
                    contentScale = ContentScale.Fit
                )
            }
            Spacer(Modifier.height((screenHeightDp * 0.02f).coerceIn(8f, 16f).dp))

            Text(
                text = stringResource(R.string.welcome),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )

            Text(
                text = stringResource(R.string.sign_in_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                modifier = Modifier.padding(
                    top = 8.dp,
                    bottom = (screenHeightDp * 0.04f).coerceIn(16f, 32f).dp
                )
            )

            // Mode Toggle
            TabRow(
                selectedTabIndex = if (formState.isStaffMode) 1 else 0,
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                contentColor = MaterialTheme.colorScheme.primary,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[if (formState.isStaffMode) 1 else 0]),
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                divider = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                Tab(
                    selected = !formState.isStaffMode,
                    onClick = { onEvent(LoginEvent.ToggleLoginMode(false)) },
                    text = { Text(stringResource(R.string.student_tab), fontWeight = if (!formState.isStaffMode) FontWeight.Bold else FontWeight.Normal) }
                )
                Tab(
                    selected = formState.isStaffMode,
                    onClick = { onEvent(LoginEvent.ToggleLoginMode(true)) },
                    text = { Text(stringResource(R.string.staff_tab), fontWeight = if (formState.isStaffMode) FontWeight.Bold else FontWeight.Normal) }
                )
            }

            OutlinedTextField(
                value = formState.registerNo,
                onValueChange = { onEvent(LoginEvent.OnRegisterNoChange(if (formState.isStaffMode) it.trim() else it.filter { char -> char.isDigit() })) },
                label = { Text(if (formState.isStaffMode) stringResource(R.string.staff_user_id_label) else stringResource(R.string.roll_number_label)) },
                placeholder = { Text(if (formState.isStaffMode) stringResource(R.string.staff_id_placeholder) else stringResource(R.string.roll_number_placeholder)) },
                enabled = !isLoading,
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Person, contentDescription = null)
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_username")
                    .semantics {
                        contentType = ContentType.Username
                    },
                shape = RoundedCornerShape(12.dp),
                isError = formState.registerNoError != null,
                supportingText = {
                    formState.registerNoError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                },
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Next,
                    keyboardType = if (formState.isStaffMode) KeyboardType.Text else KeyboardType.Number
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = formState.password,
                onValueChange = { onEvent(LoginEvent.OnPasswordChange(it)) },
                label = { Text(stringResource(R.string.password_label)) },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Lock, contentDescription = null)
                },
                enabled = !isLoading,
                trailingIcon = {
                    val image = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = image,
                            contentDescription = if (passwordVisible) stringResource(R.string.hide_password) else stringResource(R.string.show_password)
                        )
                    }
                },
                singleLine = true,
                isError = formState.passwordError != null,
                supportingText = {
                    formState.passwordError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_password")
                    .semantics {
                        contentType = ContentType.Password
                    },
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Done,
                    keyboardType = KeyboardType.Password
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        passwordVisible = false
                        onEvent(LoginEvent.OnLogin)
                    }
                )
            )

            Spacer(
                modifier = Modifier.height(
                    (screenHeightDp * 0.06f).coerceIn(
                        24f,
                        48f
                    ).dp
                )
            )

            ExpressiveButton(
                onClick = {
                    focusManager.clearFocus()
                    passwordVisible = false
                    onEvent(LoginEvent.OnLogin)
                },
                loading = isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.login_button),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(
                onClick = onForgotPassword,
                enabled = !isLoading
            ) {
                Text(
                    text = stringResource(R.string.forgot_password),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Preview(name = "Small Phone", device = "spec:width=360dp,height=640dp,dpi=320", showBackground = true)
@Preview(name = "Normal Phone", device = "spec:width=390dp,height=844dp,dpi=320", showBackground = true)
@Preview(name = "Large Phone", device = "spec:width=430dp,height=932dp,dpi=320", showBackground = true)
@Preview(
    name = "Dark Theme", device = "spec:width=390dp,height=844dp,dpi=320", showBackground = true,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun LoginPreview() {
    com.barath.gceshostel.ui.theme.GCESHostelTheme {
        Scaffold {
            LoginScreen(
                formState = LoginFormState(registerNo = "830123104001", password = ""),
                isLoading = false,
                onEvent = {},
                onForgotPassword = {}
            )
        }
    }
}