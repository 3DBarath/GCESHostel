package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.drawToBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.R
import com.barath.gceshostel.BuildConfig
import com.barath.gceshostel.ui.theme.ThemeOverride
import com.barath.gceshostel.ui.theme.ThemeTransitionController
import com.barath.gceshostel.ui.theme.RevealMode
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.viewmodel.SettingsViewModel
import com.barath.gceshostel.ui.theme.AppShapes
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.components.SectionTitle
import com.barath.gceshostel.ui.components.ColorPickerDialog

private val BentoCardShape = RoundedCornerShape(28.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToManageUsers: (List<String>) -> Unit,
    onNavigateToPortfolio: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    val themeOverride by viewModel.themeOverride.collectAsStateWithLifecycle()
    val user by viewModel.userState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.settings_title),
                        style = TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = tokens.headingInk
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_button),
                            tint = tokens.brandPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = tokens.canvasBg
                )
            )
        },
        containerColor = tokens.canvasBg
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Appearance Section
            val isDevAdmin = (user as? com.barath.common.data.Student)?.admin_level == com.barath.common.data.AdminLevel.DEV_ADMIN
            SettingsSection(title = stringResource(R.string.appearance_section)) {
                ThemeSettings(
                    currentTheme = themeOverride,
                    isDevAdmin = isDevAdmin,
                    onThemeOverride = viewModel::setThemeOverride,
                    onGenerateTheme = viewModel::generateRandomTheme
                )
            }

            // Management Section (For Admins)
            val localUser = user
            val isStudentAdmin = localUser is com.barath.common.data.Student &&
                (localUser.admin_level == com.barath.common.data.AdminLevel.HEAD || localUser.admin_level == com.barath.common.data.AdminLevel.DEV_ADMIN)

            if (isStudentAdmin) {
                SettingsSection(title = stringResource(R.string.management_section)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = 8.dp,
                                shape = BentoCardShape,
                                ambientColor = tokens.brandPrimary.copy(alpha = 0.04f),
                                spotColor = tokens.brandPrimary.copy(alpha = 0.08f)
                            )
                            .border(
                                width = 1.5.dp,
                                color = Color.White.copy(alpha = 0.9f),
                                shape = BentoCardShape
                            ),
                        shape = BentoCardShape,
                        color = tokens.cardSurface
                    ) {
                        val routes = mutableListOf<String>()
                        val canAddRemove = localUser.admin_level == com.barath.common.data.AdminLevel.DEV_ADMIN

                        if (canAddRemove) {
                            routes.add(Screen.AddStudent.route)
                        }

                        val gender = localUser.gender

                        if (gender == com.barath.common.data.Gender.MALE || isDevAdmin) {
                            routes.add(Screen.BulkDisable.route)
                            if (canAddRemove) {
                                routes.add(Screen.PromotionScreen.route)
                            }
                        }

                        routes.add(Screen.PassAdminAccess.route)

                        val isFemaleHead = gender == com.barath.common.data.Gender.FEMALE && localUser.admin_level == com.barath.common.data.AdminLevel.HEAD

                        if (routes.isNotEmpty()) {
                            SettingsClickItem(
                                icon = if (isFemaleHead) Icons.Default.AdminPanelSettings else Icons.Default.People,
                                label = stringResource(if (isFemaleHead) R.string.pass_access else R.string.manage_students),
                                description = stringResource(if (isFemaleHead) R.string.pass_access_desc else R.string.manage_students_desc),
                                onClick = { onNavigateToManageUsers(routes) }
                            )
                        }
                    }
                }
            }

            // About Section
            SettingsSection(title = stringResource(R.string.about_section)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = 8.dp,
                                shape = BentoCardShape,
                                ambientColor = tokens.brandPrimary.copy(alpha = 0.04f),
                                spotColor = tokens.brandPrimary.copy(alpha = 0.08f)
                            )
                            .border(
                                width = 1.5.dp,
                                color = Color.White.copy(alpha = 0.9f),
                                shape = BentoCardShape
                            ),
                        shape = BentoCardShape,
                        color = tokens.cardSurface
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(tokens.tonalWellFill),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Info,
                                        contentDescription = null,
                                        tint = tokens.brandPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column {
                                    Text(
                                        stringResource(R.string.app_name),
                                        style = TextStyle(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = tokens.headingInk
                                        )
                                    )
                                    Text(
                                        stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
                                        style = TextStyle(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Normal,
                                            color = tokens.subtitleInk
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Developer Section
                    Surface(
                        onClick = onNavigateToPortfolio,
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = 8.dp,
                                shape = BentoCardShape,
                                ambientColor = tokens.brandPrimary.copy(alpha = 0.04f),
                                spotColor = tokens.brandPrimary.copy(alpha = 0.08f)
                            )
                            .border(
                                width = 1.5.dp,
                                color = Color.White.copy(alpha = 0.9f),
                                shape = BentoCardShape
                            ),
                        shape = BentoCardShape,
                        color = tokens.cardSurface
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tokens.brandContainerActive),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Code,
                                    contentDescription = null,
                                    tint = tokens.brandPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(
                                    stringResource(R.string.about_developer),
                                    style = TextStyle(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.headingInk
                                    )
                                )
                                Text(
                                    stringResource(R.string.developer_credit),
                                    style = TextStyle(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = tokens.subtitleInk
                                    )
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForwardIos,
                                contentDescription = null,
                                tint = tokens.subtitleInk.copy(alpha = 0.6f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.footer_credit),
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = tokens.subtitleInk.copy(alpha = 0.7f)
                    )
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle(title)
        content()
    }
}

