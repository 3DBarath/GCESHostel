package com.barath.gceshostel.ui.screen.notification

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeSmall

/**
 * Shown instead of the app while notifications are off for the hostel app. Menu changes,
 * mess reduction decisions, food reminders and notices reach students only as
 * notifications, so the app stays closed until they are allowed. It opens by itself
 * as soon as notifications are on (checked again whenever the app comes back).
 */
@Composable
fun NotificationGateScreen(onAllow: () -> Unit) {
    val tokens = LocalHostelTokens.current
    Surface(color = tokens.canvasBg, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .testTag("notification_gate"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier.size(48.dp).background(tokens.brandContainerActive, ShapeSmall),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = tokens.onBrandContainerActive) }
                    Text(
                        "Turn on notifications",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk,
                        modifier = Modifier.semantics { heading() }
                    )
                }
                Text(
                    "The hostel app sends menu changes, mess reduction decisions, food reminders and notices " +
                        "as notifications. Allow notifications to use the app.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.bodyInk
                )
                Button(
                    onClick = onAllow,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("notification_gate_allow"),
                    shape = ShapeSmall,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.brandPrimary, contentColor = tokens.onBrandPrimary)
                ) { Text("Allow notifications") }
                Text(
                    "If no request appears, the phone settings open: turn on notifications for GCES Hostel and come back.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk
                )
            }
        }
    }
}
