package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val CuraGlassColorScheme = lightColorScheme(
    primary = InkPrimary,
    onPrimary = Color.White,
    primaryContainer = GlassFillSubtle,
    onPrimaryContainer = InkPrimary,
    secondary = AccentBlue,
    onSecondary = Color.White,
    secondaryContainer = AccentBlueTint,
    onSecondaryContainer = AccentBlue,
    tertiary = PendingAmber,
    onTertiary = Color.White,
    tertiaryContainer = PendingAmberTint,
    onTertiaryContainer = PendingAmber,
    background = GlassCanvasBase,
    onBackground = InkPrimary,
    surface = PureWhite,
    onSurface = InkPrimary,
    surfaceVariant = SoftInputFill,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = GlassCanvasBase,
    surfaceContainer = SoftInputFill,
    surfaceContainerHigh = Color(0xFFEAEFF6),
    surfaceContainerHighest = Color(0xFFE2E8F0),
    outline = GlassEdgeShadow,
    outlineVariant = GlassDivider,
    error = UrgentRed,
    onError = Color.White,
    errorContainer = UrgentRedTint,
    onErrorContainer = UrgentRed
)

val CuraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CuraTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = true
                isAppearanceLightNavigationBars = true
            }
        }
    }

    MaterialTheme(
        colorScheme = CuraGlassColorScheme,
        typography = AppTypography,
        shapes = CuraShapes,
        content = content
    )
}
