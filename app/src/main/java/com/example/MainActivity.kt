package com.example

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.GeminiRepository
import com.example.ai.SirajVoice
import com.example.ai.configureAppCheck
import com.example.data.FirestorePlatformRepository
import com.example.ui.MainViewModel
import com.example.ui.SirajApp
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.SirajTheme
import com.example.util.ChatHistoryStorage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

private fun FirebaseAuth.authStateFlow() = callbackFlow<FirebaseUser?> {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    trySend(currentUser)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or Firebase operations
        configureAppCheck(this, intent)

        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        enableEdgeToEdge()

        val prefs = applicationContext.getSharedPreferences("siraj_prefs", Context.MODE_PRIVATE)
        val savedDarkTheme = prefs.getBoolean("is_dark_theme", true)
        val savedEyeComfort = prefs.getBoolean("is_eye_comfort_mode", false)
        val savedUiScale = prefs.getFloat("ui_scale", 1.0f)
        val savedVoiceId = prefs.getString("selected_voice_id", null)
        val savedVoice = SirajVoice.entries.firstOrNull { it.voiceId == savedVoiceId }
        val savedThemeStyleName = prefs.getString("app_theme_style", null)
        val savedThemeStyle = AppThemeStyle.entries.firstOrNull { it.name == savedThemeStyleName }
        val savedChatHistory = ChatHistoryStorage.load(applicationContext)

        val authFlow = Firebase.auth.authStateFlow()

        setContent {
            val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
            val user = currentUser

            if (user == null) {
                val useDarkUnauth = savedDarkTheme || savedEyeComfort
                LaunchedEffect(useDarkUnauth) {
                    if (useDarkUnauth) {
                        enableEdgeToEdge(
                            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
                        )
                    } else {
                        enableEdgeToEdge(
                            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        )
                    }
                }
                SirajTheme(
                    darkTheme = savedDarkTheme,
                    eyeComfortMode = savedEyeComfort,
                    themeStyle = savedThemeStyle ?: AppThemeStyle.CLASSIC,
                    uiScale = savedUiScale
                ) {
                    AuthScreen()
                }
            } else {
                key(user.uid) {
                    val firestoreRepo = remember(user.uid) {
                        FirestorePlatformRepository(applicationContext)
                    }
                    val mainViewModel: MainViewModel = viewModel(
                        key = "main_vm_${user.uid}",
                        factory = object : ViewModelProvider.Factory {
                            @Suppress("UNCHECKED_CAST")
                            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                                return MainViewModel(
                                    repository = GeminiRepository(),
                                    firestoreRepo = firestoreRepo,
                                    currentUserId = user.uid
                                ) as T
                            }
                        }
                    )

                    remember(user.uid) {
                        mainViewModel.restorePreferences(
                            isDarkTheme = savedDarkTheme,
                            isEyeComfortMode = savedEyeComfort,
                            uiScale = savedUiScale,
                            selectedVoice = savedVoice,
                            themeStyle = savedThemeStyle
                        )
                        mainViewModel.restoreChatHistory(savedChatHistory)
                        true
                    }

                    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
                    val useDarkSystemBars = uiState.isDarkTheme || uiState.isEyeComfortMode

                    LaunchedEffect(useDarkSystemBars) {
                        if (useDarkSystemBars) {
                            enableEdgeToEdge(
                                statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                                navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
                            )
                        } else {
                            enableEdgeToEdge(
                                statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                                navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                            )
                        }
                    }

                    SirajTheme(
                        darkTheme = uiState.isDarkTheme,
                        eyeComfortMode = uiState.isEyeComfortMode,
                        themeStyle = uiState.appThemeStyle,
                        uiScale = uiState.uiScale
                    ) {
                        SirajApp(
                            uiState = uiState,
                            viewModel = mainViewModel
                        )
                    }
                }
            }
        }
    }
}
