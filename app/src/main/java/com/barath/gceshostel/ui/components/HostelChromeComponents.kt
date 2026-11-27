package com.barath.gceshostel.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.drawToBitmap
import com.barath.gceshostel.BuildConfig
import com.barath.gceshostel.R
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.MotionTokens
import com.barath.gceshostel.ui.theme.RevealMode
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.theme.ThemeOverride
import com.barath.gceshostel.ui.theme.ThemeTransitionController
import com.barath.gceshostel.ui.theme.rememberReducedMotion

/**
 * Standard 48dp touch-target circular tonal icon button used across top bars and actions.
 */
@Composable
fun HostelCircleIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    iconTint: Color = Color.Unspecified,
    circleSize: Dp = 38.dp,
    iconSize: Dp = 20.dp
) {
    val tokens = LocalHostelTokens.current
    val resolvedContainer = if (containerColor != Color.Unspecified) containerColor else tokens.tonalWellFill
    val resolvedTint = if (iconTint != Color.Unspecified) iconTint else tokens.brandPrimary

    IconButton(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Box(
            modifier = Modifier
                .size(circleSize)
                .clip(CircleShape)
                .background(resolvedContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = resolvedTint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Standard transparent center-aligned top bar so HostelAmbientBackdrop flows uninterrupted.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostelTopBar(
    title: String,
    onNavBack: () -> Unit,
    subtitle: String? = null,
    backButtonTestTag: String = "nav_back_button",
    scrollBehavior: TopAppBarScrollBehavior? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val tokens = LocalHostelTokens.current
    CenterAlignedTopAppBar(
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.subtitleInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            HostelCircleIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back_button),
                onClick = onNavBack,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .testTag(backButtonTestTag)
            )
        },
        actions = actions,
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = tokens.headingInk,
            navigationIconContentColor = tokens.brandPrimary,
            actionIconContentColor = tokens.brandPrimary
        )
    )
}

/**
 * Shared sub-screen shell combining [HostelAmbientBackdrop], transparent [Scaffold],
 * and [HostelTopBar] with an optional transparent [headerExtension] (e.g., segmented tabs).
 * Prevents per-screen topBar implementations from painting opaque seams over the backdrop.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostelSubScreenScaffold(
    title: String,
    onNavBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    backButtonTestTag: String = "nav_back_button",
    scrollBehavior: TopAppBarScrollBehavior? = null,
    actions: @Composable RowScope.() -> Unit = {},
    headerExtension: (@Composable ColumnScope.() -> Unit)? = null,
    floatingActionButton: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    content: @Composable (PaddingValues) -> Unit
) {
    val tokens = LocalHostelTokens.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvasBg)
    ) {
        HostelAmbientBackdrop(tokens = tokens)

        Scaffold(
            modifier = if (scrollBehavior != null) {
                Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
            } else {
                Modifier
            },
            containerColor = Color.Transparent,
            contentWindowInsets = contentWindowInsets,
            topBar = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HostelTopBar(
                        title = title,
                        subtitle = subtitle,
                        onNavBack = onNavBack,
                        backButtonTestTag = backButtonTestTag,
                        scrollBehavior = scrollBehavior,
                        actions = actions
                    )
                    headerExtension?.invoke(this)
                }
            },
            floatingActionButton = floatingActionButton,
            bottomBar = bottomBar,
            snackbarHost = snackbarHost,
            content = content
        )
    }
}

@Immutable
data class HostelSegmentedTabItem(
    val label: String,
    val icon: ImageVector? = null,
    val testTag: String? = null
)

/**
 * Shared animated sliding-capsule segmented tab bar used across Tokens, Review Analytics,
 * View Status, Student Directory, Add Student, and Login screens.
 */
