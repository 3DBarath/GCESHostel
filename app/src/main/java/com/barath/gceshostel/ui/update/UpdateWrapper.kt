package com.barath.gceshostel.ui.update

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun UpdateWrapper(
    modifier: Modifier = Modifier,
    viewModel: UpdateViewModel = hiltViewModel(),
    content: @Composable () -> Unit
) {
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
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Update Required",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "A mandatory new version of GCES Hostel is available. Please update to continue securely using the app.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(32.dp))
                        Button(
                            onClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        data = Uri.parse("market://details?id=${context.packageName}")
                                        setPackage("com.android.vending")
                                    }
                                    context.startActivity(intent)
                                } catch (e: ActivityNotFoundException) {
                                    com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().log("Hardware: Play Store (market://) not found. Falling back to browser.")
                                    try {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}"))
                                        )
                                    } catch (ex: Exception) {
                                        com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().log("Hardware: Browser fallback for Play Store failed.")
                                        com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(ex)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 14.dp)
                        ) {
                            Text("Update Application", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
