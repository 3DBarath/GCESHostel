package com.barath.gceshostel.ui.screen.contact

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapeSmall

/**
 * Shown instead of the app while the server has no mobile number for the student.
 * It cannot be dismissed; the student can log out. Saving a valid number opens the app.
 */
@Composable
fun PhoneGateScreen(
    onLogout: () -> Unit,
    viewModel: PhoneGateViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    var confirmLogout by remember { mutableStateOf(false) }
    val submit = { focus.clearFocus(); viewModel.submit() }

    Surface(color = tokens.canvasBg, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .testTag("phone_gate"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier.size(48.dp).background(tokens.brandContainerActive, ShapeSmall),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Phone, contentDescription = null, tint = tokens.onBrandContainerActive) }
                    Text(
                        "Add your mobile number",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk,
                        modifier = Modifier.semantics { heading() }
                    )
                }
                Text(
                    "The hostel office and staff use this number to contact you. The app opens as soon as it is saved.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.bodyInk
                )

                OutlinedTextField(
                    value = state.input,
                    onValueChange = viewModel::onInput,
                    label = { Text("Mobile Number") },
                    placeholder = { Text("10-digit number") },
                    isError = state.inputError != null,
                    supportingText = state.inputError?.let { msg -> { Text(msg) } },
                    shape = ShapeInnerSlot,
                    singleLine = true,
                    enabled = !state.saving,
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("phone_gate_input")
                        .semantics {
                            contentType = ContentType.PhoneNumber
                            state.inputError?.let { error(it) }
                        }
                )

                state.saveError?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }

                LoadingButton(
                    onClick = submit,
                    loading = state.saving,
                    enabled = !state.saving,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("phone_gate_save"),
                    shape = ShapeSmall,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary, contentColor = tokens.onBrandPrimary)
                ) { Text("Save mobile number") }

                HorizontalDivider(color = tokens.dividerHairline)
                TextButton(
                    onClick = { confirmLogout = true },
                    modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp).testTag("phone_gate_logout")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Log out")
                }
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log out?") },
            text = { Text("You will need to give your mobile number the next time you sign in.") },
            confirmButton = { TextButton(onClick = { confirmLogout = false; onLogout() }) { Text("Log out") } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancel") } }
        )
    }
}
