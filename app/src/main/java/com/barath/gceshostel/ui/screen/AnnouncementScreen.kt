package com.barath.gceshostel.ui.screen

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.barath.common.data.AnnouncementLevel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnouncementScreen(
    viewModel: AnnouncementViewModel = hiltViewModel(),
    onShowToast: (String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var showLevelDropdown by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            Log.d("Announcement Error", it)
            onShowToast(it)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Create Announcement") })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Title
            OutlinedTextField(
                value = uiState.title,
                onValueChange = viewModel::onTitleChange,
                label = { Text("Title") },
                modifier = Modifier.fillMaxWidth()
            )

            // Message Body
            OutlinedTextField(
                value = uiState.message,
                onValueChange = viewModel::onMessageChange,
                label = { Text("Message") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            )

            // Level Selection
            val userCaps = uiState.userCapabilities
            val canSendFull = userCaps?.sendAccessControl == AnnouncementLevel.FULL

            ExposedDropdownMenuBox(
                expanded = showLevelDropdown && canSendFull, // Only expand if allowed
                onExpandedChange = { if (canSendFull) showLevelDropdown = !showLevelDropdown }
            ) {
                OutlinedTextField(
                    value = uiState.level.name,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Target Level") },
                    trailingIcon = {
                        if (canSendFull) ExposedDropdownMenuDefaults.TrailingIcon(expanded = showLevelDropdown)
                    },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    enabled = canSendFull // Visually indicate locked if not FULL
                )
                if (canSendFull) {
                    ExposedDropdownMenu(
                        expanded = showLevelDropdown,
                        onDismissRequest = { showLevelDropdown = false }
                    ) {
                        AnnouncementLevel.entries.forEach { level ->
                            DropdownMenuItem(
                                text = { Text(level.name) },
                                onClick = {
                                    viewModel.onLevelChange(level)
                                    showLevelDropdown = false
                                }
                            )
                        }
                    }
                }
            }


            // Filters (Visible only if FULL)
            if (uiState.level == AnnouncementLevel.FULL) {
                Text(
                    "Targeting Filters (Leave empty to include all in restricted set)",
                    style = MaterialTheme.typography.bodySmall
                )

                OutlinedTextField(
                    value = uiState.dept ?: "",
                    onValueChange = viewModel::onDeptChange,
                    label = { Text("Department (e.g., CSE)") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = uiState.year ?: "",
                    onValueChange = viewModel::onYearChange,
                    label = { Text("Year (1-4)") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = uiState.gender ?: "",
                    onValueChange = viewModel::onGenderChange,
                    label = { Text("Gender (Male/Female)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    viewModel.sendAnnouncement {
                        Toast.makeText(context, "Announcement Sent!", Toast.LENGTH_LONG).show()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isLoading && uiState.title.isNotBlank() && uiState.message.isNotBlank()
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Send Announcement")
                }
            }
        }
    }
}