@Composable
private fun ThemeSettings(
    currentTheme: ThemeOverride,
    isDevAdmin: Boolean,
    onThemeOverride: (ThemeOverride) -> Unit,
    onGenerateTheme: (androidx.compose.ui.graphics.Color, Boolean) -> Unit
) {
    val view = LocalView.current
    var switchCenter by remember { mutableStateOf(Offset.Zero) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = AppShapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        val isDark = when (currentTheme) {
            ThemeOverride.ForceDark, ThemeOverride.ForceMaleDark, ThemeOverride.ForceFemaleDark -> true
            ThemeOverride.ForceLight, ThemeOverride.ForceMaleLight, ThemeOverride.ForceFemaleLight -> false
            is ThemeOverride.CustomTheme -> currentTheme.isDark
            ThemeOverride.SystemDefault -> androidx.compose.foundation.isSystemInDarkTheme()
        }

        SettingsSwitchItem(
            icon = if (isDark) Icons.Default.DarkMode else Icons.Default.LightMode,
            label = stringResource(R.string.dark_mode),
            checked = isDark,
            onCheckedChange = { checked ->
                val bitmap = try { view.drawToBitmap().asImageBitmap() } catch (e: Exception) { null }
                if (bitmap != null) {
                    val mode = if (checked) RevealMode.CONTRACT else RevealMode.EXPAND
                    ThemeTransitionController.startReveal(bitmap, switchCenter, mode)
                }
                
                val overrideParams = if (checked) ThemeOverride.ForceDark else ThemeOverride.ForceLight
                onThemeOverride(overrideParams)
            },
            onPositioned = { coords ->
                switchCenter = coords.positionInRoot() + Offset(coords.size.width / 2f, coords.size.height / 2f)
            }
        )
        
        if (isDevAdmin) {
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            var expanded by remember { mutableStateOf(false) }
            var showColorPicker by remember { mutableStateOf(false) }
            var isPickingDarkTheme by remember { mutableStateOf(false) }

            Box {
                SettingsClickItem(
                    icon = Icons.Default.Palette,
                    label = stringResource(R.string.theme_palette),
                    description = stringResource(R.string.theme_palette_desc),
                    onClick = { expanded = true }
                )
                
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    val overrides = listOf(
                        ThemeOverride.SystemDefault to stringResource(R.string.system_default),
                        ThemeOverride.ForceMaleLight to "Force Male Light",
                        ThemeOverride.ForceMaleDark to "Force Male Dark",
                        ThemeOverride.ForceFemaleLight to "Force Female Light",
                        ThemeOverride.ForceFemaleDark to "Force Female Dark"
                    )
                    overrides.forEach { (override, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { onThemeOverride(override); expanded = false })
                    }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text(stringResource(R.string.custom_color_light)) }, onClick = { showColorPicker = true; isPickingDarkTheme = false; expanded = false })
                    DropdownMenuItem(text = { Text(stringResource(R.string.custom_color_dark)) }, onClick = { showColorPicker = true; isPickingDarkTheme = true; expanded = false })
                }
            }

            if (showColorPicker) {
                ColorPickerDialog(
                    isDark = isPickingDarkTheme,
                    onDismiss = { showColorPicker = false },
                    onColorSelected = { color, dark -> onGenerateTheme(color, dark); showColorPicker = false }
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchItem(
    icon: ImageVector,
    label: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onPositioned: (androidx.compose.ui.layout.LayoutCoordinates) -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text(text = label, style = MaterialTheme.typography.bodyLarge, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline)
                if (description != null) {
                    Text(text = description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Switch(
            checked = checked, 
            onCheckedChange = onCheckedChange, 
            enabled = enabled,
            modifier = Modifier.onGloballyPositioned { onPositioned(it) }
        )
    }
}

@Composable
private fun SettingsClickItem(
    icon: ImageVector,
    label: String,
    description: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (description != null) {
                Text(text = description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
