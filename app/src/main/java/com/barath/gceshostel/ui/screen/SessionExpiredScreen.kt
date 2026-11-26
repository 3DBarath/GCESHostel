package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.ui.components.HostelAmbientBackdrop
import com.barath.gceshostel.ui.components.HostelEmblemMedallion
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapePill
import kotlinx.coroutines.launch

@Composable
fun SessionExpiredScreen(
    onLogin: () -> Unit
) {
    val viewModel: SessionExpiredViewModel = hiltViewModel()
    val scope = rememberCoroutineScope()
    val tokens = LocalHostelTokens.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg),
        contentAlignment = Alignment.Center
    ) {
        HostelAmbientBackdrop(tokens = tokens, modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                shape = ShapeHeroCard,
                color = tokens.cardSurface,
                tonalElevation = 2.dp,
                shadowElevation = if (tokens.isDark) 0.dp else 3.dp,
                border = BorderStroke(1.dp, tokens.cardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    HostelEmblemMedallion(
                        backgroundColor = tokens.errorSoftBg,
                        iconTint = tokens.errorSoftInk,
                        icon = Icons.Default.LockReset,
                        contentDescription = "Session expired"
                    )

                    Text(
                        text = "Session expired",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Your session expired. Sign in again to continue.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.subtitleInk,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Button(
                        onClick = {
                            scope.launch {
                                viewModel.onAck()
                                onLogin()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.brandPrimary,
                            contentColor = tokens.onBrandPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("session_expired_login_button"),
                        shape = ShapePill
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Sign in",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@dagger.hilt.android.lifecycle.HiltViewModel
class SessionExpiredViewModel @javax.inject.Inject constructor(
    private val sessionManager: SessionManager
) : androidx.lifecycle.ViewModel() {
    suspend fun onAck() {
        sessionManager.clearSessionExpired()
    }
}
