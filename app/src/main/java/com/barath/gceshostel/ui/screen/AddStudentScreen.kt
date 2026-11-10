package com.barath.gceshostel.ui.screen

import android.util.Log
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.viewmodel.StudentAdjustmentViewModel

// Geometry Tokens
private val FormInputShape = RoundedCornerShape(18.dp)
private val FormCardShape = RoundedCornerShape(22.dp)
private val PillShape = RoundedCornerShape(100.dp)
private val TiltedSquircleShape = RoundedCornerShape(24.dp)

private val ScallopedBackdropPolygon = RoundedPolygon.star(
    numVerticesPerRadius = 12,
    innerRadius = 0.75f,
    rounding = CornerRounding(radius = 0.45f)
)

/**
 * AddStudentScreen:
 * Grounded in CanvasBg with organic scalloped backdrop halos, borderless tonal form wells (18dp),
 * tactile segmented mode capsule switches, and focused BrandPrimary highlights.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStudentScreen(
    userId: String,
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: StudentAdjustmentViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var regnoInput by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    val isMale = uiState.userGender == "MALE"
    val focusManager = LocalFocusManager.current

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            onShowToast(it)
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            onShowToast(it)
            Log.d("Error", it)
            viewModel.clearMessages()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg)
    ) {
        // 1. Organic Scalloped Backdrop Halos
        AddStudentBackdrop(tokens = tokens)

        Column(modifier = Modifier.fillMaxSize()) {
            // 2. Tactile Floating Top Bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = PillShape,
                        ambientColor = tokens.brandPrimary.copy(alpha = 0.05f),
                        spotColor = tokens.brandPrimary.copy(alpha = 0.10f)
                    ),
                shape = PillShape,
                color = tokens.cardSurface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(tokens.tonalWellFill)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = tokens.brandPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Text(
                        text = "Add Student Registration",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk
                    )
                }
            }

            // 3. Screen Form Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Tactile Mode Segmented Switch (Single Add vs Bulk Add)
                if (isMale) {
                    Surface(
                        shape = PillShape,
                        color = tokens.tonalWellFill,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AddStudentTabCapsule(
                                title = "Single Student",
                                isSelected = selectedTab == 0,
                                icon = Icons.Default.PersonAdd,
                                tokens = tokens,
                                modifier = Modifier.weight(1f),
                                onClick = { selectedTab = 0 }
                            )

                            AddStudentTabCapsule(
                                title = "Bulk Range",
                                isSelected = selectedTab == 1,
                                icon = Icons.Default.Groups,
                                tokens = tokens,
                                modifier = Modifier.weight(1f),
                                onClick = { selectedTab = 1 }
                            )
                        }
                    }
                }

                // Single Student Registration Form Card
                if (selectedTab == 0) {
                    Surface(
                        color = tokens.cardSurface,
                        shape = FormCardShape,
                        shadowElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = tokens.tonalWellFill,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.PersonAdd,
                                            contentDescription = null,
                                            tint = tokens.brandPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Individual Student Enrollment",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.headingInk
                                    )
                                    Text(
                                        text = "Add student credentials and academic assignment",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.subtitleInk
                                    )
                                }
                            }

                            val isHead = uiState.userRole == "HEAD" || uiState.userRole == "DEV_ADMIN"

                            val regValidation =
                                if (regnoInput.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateRegNo(
                                    regnoInput
                                ) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                            val isRegError =
                                (regnoInput.isNotBlank() && regValidation is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) || uiState.regNoError != null

                            // Borderless Tonal Registration Number Field
                            TonalBorderlessTextField(
                                value = regnoInput,
                                onValueChange = { regnoInput = it.uppercase() },
                                label = "Registration Number",
                                placeholder = "e.g., 23CS501",
                                enabled = !uiState.isLoading,
                                isError = isRegError,
                                keyboardOptions = KeyboardOptions(
                                    imeAction = if (isHead) ImeAction.Next else ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Next) },
                                    onDone = { focusManager.clearFocus() }
                                ),
                                supportingText = if (isRegError) {
                                    uiState.regNoError ?: (regValidation as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason ?: ""
                                } else null,
                                tokens = tokens
                            )

                            var deptInput by remember { mutableStateOf("") }
                            var yearInput by remember { mutableStateOf("") }
                            val genderInput = uiState.userGender

                            if (isHead) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val deptVal =
                                        if (deptInput.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateDept(
                                            deptInput
                                        ) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                                    val isDeptError =
                                        (deptInput.isNotBlank() && deptVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) || uiState.deptError != null

                                    TonalBorderlessTextField(
                                        value = deptInput,
                                        onValueChange = { deptInput = it.uppercase() },
                                        label = "Department",
                                        placeholder = "CS",
                                        enabled = !uiState.isLoading,
                                        isError = isDeptError,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                                        supportingText = if (isDeptError) {
                                            uiState.deptError ?: (deptVal as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason ?: ""
                                        } else null,
                                        tokens = tokens,
                                        modifier = Modifier.weight(1f)
                                    )

                                    val yearVal =
                                        if (yearInput.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateYear(
                                            yearInput
                                        ) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                                    val isYearError =
                                        (yearInput.isNotBlank() && yearVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) || uiState.yearError != null

                                    TonalBorderlessTextField(
                                        value = yearInput,
                                        onValueChange = { yearInput = it },
                                        label = "Year",
                                        placeholder = "1-4",
                                        enabled = !uiState.isLoading,
                                        isError = isYearError,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                        supportingText = if (isYearError) {
                                            uiState.yearError ?: (yearVal as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason ?: ""
                                        } else null,
                                        tokens = tokens,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                Surface(
                                    shape = FormInputShape,
                                    color = tokens.tonalWellFill.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Adding to your assigned class: ${uiState.classInfo}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = tokens.subtitleInk,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }

                            LoadingButton(
                                onClick = {
                                    if (regnoInput.isNotBlank()) {
                                        if (isHead) {
                                            val y = yearInput.toIntOrNull() ?: 1
                                            viewModel.addSingleStudentWithDetails(
                                                regnoInput.trim(),
                                                deptInput.trim(),
                                                y,
                                                genderInput
                                            )
                                        } else {
                                            viewModel.addSkeletonUser(regnoInput.trim())
                                        }
                                        regnoInput = ""
                                    }
                                },
                                loading = uiState.isLoading,
                                enabled = com.barath.gceshostel.ui.util.InputValidator.validateRegNo(regnoInput) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid &&
                                        (!isHead || (
                                                com.barath.gceshostel.ui.util.InputValidator.validateDept(deptInput) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid &&
                                                        com.barath.gceshostel.ui.util.InputValidator.validateYear(yearInput) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                                                )),
                                shape = PillShape,
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Icon(Icons.Default.Add, "Add", modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Register Student", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    // Bulk Range Enrollment Card
                    AddStudentBulkSection(
                        uiState = uiState,
                        isLoading = uiState.isLoading,
                        tokens = tokens,
                        onBulkAdd = { start: String, end: String, dept: String, year: Int, gender: String ->
                            viewModel.addBundleStudent(start, end, dept, year, gender)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddStudentTabCapsule(
    title: String,
    isSelected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor = if (isSelected) tokens.brandPrimary else Color.Transparent
    val contentColor = if (isSelected) Color.White else tokens.subtitleInk

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(PillShape)
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun AddStudentBulkSection(
    uiState: com.barath.gceshostel.ui.viewmodel.StudentAdjustmentUiState,
    isLoading: Boolean,
    tokens: HostelPaletteTokens,
    onBulkAdd: (start: String, end: String, dept: String, year: Int, gender: String) -> Unit
) {
    var startReg by remember { mutableStateOf("") }
    var endReg by remember { mutableStateOf("") }
    var dept by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    Surface(
        color = tokens.cardSurface,
        shape = FormCardShape,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = tokens.tonalWellFill,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Groups,
                            contentDescription = null,
                            tint = tokens.brandPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Bulk Batch Registration",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk
                    )
                    Text(
                        text = "Generate contiguous registration range in a single step",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val startVal =
                    if (startReg.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateRegNo(startReg) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                val isStartError =
                    (startReg.isNotBlank() && startVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) || uiState.startRegError != null

                TonalBorderlessTextField(
                    value = startReg,
                    onValueChange = { startReg = it.uppercase() },
                    label = "Start RegNo",
                    placeholder = "23CS501",
                    enabled = !isLoading,
                    isError = isStartError,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    supportingText = if (isStartError) {
                        uiState.startRegError ?: (startVal as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason ?: ""
                    } else null,
                    tokens = tokens,
                    modifier = Modifier.weight(1f)
                )

                val endVal =
                    if (endReg.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateRegNo(endReg) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                val isEndError =
                    (endReg.isNotBlank() && endVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) || uiState.endRegError != null

                TonalBorderlessTextField(
                    value = endReg,
                    onValueChange = { endReg = it.uppercase() },
                    label = "End RegNo",
                    placeholder = "23CS560",
                    enabled = !isLoading,
                    isError = isEndError,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    supportingText = if (isEndError) {
                        uiState.endRegError ?: (endVal as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason ?: ""
                    } else null,
                    tokens = tokens,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val deptVal =
                    if (dept.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateDept(dept) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                val isDeptError =
                    (dept.isNotBlank() && deptVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) || uiState.deptError != null

                TonalBorderlessTextField(
                    value = dept,
                    onValueChange = { dept = it.uppercase() },
                    label = "Dept",
                    placeholder = "CS",
                    enabled = !isLoading,
                    isError = isDeptError,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    supportingText = if (isDeptError) {
                        uiState.deptError ?: (deptVal as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason ?: ""
                    } else null,
                    tokens = tokens,
                    modifier = Modifier.weight(1f)
                )

                val yearVal =
                    if (year.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateYear(year) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                val isYearError =
                    (year.isNotBlank() && yearVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) || uiState.yearError != null

                TonalBorderlessTextField(
                    value = year,
                    onValueChange = { year = it },
                    label = "Year",
                    placeholder = "1-4",
                    enabled = !isLoading,
                    isError = isYearError,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    supportingText = if (isYearError) {
                        uiState.yearError ?: (yearVal as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason ?: ""
                    } else null,
                    tokens = tokens,
                    modifier = Modifier.weight(1f)
                )
            }

            val isStartValid =
                com.barath.gceshostel.ui.util.InputValidator.validateRegNo(startReg) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
            val isEndValid =
                com.barath.gceshostel.ui.util.InputValidator.validateRegNo(endReg) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
            val isDeptValid =
                com.barath.gceshostel.ui.util.InputValidator.validateDept(dept) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
            val isYearValid =
                com.barath.gceshostel.ui.util.InputValidator.validateYear(year) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid

            LoadingButton(
                onClick = {
                    val safeYear = year.toIntOrNull() ?: 1
                    onBulkAdd(startReg.trim(), endReg.trim(), dept.trim(), safeYear, "MALE")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary),
                loading = isLoading,
                enabled = isStartValid && isEndValid && isDeptValid && isYearValid
            ) {
                Text("Register Bundle Range", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * TonalBorderlessTextField:
 * High-craft borderless 18dp tonal well with focused BrandPrimary accents and zero harsh outlines.
 */
