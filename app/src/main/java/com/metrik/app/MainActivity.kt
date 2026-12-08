package com.metrik.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrik.app.navigation.MetrikApp
import com.metrik.app.ui.theme.MetrikTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * AppCompatActivity (not ComponentActivity) is required so that
 * AppCompatDelegate.setApplicationLocales recreates the screen in the new language
 * on Android versions older than 13.
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Keep the splash until preferences are read, so the theme never flashes.
        splash.setKeepOnScreenCondition { viewModel.uiState.value is MainUiState.Loading }
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val prefs = (state as? MainUiState.Ready)?.preferences ?: return@setContent
            MetrikTheme(themeMode = prefs.themeMode, dynamicColor = prefs.dynamicColor) {
                MetrikApp(preferences = prefs)
            }
        }
    }
}
