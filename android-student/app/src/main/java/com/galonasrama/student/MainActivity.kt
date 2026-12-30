package com.galonasrama.student

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.galonasrama.student.data.StudentViewModel
import com.galonasrama.student.glass.LocalGlassOpacity
import com.galonasrama.student.theme.MaterialGlassTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val model: StudentViewModel = viewModel()
            val state by model.state.collectAsStateWithLifecycle()
            val dark = state.darkOverride ?: isSystemInDarkTheme()

            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(style, style)
            }

            MaterialGlassTheme(dark = dark, dynamic = state.dynamicColor) {
                CompositionLocalProvider(LocalGlassOpacity provides state.glassOpacity) {
                    Surface {
                        GalonStudentApp(state = state, model = model)
                    }
                }
            }
        }
    }
}
