package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.barath.gceshostel.data.local.SessionManager
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import kotlinx.coroutines.launch

private val BentoCardShape = RoundedCornerShape(28.dp)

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
        ExpressiveDaylightBackdrop(tokens = tokens, modifier = Modifier.fillMaxSize())

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = BentoCardShape,
                    ambientColor = tokens.scoreCoralInk.copy(alpha = 0.08f),
                    spotColor = tokens.scoreCoralInk.copy(alpha = 0.12f)
                )
                .border(
                    width = 1.5.dp,
                    color = Color.White.copy(alpha = 0.9f),
                    shape = BentoCardShape
                ),
            shape = BentoCardShape,
            color = tokens.cardSurface
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Warning Coral Medallion
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(tokens.scoreCoralBg)
                        .border(1.5.dp, tokens.scoreCoralInk.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LockReset,
                        contentDescription = null,
                        tint = tokens.scoreCoralInk,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Text(
                    text = "Session Expired",
                    style = TextStyle(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = tokens.headingInk
                    )
                )

                Text(
                    text = "Your login session has expired or was revoked on another device. Please log in again to continue.",
                    style = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                        color = tokens.subtitleInk
                    ),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        scope.launch {
                            viewModel.onAck()
                            onLogin()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.brandPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "LOG IN AGAIN",
                        style = TextStyle(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.05.sp
                        )
                    )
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
