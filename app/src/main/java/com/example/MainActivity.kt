package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.util.ThemePreferences
import com.example.ui.AppNavigation
import com.example.ui.theme.MawuoodScoutsTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themePrefs = remember { ThemePreferences(applicationContext) }
            val systemDark = isSystemInDarkTheme()
            val isDarkMode by themePrefs.isDarkMode.collectAsStateWithLifecycle(initialValue = systemDark)
            val scope = rememberCoroutineScope()

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MawuoodScoutsTheme(darkTheme = isDarkMode) {
                    AppNavigation(
                        isDarkMode = isDarkMode,
                        onToggleDarkMode = { enabled ->
                            scope.launch { themePrefs.setDarkMode(enabled) }
                        }
                    )
                }
            }
        }
    }
}