@Composable
fun HostelSegmentedTabBar(
    tabs: List<HostelSegmentedTabItem>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    containerColor: Color = Color.Unspecified,
    activePillColor: Color = Color.Unspecified,
    activeContentColor: Color = Color.Unspecified,
    inactiveContentColor: Color = Color.Unspecified
) {
    if (tabs.isEmpty()) return
    val tokens = LocalHostelTokens.current
    val resolvedContainer = if (containerColor != Color.Unspecified) containerColor else tokens.tonalWellFill
    val resolvedPill = if (activePillColor != Color.Unspecified) activePillColor else tokens.brandPrimary
    val resolvedActiveContent = if (activeContentColor != Color.Unspecified) activeContentColor else tokens.onBrandPrimary
    val resolvedInactiveContent = if (inactiveContentColor != Color.Unspecified) inactiveContentColor else tokens.subtitleInk

    val safeIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
    val reducedMotion = rememberReducedMotion()
    val tabProgress = remember { Animatable(safeIndex.toFloat()) }

    LaunchedEffect(safeIndex, reducedMotion) {
        if (reducedMotion) {
            tabProgress.snapTo(safeIndex.toFloat())
        } else {
            tabProgress.animateTo(
                targetValue = safeIndex.toFloat(),
                animationSpec = MotionTokens.springSpatial()
            )
        }
    }

    Surface(
        shape = ShapePill,
        color = resolvedContainer,
        border = BorderStroke(1.dp, tokens.cardBorder),
        modifier = modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .height(height)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(1f / tabs.size)
                    .graphicsLayer {
                        translationX = tabProgress.value * size.width
                    }
                    .clip(ShapePill)
                    .background(resolvedPill)
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEachIndexed { index, item ->
                    val isSelected = safeIndex == index
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) resolvedActiveContent else resolvedInactiveContent,
                        animationSpec = tween(durationMillis = 180),
                        label = "SegmentedTabColor"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(ShapePill)
                            .then(if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier)
                            .clickable(enabled = enabled, role = Role.Tab) { onTabSelected(index) }
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                        ) {
                            if (item.icon != null) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shared grouped bento card container for Profile, Settings, and Action Sheets.
 */
@Composable
fun HostelCardGroup(
    modifier: Modifier = Modifier,
    tokens: HostelPaletteTokens = LocalHostelTokens.current,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ShapeHeroCard,
        color = tokens.cardSurface,
        tonalElevation = if (tokens.isDark) 0.dp else 1.dp,
        shadowElevation = if (tokens.isDark) 0.dp else 1.dp,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

/**
 * Shared clickable row with icon well, title, optional subtitle/badge, and chevron.
 */
@Composable
fun HostelActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tokens: HostelPaletteTokens = LocalHostelTokens.current,
    subtitle: String? = null,
    trailingBadge: String? = null,
    iconContainerColor: Color = tokens.tonalWellFill,
    iconTint: Color = tokens.brandPrimary
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(ShapeInnerSlot)
                .background(iconContainerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = tokens.headingInk
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk
                )
            }
        }
        if (!trailingBadge.isNullOrBlank()) {
            Surface(
                shape = ShapePill,
                color = tokens.tonalWellFill,
                border = BorderStroke(1.dp, tokens.cardBorder),
                modifier = Modifier.padding(end = 8.dp)
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.brandPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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

/**
 * Shared switch setting row with icon well, title, optional subtitle, and M3 Switch.
 */
@Composable
fun HostelSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    switchTestTag: String? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    onSwitchPositioned: (LayoutCoordinates) -> Unit = {},
    tokens: HostelPaletteTokens = LocalHostelTokens.current
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(ShapeInnerSlot)
                    .background(tokens.tonalWellFill),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) tokens.brandPrimary else tokens.subtitleInk,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) tokens.headingInk else tokens.subtitleInk
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            modifier = Modifier
                .onGloballyPositioned(onSwitchPositioned)
                .then(if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier)
        )
    }
}

/**
 * Shared static info row with icon well, title/label, and value/subtitle.
 */
@Composable
fun HostelInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    tokens: HostelPaletteTokens = LocalHostelTokens.current,
    invertHierarchy: Boolean = false,
    isMonospace: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(ShapeInnerSlot)
                .background(tokens.tonalWellFill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.brandPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (invertHierarchy) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.subtitleInk
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = if (isMonospace) FontFamily.Monospace else null,
                        fontFeatureSettings = if (isMonospace) "tnum" else null,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = tokens.headingInk
                )
            } else {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.headingInk
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk
                )
            }
        }
    }
}

/**
 * Shared Appearance settings card (Dark Mode circular reveal + DEV_ADMIN Theme Palette picker)
 * used by both ProfileScreen and SettingsScreen.
 */
