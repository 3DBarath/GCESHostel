package com.barath.gceshostel.ui.update

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.components.HostelEmblemMedallion
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapePill

@Composable
fun UpdateWrapper(
    modifier: Modifier = Modifier,
    viewModel: UpdateViewModel = hiltViewModel(),
    content: @Composable () -> Unit
) {
    val tokens = LocalHostelTokens.current
    val updateRequired by viewModel.updateRequired.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        viewModel.checkForUpdates()
    }

    Box(modifier = modifier.fillMaxSize()) {
        content()

        if (updateRequired) {
            Dialog(
                onDismissRequest = { /* Must not dismiss */ },
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                    usePlatformDefaultWidth = false
                )
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .padding(horizontal = 24.dp),
                    shape = ShapeHeroCard,
                    color = tokens.cardSurface,
                    border = BorderStroke(1.dp, tokens.cardBorder),
                    tonalElevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        HostelEmblemMedallion(
                            backgroundColor = tokens.brandContainerActive,
                            iconTint = tokens.onBrandContainerActive,
                            icon = Icons.Rounded.SystemUpdate,
                            contentDescription = "Update Required",
                            size = 84.dp,
                            iconSize = 36.dp
                        )

                        Text(
                            text = "Update Required",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.headingInk,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = "A mandatory new version of GCES Hostel is available. Please update to continue securely using the app.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = tokens.subtitleInk
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Button(
                            onClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        data = Uri.parse("market://details?id=${context.packageName}")
                                        setPackage("com.android.vending")
                                    }
                                    context.startActivity(intent)
                                } catch (e: ActivityNotFoundException) {
                                    runCatching {
                                        com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance()
                                            .log("Hardware: Play Store (market://) not found. Falling back to browser.")
                                    }
                                    try {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}")
                                            )
                                        )
                                    } catch (ex: Exception) {
                                        runCatching {
                                            com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance()
                                                .log("Hardware: Browser fallback for Play Store failed.")
                                            com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance()
                                                .recordException(ex)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("update_wrapper_action_button"),
                            shape = ShapePill,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.brandPrimary,
                                contentColor = tokens.onBrandPrimary
                            )
                        ) {
                            Text(
                                "Update Application",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
