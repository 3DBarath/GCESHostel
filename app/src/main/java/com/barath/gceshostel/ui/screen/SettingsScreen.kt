package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AdminLevel
import com.barath.common.data.Student
import com.barath.gceshostel.R
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.components.HostelAboutSection
import com.barath.gceshostel.ui.components.HostelActionRow
import com.barath.gceshostel.ui.components.HostelAppearanceSection
import com.barath.gceshostel.ui.components.HostelCardGroup
import com.barath.gceshostel.ui.components.HostelSubScreenScaffold
import com.barath.gceshostel.ui.components.SectionTitle
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToManageUsers: (List<String>) -> Unit,
    onNavigateToPortfolio: () -> Unit,
    onNavigateToDeveloperConsole: () -> Unit = {}
) {
    val tokens = LocalHostelTokens.current
    val themeOverride by viewModel.themeOverride.collectAsStateWithLifecycle()
    val user by viewModel.userState.collectAsStateWithLifecycle()

    HostelSubScreenScaffold(
        title = stringResource(R.string.settings_title),
        onNavBack = onNavigateBack
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                val isDevAdmin = (user as? Student)?.admin_level == AdminLevel.DEV_ADMIN

                HostelAppearanceSection(
                    currentTheme = themeOverride,
                    isDevAdmin = isDevAdmin,
                    onThemeOverride = viewModel::setThemeOverride,
                    onGenerateTheme = viewModel::generateRandomTheme,
                    darkModeRowTestTag = "settings_dark_mode_row",
                    darkModeSwitchTestTag = "settings_dark_mode_switch",
                    themePaletteTestTag = "settings_theme_palette_row",
                    tokens = tokens
                )

                val localUser = user
                val isStudentAdmin = localUser is Student &&
                    (localUser.admin_level == AdminLevel.HEAD || localUser.admin_level == AdminLevel.DEV_ADMIN)

                if (isStudentAdmin) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle(stringResource(R.string.management_section))
                        HostelCardGroup(tokens = tokens) {
                            val routes = mutableListOf<String>()
                            // Admission, deactivation and promotion belong to the hostel office
                            // (GCES Office); here only the developer administrator keeps them.
                            // The Hostel Rep can only pass on their own role.
                            val isDev = localUser.admin_level == AdminLevel.DEV_ADMIN
                            if (isDev) {
                                routes.add(Screen.AddStudent.route)
                                routes.add(Screen.BulkDisable.route)
                                routes.add(Screen.PromotionScreen.route)
                            }
                            if (localUser.admin_level == AdminLevel.HEAD) {
                                routes.add(Screen.PassAdminAccess.route)
                            }

                            val isRepOnly = !isDev
                            if (routes.isNotEmpty()) {
                                HostelActionRow(
                                    icon = if (isRepOnly) Icons.Default.AdminPanelSettings else Icons.Default.People,
                                    title = stringResource(if (isRepOnly) R.string.pass_access else R.string.manage_students),
                                    tokens = tokens,
                                    onClick = { onNavigateToManageUsers(routes) },
                                    modifier = Modifier.testTag("settings_manage_users_row")
                                )
                            }

                            if (isDevAdmin) {
                                if (routes.isNotEmpty()) {
                                    HorizontalDivider(
                                        color = tokens.dividerHairline,
                                        thickness = 1.dp,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                                HostelActionRow(
                                    icon = Icons.Default.DeveloperMode,
                                    title = "Developer Console",
                                    tokens = tokens,
                                    iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    onClick = onNavigateToDeveloperConsole,
                                    modifier = Modifier.testTag("settings_dev_console_row")
                                )
                            }
                        }
                    }
                }

                HostelAboutSection(
                    onNavigateToPortfolio = onNavigateToPortfolio,
                    aboutDeveloperTestTag = "settings_about_developer_row",
                    tokens = tokens
                )

                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
