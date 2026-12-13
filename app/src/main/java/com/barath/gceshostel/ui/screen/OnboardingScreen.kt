package com.barath.gceshostel.ui.screen

import android.content.res.Configuration
import android.util.Patterns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.HostelEmblemMedallion
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.SectionTitle
import com.barath.gceshostel.ui.theme.DisplayFontFamily
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.viewmodel.OnboardingFormState
import com.barath.gceshostel.ui.viewmodel.OnboardingViewModel

@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val autofillManager = LocalAutofillManager.current

    LaunchedEffect(uiState) {
        if (uiState is UiState.Success) {
            autofillManager?.commit()
        }
    }

    OnboardingContent(
        formState = formState,
        uiState = uiState,
        onFormEvent = viewModel::onFormEvent,
        onSubmit = viewModel::submitOnboarding
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OnboardingContent(
    formState: OnboardingFormState,
    uiState: UiState<*>,
    onFormEvent: ((OnboardingFormState) -> OnboardingFormState) -> Unit,
    onSubmit: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val tokens = LocalHostelTokens.current

    var submitAttempted by rememberSaveable { mutableStateOf(false) }
    var nameFocused by remember { mutableStateOf(false) }
    var nameTouched by rememberSaveable { mutableStateOf(false) }
    var initialFocused by remember { mutableStateOf(false) }
    var initialTouched by rememberSaveable { mutableStateOf(false) }
    var emailFocused by remember { mutableStateOf(false) }
    var emailTouched by rememberSaveable { mutableStateOf(false) }
    var phoneFocused by remember { mutableStateOf(false) }
    var phoneTouched by rememberSaveable { mutableStateOf(false) }
    var passwordFocused by remember { mutableStateOf(false) }
    var passwordTouched by rememberSaveable { mutableStateOf(false) }
    var confirmPasswordFocused by remember { mutableStateOf(false) }
    var confirmPasswordTouched by rememberSaveable { mutableStateOf(false) }

    val nameError = if ((nameTouched || submitAttempted) && formState.name.isBlank()) {
        "Full name is required"
    } else null
    val initialError = if ((initialTouched || submitAttempted) && formState.initial.isBlank()) {
        "Initial is required"
    } else null
    val emailError = if (emailTouched || submitAttempted) {
        when {
            formState.email.isBlank() -> "Email address is required"
            !Patterns.EMAIL_ADDRESS.matcher(formState.email.trim()).matches() -> "Enter a valid email address"
            else -> null
        }
    } else null
    val phoneError = if (phoneTouched || submitAttempted) {
        when {
            formState.phone.isBlank() -> "Mobile number is required"
            OnboardingViewModel.normalizePhone(formState.phone) == null -> "Enter a valid 10-digit mobile number"
            else -> null
        }
    } else null
    val passwordError = if (passwordTouched || submitAttempted) {
        when {
            formState.password.isBlank() -> "Password is required"
            formState.password.length < 6 -> "Use at least 6 characters"
            else -> null
        }
    } else null
    val confirmPasswordError = if (confirmPasswordTouched || submitAttempted) {
        when {
            formState.confirmPassword.isBlank() -> "Confirm your password"
            formState.confirmPassword != formState.password -> "Passwords do not match"
            else -> null
        }
    } else null

    val triggerSubmit = {
        submitAttempted = true
        focusManager.clearFocus()
        onSubmit()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg)
    ) {
        HostelAmbientBackdrop(tokens = tokens)

        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = "Complete Profile",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = tokens.headingInk
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    )
                )
            },
            bottomBar = {
                Surface(
                    color = tokens.cardSurface.copy(alpha = 0.96f),
                    tonalElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                    ) {
                        HorizontalDivider(color = tokens.dividerHairline, thickness = 1.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LoadingButton(
                                onClick = triggerSubmit,
                                modifier = Modifier
                                    .widthIn(max = 560.dp)
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 54.dp)
                                    .testTag("onboarding_submit_button"),
                                loading = formState.isLoading,
                                shape = ShapeInnerSlot
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Complete Profile", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            },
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
                        .widthIn(max = 560.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .imeNestedScroll()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HostelEmblemMedallion(
                            backgroundColor = tokens.brandContainerActive,
                            iconTint = tokens.onBrandContainerActive,
                            icon = Icons.Default.PersonAdd,
                            size = 76.dp,
                            iconSize = 32.dp
                        )
                        Text(
                            text = "Set Up Your Account",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = tokens.headingInk
                        )
                    }

                    // ─── Personal Details Bento Card
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionTitle("Personal Details")
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = ShapeHeroCard,
                            color = tokens.cardSurface,
                            tonalElevation = 1.dp,
                            shadowElevation = if (tokens.isDark) 0.dp else 2.dp,
                            border = BorderStroke(1.dp, tokens.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = formState.name,
                                    onValueChange = {
                                        onFormEvent { state -> state.copy(name = it.uppercase(), errorMessage = null) }
                                    },
                                    label = { Text("Full Name") },
                                    isError = nameError != null,
                                    supportingText = nameError?.let { msg -> { Text(msg) } },
                                    shape = ShapeInnerSlot,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged {
                                            if (it.isFocused) nameFocused = true
                                            else if (nameFocused) nameTouched = true
                                        }
                                        .testTag("onboarding_name")
                                        .semantics {
                                            contentType = ContentType.PersonFullName
                                            if (nameError != null) error(nameError)
                                        },
                                    singleLine = true,
                                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) })
                                )

                                OutlinedTextField(
                                    value = formState.initial,
                                    onValueChange = {
                                        onFormEvent { state -> state.copy(initial = it.uppercase(), errorMessage = null) }
                                    },
                                    label = { Text("Initial") },
                                    isError = initialError != null,
                                    supportingText = initialError?.let { msg -> { Text(msg) } },
                                    shape = ShapeInnerSlot,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged {
                                            if (it.isFocused) initialFocused = true
                                            else if (initialFocused) initialTouched = true
                                        }
                                        .testTag("onboarding_initial")
                                        .semantics {
                                            if (initialError != null) error(initialError)
                                        },
                                    singleLine = true,
                                    leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) })
                                )

                                OutlinedTextField(
                                    value = formState.email,
                                    onValueChange = {
                                        onFormEvent { state -> state.copy(email = it, errorMessage = null) }
                                    },
                                    label = { Text("Email Address") },
                                    isError = emailError != null,
                                    supportingText = emailError?.let { msg -> { Text(msg) } },
                                    shape = ShapeInnerSlot,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged {
                                            if (it.isFocused) emailFocused = true
                                            else if (emailFocused) emailTouched = true
                                        }
                                        .testTag("onboarding_email")
                                        .semantics {
                                            contentType = ContentType.EmailAddress
                                            if (emailError != null) error(emailError)
                                        },
                                    singleLine = true,
                                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) })
                                )

                                OutlinedTextField(
                                    value = formState.phone,
                                    onValueChange = { value ->
                                        val cleaned = value.filter { it.isDigit() || it == '+' || it == ' ' }.take(16)
                                        onFormEvent { state -> state.copy(phone = cleaned, errorMessage = null) }
                                    },
                                    label = { Text("Mobile Number") },
                                    isError = phoneError != null,
                                    supportingText = {
                                        Text(phoneError ?: "The hostel office uses this to contact you")
                                    },
                                    shape = ShapeInnerSlot,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged {
                                            if (it.isFocused) phoneFocused = true
                                            else if (phoneFocused) phoneTouched = true
                                        }
                                        .testTag("onboarding_phone")
                                        .semantics {
                                            contentType = ContentType.PhoneNumber
                                            if (phoneError != null) error(phoneError)
                                        },
                                    singleLine = true,
                                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Phone,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) })
                                )
                            }
                        }
                    }

                    // ─── Gender Bento Card
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionTitle("Hostel Wing / Gender")
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = ShapeHeroCard,
                            color = tokens.cardSurface,
                            tonalElevation = 1.dp,
                            shadowElevation = if (tokens.isDark) 0.dp else 2.dp,
                            border = BorderStroke(1.dp, tokens.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val genderOptions = listOf("Male", "Female")
                                val selectedGenderIndex = when (formState.gender) {
                                    "MALE" -> 0
                                    "FEMALE" -> 1
                                    else -> -1
                                }
                                SingleChoiceSegmentedButtonRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    genderOptions.forEachIndexed { index, label ->
                                        SegmentedButton(
                                            selected = index == selectedGenderIndex,
                                            onClick = {
                                                onFormEvent { it.copy(gender = label.uppercase()) }
                                            },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = genderOptions.size
                                            ),
                                            colors = SegmentedButtonDefaults.colors(
                                                activeContainerColor = tokens.brandContainerActive,
                                                activeContentColor = tokens.onBrandContainerActive
                                            )
                                        ) {
                                            Text(label, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ─── Security Bento Card
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionTitle("Set Password")
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = ShapeHeroCard,
                            color = tokens.cardSurface,
                            tonalElevation = 1.dp,
                            shadowElevation = if (tokens.isDark) 0.dp else 2.dp,
                            border = BorderStroke(1.dp, tokens.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                var passwordVisible by rememberSaveable { mutableStateOf(false) }
                                var confirmPasswordVisible by rememberSaveable { mutableStateOf(false) }

                                OutlinedTextField(
                                    value = formState.password,
                                    onValueChange = {
                                        onFormEvent { state -> state.copy(password = it, errorMessage = null) }
                                    },
                                    label = { Text("New Password") },
                                    isError = passwordError != null,
                                    supportingText = passwordError?.let { msg -> { Text(msg) } },
                                    shape = ShapeInnerSlot,
                                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { passwordVisible = !passwordVisible },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged {
                                            if (it.isFocused) passwordFocused = true
                                            else if (passwordFocused) passwordTouched = true
                                        }
                                        .testTag("onboarding_password")
                                        .semantics {
                                            contentType = ContentType.NewPassword
                                            if (passwordError != null) error(passwordError)
                                        },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) })
                                )

                                OutlinedTextField(
                                    value = formState.confirmPassword,
                                    onValueChange = {
                                        onFormEvent { state -> state.copy(confirmPassword = it, errorMessage = null) }
                                    },
                                    label = { Text("Confirm Password") },
                                    isError = confirmPasswordError != null,
                                    supportingText = confirmPasswordError?.let { msg -> { Text(msg) } },
                                    shape = ShapeInnerSlot,
                                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                    visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { confirmPasswordVisible = !confirmPasswordVisible },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = if (confirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                contentDescription = if (confirmPasswordVisible) "Hide password" else "Show password"
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged {
                                            if (it.isFocused) confirmPasswordFocused = true
                                            else if (confirmPasswordFocused) confirmPasswordTouched = true
                                        }
                                        .testTag("onboarding_confirm_password")
                                        .semantics {
                                            if (confirmPasswordError != null) error(confirmPasswordError)
                                        },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { triggerSubmit() })
                                )

                                formState.errorMessage?.let { error ->
                                    Text(
                                        text = error,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                                    )
                                }
                                if (uiState is UiState.Error) {
                                    Text(
                                        text = uiState.message,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Preview(name = "Onboarding Light", device = "spec:width=390dp,height=844dp,dpi=320", showBackground = true)
@Preview(
    name = "Onboarding Dark",
    device = "spec:width=390dp,height=844dp,dpi=320",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun OnboardingPreview() {
    GCESHostelTheme {
        OnboardingContent(
            formState = OnboardingFormState(
                name = "BARATH",
                initial = "B",
                email = "barath@example.com",
                gender = "MALE",
                password = "",
                confirmPassword = ""
            ),
            uiState = UiState.Idle,
            onFormEvent = {},
            onSubmit = {}
        )
    }
}