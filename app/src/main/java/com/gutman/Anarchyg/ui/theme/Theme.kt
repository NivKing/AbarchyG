package com.gutman.Anarchyg.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// ── Color palette ─────────────────────────────────────────────────────
val DeepNavy      = Color(0xFF0D1B2A)
val DarkSlate     = Color(0xFF1B2838)
val Charcoal      = Color(0xFF243447)
val TealAccent    = Color(0xFF00BFA6)
val TealDark      = Color(0xFF009688)
val SoftWhite     = Color(0xFFF0F4F8)
val MutedGray     = Color(0xFF8899AA)
val ErrorRed      = Color(0xFFEF5350)
val WarningAmber  = Color(0xFFFFB74D)
val SurfaceDark   = Color(0xFF162032)

private val DarkColorScheme = darkColorScheme(
    primary = TealAccent,
    onPrimary = DeepNavy,
    primaryContainer = TealDark,
    secondary = Color(0xFF80CBC4),
    onSecondary = DeepNavy,
    background = DeepNavy,
    surface = DarkSlate,
    surfaceVariant = Charcoal,
    onBackground = SoftWhite,
    onSurface = SoftWhite,
    onSurfaceVariant = MutedGray,
    error = ErrorRed,
    outline = MutedGray.copy(alpha = 0.3f)
)

private val LightColorScheme = lightColorScheme(
    primary = TealDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB2DFDB),
    secondary = TealAccent,
    background = Color(0xFFF5F7FA),
    surface = Color.White,
    surfaceVariant = Color(0xFFE8EDF2),
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F),
    onSurfaceVariant = Color(0xFF49454F),
    error = ErrorRed,
    outline = Color(0xFFCAC4D0)
)

@Composable
fun AnarchyGTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content
    )
}
