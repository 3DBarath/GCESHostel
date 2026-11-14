package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.drawToBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AdminLevel
import com.barath.common.data.Gender
import com.barath.common.data.Student
import com.barath.gceshostel.BuildConfig
import com.barath.gceshostel.R
import com.barath.gceshostel.Screen
import com.barath.gceshostel.ui.components.ColorPickerDialog
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.SectionTitle
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.RevealMode
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ThemeOverride
import com.barath.gceshostel.ui.theme.ThemeTransitionController
import com.barath.gceshostel.ui.viewmodel.SettingsViewModel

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg)
    ) {
        HostelAmbientBackdrop(tokens = tokens)

        Scaffold(
            topBar = NavBackTopBar(
                title = stringResource(R.string.settings_title),
                onNavBack = onNavigateBack
            ),
            containerColor = Color.Transparent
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
                    SettingsSection(title = stringResource(R.string.appearance_section)) {
                        ThemeSettings(
                            currentTheme = themeOverride,
                            isDevAdmin = isDevAdmin,
                            tokens = tokens,
                            onThemeOverride = viewModel::setThemeOverride,
                            onGenerateTheme = viewModel::generateRandomTheme
                        )
                    }

                    val localUser = user
                    val isStudentAdmin = localUser is Student &&
                        (localUser.admin_level == AdminLevel.HEAD || localUser.admin_level == AdminLevel.DEV_ADMIN)

                    if (isStudentAdmin) {
                        SettingsSection(title = stringResource(R.string.management_section)) {
                            SettingsCardGroup(tokens = tokens) {
                                val routes = mutableListOf<String>()
                                val canAddRemove = localUser.admin_level == AdminLevel.DEV_ADMIN

                                if (canAddRemove) {
                                    routes.add(Screen.AddStudent.route)
                                }

                                val gender = localUser.gender
                                if (gender == Gender.MALE || isDevAdmin) {
                                    routes.add(Screen.BulkDisable.route)
                                    if (canAddRemove) {
                                        routes.add(Screen.PromotionScreen.route)
                                    }
                                }

                                routes.add(Screen.PassAdminAccess.route)

                                val isFemaleHead = gender == Gender.FEMALE && localUser.admin_level == AdminLevel.HEAD
                                if (routes.isNotEmpty()) {
                                    SettingsClickItem(
                                        icon = if (isFemaleHead) Icons.Default.AdminPanelSettings else Icons.Default.People,
                                        label = stringResource(if (isFemaleHead) R.string.pass_access else R.string.manage_students),
                                        tokens = tokens,
                                        onClick = { onNavigateToManageUsers(routes) },
                                        modifier = Modifier.testTag("settings_manage_users_row")
                                    )
                                }
                            }
                        }
                    }

                    SettingsSection(title = stringResource(R.string.about_section)) {
                        SettingsCardGroup(tokens = tokens) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(ShapeInnerSlot)
                                        .background(tokens.tonalWellFill),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Info,
                                        contentDescription = null,
                                        tint = tokens.brandPrimary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = tokens.headingInk
                                    )
                                    Text(
                                        stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.subtitleInk
                                    )
                                }
                            }

                            HorizontalDivider(
                                color = tokens.dividerHairline,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )

                            SettingsClickItem(
                                icon = Icons.Default.Code,
                                label = stringResource(R.string.about_developer),
                                tokens = tokens,
                                iconContainerColor = tokens.brandContainerActive,
                                iconTint = tokens.onBrandContainerActive,
                                onClick = onNavigateToPortfolio,
                                modifier = Modifier.testTag("settings_about_developer_row")
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(title)
        content()
    }
}

@Composable
private fun SettingsCardGroup(
    tokens: HostelPaletteTokens,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeHeroCard,
        color = tokens.cardSurface,
        tonalElevation = 1.dp,
        shadowElevation = if (tokens.isDark) 0.dp else 2.dp,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun ThemeSettings(
    currentTheme: ThemeOverride,
    isDevAdmin: Boolean,
    tokens: HostelPaletteTokens,
    onThemeOverride: (ThemeOverride) -> Unit,
    onGenerateTheme: (Color, Boolean) -> Unit
) {
    val view = LocalView.current
    var switchCenter by remember { mutableStateOf(Offset.Zero) }

    SettingsCardGroup(tokens = tokens) {
        val isDark = when (currentTheme) {
            ThemeOverride.ForceDark, ThemeOverride.ForceMaleDark, ThemeOverride.ForceFemaleDark -> true
            ThemeOverride.ForceLight, ThemeOverride.ForceMaleLight, ThemeOverride.ForceFemaleLight -> false
            is ThemeOverride.CustomTheme -> currentTheme.isDark
            ThemeOverride.SystemDefault -> isSystemInDarkTheme()
        }

        SettingsSwitchItem(
            icon = if (isDark) Icons.Default.DarkMode else Icons.Default.LightMode,
            label = stringResource(R.string.dark_mode),
            checked = isDark,
            tokens = tokens,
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
            },
            modifier = Modifier.testTag("settings_dark_mode_switch")
        )

        if (isDevAdmin) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = tokens.dividerHairline
            )

            var expanded by remember { mutableStateOf(false) }
            var showColorPicker by remember { mutableStateOf(false) }
            var isPickingDarkTheme by remember { mutableStateOf(false) }

            Box {
                SettingsClickItem(
                    icon = Icons.Default.Palette,
                    label = stringResource(R.string.theme_palette),
                    tokens = tokens,
                    onClick = { expanded = true },
                    modifier = Modifier.testTag("settings_theme_palette_row")
                )

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    containerColor = tokens.cardSurface
                ) {
                    val overrides = listOf(
                        ThemeOverride.SystemDefault to stringResource(R.string.system_default),
                        ThemeOverride.ForceMaleLight to "Force Male Light",
                        ThemeOverride.ForceMaleDark to "Force Male Dark",
                        ThemeOverride.ForceFemaleLight to "Force Female Light",
                        ThemeOverride.ForceFemaleDark to "Force Female Dark"
                    )
                    overrides.forEach { (override, label) ->
                        DropdownMenuItem(
                            text = { Text(label, color = tokens.headingInk) },
                            onClick = { onThemeOverride(override); expanded = false }
                        )
                    }
                    HorizontalDivider(color = tokens.dividerHairline)
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.custom_color_light), color = tokens.headingInk) },
                        onClick = { showColorPicker = true; isPickingDarkTheme = false; expanded = false }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.custom_color_dark), color = tokens.headingInk) },
                        onClick = { showColorPicker = true; isPickingDarkTheme = true; expanded = false }
                    )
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
    tokens: HostelPaletteTokens,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onPositioned: (LayoutCoordinates) -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(ShapeInnerSlot)
                    .background(tokens.tonalWellFill),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) tokens.brandPrimary else tokens.subtitleInk,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (enabled) tokens.headingInk else tokens.subtitleInk
                )
                if (description != null) {
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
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
    tokens: HostelPaletteTokens,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconContainerColor: Color = tokens.tonalWellFill,
    iconTint: Color = tokens.brandPrimary
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(ShapeInnerSlot)
                .background(iconContainerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = tokens.headingInk
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.ArrowForwardIos,
            contentDescription = null,
            tint = tokens.subtitleInk.copy(alpha = 0.6f),
            modifier = Modifier.size(14.dp)
        )
    }
}
