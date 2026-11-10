package com.barath.gceshostel.ui.screen

import android.annotation.SuppressLint
import androidx.compose.ui.graphics.Matrix
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.R
import com.barath.gceshostel.ui.common.UiEvent
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.theme.BoysCeruleanPalette
import com.barath.gceshostel.ui.theme.GirlsBlossomPalette
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.viewmodel.LoginEvent
import com.barath.gceshostel.ui.viewmodel.LoginFormState
import com.barath.gceshostel.ui.viewmodel.LoginViewModel

// =========================================================================
// 1. INVENTORY & TOKENS
// Target Screen & Symbols:
// File Path: app/src/main/java/com/barath/gceshostel/ui/screen/LoginScreen.kt
// Root Composable: LoginScreen
// Theme Variant Tokens: BoysCeruleanPalette & GirlsBlossomPalette (HostelPaletteTokens)
// =========================================================================

// Shared Geometry Tokens
private val BentoCardShape = RoundedCornerShape(28.dp)
private val TonalInputShape = RoundedCornerShape(18.dp)
private val PillSwitcherShape = RoundedCornerShape(100.dp)
private val DecorativeSquircleShape = RoundedCornerShape(28.dp)

val LocalHostelPalette get() = com.barath.gceshostel.ui.theme.LocalHostelTokens

/**
 * 12-lobed M3 scalloped cookie polygon definition.
 * Generated using AndroidX RoundedPolygon.star with 12 vertices,
 * an inner radius of 0.82f for soft scallops, and smooth corner roundings.
 */
private val ScallopedCookiePolygon = RoundedPolygon.star(
    numVerticesPerRadius = 12,
    innerRadius = 0.82f,
    rounding = CornerRounding(radius = 0.45f)
)

// =========================================================================
// 2. ENTRY POINT / ROUTE
// =========================================================================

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

// =========================================================================
// 3. MAIN COMPOSABLE: LoginScreen
// =========================================================================

