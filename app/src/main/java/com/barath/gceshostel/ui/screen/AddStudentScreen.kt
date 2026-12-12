package com.barath.gceshostel.ui.screen

import com.barath.gceshostel.domain.model.AdmissionInput
import com.barath.gceshostel.ui.components.AdmissionDetailsFields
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.components.HostelSegmentedTabBar
import com.barath.gceshostel.ui.components.HostelSegmentedTabItem
import com.barath.gceshostel.ui.components.HostelSubScreenScaffold
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.util.InputValidator
import com.barath.gceshostel.ui.viewmodel.StudentAdjustmentUiState
import com.barath.gceshostel.ui.viewmodel.StudentAdjustmentViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddStudentScreen(
    userId: String,
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: StudentAdjustmentViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var regnoInput by rememberSaveable { mutableStateOf("") }
    var regTouched by rememberSaveable { mutableStateOf(false) }
    var regHadFocus by remember { mutableStateOf(false) }
    var admission by remember { mutableStateOf(AdmissionInput()) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val isMale = uiState.userGender == "MALE"
    val focusManager = LocalFocusManager.current

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            regnoInput = ""
            regTouched = false
            admission = AdmissionInput()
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

    HostelSubScreenScaffold(
        title = "Add Student Registration",
        onNavBack = onNavigateBack,
        backButtonTestTag = "add_student_back_button"
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .imeNestedScroll()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (isMale) {
                    HostelSegmentedTabBar(
                        tabs = listOf(
                            HostelSegmentedTabItem(
                                label = "Single Student",
                                icon = Icons.Default.PersonAdd,
                                testTag = "add_student_single_tab"
                            ),
                            HostelSegmentedTabItem(
                                label = "Bulk Range",
                                icon = Icons.Default.Groups,
                                testTag = "add_student_bulk_tab"
                            )
                        ),
                        selectedIndex = selectedTab,
                        onTabSelected = { selectedTab = it },
                        height = 50.dp,
                        containerColor = tokens.cardSurface,
                        activePillColor = tokens.brandContainerActive,
                        activeContentColor = tokens.onBrandContainerActive
                    )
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
                                            text = "Enroll a single student",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.headingInk
                                        )
                                        Text(
                                            text = "Add student registration and class details",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tokens.subtitleInk
                                        )
                                    }
                                }

                                val isHead = uiState.userRole == "HEAD" || uiState.userRole == "DEV_ADMIN"

                                val regValidation = if (regTouched && regnoInput.isNotBlank()) {
                                    InputValidator.validateRegNo(regnoInput)
                                } else {
                                    InputValidator.ValidationResult.Valid
                                }
                                val isRegError = (regTouched && regnoInput.isNotBlank() && regValidation is InputValidator.ValidationResult.Invalid) || uiState.regNoError != null

                                TonalBorderlessTextField(
                                    value = regnoInput,
                                    onValueChange = {
                                        regnoInput = it.uppercase()
                                        regTouched = false
                                    },
                                    label = "Registration Number",
                                    placeholder = "e.g., 23CS501",
                                    enabled = !uiState.isLoading,
                                    isError = isRegError,
                                    keyboardOptions = KeyboardOptions(
                                        imeAction = if (isHead) ImeAction.Next else ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = {
                                            regTouched = true
                                            focusManager.moveFocus(FocusDirection.Next)
                                        },
                                        onDone = {
                                            regTouched = true
                                            focusManager.clearFocus()
                                        }
                                    ),
                                    supportingText = if (isRegError) {
                                        uiState.regNoError ?: (regValidation as? InputValidator.ValidationResult.Invalid)?.reason ?: ""
                                    } else null,
                                    tokens = tokens,
                                    modifier = Modifier
                                        .onFocusChanged { state ->
                                            if (regHadFocus && !state.isFocused) {
                                                regTouched = true
                                            }
                                            regHadFocus = state.isFocused
                                        }
                                        .testTag("add_student_regno_input")
                                )

                                var deptInput by rememberSaveable { mutableStateOf("") }
                                var deptTouched by rememberSaveable { mutableStateOf(false) }
                                var deptHadFocus by remember { mutableStateOf(false) }
                                var yearInput by rememberSaveable { mutableStateOf("") }
                                var yearTouched by rememberSaveable { mutableStateOf(false) }
                                var yearHadFocus by remember { mutableStateOf(false) }
                                val genderInput = uiState.userGender

                                if (isHead) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        val deptVal = if (deptTouched && deptInput.isNotBlank()) {
                                            InputValidator.validateDept(deptInput)
                                        } else {
                                            InputValidator.ValidationResult.Valid
                                        }
                                        val isDeptError = (deptTouched && deptInput.isNotBlank() && deptVal is InputValidator.ValidationResult.Invalid) || uiState.deptError != null

                                        TonalBorderlessTextField(
                                            value = deptInput,
                                            onValueChange = {
                                                deptInput = it.uppercase()
                                                deptTouched = false
                                            },
                                            label = "Department",
                                            placeholder = "CS",
                                            enabled = !uiState.isLoading,
                                            isError = isDeptError,
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                            keyboardActions = KeyboardActions(onNext = {
                                                deptTouched = true
                                                focusManager.moveFocus(FocusDirection.Next)
                                            }),
                                            supportingText = if (isDeptError) {
                                                uiState.deptError ?: (deptVal as? InputValidator.ValidationResult.Invalid)?.reason ?: ""
                                            } else null,
                                            tokens = tokens,
                                            modifier = Modifier
                                                .weight(1f)
                                                .onFocusChanged { state ->
                                                    if (deptHadFocus && !state.isFocused) {
                                                        deptTouched = true
                                                    }
                                                    deptHadFocus = state.isFocused
                                                }
                                                .testTag("add_student_dept_input")
                                        )

                                        val yearVal = if (yearTouched && yearInput.isNotBlank()) {
                                            InputValidator.validateYear(yearInput)
                                        } else {
                                            InputValidator.ValidationResult.Valid
                                        }
                                        val isYearError = (yearTouched && yearInput.isNotBlank() && yearVal is InputValidator.ValidationResult.Invalid) || uiState.yearError != null

                                        TonalBorderlessTextField(
                                            value = yearInput,
                                            onValueChange = {
                                                yearInput = it
                                                yearTouched = false
                                            },
                                            label = "Year",
                                            placeholder = "1-4",
                                            enabled = !uiState.isLoading,
                                            isError = isYearError,
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Number,
                                                imeAction = ImeAction.Done
                                            ),
                                            keyboardActions = KeyboardActions(onDone = {
                                                yearTouched = true
                                                focusManager.clearFocus()
                                            }),
                                            supportingText = if (isYearError) {
                                                uiState.yearError ?: (yearVal as? InputValidator.ValidationResult.Invalid)?.reason ?: ""
                                            } else null,
                                            tokens = tokens,
                                            modifier = Modifier
                                                .weight(1f)
                                                .onFocusChanged { state ->
                                                    if (yearHadFocus && !state.isFocused) {
                                                        yearTouched = true
                                                    }
                                                    yearHadFocus = state.isFocused
                                                }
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

                                AdmissionDetailsFields(value = admission, onChange = { admission = it })

                                val isSubmitEnabled = InputValidator.validateRegNo(regnoInput) is InputValidator.ValidationResult.Valid &&
                                    (!isHead || (
                                        InputValidator.validateDept(deptInput) is InputValidator.ValidationResult.Valid &&
                                            InputValidator.validateYear(yearInput) is InputValidator.ValidationResult.Valid
                                        ))

                                LoadingButton(
                                    onClick = {
                                        regTouched = true
                                        deptTouched = true
                                        yearTouched = true
                                        if (regnoInput.isNotBlank()) {
                                            if (isHead) {
                                                val y = yearInput.toIntOrNull() ?: 1
                                                viewModel.addSingleStudentWithDetails(
                                                    regnoInput.trim(),
                                                    deptInput.trim(),
                                                    y,
                                                    genderInput,
                                                    admission
                                                )
                                            } else {
                                                viewModel.addSkeletonUser(regnoInput.trim(), admission)
                                            }
                                        }
                                    },
                                    loading = uiState.isLoading,
                                    enabled = isSubmitEnabled,
                                    shape = ShapePill,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.brandPrimary,
                                        contentColor = tokens.onBrandPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 50.dp)
                                        .testTag("add_student_submit_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Register Student", fontWeight = FontWeight.Bold)
                                }

                                if (!isSubmitEnabled && !uiState.isLoading) {
                                    Text(
                                        text = if (isHead) {
                                            "Enter a valid registration number, department, and year (1–4) to continue."
                                        } else {
                                            "Enter a valid registration number to continue."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.subtitleInk
                                    )
                                }
                            }
                        }
                    } else {
                        AddStudentBulkSection(
                            uiState = uiState,
                            isLoading = uiState.isLoading,
                            tokens = tokens,
                            onBulkAdd = { start: String, end: String, dept: String, year: Int, gender: String, bulkAdmission: AdmissionInput ->
                                viewModel.addBundleStudent(start, end, dept, year, gender, bulkAdmission)
                            }
                        )
                    }
            }
        }
    }
}

