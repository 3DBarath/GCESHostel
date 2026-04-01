package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.drawToBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.theme.ThemeOverride
import com.barath.gceshostel.ui.theme.ThemeTransitionController
import com.barath.gceshostel.ui.theme.RevealMode
import com.barath.gceshostel.ui.viewmodel.SettingsViewModel
import com.barath.gceshostel.ui.theme.AppShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToDeveloperMetrics: () -> Unit = {}
) {
    val themeOverride by viewModel.themeOverride.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val mealRemindersEnabled by viewModel.mealRemindersEnabled.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Appearance Section
            SettingsSection(title = "Appearance") {
                ThemeSettings(
                    currentTheme = themeOverride,
                    onThemeOverride = viewModel::setThemeOverride,
                    onGenerateTheme = viewModel::generateRandomTheme
                )
            }

            // Notifications Section
            SettingsSection(title = "Notifications") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    shape = AppShapes.large
                ) {
                    Column {
                        SettingsSwitchItem(
                            icon = Icons.Default.Notifications,
                            label = "Allow Notifications",
                            description = "Enable global app push notifications",
                            checked = notificationsEnabled,
                            onCheckedChange = viewModel::toggleNotifications
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        SettingsSwitchItem(
                            icon = Icons.Default.Restaurant,
                            label = "Meal Reminders",
                            description = "Nudge to verify food confirm at 8:00 AM",
                            checked = mealRemindersEnabled,
                            onCheckedChange = viewModel::toggleMealReminders,
                            enabled = notificationsEnabled
                        )
                    }
                }
            }

            // Advanced Section (Optional, could be conditional)
            SettingsSection(title = "Advanced") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    shape = AppShapes.large
                ) {
                    SettingsClickItem(
                        icon = Icons.Default.QueryStats,
                        label = "Performance Metrics",
                        description = "View real-time server telemetry",
                        onClick = onNavigateToDeveloperMetrics
                    )
                }
            }

            // About Section
            SettingsSection(title = "About") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    shape = AppShapes.large
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text("GCES Hostel App", fontWeight = FontWeight.Bold)
                                Text("Version 1.4.1 (Stable)", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(48.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Made with ❤️ for GCES", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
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
    onThemeOverride: (ThemeOverride) -> Unit,
    onGenerateTheme: (androidx.compose.ui.graphics.Color, Boolean) -> Unit
) {
    val view = LocalView.current
    var switchCenter by remember { mutableStateOf(Offset.Zero) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = AppShapes.large
    ) {
        val isDark = when (currentTheme) {
            ThemeOverride.ForceMaleDark, ThemeOverride.ForceFemaleDark -> true
            ThemeOverride.ForceMaleLight, ThemeOverride.ForceFemaleLight -> false
            is ThemeOverride.CustomTheme -> currentTheme.isDark
            ThemeOverride.SystemDefault -> androidx.compose.foundation.isSystemInDarkTheme()
        }

        SettingsSwitchItem(
            icon = if (isDark) Icons.Default.DarkMode else Icons.Default.LightMode,
            label = "Dark Mode",
            checked = isDark,
            onCheckedChange = { checked ->
                val bitmap = try { view.drawToBitmap().asImageBitmap() } catch (e: Exception) { null }
                if (bitmap != null) {
                    val mode = if (checked) RevealMode.CONTRACT else RevealMode.EXPAND
                    ThemeTransitionController.startReveal(bitmap, switchCenter, mode)
                }
                
                // Simplified gender check for demonstration, usually would pass user context
                val overrideParams = if (checked) ThemeOverride.ForceMaleDark else ThemeOverride.ForceMaleLight
                onThemeOverride(overrideParams)
            },
            modifier = Modifier.onGloballyPositioned { coords ->
                switchCenter = coords.positionInRoot() + Offset(coords.size.width / 2f, coords.size.height / 2f)
            }
        )
        
        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        var expanded by remember { mutableStateOf(false) }
        var showColorPicker by remember { mutableStateOf(false) }
        var isPickingDarkTheme by remember { mutableStateOf(false) }

        Box {
            SettingsClickItem(
                icon = Icons.Default.Palette,
                label = "Theme Palette",
                description = "Choose preset or custom colors",
                onClick = { expanded = true }
            )
            
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                val overrides = listOf(
                    ThemeOverride.SystemDefault to "System Default",
                    ThemeOverride.ForceMaleLight to "Force Male Light",
                    ThemeOverride.ForceMaleDark to "Force Male Dark",
                    ThemeOverride.ForceFemaleLight to "Force Female Light",
                    ThemeOverride.ForceFemaleDark to "Force Female Dark"
                )
                overrides.forEach { (override, label) ->
                    DropdownMenuItem(text = { Text(label) }, onClick = { onThemeOverride(override); expanded = false })
                }
                HorizontalDivider()
                DropdownMenuItem(text = { Text("Custom Color (Light)...") }, onClick = { showColorPicker = true; isPickingDarkTheme = false; expanded = false })
                DropdownMenuItem(text = { Text("Custom Color (Dark)...") }, onClick = { showColorPicker = true; isPickingDarkTheme = true; expanded = false })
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

@Composable
private fun SettingsSwitchItem(
    icon: ImageVector,
    label: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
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
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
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
