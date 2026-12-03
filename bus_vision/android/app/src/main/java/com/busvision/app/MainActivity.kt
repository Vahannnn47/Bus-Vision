package com.busvision.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.busvision.app.ui.BusViewModel
import com.busvision.app.ui.ChatScreen
import com.busvision.app.ui.MapScreen
import com.busvision.app.ui.PlanScreen
import com.busvision.app.ui.TripModeScreen
import com.busvision.app.ui.theme.BusVisionTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            BusVisionTheme {
                BusVisionApp()
            }
        }
    }
}

@Composable
fun BusVisionApp(vm: BusViewModel = viewModel()) {
    var tab by remember { mutableIntStateOf(0) }
    val uiState = vm.uiState
    val haptics = LocalHapticFeedback.current

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    if (uiState.activeTripOption != null) {
        TripModeScreen(
            option = uiState.activeTripOption!!,
            onEndTrip = { vm.endTrip() }
        )
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF0F172A),
                contentColor = Color.White
            ) {
                val items = listOf(
                    Quad("Map", "📍", 0, false),
                    Quad("AI Chat", "💬", 1, false),
                    Quad("Notifications", "🔔", 2, true),
                    Quad("Statistics", "📊", 3, false)
                )
                items.forEach { (label, emoji, index, hasBadge) ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = {
                            if (tab != index) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                tab = index
                            }
                        },
                        icon = {
                            if (hasBadge) {
                                BadgedBox(badge = {
                                    Badge(containerColor = Color(0xFFEF4444)) {
                                        Text("2", color = Color.White, fontSize = 10.sp)
                                    }
                                }) {
                                    Text(emoji, fontSize = 20.sp)
                                }
                            } else {
                                Text(emoji, fontSize = 20.sp)
                            }
                        },
                        label = {
                            Text(
                                label,
                                fontSize = 11.sp,
                                fontWeight = if (tab == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (tab == index) Color(0xFF3B82F6) else Color.Gray
                            )
                        },
                        modifier = Modifier.semantics { contentDescription = "Navigation tab $label" }
                    )
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "TabTransition"
            ) { targetTab ->
                when (targetTab) {
                    0 -> MapScreen(vm, onNavigateToPlan = { tab = 1 })
                    1 -> ChatScreen(vm, onOpenPlan = { tab = 0 })
                    2 -> NotificationsPlaceholderScreen()
                    else -> StatisticsPlaceholderScreen()
                }
            }
        }
    }
}

data class Quad(val label: String, val emoji: String, val index: Int, val hasBadge: Boolean)

@Composable
fun NotificationsPlaceholderScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B131C)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("🔔", fontSize = 48.sp)
            Text("Trip Notifications (2 Unread)", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
            Text("Upcoming trip alerts will appear here.", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
        }
    }
}

@Composable
fun StatisticsPlaceholderScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B131C)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("📊", fontSize = 48.sp)
            Text("Transit Statistics", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
            Text("Your carbon savings & travel history.", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
        }
    }
}
