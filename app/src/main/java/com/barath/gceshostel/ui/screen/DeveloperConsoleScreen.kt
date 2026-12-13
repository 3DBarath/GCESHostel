package com.barath.gceshostel.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.BuildConfig
import com.barath.gceshostel.domain.usecase.developer.ServerHealthStatus
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.SectionTitle
import com.barath.gceshostel.ui.components.SyncStatusCard
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.theme.rememberReducedMotion
import com.barath.gceshostel.ui.viewmodel.DeveloperConsoleUiState
import com.barath.gceshostel.ui.viewmodel.DeveloperConsoleViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VersionControlScreen(
    onNavigateBack: () -> Unit,
    viewModel: DeveloperConsoleViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val focusManager = LocalFocusManager.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var minVersionInput by rememberSaveable { mutableStateOf("") }
    var inputError by rememberSaveable { mutableStateOf<String?>(null) }
    val scrollState = rememberScrollState()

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
                title = "App Distribution",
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
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeHeroCard,
                        color = tokens.cardSurface,
                        border = BorderStroke(1.dp, tokens.cardBorder)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VersionBadge(
                                    label = "INSTALLED",
                                    version = BuildConfig.VERSION_NAME,
                                    containerColor = tokens.brandContainerActive,
                                    contentColor = tokens.onBrandContainerActive,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = tokens.subtitleInk,
                                    modifier = Modifier.size(20.dp)
                                )
                                VersionBadge(
                                    label = "TARGET",
                                    version = if (minVersionInput.isBlank()) "—" else minVersionInput,
                                    containerColor = if (minVersionInput.isBlank()) tokens.tonalWellFill else tokens.committeeGoldBg,
                                    contentColor = if (minVersionInput.isBlank()) tokens.subtitleInk else tokens.committeeGoldInk,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(Modifier.height(16.dp))
                            HorizontalDivider(color = tokens.dividerHairline)
                            Spacer(Modifier.height(14.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = tokens.brandPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Safety Check: Minimum version changes apply to all clients immediately.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.subtitleInk
                                )
                            }
                        }
                    }

                    SectionTitle(title = "Minimum Required Version")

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
                                value = minVersionInput,
                                onValueChange = { input ->
                                    if (input.all { it.isDigit() || it == '.' }) {
                                        minVersionInput = input
                                        inputError = null
                                    }
                                },
                                label = { Text("Target Version") },
                                placeholder = { Text("e.g. 1.1.0") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics {
                                        inputError?.let { error(it) }
                                    }
                                    .testTag("version_control_input"),
                                shape = ShapeInnerSlot,
                                singleLine = true,
                                isError = inputError != null,
                                supportingText = {
                                    inputError?.let {
                                        Text(it, color = tokens.errorSoftInk)
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = tokens.brandPrimary,
                                    unfocusedBorderColor = tokens.cardBorder,
                                    focusedLabelColor = tokens.brandPrimary,
                                    unfocusedLabelColor = tokens.subtitleInk,
                                    focusedTextColor = tokens.headingInk,
                                    unfocusedTextColor = tokens.headingInk,
                                    cursorColor = tokens.brandPrimary
                                ),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Ascii,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { focusManager.clearFocus() }
                                ),
                                trailingIcon = {
                                    if (minVersionInput.isNotEmpty()) {
                                        IconButton(
                                            onClick = { minVersionInput = "" },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear version input",
                                                tint = tokens.subtitleInk
                                            )
                                        }
                                    }
                                }
                            )

                            LoadingButton(
                                onClick = {
                                    val error = validateVersion(minVersionInput, BuildConfig.VERSION_NAME)
                                    if (error != null) {
                                        inputError = error
                                    } else {
                                        viewModel.updateAppMinVersion(minVersionInput)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 54.dp)
                                    .testTag("version_control_push_button"),
                                enabled = minVersionInput.isNotBlank(),
                                loading = uiState is DeveloperConsoleUiState.Loading,
                                shape = ShapePill,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.brandPrimary,
                                    contentColor = tokens.onBrandPrimary
                                )
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudUpload,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Push Update to Server",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = uiState !is DeveloperConsoleUiState.Idle && uiState !is DeveloperConsoleUiState.Loading,
                        enter = fadeIn() + slideInVertically(),
                        exit = fadeOut()
                    ) {
                        StatusAlert(uiState)
                    }
                }
            }
        }
    }
}

