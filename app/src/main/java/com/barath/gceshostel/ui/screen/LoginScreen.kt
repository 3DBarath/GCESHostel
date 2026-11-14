package com.barath.gceshostel.ui.screen

import android.annotation.SuppressLint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.theme.BoysCeruleanPalette
import com.barath.gceshostel.ui.theme.DisplayFontFamily
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.GirlsBlossomPalette
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.viewmodel.LoginEvent
import com.barath.gceshostel.ui.viewmodel.LoginFormState
import com.barath.gceshostel.ui.viewmodel.LoginResult
import com.barath.gceshostel.ui.viewmodel.LoginViewModel

val LocalHostelPalette get() = LocalHostelTokens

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
                is UiEvent.ShowToast -> onShowToast(event.message)
                else -> {}
            }
        }
    }

    LaunchedEffect(uiState) {
        when (val currentUiState = uiState) {
            is UiState.Success -> {
                autofillManager?.commit()
                when (val result = currentUiState.data) {
                    is LoginResult.Success -> {
                        onNavHome()
                        viewModel.resetState()
                    }
                    is LoginResult.OnboardingRequired -> {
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
            else -> {}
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
    onForgotPassword: () -> Unit,
    paletteTokens: HostelPaletteTokens? = null
) {
    val focusManager = LocalFocusManager.current
    var passwordVisible by remember { mutableStateOf(false) }
    val resolvedTokens = paletteTokens ?: LocalHostelTokens.current

    CompositionLocalProvider(LocalHostelTokens provides resolvedTokens) {
        val tokens = LocalHostelTokens.current

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.canvasBg)
                .semantics { testTagsAsResourceId = true },
            contentAlignment = Alignment.Center
        ) {
            ExpressiveDaylightBackdrop(
                tokens = tokens,
                modifier = Modifier.fillMaxSize()
            )

            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ExpressiveDaylightHeader(tokens = tokens)

                Spacer(modifier = Modifier.height(28.dp))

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
                        TonalPillSwitcher(
                            isStaffMode = formState.isStaffMode,
                            onToggleMode = { onEvent(LoginEvent.ToggleLoginMode(it)) },
                            enabled = !isLoading,
                            tokens = tokens
                        )

                        Spacer(modifier = Modifier.height(22.dp))

                        BorderlessTonalInputWell(
                            value = formState.registerNo,
                            onValueChange = {
                                onEvent(
                                    LoginEvent.OnRegisterNoChange(
                                        if (formState.isStaffMode) it.trim() else it.filter { c -> c.isDigit() }
                                    )
                                )
                            },
                            label = if (formState.isStaffMode) {
                                stringResource(R.string.staff_user_id_label)
                            } else {
                                stringResource(R.string.roll_number_label)
                            },
                            placeholder = if (formState.isStaffMode) {
                                stringResource(R.string.staff_id_placeholder)
                            } else {
                                stringResource(R.string.roll_number_placeholder)
                            },
                            leadingIcon = Icons.Default.Person,
                            errorMessage = formState.registerNoError,
                            enabled = !isLoading,
                            keyboardOptions = KeyboardOptions(
                                imeAction = ImeAction.Next,
                                keyboardType = if (formState.isStaffMode) KeyboardType.Text else KeyboardType.Number
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_username")
                                .semantics { contentType = ContentType.Username },
                            tokens = tokens
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        BorderlessTonalInputWell(
                            value = formState.password,
                            onValueChange = { onEvent(LoginEvent.OnPasswordChange(it)) },
                            label = stringResource(R.string.password_label),
                            placeholder = stringResource(R.string.password_label),
                            leadingIcon = Icons.Default.Lock,
                            errorMessage = formState.passwordError,
                            enabled = !isLoading,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingContent = {
                                val image = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    enabled = !isLoading,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = image,
                                        contentDescription = if (passwordVisible) {
                                            stringResource(R.string.hide_password)
                                        } else {
                                            stringResource(R.string.show_password)
                                        },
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
                                    passwordVisible = false
                                    onEvent(LoginEvent.OnLogin)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_password")
                                .semantics { contentType = ContentType.Password },
                            tokens = tokens
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            TextButton(
                                onClick = onForgotPassword,
                                enabled = !isLoading,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("login_forgot_password_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.forgot_password),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.brandPrimary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        TactilePrimaryLoginButton(
                            text = stringResource(R.string.login_button),
                            isLoading = isLoading,
                            onClick = {
                                focusManager.clearFocus()
                                passwordVisible = false
                                onEvent(LoginEvent.OnLogin)
                            },
                            tokens = tokens,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("login_submit_button")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun ExpressiveDaylightBackdrop(
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    HostelAmbientBackdrop(tokens = tokens, modifier = modifier)
}

@Composable
fun ExpressiveDaylightHeader(
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .border(
                    width = 2.dp,
                    color = tokens.crestGoldHalo,
                    shape = CircleShape
                )
                .clip(CircleShape)
                .background(tokens.cardSurface),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.gces),
                contentDescription = stringResource(R.string.gces_logo_description),
                modifier = Modifier.size(72.dp),
                contentScale = ContentScale.Fit
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.welcome),
            style = MaterialTheme.typography.displaySmall.copy(
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = tokens.headingInk
        )
    }
}

@Composable
fun TonalPillSwitcher(
    isStaffMode: Boolean,
    onToggleMode: (Boolean) -> Unit,
    enabled: Boolean,
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    val targetIndex = if (isStaffMode) 1f else 0f
    val animatedProgress = remember { Animatable(targetIndex) }

    LaunchedEffect(isStaffMode) {
        animatedProgress.animateTo(
            targetValue = if (isStaffMode) 1f else 0f,
            animationSpec = spring(
                dampingRatio = 0.74f,
                stiffness = 460f
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(ShapePill)
            .background(tokens.tonalWellFill)
            .border(1.dp, tokens.cardBorder, ShapePill)
            .padding(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.5f)
                .graphicsLayer {
                    translationX = animatedProgress.value * size.width
                }
                .clip(ShapePill)
                .background(tokens.brandPrimary)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(ShapePill)
                    .testTag("login_mode_student")
                    .clickable(enabled = enabled, role = Role.Tab) { onToggleMode(false) },
                contentAlignment = Alignment.Center
            ) {
                val studentColor by animateColorAsState(
                    targetValue = if (!isStaffMode) tokens.onBrandPrimary else tokens.subtitleInk,
                    animationSpec = tween(durationMillis = 180),
                    label = "StudentTextColor"
                )
                Text(
                    text = stringResource(R.string.student_tab),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (!isStaffMode) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = studentColor
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(ShapePill)
                    .testTag("login_mode_staff")
                    .clickable(enabled = enabled, role = Role.Tab) { onToggleMode(true) },
                contentAlignment = Alignment.Center
            ) {
                val staffColor by animateColorAsState(
                    targetValue = if (isStaffMode) tokens.onBrandPrimary else tokens.subtitleInk,
                    animationSpec = tween(durationMillis = 180),
                    label = "StaffTextColor"
                )
                Text(
                    text = stringResource(R.string.staff_tab),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isStaffMode) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = staffColor
                )
            }
        }
    }
}

@Composable
fun BorderlessTonalInputWell(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    leadingIcon: ImageVector,
    errorMessage: String?,
    enabled: Boolean,
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingContent: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    var isFocused by remember { mutableStateOf(false) }

    val focusedSurface = if (tokens.isDark) tokens.canvasElevated else tokens.cardSurface
    val containerBackground by animateColorAsState(
        targetValue = if (isFocused) focusedSurface else tokens.tonalWellFill,
        animationSpec = tween(durationMillis = 180),
        label = "InputBgColor"
    )

    val borderStrokeColor by animateColorAsState(
        targetValue = when {
            errorMessage != null -> MaterialTheme.colorScheme.error
            isFocused -> tokens.brandPrimary
            else -> tokens.cardBorder
        },
        animationSpec = tween(durationMillis = 180),
        label = "InputBorderColor"
    )

    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (errorMessage != null) MaterialTheme.colorScheme.error else tokens.bodyInk,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(ShapeInnerSlot)
                .background(containerBackground)
                .border(
                    width = if (isFocused || errorMessage != null) 1.5.dp else 1.dp,
                    color = borderStrokeColor,
                    shape = ShapeInnerSlot
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (isFocused) tokens.brandPrimary else tokens.subtitleInk,
                    modifier = Modifier.size(20.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.subtitleInk.copy(alpha = 0.65f)
                        )
                    }

                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        enabled = enabled,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Medium,
                            color = tokens.headingInk
                        ),
                        cursorBrush = SolidColor(tokens.brandPrimary),
                        visualTransformation = visualTransformation,
                        keyboardOptions = keyboardOptions,
                        keyboardActions = keyboardActions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isFocused = it.isFocused }
                    )
                }

                if (trailingContent != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    trailingContent()
                }
            }
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp)
            )
        }
    }
}

