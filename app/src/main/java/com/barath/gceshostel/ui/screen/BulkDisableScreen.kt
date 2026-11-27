package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.Student
import com.barath.common.dto.DisableOption
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.components.BulkDisableForm
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.SectionTitle
import com.barath.gceshostel.ui.theme.Haptics
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.viewmodel.BulkActionViewModel
import com.barath.gceshostel.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BulkDisableScreen(
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: BulkActionViewModel = hiltViewModel(),
    mainViewModel: MainViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val systemStatus by mainViewModel.systemStatus.collectAsStateWithLifecycle()
    val user by mainViewModel.user.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    var isAllDepartments by rememberSaveable { mutableStateOf(false) }
    var dept by rememberSaveable { mutableStateOf("") }
    var year by rememberSaveable { mutableStateOf("") }
    var isEnabled by rememberSaveable { mutableStateOf(false) }
    var disableOption by rememberSaveable { mutableStateOf(DisableOption.UNTIL_CHANGED) }
    var customDateIso by rememberSaveable { mutableStateOf<String?>(null) }
    var reason by rememberSaveable { mutableStateOf("") }

    var yearError by rememberSaveable { mutableStateOf<String?>(null) }
    var deptError by rememberSaveable { mutableStateOf<String?>(null) }
    var dateError by rememberSaveable { mutableStateOf<String?>(null) }

    var isAppLocked by rememberSaveable { mutableStateOf(false) }
    var lockMessage by rememberSaveable { mutableStateOf("") }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(systemStatus) {
        systemStatus?.let {
            isAppLocked = it.isAppLocked
            lockMessage = it.lockMessage ?: ""
        }
    }

    LaunchedEffect(uiState) {
        when (uiState) {
            is UiState.Success -> {
                onShowToast((uiState as UiState.Success).data)
                onNavigateBack()
            }
            is UiState.Error -> {
                onShowToast((uiState as UiState.Error).message)
            }
            else -> {}
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = tokens.brandPrimary,
        unfocusedBorderColor = tokens.cardBorder,
        focusedLabelColor = tokens.brandPrimary,
        unfocusedLabelColor = tokens.subtitleInk,
        focusedTextColor = tokens.headingInk,
        unfocusedTextColor = tokens.headingInk,
        cursorColor = tokens.brandPrimary
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg)
    ) {
        HostelAmbientBackdrop(tokens = tokens)

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = NavBackTopBar(
                title = "Bulk User Management",
                onNavBack = onNavigateBack
            )
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .verticalScroll(scrollState)
                        .imeNestedScroll()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SectionTitle(title = "Access Status & Schedule")

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeBentoTile,
                        color = tokens.cardSurface,
                        border = BorderStroke(1.dp, tokens.cardBorder)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            BulkDisableForm(
                                isEnabled = isEnabled,
                                onEnabledChange = {
                                    isEnabled = it
                                    dateError = null
                                },
                                disableOption = disableOption,
                                onDisableOptionChange = {
                                    disableOption = it
                                    dateError = null
                                },
                                customDateIso = customDateIso,
                                onCustomDateChange = {
                                    customDateIso = it
                                    dateError = null
                                },
                                reason = reason,
                                onReasonChange = { reason = it },
                                showDatePicker = showDatePicker,
                                onShowDatePickerChange = { showDatePicker = it }
                            )
                            dateError?.let { err ->
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.errorSoftInk
                                )
                            }
                        }
                    }

                    SectionTitle(title = "Target Cohort")

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeBentoTile,
                        color = tokens.cardSurface,
                        border = BorderStroke(1.dp, tokens.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(ShapeInnerSlot)
                                        .background(tokens.tonalWellFill),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ManageAccounts,
                                        contentDescription = null,
                                        tint = tokens.brandPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Cohort Scope",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.headingInk
                                    )
                                    Text(
                                        text = "Apply status updates by year or department",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.subtitleInk
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = year,
                                onValueChange = {
                                    if (it.all { char -> char.isDigit() }) {
                                        year = it
                                        yearError = null
                                    }
                                },
                                label = { Text("Year") },
                                placeholder = { Text("e.g., 1, 2, 3, or 4") },
                                isError = yearError != null,
                                supportingText = yearError?.let { err ->
                                    { Text(err, color = tokens.errorSoftInk) }
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = if (isAllDepartments) ImeAction.Done else ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Next) },
                                    onDone = { focusManager.clearFocus() }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics {
                                        yearError?.let { error(it) }
                                    }
                                    .testTag("bulk_disable_year_input"),
                                shape = ShapeInnerSlot,
                                colors = fieldColors,
                                singleLine = true
                            )

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ShapeInnerSlot)
                                    .minimumInteractiveComponentSize()
                                    .testTag("bulk_disable_all_depts_row")
                                    .toggleable(
                                        value = isAllDepartments,
                                        role = Role.Checkbox,
                                        onValueChange = {
                                            Haptics.clockTick(view)
                                            isAllDepartments = it
                                            deptError = null
                                        }
                                    ),
                                shape = ShapeInnerSlot,
                                color = if (isAllDepartments) tokens.brandContainerActive else tokens.tonalWellFill,
                                border = BorderStroke(
                                    1.dp,
                                    if (isAllDepartments) tokens.brandPrimary else tokens.cardBorder
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Checkbox(
                                        checked = isAllDepartments,
                                        onCheckedChange = null,
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = tokens.brandPrimary,
                                            checkmarkColor = tokens.onBrandPrimary,
                                            uncheckedColor = tokens.subtitleInk
                                        )
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "All Departments",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isAllDepartments) tokens.onBrandContainerActive else tokens.headingInk
                                        )
                                        Text(
                                            text = "Applies across every department in this year",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isAllDepartments) tokens.onBrandContainerActive.copy(alpha = 0.8f) else tokens.subtitleInk
                                        )
                                    }
                                }
                            }

                            if (!isAllDepartments) {
                                OutlinedTextField(
                                    value = dept,
                                    onValueChange = {
                                        dept = it.uppercase()
                                        deptError = null
                                    },
                                    label = { Text("Department") },
                                    placeholder = { Text("e.g., CSE, ECE, MECH") },
                                    isError = deptError != null,
                                    supportingText = deptError?.let { err ->
                                        { Text(err, color = tokens.errorSoftInk) }
                                    },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(
                                        onDone = { focusManager.clearFocus() }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics {
                                            deptError?.let { error(it) }
                                        }
                                        .testTag("bulk_disable_dept_input"),
                                    shape = ShapeInnerSlot,
                                    colors = fieldColors,
                                    singleLine = true
                                )
                            }

                            LoadingButton(
                                onClick = {
                                    val yearInt = year.toIntOrNull()
                                    var hasError = false
                                    if (yearInt == null || yearInt !in 1..4) {
                                        yearError = "Enter a valid year (1–4)"
                                        hasError = true
                                    }
                                    if (!isAllDepartments && dept.isBlank()) {
                                        deptError = "Enter a department"
                                        hasError = true
                                    }
                                    if (!isEnabled && disableOption == DisableOption.CUSTOM && customDateIso == null) {
                                        dateError = "Select a custom end date"
                                        hasError = true
                                    }
                                    if (hasError || yearInt == null) return@LoadingButton

                                    if (!isAllDepartments) {
                                        viewModel.disableClass(
                                            dept = dept,
                                            year = yearInt,
                                            enabled = isEnabled,
                                            disableOption = if (!isEnabled) disableOption else null,
                                            customDate = if (!isEnabled) customDateIso else null,
                                            reason = reason.ifBlank { null }
                                        )
                                    } else {
                                        viewModel.disableYear(
                                            year = yearInt,
                                            enabled = isEnabled,
                                            disableOption = if (!isEnabled) disableOption else null,
                                            customDate = if (!isEnabled) customDateIso else null,
                                            reason = reason.ifBlank { null }
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp)
                                    .testTag("bulk_disable_submit_button"),
                                shape = ShapePill,
                                loading = uiState is UiState.Loading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.brandPrimary,
                                    contentColor = tokens.onBrandPrimary
                                )
                            ) {
                                Text(
                                    text = if (!isAllDepartments) "Update Class Status" else "Update Year Status",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if ((user as? Student)?.admin_level?.name == "DEV_ADMIN") {
                        Spacer(Modifier.height(4.dp))
                        HorizontalDivider(color = tokens.dividerHairline)
                        Spacer(Modifier.height(4.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = tokens.errorSoftInk,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Global app lock",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = tokens.errorSoftInk
                            )
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = ShapeBentoTile,
                            color = tokens.errorSoftBg,
                            border = BorderStroke(1.dp, tokens.errorSoftInk.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (isAppLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                            contentDescription = null,
                                            tint = tokens.errorSoftInk,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column {
                                            Text(
                                                text = if (isAppLocked) "App is locked" else "App is unlocked",
                                                color = tokens.errorSoftInk,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (isAppLocked) "Student access is currently restricted" else "Normal access active",
                                                color = tokens.bodyInk,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = isAppLocked,
                                        onCheckedChange = {
                                            Haptics.toggle(view, it)
                                            isAppLocked = it
                                        },
                                        modifier = Modifier.testTag("bulk_global_lock_switch"),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = MaterialTheme.colorScheme.onError,
                                            checkedTrackColor = MaterialTheme.colorScheme.error,
                                            uncheckedThumbColor = tokens.subtitleInk,
                                            uncheckedTrackColor = tokens.cardSurface
                                        )
                                    )
                                }

                                OutlinedTextField(
                                    value = lockMessage,
                                    onValueChange = { lockMessage = it },
                                    label = { Text("Lock Message") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bulk_global_lock_message_input"),
                                    shape = ShapeInnerSlot,
                                    colors = fieldColors,
                                    minLines = 3
                                )

                                LoadingButton(
                                    onClick = {
                                        viewModel.updateSystemLock(isAppLocked, lockMessage.ifBlank { null })
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .testTag("bulk_global_lock_apply_button"),
                                    shape = ShapePill,
                                    loading = uiState is UiState.Loading,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    )
                                ) {
                                    Text(
                                        text = "Apply Global Lock Settings",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}
