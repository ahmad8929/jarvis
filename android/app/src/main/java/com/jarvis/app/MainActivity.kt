package com.jarvis.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import com.jarvis.app.auth.AuthState
import com.jarvis.app.auth.AuthViewModel
import com.jarvis.app.ui.screens.BriefingSettingsScreen
import com.jarvis.app.ui.screens.DashboardScreen
import com.jarvis.app.ui.screens.HomeScreen
import com.jarvis.app.ui.screens.IntegrationsScreen
import com.jarvis.app.ui.screens.LoginScreen
import com.jarvis.app.ui.screens.MemoryScreen
import com.jarvis.app.ui.screens.RegisterScreen
import com.jarvis.app.ui.screens.TaskScreen
import com.jarvis.app.ui.screens.VoiceSettingsScreen
import com.jarvis.app.ui.theme.JarvisTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarvisTheme {
                val authViewModel: AuthViewModel = hiltViewModel()
                val authState by authViewModel.authState.collectAsState()

                var screen by remember {
                    mutableStateOf(intent.getStringExtra("navigate_to") ?: "home")
                }

                when {
                    authState is AuthState.LoggedOut && screen != "register" -> {
                        LoginScreen(
                            onNavigateToRegister = { screen = "register" }
                        )
                    }
                    authState is AuthState.LoggedOut && screen == "register" -> {
                        RegisterScreen(
                            onNavigateToLogin = { screen = "home" }
                        )
                    }
                    else -> {
                        when (screen) {
                            "memories"          -> MemoryScreen(onBack = { screen = "home" })
                            "tasks"             -> TaskScreen(onBack = { screen = "home" })
                            "voice_settings"    -> VoiceSettingsScreen(onBack = { screen = "home" })
                            "dashboard"         -> DashboardScreen(
                                onBack = { screen = "home" },
                                onNavigateToBriefingSettings = { screen = "briefing_settings" }
                            )
                            "briefing_settings" -> BriefingSettingsScreen(onBack = { screen = "dashboard" })
                            "integrations"      -> IntegrationsScreen(onBack = { screen = "home" })
                            else                -> HomeScreen(
                                onNavigateToMemories      = { screen = "memories" },
                                onNavigateToTasks         = { screen = "tasks" },
                                onNavigateToVoiceSettings = { screen = "voice_settings" },
                                onNavigateToDashboard     = { screen = "dashboard" },
                                onNavigateToIntegrations  = { screen = "integrations" }
                            )
                        }
                    }
                }
            }
        }
    }
}