@Composable
fun HostelAppearanceSection(
    currentTheme: ThemeOverride,
    isDevAdmin: Boolean,
    onThemeOverride: (ThemeOverride) -> Unit,
    onGenerateTheme: (Color, Boolean) -> Unit,
    darkModeRowTestTag: String = "profile_dark_mode_row",
    darkModeSwitchTestTag: String = "profile_dark_mode_switch",
    themePaletteTestTag: String = "profile_theme_palette_row",
    tokens: HostelPaletteTokens = LocalHostelTokens.current
) {
    val view = LocalView.current
    var switchCenter by remember { mutableStateOf(Offset.Zero) }
    val isDark = when (currentTheme) {
        ThemeOverride.ForceDark, ThemeOverride.ForceMaleDark, ThemeOverride.ForceFemaleDark -> true
        ThemeOverride.ForceLight, ThemeOverride.ForceMaleLight, ThemeOverride.ForceFemaleLight -> false
        is ThemeOverride.CustomTheme -> currentTheme.isDark
        ThemeOverride.SystemDefault -> isSystemInDarkTheme()
    }

    val toggleDarkMode: (Boolean) -> Unit = { checked ->
        val bitmap = try {
            view.drawToBitmap().asImageBitmap()
        } catch (_: Exception) {
            null
        }
        if (bitmap != null) {
            val mode = if (checked) RevealMode.CONTRACT else RevealMode.EXPAND
            ThemeTransitionController.startReveal(bitmap, switchCenter, mode)
        }
        onThemeOverride(if (checked) ThemeOverride.ForceDark else ThemeOverride.ForceLight)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.appearance_section))

        HostelCardGroup(tokens = tokens) {
            HostelSwitchRow(
                icon = if (isDark) Icons.Default.DarkMode else Icons.Default.LightMode,
                title = stringResource(R.string.dark_mode),
                checked = isDark,
                onCheckedChange = toggleDarkMode,
                onSwitchPositioned = { coords ->
                    switchCenter = coords.positionInRoot() + Offset(
                        coords.size.width / 2f,
                        coords.size.height / 2f
                    )
                },
                modifier = Modifier.testTag(darkModeRowTestTag),
                switchTestTag = darkModeSwitchTestTag,
                tokens = tokens
            )

            if (isDevAdmin) {
                HorizontalDivider(
                    color = tokens.dividerHairline,
                    thickness = 1.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                var expanded by remember { mutableStateOf(false) }
                var showColorPicker by remember { mutableStateOf(false) }
                var isPickingDarkTheme by remember { mutableStateOf(false) }

                Box {
                    HostelActionRow(
                        icon = Icons.Default.Palette,
                        title = stringResource(R.string.theme_palette),
                        tokens = tokens,
                        onClick = { expanded = true },
                        modifier = Modifier.testTag(themePaletteTestTag)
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
                                onClick = {
                                    onThemeOverride(override)
                                    expanded = false
                                }
                            )
                        }
                        HorizontalDivider(color = tokens.dividerHairline)
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.custom_color_light), color = tokens.headingInk) },
                            onClick = {
                                showColorPicker = true
                                isPickingDarkTheme = false
                                expanded = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.custom_color_dark), color = tokens.headingInk) },
                            onClick = {
                                showColorPicker = true
                                isPickingDarkTheme = true
                                expanded = false
                            }
                        )
                    }
                }

                if (showColorPicker) {
                    ColorPickerDialog(
                        isDark = isPickingDarkTheme,
                        onDismiss = { showColorPicker = false },
                        onColorSelected = { color, dark ->
                            onGenerateTheme(color, dark)
                            showColorPicker = false
                        }
                    )
                }
            }
        }
    }
}

/**
 * Shared About section (app version + developer portfolio) used by ProfileScreen and SettingsScreen.
 */
@Composable
fun HostelAboutSection(
    onNavigateToPortfolio: () -> Unit,
    aboutDeveloperTestTag: String = "profile_about_developer_row",
    tokens: HostelPaletteTokens = LocalHostelTokens.current
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.about_section))

        HostelCardGroup(tokens = tokens) {
            HostelInfoRow(
                icon = Icons.Default.Info,
                title = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
                tokens = tokens
            )

            HorizontalDivider(
                color = tokens.dividerHairline,
                thickness = 1.dp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            HostelActionRow(
                icon = Icons.Default.Code,
                title = stringResource(R.string.about_developer),
                tokens = tokens,
                iconContainerColor = tokens.brandContainerActive,
                iconTint = tokens.onBrandContainerActive,
                onClick = onNavigateToPortfolio,
                modifier = Modifier.testTag(aboutDeveloperTestTag)
            )
        }
    }
}
