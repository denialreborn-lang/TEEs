package com.example.keyboxstudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.example.keyboxstudio.ui.components.LiquidGlassBottomNav
import com.example.keyboxstudio.ui.inspector.InspectorScreen
import com.example.keyboxstudio.ui.profiles.ProfilesScreen
import com.example.keyboxstudio.ui.theme.KeyboxStudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            KeyboxStudioTheme {
                KeyboxStudioApp()
            }
        }
    }
}

@Composable
fun KeyboxStudioApp() {
    var selectedTab by remember { mutableIntStateOf(0) }

    // Latar belakang bergradasi halus agar efek refraksi & dispersi Liquid Glass terlihat jelas
    val backdropBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.10f)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropBrush)
    ) {
        // Konten utama berada di belakang LiquidGlassBottomNav agar direfraksikan secara real-time
        when (selectedTab) {
            0 -> InspectorScreen()
            1 -> ProfilesScreen()
        }

        LiquidGlassBottomNav(
            selectedTab = selectedTab,
            onTabSelected = { selectedTab = it },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
