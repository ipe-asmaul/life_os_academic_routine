package com.lifeos.core.designsystem

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

object LifeColors {
    val Navy = Color(0xFF0B1020)
    val Navy2 = Color(0xFF111A2E)
    val Blue = Color(0xFF3B82F6)
    val Indigo = Color(0xFF6366F1)
    val Soft = Color(0xFFF8FAFC)
    val Muted = Color(0xFF94A3B8)
    val Success = Color(0xFF22C55E)
    val Warning = Color(0xFFF59E0B)
    val Error = Color(0xFFEF4444)
}

private val Dark = darkColorScheme(
    primary = LifeColors.Blue, secondary = LifeColors.Indigo, background = LifeColors.Navy,
    surface = LifeColors.Navy, surfaceContainer = LifeColors.Navy2, surfaceVariant = LifeColors.Navy2,
    onBackground = LifeColors.Soft, onSurface = LifeColors.Soft, onSurfaceVariant = LifeColors.Muted,
    error = LifeColors.Error, onPrimary = Color.White
)
private val Light = lightColorScheme(
    primary = Color(0xFF2563EB), secondary = LifeColors.Indigo, background = LifeColors.Soft,
    surface = LifeColors.Soft, surfaceContainer = Color.White, surfaceVariant = Color.White,
    onBackground = LifeColors.Navy, onSurface = LifeColors.Navy, onSurfaceVariant = Color(0xFF475569),
    error = Color(0xFFDC2626), onPrimary = Color.White
)

private val Type = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        labelSmall = labelSmall.copy(letterSpacing = 1.2.sp)
    )
}

@Composable
fun LifeOsTheme(light: Boolean, content: @Composable () -> Unit) {
    val view = LocalView.current
    SideEffect {
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }
    MaterialTheme(
        colorScheme = if (light) Light else Dark,
        typography = Type,
        shapes = Shapes(medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp)),
        content = content
    )
}