@Composable
private fun VersionBadge(
    label: String,
    version: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = ShapeInnerSlot,
        color = containerColor
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor.copy(alpha = 0.78f)
            )
            Text(
                text = version,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatusAlert(state: DeveloperConsoleUiState) {
    val tokens = LocalHostelTokens.current
    val (message, bg, fg, icon) = when (state) {
        is DeveloperConsoleUiState.Success -> Quadruple(
            state.message,
            tokens.successBg,
            tokens.successInk,
            Icons.Rounded.CheckCircle
        )
        is DeveloperConsoleUiState.Error -> Quadruple(
            state.message,
            tokens.errorSoftBg,
            tokens.errorSoftInk,
            Icons.Rounded.Error
        )
        else -> Quadruple(
            "",
            tokens.tonalWellFill,
            tokens.subtitleInk,
            Icons.Rounded.Info
        )
    }

    Surface(
        color = bg,
        shape = ShapeBentoTile,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                text = message,
                color = fg,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerEnvironmentScreen(
    onNavigateBack: () -> Unit,
    viewModel: DeveloperConsoleViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val manualServerUrl by viewModel.manualServerUrl.collectAsStateWithLifecycle()
    val disabledServers by viewModel.disabledServers.collectAsStateWithLifecycle()
    val serverHealthMap by viewModel.serverHealthMap.collectAsStateWithLifecycle()
    val isCheckingHealth by viewModel.isCheckingHealth.collectAsStateWithLifecycle()
    val allServers = viewModel.allServers
    val scrollState = rememberScrollState()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val isLoadingSync by viewModel.isLoadingSync.collectAsStateWithLifecycle()
    val isTriggeringSync by viewModel.isTriggeringSync.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.checkAllServers()
        viewModel.fetchSyncStatus()
    }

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
                title = "Environment Manager",
                onNavBack = onNavigateBack,
                actions = {
                    IconButton(
                        onClick = { viewModel.checkAllServers() },
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("env_sync_health_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(tokens.tonalWellFill),
                            contentAlignment = Alignment.Center
                        ) {
                            SyncSpinningIcon(
                                rotating = isCheckingHealth,
                                tint = tokens.brandPrimary
                            )
                        }
                    }
                }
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
                        .widthIn(max = 760.dp)
                        .verticalScroll(scrollState)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    HealthSummaryHeader(serverHealthMap, allServers)

                    SyncStatusCard(
                        syncStatus = syncStatus,
                        isLoading = isLoadingSync,
                        isTriggering = isTriggeringSync,
                        onRefresh = { viewModel.fetchSyncStatus(full = true) },
                        onTrigger = { viewModel.triggerSync() },
                        onRepair = { viewModel.repairSync() },
                        onHardSync = { dir -> viewModel.hardSync(dir) }
                    )

                    ActiveEnvironmentDropdown(
                        manualUrl = manualServerUrl,
                        allServers = allServers,
                        onSelectNode = { viewModel.selectServer(it) }
                    )

                    Spacer(Modifier.height(4.dp))
                    SectionTitle(title = "Health & Deployment Pool")

                    allServers.forEach { url ->
                        ServerInventoryItem(
                            url = url,
                            isActive = manualServerUrl == url,
                            isEnabled = !disabledServers.contains(url),
                            health = serverHealthMap[url] ?: ServerHealthStatus.Checking,
                            onTogglePool = { viewModel.toggleServerAllowed(url, it) }
                        )
                    }

                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveEnvironmentDropdown(
    manualUrl: String?,
    allServers: List<String>,
    onSelectNode: (String?) -> Unit
) {
    val tokens = LocalHostelTokens.current
    var expanded by remember { mutableStateOf(false) }

    val isAutomatic = manualUrl == null
    val cardColor = if (isAutomatic) tokens.brandPrimary else tokens.cardSurface
    val labelColor = if (isAutomatic) tokens.onBrandPrimary.copy(alpha = 0.78f) else tokens.subtitleInk
    val valueColor = if (isAutomatic) tokens.onBrandPrimary else tokens.headingInk
    val border = if (isAutomatic) null else BorderStroke(1.5.dp, tokens.brandPrimary)

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            onClick = { expanded = !expanded },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .minimumInteractiveComponentSize()
                .testTag("env_active_node_dropdown"),
            shape = ShapeBentoTile,
            color = cardColor,
            border = border
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Active server",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = labelColor
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = manualUrl ?: "Automatic Failover Pool",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = valueColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Select server environment",
                    tint = valueColor
                )
            }
        }

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(tokens.cardSurface)
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Automatic Failover (Recommended)",
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk
                    )
                },
                onClick = {
                    onSelectNode(null)
                    expanded = false
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = tokens.brandPrimary
                    )
                },
                trailingIcon = if (manualUrl == null) {
                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = tokens.brandPrimary) }
                } else null
            )

            HorizontalDivider(
                color = tokens.dividerHairline,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            allServers.forEach { url ->
                DropdownMenuItem(
                    text = { Text(url, color = tokens.bodyInk) },
                    onClick = {
                        onSelectNode(url)
                        expanded = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = tokens.subtitleInk
                        )
                    },
                    trailingIcon = if (manualUrl == url) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = tokens.brandPrimary) }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun HealthSummaryHeader(
    healthMap: Map<String, ServerHealthStatus>,
    allServers: List<String>
) {
    val tokens = LocalHostelTokens.current
    val totalCount = allServers.size
    val (onlineCount, isChecking, allOnline) = remember(healthMap, totalCount) {
        var online = 0
        var checking = healthMap.isEmpty()
        for (status in healthMap.values) {
            if (status is ServerHealthStatus.Up) online++
            else if (status is ServerHealthStatus.Checking) checking = true
        }
        Triple(online, checking, totalCount > 0 && online == totalCount && !checking)
    }

    val containerColor = when {
        allOnline -> tokens.successBg
        isChecking -> tokens.cardSurface
        else -> tokens.warningBg
    }
    val statusTextColor = when {
        allOnline -> tokens.successInk
        isChecking -> tokens.brandPrimary
        else -> tokens.warningInk
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeHeroCard,
        color = containerColor,
        border = BorderStroke(
            1.dp,
            if (allOnline) tokens.successInk.copy(alpha = 0.25f) else tokens.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = when {
                        isChecking -> "Checking nodes…"
                        allOnline -> "All nodes online"
                        else -> "Some nodes degraded"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = statusTextColor
                )
                Text(
                    text = "$onlineCount of $totalCount nodes online",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
            }
            StatusPulse(isChecking = isChecking, allOnline = allOnline)
        }
    }
}