@Composable
private fun AddStudentBulkSection(
    uiState: StudentAdjustmentUiState,
    isLoading: Boolean,
    tokens: HostelPaletteTokens,
    onBulkAdd: (start: String, end: String, dept: String, year: Int, gender: String, admission: AdmissionInput) -> Unit
) {
    var bulkAdmission by remember { mutableStateOf(AdmissionInput()) }
    var startReg by rememberSaveable { mutableStateOf("") }
    var startTouched by rememberSaveable { mutableStateOf(false) }
    var startHadFocus by remember { mutableStateOf(false) }
    var endReg by rememberSaveable { mutableStateOf("") }
    var endTouched by rememberSaveable { mutableStateOf(false) }
    var endHadFocus by remember { mutableStateOf(false) }
    var dept by rememberSaveable { mutableStateOf("") }
    var deptTouched by rememberSaveable { mutableStateOf(false) }
    var deptHadFocus by remember { mutableStateOf(false) }
    var year by rememberSaveable { mutableStateOf("") }
    var yearTouched by rememberSaveable { mutableStateOf(false) }
    var yearHadFocus by remember { mutableStateOf(false) }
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
                        text = "Enroll a roll-number range",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk
                    )
                    Text(
                        text = "Create accounts for a consecutive range of roll numbers",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val startVal = if (startTouched && startReg.isNotBlank()) InputValidator.validateRegNo(startReg) else InputValidator.ValidationResult.Valid
                val isStartError = (startTouched && startReg.isNotBlank() && startVal is InputValidator.ValidationResult.Invalid) || uiState.startRegError != null

                TonalBorderlessTextField(
                    value = startReg,
                    onValueChange = {
                        startReg = it.uppercase()
                        startTouched = false
                    },
                    label = "Start RegNo",
                    placeholder = "23CS501",
                    enabled = !isLoading,
                    isError = isStartError,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = {
                        startTouched = true
                        focusManager.moveFocus(FocusDirection.Next)
                    }),
                    supportingText = if (isStartError) {
                        uiState.startRegError ?: (startVal as? InputValidator.ValidationResult.Invalid)?.reason ?: ""
                    } else null,
                    tokens = tokens,
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { state ->
                            if (startHadFocus && !state.isFocused) startTouched = true
                            startHadFocus = state.isFocused
                        }
                )

                val endVal = if (endTouched && endReg.isNotBlank()) InputValidator.validateRegNo(endReg) else InputValidator.ValidationResult.Valid
                val isEndError = (endTouched && endReg.isNotBlank() && endVal is InputValidator.ValidationResult.Invalid) || uiState.endRegError != null

                TonalBorderlessTextField(
                    value = endReg,
                    onValueChange = {
                        endReg = it.uppercase()
                        endTouched = false
                    },
                    label = "End RegNo",
                    placeholder = "23CS560",
                    enabled = !isLoading,
                    isError = isEndError,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = {
                        endTouched = true
                        focusManager.moveFocus(FocusDirection.Next)
                    }),
                    supportingText = if (isEndError) {
                        uiState.endRegError ?: (endVal as? InputValidator.ValidationResult.Invalid)?.reason ?: ""
                    } else null,
                    tokens = tokens,
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { state ->
                            if (endHadFocus && !state.isFocused) endTouched = true
                            endHadFocus = state.isFocused
                        }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val deptVal = if (deptTouched && dept.isNotBlank()) InputValidator.validateDept(dept) else InputValidator.ValidationResult.Valid
                val isDeptError = (deptTouched && dept.isNotBlank() && deptVal is InputValidator.ValidationResult.Invalid) || uiState.deptError != null

                TonalBorderlessTextField(
                    value = dept,
                    onValueChange = {
                        dept = it.uppercase()
                        deptTouched = false
                    },
                    label = "Dept",
                    placeholder = "CS",
                    enabled = !isLoading,
                    isError = isDeptError,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = {
                        deptTouched = true
                        focusManager.moveFocus(FocusDirection.Next)
                    }),
                    supportingText = if (isDeptError) {
                        uiState.deptError ?: (deptVal as? InputValidator.ValidationResult.Invalid)?.reason ?: ""
                    } else null,
                    tokens = tokens,
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { state ->
                            if (deptHadFocus && !state.isFocused) deptTouched = true
                            deptHadFocus = state.isFocused
                        }
                )

                val yearVal = if (yearTouched && year.isNotBlank()) InputValidator.validateYear(year) else InputValidator.ValidationResult.Valid
                val isYearError = (yearTouched && year.isNotBlank() && yearVal is InputValidator.ValidationResult.Invalid) || uiState.yearError != null

                TonalBorderlessTextField(
                    value = year,
                    onValueChange = {
                        year = it
                        yearTouched = false
                    },
                    label = "Year",
                    placeholder = "1-4",
                    enabled = !isLoading,
                    isError = isYearError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = {
                        yearTouched = true
                        focusManager.clearFocus()
                    }),
                    supportingText = if (isYearError) {
                        uiState.yearError ?: (yearVal as? InputValidator.ValidationResult.Invalid)?.reason ?: ""
                    } else null,
                    tokens = tokens,
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { state ->
                            if (yearHadFocus && !state.isFocused) yearTouched = true
                            yearHadFocus = state.isFocused
                        }
                )
            }

            val isStartValid = InputValidator.validateRegNo(startReg) is InputValidator.ValidationResult.Valid
            val isEndValid = InputValidator.validateRegNo(endReg) is InputValidator.ValidationResult.Valid
            val isDeptValid = InputValidator.validateDept(dept) is InputValidator.ValidationResult.Valid
            val isYearValid = InputValidator.validateYear(year) is InputValidator.ValidationResult.Valid
            val isBulkEnabled = isStartValid && isEndValid && isDeptValid && isYearValid

            AdmissionDetailsFields(value = bulkAdmission, onChange = { bulkAdmission = it })

            LoadingButton(
                onClick = {
                    val safeYear = year.toIntOrNull() ?: 1
                    onBulkAdd(startReg.trim(), endReg.trim(), dept.trim(), safeYear, "MALE", bulkAdmission)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
                    .testTag("add_student_bulk_submit_button"),
                shape = ShapePill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.brandPrimary,
                    contentColor = tokens.onBrandPrimary
                ),
                loading = isLoading,
                enabled = isBulkEnabled
            ) {
                Text("Enroll range", fontWeight = FontWeight.Bold)
            }

            if (!isBulkEnabled && !isLoading) {
                Text(
                    text = "Enter valid start/end registration numbers, department, and year (1–4) to continue.",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.subtitleInk
                )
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
                color = if (isError) tokens.errorSoftInk else tokens.cardBorder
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
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        if (isError && !supportingText.isNullOrBlank()) {
                            error(supportingText)
                        }
                    }
            )
        }

        if (!supportingText.isNullOrBlank()) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.labelSmall,
                color = if (isError) tokens.errorSoftInk else tokens.subtitleInk,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
    }
}
