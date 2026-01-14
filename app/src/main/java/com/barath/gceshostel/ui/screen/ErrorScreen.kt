package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Composable
fun ErrorScreen(){
    Column(Modifier
        .fillMaxSize()
        .background(color = MaterialTheme.colorScheme.errorContainer)
        .padding(top = 200.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.ErrorOutline,"", Modifier.fillMaxSize(0.3f), tint = MaterialTheme.colorScheme.error)
        Text("App run into a trouble...\nReport the bug \uD83D\uDEA8", style = MaterialTheme.typography.headlineLarge, fontFamily = FontFamily.Cursive)
    }
}

@Preview
@Composable
private fun Preve() {
    ErrorScreen()
}