@Composable
private fun SyncSpinningIcon(rotating: Boolean, tint: Color) {
    val reducedMotion = rememberReducedMotion()
    val iconModifier = if (rotating && !reducedMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "sync")
        val rotationState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rotation"
        )
        Modifier
            .size(20.dp)
            .graphicsLayer { rotationZ = rotationState.value }
    } else {
        Modifier.size(20.dp)
    }

    Icon(
        imageVector = Icons.Rounded.Sync,
        contentDescription = "Sync server health",
        tint = tint,
        modifier = iconModifier
    )
}

@Composable
private fun StatusPulse(isChecking: Boolean, allOnline: Boolean) {
    val tokens = LocalHostelTokens.current
    val reducedMotion = rememberReducedMotion()
    val dotColor = when {
        isChecking -> tokens.brandPrimary
        allOnline -> tokens.successInk
        else -> tokens.errorSoftInk
    }
    val statusDescription = when {
        isChecking -> "Checking server health"
        allOnline -> "All nodes online"
        else -> "Some nodes offline"
    }

    if (isChecking && !reducedMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "pulse")
        val alphaState = infiniteTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "alpha"
        )
        Spacer(
            modifier = Modifier
                .size(14.dp)
                .semantics { contentDescription = statusDescription }
                .drawBehind {
                    drawCircle(color = dotColor, alpha = alphaState.value)
                }
        )
    } else {
        Spacer(
            modifier = Modifier
                .size(14.dp)
                .semantics { contentDescription = statusDescription }
                .drawBehind {
                    drawCircle(color = dotColor)
                }
        )
    }
}