@Composable
fun LoginScreen(
    formState: LoginFormState,
    isLoading: Boolean,
    onEvent: (LoginEvent) -> Unit,
    onForgotPassword: () -> Unit,
    paletteTokens: HostelPaletteTokens = BoysCeruleanPalette
) {
    val focusManager = LocalFocusManager.current
    var passwordVisible by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalHostelPalette provides paletteTokens) {
        val tokens = LocalHostelPalette.current

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.canvasBg)
                .semantics { testTagsAsResourceId = true }
        ) {
            // Background Decorative Shapes: Scalloped Cookie and Tilted Squircle
            ExpressiveDaylightBackdrop(
                tokens = tokens,
                modifier = Modifier.fillMaxSize()
            )

            // Scrollable Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                // Expressive Daylight Header (Crest Medallion + Greeting)
                ExpressiveDaylightHeader(tokens = tokens)

                Spacer(modifier = Modifier.height(28.dp))

                // Floating Bento Form Container
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 18.dp,
                            shape = BentoCardShape,
                            ambientColor = tokens.brandPrimary.copy(alpha = 0.06f),
                            spotColor = tokens.brandPrimary.copy(alpha = 0.10f)
                        )
                        .border(
                            width = 1.5.dp,
                            color = Color.White.copy(alpha = 0.85f),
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
                        // Spring-Loaded Tonal Role Pill (Student / Staff)
                        TonalPillSwitcher(
                            isStaffMode = formState.isStaffMode,
                            onToggleMode = { onEvent(LoginEvent.ToggleLoginMode(it)) },
                            enabled = !isLoading,
                            tokens = tokens
                        )

                        Spacer(modifier = Modifier.height(22.dp))

                        // Borderless Tonal Input Well: Register Number / User ID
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

                        Spacer(modifier = Modifier.height(16.dp))

                        // Borderless Tonal Input Well: Password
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
                                    enabled = !isLoading
                                ) {
                                    Icon(
                                        imageVector = image,
                                        contentDescription = if (passwordVisible) {
                                            stringResource(R.string.hide_password)
                                        } else {
                                            stringResource(R.string.show_password)
                                        },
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
                                    passwordVisible = false
                                    // [TODO: Agent A — connect to auth handler]
                                    onEvent(LoginEvent.OnLogin)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_password")
                                .semantics { contentType = ContentType.Password },
                            tokens = tokens
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Right-Aligned Recovery Pill
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Text(
                                text = stringResource(R.string.forgot_password),
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tokens.brandPrimary
                                ),
                                modifier = Modifier
                                    .clip(PillSwitcherShape)
                                    .clickable(enabled = !isLoading) { onForgotPassword() }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Tactile Saturated Primary CTA: LOGIN Button with 0.97x spring press-scale
                        TactilePrimaryLoginButton(
                            text = stringResource(R.string.login_button),
                            isLoading = isLoading,
                            onClick = {
                                focusManager.clearFocus()
                                passwordVisible = false
                                // [TODO: Agent A — connect to auth handler]
                                onEvent(LoginEvent.OnLogin)
                            },
                            tokens = tokens,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

// =========================================================================
// 4. SUB-COMPONENTS
// =========================================================================

/**
 * Expressive Daylight Backdrop.
 * Caches the 12-lobed M3 scalloped cookie path across recompositions so keyboard
 * appearances and text entries never recompute vector geometry.
 */
@Composable
fun ExpressiveDaylightBackdrop(
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    // 12-lobed M3 scalloped cookie path caching:
    // ScallopedCookiePolygon generates the star geometry once, then transformed to pixel bounds.
    val rawPolygonPath = remember { ScallopedCookiePolygon.toPath().asComposePath() }

    Box(modifier = modifier) {
        // Scalloped cookie on top-left behind crest
        Canvas(
            modifier = Modifier
                .size(240.dp)
                .offset(x = (-40).dp, y = (-20).dp)
                .graphicsLayer {
                    // Render decorative header shape in hardware layer for silky compositing
                    clip = false
                }
        ) {
            val sizePx = size.minDimension * 1.2f
            val left = size.width / 2f - sizePx / 2f
            val top = size.height / 2f - sizePx / 2f

            val matrix = Matrix().apply {
                translate(left, top)
                scale(sizePx, sizePx)
            }
            val finalPath = Path().apply {
                addPath(rawPolygonPath)
                transform(matrix)
            }
            drawPath(path = finalPath, color = tokens.blobAccentPrimary, style = Fill)
        }

        // Tilted squircle on top-right
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 36.dp, y = 40.dp)
                .size(150.dp)
                .rotate(-14f)
                .clip(DecorativeSquircleShape)
                .background(tokens.blobAccentSecondary)
                .graphicsLayer {
                    // Hardware layer isolation for rotated background squircle
                }
        )
    }
}

/**
 * Expressive Daylight Header with Crest Halo Medallion and Two-Tone Welcome Greeting.
 */
@Composable
fun ExpressiveDaylightHeader(
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Crest Halo Medallion: 108dp circular pure-white badge with CrestGoldHalo border & soft shadow
        Box(
            modifier = Modifier
                .size(108.dp)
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
            Image(
                painter = painterResource(id = R.drawable.gces),
                contentDescription = stringResource(R.string.gces_logo_description),
                modifier = Modifier.size(80.dp),
                contentScale = ContentScale.Fit
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Two-Tone Hostel Header: Welcome (30sp ExtraBold, -0.02em) & Subtitle (15sp Medium)
        Text(
            text = stringResource(R.string.welcome),
            style = TextStyle(
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.02).sp,
                color = tokens.headingInk
            )
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = stringResource(R.string.sign_in_subtitle),
            style = TextStyle(
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp,
                color = tokens.subtitleInk
            )
        )
    }
}

/**
 * Spring-Loaded Tonal Role Pill Switcher (Student / Staff).
 * Physics:
 * - Spring specification: dampingRatio = 0.72f, stiffness = 480f for snappy Duolingo-like tactility.
 * - Hardware layer rendering enabled on the sliding capsule thumb.
 * - Thumb position offset read and applied via graphicsLayer translation lambda to prevent form relayouts.
 */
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
                dampingRatio = 0.72f,
                stiffness = 480f
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(PillSwitcherShape)
            .background(tokens.tonalWellFill)
            .padding(4.dp)
    ) {
        // Sliding Active Capsule Thumb
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.5f)
                .graphicsLayer {
                    // Translation is computed inside graphicsLayer lambda to prevent relayout passes
                    translationX = animatedProgress.value * size.width
                }
                .clip(PillSwitcherShape)
                .background(tokens.brandPrimary)
        )

        // Labels Row
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(PillSwitcherShape)
                    .clickable(
                        enabled = enabled,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onToggleMode(false) },
                contentAlignment = Alignment.Center
            ) {
                val studentColor by animateColorAsState(
                    targetValue = if (!isStaffMode) Color.White else tokens.subtitleInk,
                    animationSpec = tween(durationMillis = 200),
                    label = "StudentTextColor"
                )
                Text(
                    text = stringResource(R.string.student_tab),
                    style = TextStyle(
                        fontSize = 15.sp,
                        fontWeight = if (!isStaffMode) FontWeight.Bold else FontWeight.SemiBold,
                        color = studentColor
                    )
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(PillSwitcherShape)
                    .clickable(
                        enabled = enabled,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onToggleMode(true) },
                contentAlignment = Alignment.Center
            ) {
                val staffColor by animateColorAsState(
                    targetValue = if (isStaffMode) Color.White else tokens.subtitleInk,
                    animationSpec = tween(durationMillis = 200),
                    label = "StaffTextColor"
                )
                Text(
                    text = stringResource(R.string.staff_tab),
                    style = TextStyle(
                        fontSize = 15.sp,
                        fontWeight = if (isStaffMode) FontWeight.Bold else FontWeight.SemiBold,
                        color = staffColor
                    )
                )
            }
        }
    }
}

