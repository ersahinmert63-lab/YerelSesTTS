package com.antigravity.yerelses

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.antigravity.yerelses.ui.YerelSesScreen
import com.antigravity.yerelses.ui.YerelSesViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            val vm: YerelSesViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()

            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFE9AA4C),
                    secondary = Color(0xFF6E8FFF),
                    background = Color(0xFF080A11),
                    surface = Color(0xFF111522),
                    onBackground = Color(0xFFF1F4FB),
                    onSurface = Color(0xFFF1F4FB)
                )
            ) {
                YerelSesScreen(
                    state = state,
                    vm = vm,
                    onOpenSystemTtsSettings = {
                        runCatching {
                            startActivity(Intent("com.android.settings.TTS_SETTINGS"))
                        }
                    }
                )
            }
        }
    }
}
