package com.example

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.player.BoomboxPlaybackService
import com.example.ui.BoomboxApp
import com.example.ui.theme.BoomboxTheme
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.BoomboxViewModel
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: BoomboxViewModel = viewModel()
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
            var showLockScreenOverlay by remember { mutableStateOf(false) }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                if (granted && (playbackState.isPlaying || playbackState.currentTrack != null)) {
                    BoomboxPlaybackService.syncService(
                        context = this@MainActivity,
                        isPlaying = playbackState.isPlaying || playbackState.isBuffering,
                    )
                }
            }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val hasPermission = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasPermission) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            val systemDark = isSystemInDarkTheme()
            val isDark = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            // Apply selected language locale for date/time/number formatting
            LaunchedEffect(prefs.appLanguage) {
                runCatching {
                    Locale.setDefault(Locale.forLanguageTag(prefs.appLanguage.tag))
                }
            }

            // Apply custom lock screen window flag when enabled
            LaunchedEffect(prefs.customLockScreen) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    setShowWhenLocked(prefs.customLockScreen)
                } else {
                    @Suppress("DEPRECATION")
                    if (prefs.customLockScreen) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
                    }
                }
                if (!prefs.customLockScreen) {
                    showLockScreenOverlay = false
                }
            }

            // Show Boombox's custom lock screen overlay on screen wake when enabled & playing
            DisposableEffect(prefs.customLockScreen) {
                if (!prefs.customLockScreen) {
                    onDispose { }
                } else {
                    val receiver = object : BroadcastReceiver() {
                        override fun onReceive(context: Context?, intent: Intent?) {
                            if (intent?.action == Intent.ACTION_SCREEN_ON &&
                                viewModel.preferences.value.customLockScreen &&
                                viewModel.playbackState.value.isPlaying
                            ) {
                                showLockScreenOverlay = true
                            }
                        }
                    }
                    val filter = IntentFilter(Intent.ACTION_SCREEN_ON)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                    } else {
                        registerReceiver(receiver, filter)
                    }
                    onDispose {
                        runCatching { unregisterReceiver(receiver) }
                    }
                }
            }

            SideEffect {
                val barStyle = if (isDark || showLockScreenOverlay) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }

            BoomboxTheme(
                themeMode = prefs.themeMode,
                accentPalette = prefs.accentPalette,
            ) {
                BoomboxApp(
                    viewModel = viewModel,
                    isDarkTheme = isDark,
                    showLockScreenOverlay = showLockScreenOverlay,
                    onShowLockScreenOverlay = { showLockScreenOverlay = true },
                    onDismissLockScreenOverlay = { showLockScreenOverlay = false },
                )
            }
        }
    }
}