/**
 * Borderless Tonal Input Well.
 * Unfocused: Borderless fill with TonalWellFill, contrast against CardSurface.
 * Focused: Smooth transition to #FFFFFF fill with a 2dp BrandPrimary animated border stroke.
 */
@Composable
fun BorderlessTonalInputWell(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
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

    val containerBackground by animateColorAsState(
        targetValue = if (isFocused) Color.White else tokens.tonalWellFill,
        animationSpec = tween(durationMillis = 180),
        label = "InputBgColor"
    )

    val borderStrokeColor by animateColorAsState(
        targetValue = when {
            errorMessage != null -> MaterialTheme.colorScheme.error
            isFocused -> tokens.brandPrimary
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 180),
        label = "InputBorderColor"
    )

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(TonalInputShape)
                .background(containerBackground)
                .border(
                    width = if (isFocused || errorMessage != null) 2.dp else 0.dp,
                    color = borderStrokeColor,
                    shape = TonalInputShape
                )
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // BrandPrimary-tinted leading icon
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (isFocused) tokens.brandPrimary else tokens.subtitleInk.copy(alpha = 0.8f),
                    modifier = Modifier.size(22.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = TextStyle(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Normal,
                                color = tokens.subtitleInk.copy(alpha = 0.55f)
                            )
                        )
                    }

                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        enabled = enabled,
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 15.sp,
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
                    Spacer(modifier = Modifier.width(8.dp))
                    trailingContent()
                }
            }
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                style = TextStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier.padding(start = 16.dp, top = 4.dp)
            )
        }
    }
}

/**
 * Duolingo-style Saturated Primary Login Button.
 * Features:
 * - 56dp height in TonalInputShape (18dp).
 * - Solid BrandPrimary fill (#00668A / #9C1D56) with bold white uppercase copy and +0.06em tracking.
 * - 0.97x spring press-scale response evaluated purely inside graphicsLayer to avoid relayouts.
 */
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
        shape = TonalInputShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = tokens.brandPrimary,
            contentColor = Color.White,
            disabledContainerColor = tokens.brandPrimary.copy(alpha = 0.65f),
            disabledContentColor = Color.White.copy(alpha = 0.8f)
        ),
        interactionSource = interactionSource,
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.graphicsLayer {
            // Read scale inside graphicsLayer lambda to prevent relayout passes
            scaleX = scale
            scaleY = scale
        }
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = Color.White,
                strokeWidth = 2.5.dp
            )
        } else {
            Text(
                text = text.uppercase(),
                style = TextStyle(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.06.sp,
                    color = Color.White
                )
            )
        }
    }
}

// =========================================================================
// 5. SIDE-BY-SIDE PREVIEWS (Boys Cerulean & Girls Blossom)
// =========================================================================

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Preview(name = "Boys Cerulean Variant", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun LoginPreviewBoys() {
    com.barath.gceshostel.ui.theme.GCESHostelTheme(isFemale = false) {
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
    com.barath.gceshostel.ui.theme.GCESHostelTheme(isFemale = true) {
        LoginScreen(
            formState = LoginFormState(registerNo = "830123104002", password = ""),
            isLoading = false,
            onEvent = {},
            onForgotPassword = {},
            paletteTokens = GirlsBlossomPalette
        )
    }
}
