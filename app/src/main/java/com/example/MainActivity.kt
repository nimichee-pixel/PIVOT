package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.PivotSessionViewModel
import com.example.ui.screens.PivotAdminScreen
import com.example.ui.screens.PivotInspectorScreen
import com.example.ui.screens.PivotLandingScreen
import com.example.ui.theme.PivotTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run before any UI, ViewModels, or Firebase AI calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            PivotTheme {
                PivotRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
private fun PivotRoot() {
    val sessionViewModel: PivotSessionViewModel = viewModel()
    var currentScreen by rememberSaveable { mutableStateOf("welcome") } // "welcome", "realtor_nina", "runner", "admin_hub"

    BackHandler(enabled = currentScreen != "welcome") {
        currentScreen = "welcome"
    }

    when (currentScreen) {
        "welcome" -> PivotLandingScreen(
            onOpenRealtorNina = { currentScreen = "realtor_nina" },
            onOpenRunner = { currentScreen = "runner" },
            onOpenAdmin = { currentScreen = "admin_hub" }
        )
        "realtor_nina" -> PivotInspectorScreen(
            userRole = "nina",
            sessionViewModel = sessionViewModel,
            onLogout = { currentScreen = "welcome" }
        )
        "runner" -> PivotInspectorScreen(
            userRole = "runner",
            sessionViewModel = sessionViewModel,
            onLogout = { currentScreen = "welcome" }
        )
        "admin_hub" -> PivotAdminScreen(
            sessionViewModel = sessionViewModel,
            onLogout = { currentScreen = "welcome" }
        )
        else -> PivotLandingScreen(
            onOpenRealtorNina = { currentScreen = "realtor_nina" },
            onOpenRunner = { currentScreen = "runner" },
            onOpenAdmin = { currentScreen = "admin_hub" }
        )
    }
}
