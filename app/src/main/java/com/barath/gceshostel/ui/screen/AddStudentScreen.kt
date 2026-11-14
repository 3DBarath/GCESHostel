package com.barath.gceshostel.ui.screen

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.util.InputValidator
import com.barath.gceshostel.ui.viewmodel.StudentAdjustmentUiState
import com.barath.gceshostel.ui.viewmodel.StudentAdjustmentViewModel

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

    Box(modifier = Modifier.fillMaxSize()) {
        HostelAmbientBackdrop(tokens = tokens)

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    shape = ShapePill,
                    color = tokens.cardSurface,
                    tonalElevation = 2.dp,
                    shadowElevation = if (tokens.isDark) 0.dp else 4.dp,
                    border = BorderStroke(1.dp, tokens.cardBorder)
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
                                .minimumInteractiveComponentSize()
                                .testTag("add_student_back_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(tokens.tonalWellFill),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = tokens.brandPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        Text(
                            text = "Add Student Registration",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = tokens.headingInk
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (isMale) {
                        Surface(
                            shape = ShapePill,
                            color = tokens.cardSurface,
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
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
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("add_student_single_tab"),
                                    onClick = { selectedTab = 0 }
                                )

                                AddStudentTabCapsule(
                                    title = "Bulk Range",
                                    isSelected = selectedTab == 1,
                                    icon = Icons.Default.Groups,
                                    tokens = tokens,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("add_student_bulk_tab"),
                                    onClick = { selectedTab = 1 }
                                )
                            }
                        }
                    }

                    if (selectedTab == 0) {
                        Surface(
                            color = tokens.cardSurface,
                            shape = ShapeBentoTile,
                            border = BorderStroke(1.dp, tokens.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = ShapeInnerSlot,
                                        color = tokens.tonalWellFill,
                                        modifier = Modifier.size(40.dp)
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

                                val regValidation = if (regnoInput.isNotBlank()) {
                                    InputValidator.validateRegNo(regnoInput)
                                } else {
                                    InputValidator.ValidationResult.Valid
                                }
                                val isRegError = (regnoInput.isNotBlank() && regValidation is InputValidator.ValidationResult.Invalid) || uiState.regNoError != null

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
                                        uiState.regNoError ?: (regValidation as? InputValidator.ValidationResult.Invalid)?.reason ?: ""
                                    } else null,
                                    tokens = tokens,
                                    modifier = Modifier.testTag("add_student_regno_input")
                                )

                                var deptInput by remember { mutableStateOf("") }
                                var yearInput by remember { mutableStateOf("") }
                                val genderInput = uiState.userGender

                                if (isHead) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        val deptVal = if (deptInput.isNotBlank()) {
                                            InputValidator.validateDept(deptInput)
                                        } else {
                                            InputValidator.ValidationResult.Valid
                                        }
                                        val isDeptError = (deptInput.isNotBlank() && deptVal is InputValidator.ValidationResult.Invalid) || uiState.deptError != null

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
                                                uiState.deptError ?: (deptVal as? InputValidator.ValidationResult.Invalid)?.reason ?: ""
                                            } else null,
                                            tokens = tokens,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("add_student_dept_input")
                                        )

                                        val yearVal = if (yearInput.isNotBlank()) {
                                            InputValidator.validateYear(yearInput)
                                        } else {
                                            InputValidator.ValidationResult.Valid
                                        }
                                        val isYearError = (yearInput.isNotBlank() && yearVal is InputValidator.ValidationResult.Invalid) || uiState.yearError != null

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
                                                uiState.yearError ?: (yearVal as? InputValidator.ValidationResult.Invalid)?.reason ?: ""
                                            } else null,
                                            tokens = tokens,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("add_student_year_input")
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = ShapeInnerSlot,
                                        color = tokens.tonalWellFill,
                                        border = BorderStroke(1.dp, tokens.cardBorder),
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
                                    enabled = InputValidator.validateRegNo(regnoInput) is InputValidator.ValidationResult.Valid &&
                                        (!isHead || (
                                            InputValidator.validateDept(deptInput) is InputValidator.ValidationResult.Valid &&
                                                InputValidator.validateYear(yearInput) is InputValidator.ValidationResult.Valid
                                            )),
                                    shape = ShapePill,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.brandPrimary,
                                        contentColor = tokens.onBrandPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("add_student_submit_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Register Student", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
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
}

