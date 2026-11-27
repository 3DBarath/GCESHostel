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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.SectionTitle
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.viewmodel.TransferAdminViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PassAdminAccessScreen(
    onNavigateBack: () -> Unit,
    onTransferComplete: () -> Unit,
    viewModel: TransferAdminViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val focusManager = LocalFocusManager.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val targetIdError by viewModel.targetIdError.collectAsStateWithLifecycle()
    var targetRegNo by rememberSaveable { mutableStateOf("") }
    var confirmText by rememberSaveable { mutableStateOf("") }
    var confirmTouched by rememberSaveable { mutableStateOf(false) }
    var confirmHadFocus by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    LaunchedEffect(uiState) {
        if (uiState is UiState.Success) {
            onTransferComplete()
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
                title = "Pass Admin Access",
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
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeBentoTile,
                        color = tokens.errorSoftBg,
                        border = BorderStroke(1.dp, tokens.errorSoftInk.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(ShapeInnerSlot)
                                    .background(tokens.cardSurface.copy(alpha = 0.7f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Critical Warning",
                                    tint = tokens.errorSoftInk,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Critical Action",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.errorSoftInk
                                )
                                Text(
                                    text = "Your admin access will be removed and you'll be signed out. The target user will become the new Head.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.bodyInk
                                )
                                Text(
                                    text = "This cannot be undone.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.errorSoftInk
                                )
                            }
                        }
                    }

                    SectionTitle(title = "Transfer Requirements")

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeBentoTile,
                        color = tokens.cardSurface,
                        border = BorderStroke(1.dp, tokens.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(
                                "Target must be in your hostel (same gender)",
                                "Target cannot be an existing HEAD",
                                "Cannot transfer to yourself"
                            ).forEach { requirement ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = tokens.brandPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = requirement,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.bodyInk
                                    )
                                }
                            }
                        }
                    }

                    SectionTitle(title = "Recipient & Confirmation")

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
                            OutlinedTextField(
                                value = targetRegNo,
                                onValueChange = {
                                    targetRegNo = it
                                    viewModel.clearTargetIdError()
                                },
                                label = { Text("Target User Registration Number") },
                                placeholder = { Text("e.g., 6GB21CS001") },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Next) }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics {
                                        targetIdError?.let { error(it) }
                                    }
                                    .testTag("pass_admin_target_reg_input"),
                                shape = ShapeInnerSlot,
                                colors = fieldColors,
                                enabled = uiState !is UiState.Loading,
                                singleLine = true,
                                isError = targetIdError != null,
                                supportingText = {
                                    targetIdError?.let {
                                        Text(it, color = tokens.errorSoftInk)
                                    }
                                }
                            )

                            val isConfirmError = confirmTouched && confirmText.isNotEmpty() && confirmText != "TRANSFER ADMIN ACCESS"
                            val confirmErrorText = "Type TRANSFER ADMIN ACCESS exactly to confirm"
                            OutlinedTextField(
                                value = confirmText,
                                onValueChange = {
                                    confirmText = it
                                    confirmTouched = false
                                },
                                label = { Text("Type: TRANSFER ADMIN ACCESS") },
                                placeholder = { Text("TRANSFER ADMIN ACCESS") },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        confirmTouched = true
                                        focusManager.clearFocus()
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { state ->
                                        if (confirmHadFocus && !state.isFocused) {
                                            confirmTouched = true
                                        }
                                        confirmHadFocus = state.isFocused
                                    }
                                    .semantics {
                                        if (isConfirmError) error(confirmErrorText)
                                    }
                                    .testTag("pass_admin_confirm_input"),
                                shape = ShapeInnerSlot,
                                colors = fieldColors,
                                enabled = uiState !is UiState.Loading,
                                singleLine = true,
                                isError = isConfirmError,
                                supportingText = if (isConfirmError) {
                                    { Text(confirmErrorText, color = tokens.errorSoftInk) }
                                } else null
                            )

                            val errorMessage = (uiState as? UiState.Error)?.message
                            if (errorMessage != null) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics { liveRegion = LiveRegionMode.Polite },
                                    shape = ShapeInnerSlot,
                                    color = tokens.errorSoftBg
                                ) {
                                    Text(
                                        text = errorMessage,
                                        color = tokens.errorSoftInk,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(4.dp))

                            val isLoading = uiState is UiState.Loading
                            val isSubmitEnabled = targetRegNo.isNotBlank() &&
                                confirmText == "TRANSFER ADMIN ACCESS"
                            LoadingButton(
                                onClick = {
                                    confirmTouched = true
                                    viewModel.transferAdminAccess(
                                        targetUserId = targetRegNo,
                                        confirmation = confirmText
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 54.dp)
                                    .testTag("pass_admin_submit_button"),
                                shape = ShapePill,
                                enabled = isSubmitEnabled,
                                loading = isLoading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                )
                            ) {
                                Text(
                                    text = "Transfer Admin Access",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (!isSubmitEnabled && !isLoading) {
                                Text(
                                    text = "Enter the target registration number and type TRANSFER ADMIN ACCESS to enable transfer.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.subtitleInk
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}