@Composable
fun ServerInventoryItem(
    url: String,
    isActive: Boolean,
    isEnabled: Boolean,
    health: ServerHealthStatus,
    onTogglePool: (Boolean) -> Unit
) {
    val tokens = LocalHostelTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeBentoTile,
        color = if (isActive) tokens.brandContainerActive.copy(alpha = 0.35f) else tokens.cardSurface,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) tokens.brandPrimary else tokens.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val displayHost = remember(url) {
                    url.substringAfter("https://").substringBefore("/").uppercase()
                }
                Text(
                    text = displayHost,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isActive) tokens.brandPrimary else tokens.headingInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusChip(health)
                    if (isActive) {
                        Surface(
                            shape = ShapePill,
                            color = tokens.brandContainerActive
                        ) {
                            Text(
                                text = "Active",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.onBrandContainerActive,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (!isEnabled) {
                        Surface(
                            shape = ShapePill,
                            color = tokens.errorSoftBg
                        ) {
                            Text(
                                text = "Disabled",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.errorSoftInk,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Switch(
                checked = isEnabled,
                onCheckedChange = onTogglePool,
                modifier = Modifier.minimumInteractiveComponentSize(),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = tokens.onBrandPrimary,
                    checkedTrackColor = tokens.brandPrimary,
                    uncheckedThumbColor = tokens.subtitleInk,
                    uncheckedTrackColor = tokens.tonalWellFill
                )
            )
        }
    }
}

@Composable
private fun StatusChip(health: ServerHealthStatus) {
    val tokens = LocalHostelTokens.current
    val (bg, fg, text) = when (health) {
        is ServerHealthStatus.Up -> Triple(tokens.successBg, tokens.successInk, "Online")
        is ServerHealthStatus.Down -> Triple(tokens.errorSoftBg, tokens.errorSoftInk, "Offline")
        is ServerHealthStatus.Checking -> Triple(tokens.lockedChipBg, tokens.lockedChipInk, "Syncing")
    }

    Surface(
        color = bg,
        shape = ShapePill
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            if (health is ServerHealthStatus.Up) {
                health.version?.let { version ->
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(1.dp, 10.dp).background(fg.copy(alpha = 0.35f)))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = version,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = fg
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(1.dp, 10.dp).background(fg.copy(alpha = 0.35f)))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${health.latencyMs}ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = fg
                )
            }
        }
    }
}

private fun validateVersion(input: String, current: String): String? {
    if (input.isBlank()) return "Version cannot be empty"

    val inputParts = input.split(".").mapNotNull { it.toIntOrNull() }
    val currentParts = current.split(".").mapNotNull { it.toIntOrNull() }

    if (inputParts.isEmpty()) return "Invalid version format"

    val maxLength = maxOf(inputParts.size, currentParts.size)
    for (i in 0 until maxLength) {
        val inPart = inputParts.getOrElse(i) { 0 }
        val curPart = currentParts.getOrElse(i) { 0 }

        if (inPart > curPart) {
            return "Version cannot be higher than installed version ($current)"
        } else if (inPart < curPart) {
            return null
        }
    }

    return null
}
