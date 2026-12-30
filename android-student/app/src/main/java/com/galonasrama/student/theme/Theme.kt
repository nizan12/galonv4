@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.galonasrama.student.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.galonasrama.student.R
import android.os.Build

/** Cool slate page, white cards, signature blue. */
private val Light = lightColorScheme(
    primary = Color(0xFF0B57D0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF00639B),
    secondaryContainer = Color(0xFFD3E3FD),
    onSecondaryContainer = Color(0xFF041E49),
    tertiary = Color(0xFF006874),
    tertiaryContainer = Color(0xFF97F0FF),
    onTertiaryContainer = Color(0xFF001F24),
    error = Color(0xFFDC2626),
    background = Color(0xFFF1F5F9),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFF5F8FC),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFE7EEF8),
    surfaceContainerHighest = Color(0xFFDCE5F2)
)

/** Neutral deep slate, no purple cast. */
private val Dark = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF0842A0),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFF80D0FF),
    secondaryContainer = Color(0xFF0842A0),
    onSecondaryContainer = Color(0xFFD3E3FD),
    tertiary = Color(0xFF4FD8EB),
    tertiaryContainer = Color(0xFF004F58),
    onTertiaryContainer = Color(0xFF97F0FF),
    error = Color(0xFFF2B8B5),
    background = Color(0xFF121316),
    onBackground = Color(0xFFE2E2E5),
    surface = Color(0xFF121316),
    onSurface = Color(0xFFE2E2E5),
    surfaceVariant = Color(0xFF444746),
    onSurfaceVariant = Color(0xFFC4C7C5),
    outline = Color(0xFF8E918F),
    outlineVariant = Color(0xFF444746),
    surfaceContainerLowest = Color(0xFF0D0E11),
    surfaceContainerLow = Color(0xFF1A1C1E),
    surfaceContainer = Color(0xFF1E2023),
    surfaceContainerHigh = Color(0xFF282A2E),
    surfaceContainerHighest = Color(0xFF333539)
)

/** Plus Jakarta Sans, bundled as one variable font. */
private val Jakarta = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(R.font.plus_jakarta_sans, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    }
)

private val Type = Typography().let { base ->
    fun TextStyle.jakarta(weight: FontWeight? = null) =
        copy(fontFamily = Jakarta, fontWeight = weight ?: fontWeight)
    Typography(
        displayLarge = base.displayLarge.jakarta(FontWeight.Bold),
        displayMedium = base.displayMedium.jakarta(FontWeight.Bold),
        displaySmall = base.displaySmall.jakarta(FontWeight.Bold),
        headlineLarge = base.headlineLarge.jakarta(FontWeight.Bold),
        headlineMedium = base.headlineMedium.jakarta(FontWeight.SemiBold),
        headlineSmall = base.headlineSmall.jakarta(FontWeight.SemiBold),
        titleLarge = base.titleLarge.jakarta(FontWeight.Bold),
        titleMedium = base.titleMedium.jakarta(FontWeight.SemiBold),
        titleSmall = base.titleSmall.jakarta(FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.jakarta(),
        bodyMedium = base.bodyMedium.jakarta(),
        bodySmall = base.bodySmall.jakarta(),
        labelLarge = base.labelLarge.jakarta(FontWeight.SemiBold),
        labelMedium = base.labelMedium.jakarta(),
        labelSmall = base.labelSmall.jakarta()
    )
}

/** [dynamic] takes the colours from the wallpaper (Material You, Android 12+). */
@Composable
fun MaterialGlassTheme(dark: Boolean, dynamic: Boolean = false, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = if (dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context)
        // White cards on a tinted page, as in the fixed scheme.
        else dynamicLightColorScheme(context).let {
            it.copy(background = it.surfaceContainer, surfaceContainer = it.surfaceContainerLowest)
        }
    } else {
        if (dark) Dark else Light
    }
    MaterialExpressiveTheme(
        colorScheme = colors,
        motionScheme = MotionScheme.expressive(),
        typography = Type,
        content = content
    )
}