@Composable
fun TonalBorderlessTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    enabled: Boolean = true,
    singleLine: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            shape = FormInputShape,
            color = tokens.tonalWellFill,
            modifier = Modifier.fillMaxWidth()
        ) {
            TextField(
                value = value,
                onValueChange = onValueChange,
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                },
                placeholder = {
                    if (placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.subtitleInk.copy(alpha = 0.5f)
                        )
                    }
                },
                singleLine = singleLine,
                enabled = enabled,
                isError = isError,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.headingInk
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    errorContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    errorIndicatorColor = Color.Transparent,
                    cursorColor = tokens.brandPrimary,
                    focusedLabelColor = tokens.brandPrimary,
                    unfocusedLabelColor = tokens.subtitleInk
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (!supportingText.isNullOrBlank()) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.labelSmall,
                color = if (isError) Color(0xFFBA1A1A) else tokens.subtitleInk,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
    }
}

@Composable
private fun AddStudentBackdrop(
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier
) {
    val rawPolygonPath = remember { ScallopedBackdropPolygon.toPath().asComposePath() }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .size(240.dp)
                .offset(x = (-40).dp, y = (-30).dp)
                .graphicsLayer { clip = false }
        ) {
            val sizePx = size.minDimension * 1.15f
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
            drawPath(path = finalPath, color = tokens.blobAccentPrimary.copy(alpha = 0.85f), style = Fill)
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 25.dp, y = 15.dp)
                .size(140.dp)
                .rotate(-14f)
                .clip(TiltedSquircleShape)
                .background(tokens.blobAccentSecondary.copy(alpha = 0.75f))
        )
    }
}