@Composable
fun TactilePrimaryLoginButton(
    text: String,
    isLoading: Boolean,
    onClick: () -> Unit,
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !isLoading) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "ButtonPressScale"
    )

    Button(
        onClick = onClick,
        enabled = !isLoading,
        shape = ShapeInnerSlot,
        colors = ButtonDefaults.buttonColors(
            containerColor = tokens.brandPrimary,
            contentColor = tokens.onBrandPrimary,
            disabledContainerColor = tokens.brandPrimary.copy(alpha = 0.6f),
            disabledContentColor = tokens.onBrandPrimary.copy(alpha = 0.8f)
        ),
        interactionSource = interactionSource,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = tokens.onBrandPrimary,
                strokeWidth = 2.5.dp
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                color = tokens.onBrandPrimary
            )
        }
    }
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Preview(name = "Boys Cerulean Variant", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun LoginPreviewBoys() {
    GCESHostelTheme(isFemale = false) {
        LoginScreen(
            formState = LoginFormState(registerNo = "830123104001", password = ""),
            isLoading = false,
            onEvent = {},
            onForgotPassword = {},
            paletteTokens = BoysCeruleanPalette
        )
    }
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Preview(name = "Girls Blossom Variant", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun LoginPreviewGirls() {
    GCESHostelTheme(isFemale = true) {
        LoginScreen(
            formState = LoginFormState(registerNo = "830123104002", password = ""),
            isLoading = false,
            onEvent = {},
            onForgotPassword = {},
            paletteTokens = GirlsBlossomPalette
        )
    }
}