@Composable
private fun AddStudentTabCapsule(
    title: String,
    isSelected: Boolean,
    icon: ImageVector,
    tokens: HostelPaletteTokens,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor = if (isSelected) tokens.brandContainerActive else Color.Transparent
    val contentColor = if (isSelected) tokens.onBrandContainerActive else tokens.subtitleInk

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(ShapePill)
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
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun AddStudentBulkSection(
    uiState: StudentAdjustmentUiState,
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
        shape = ShapeBentoTile,
        border = BorderStroke(1.dp, tokens.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = ShapeInnerSlot,
                    color = tokens.tonalWellFill,
                    modifier = Modifier.size(40.dp)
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
                val startVal = if (startReg.isNotBlank()) InputValidator.validateRegNo(startReg) else InputValidator.ValidationResult.Valid
                val isStartError = (startReg.isNotBlank() && startVal is InputValidator.ValidationResult.Invalid) || uiState.startRegError != null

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
                        uiState.startRegError ?: (startVal as? InputValidator.ValidationResult.Invalid)?.reason ?: ""
                    } else null,
                    tokens = tokens,
                    modifier = Modifier.weight(1f)
                )

                val endVal = if (endReg.isNotBlank()) InputValidator.validateRegNo(endReg) else InputValidator.ValidationResult.Valid
                val isEndError = (endReg.isNotBlank() && endVal is InputValidator.ValidationResult.Invalid) || uiState.endRegError != null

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
                        uiState.endRegError ?: (endVal as? InputValidator.ValidationResult.Invalid)?.reason ?: ""
                    } else null,
                    tokens = tokens,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val deptVal = if (dept.isNotBlank()) InputValidator.validateDept(dept) else InputValidator.ValidationResult.Valid
                val isDeptError = (dept.isNotBlank() && deptVal is InputValidator.ValidationResult.Invalid) || uiState.deptError != null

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
                        uiState.deptError ?: (deptVal as? InputValidator.ValidationResult.Invalid)?.reason ?: ""
                    } else null,
                    tokens = tokens,
                    modifier = Modifier.weight(1f)
                )

                val yearVal = if (year.isNotBlank()) InputValidator.validateYear(year) else InputValidator.ValidationResult.Valid
                val isYearError = (year.isNotBlank() && yearVal is InputValidator.ValidationResult.Invalid) || uiState.yearError != null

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
                        uiState.yearError ?: (yearVal as? InputValidator.ValidationResult.Invalid)?.reason ?: ""
                    } else null,
                    tokens = tokens,
                    modifier = Modifier.weight(1f)
                )
            }

            val isStartValid = InputValidator.validateRegNo(startReg) is InputValidator.ValidationResult.Valid
            val isEndValid = InputValidator.validateRegNo(endReg) is InputValidator.ValidationResult.Valid
            val isDeptValid = InputValidator.validateDept(dept) is InputValidator.ValidationResult.Valid
            val isYearValid = InputValidator.validateYear(year) is InputValidator.ValidationResult.Valid

            LoadingButton(
                onClick = {
                    val safeYear = year.toIntOrNull() ?: 1
                    onBulkAdd(startReg.trim(), endReg.trim(), dept.trim(), safeYear, "MALE")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("add_student_bulk_submit_button"),
                shape = ShapePill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.brandPrimary,
                    contentColor = tokens.onBrandPrimary
                ),
                loading = isLoading,
                enabled = isStartValid && isEndValid && isDeptValid && isYearValid
            ) {
                Text("Register Bundle Range", fontWeight = FontWeight.Bold)
            }
        }
    }
}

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
            shape = ShapeInnerSlot,
            color = tokens.tonalWellFill,
            border = BorderStroke(
                width = 1.dp,
                color = if (isError) tokens.scoreCoralInk else tokens.cardBorder
            ),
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
                            color = tokens.subtitleInk.copy(alpha = 0.55f)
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
                color = if (isError) tokens.scoreCoralInk else tokens.subtitleInk,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
    }
}
