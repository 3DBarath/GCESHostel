package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.barath.gceshostel.ui.components.UserRoleItem
import com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel
import com.barath.gceshostel.ui.viewmodel.RoleDialogState
import com.barath.gceshostel.ui.viewmodel.RoleManagementViewModel
import com.barath.gceshostel.ui.viewmodel.RoleUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserListScreen(
    viewModel: ManageUsersViewModel = hiltViewModel(),
    roleViewModel: RoleManagementViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val currentUserRole by viewModel.currentUserRole.collectAsState()

    // Role Management States
    val roleUiState by roleViewModel.uiState.collectAsState()
    val roleDialogState by roleViewModel.dialogState.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        // Load initial data - hardcoded ID for now, should come from Session
        viewModel.loadStudents("33333333-3333-3333-3333-333333333333")
    }

    // Handle Role UI States
    LaunchedEffect(roleUiState) {
        when (val state = roleUiState) {
            is RoleUiState.Success -> {
                snackbarHostState.showSnackbar(state.message)
                roleViewModel.resetUiState()
                // Refresh list
                viewModel.loadStudents("33333333-3333-3333-3333-333333333333")
            }

            is RoleUiState.Error -> {
                snackbarHostState.showSnackbar(state.message)
                roleViewModel.resetUiState()
            }

            else -> {}
        }
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    // Confirmation Dialog
    if (roleDialogState is RoleDialogState.ConfirmRoleChange) {
        val state = roleDialogState as RoleDialogState.ConfirmRoleChange
        AlertDialog(
            onDismissRequest = { roleViewModel.dismissDialog() },
            title = { Text("Confirm Role Change") },
            text = {
                Text("Are you sure you want to change ${state.targetUser.name}'s role to ${state.newRole.name}?")
            },
            confirmButton = {
                TextButton(
                    onClick = { roleViewModel.confirmChange() }
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { roleViewModel.dismissDialog() }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Manage Roles") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                navigationIcon = {
                    // Add back button or similar if needed
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues)) {
            if (uiState.isLoading || roleUiState is RoleUiState.Loading) {
                CircularProgressIndicator(modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth())
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.students) { studentDto ->
                    // Convert DTO to Student object for RoleViewModel (temporary mapping)
                    // In real app, DTO and Entity should be handled cleaner
                    val student = com.barath.common.data.Student(
                        id = studentDto.id,
                        name = studentDto.name,
                        dept = studentDto.dept,
                        gender = com.barath.common.data.Gender.valueOf(studentDto.gender ?: "MALE"),
                        year = studentDto.year,
                        attendance = false, // defaults
                        admin_level = com.barath.common.data.AdminLevel.fromString(studentDto.adminLevel ?: "NONE"),
                        active_tokens = emptyList(),
                        permanent_tokens = emptyList(),
                        isProfileComplete = true
                    )

                    UserRoleItem(
                        student = studentDto,
                        currentUserRole = currentUserRole,
                        onRoleChange = { newRole ->
                            roleViewModel.onRoleSelected(student, newRole)
                        }
                    )
                }
            }
        }
    }
}
