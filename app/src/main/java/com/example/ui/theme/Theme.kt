package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LiquidGlassColorScheme = darkColorScheme(
    primary = LiquidCyan,
    onPrimary = Color(0xFF031926),
    primaryContainer = Color(0xFF0E344D),
    onPrimaryContainer = Color(0xFFCFF2FF),
    secondary = LiquidViolet,
    onSecondary = Color(0xFF121036),
    secondaryContainer = Color(0xFF252459),
    onSecondaryContainer = Color(0xFFE0E2FF),
    tertiary = CinemaCrimson,
    onTertiary = Color.White,
    background = ObsidianCanvas,
    onBackground = IvoryPrimary,
    surface = MidnightSurface,
    onSurface = IvoryPrimary,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = SilverSecondary,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = SlateSurfaceVariant,
    surfaceContainerHigh = ElevatedCardSurface,
    outline = HairlineOutline,
    outlineVariant = Color(0xFF1E2740)
)

private val LiquidGlassShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun MovieCloneTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LiquidGlassColorScheme,
        typography = Typography,
        shapes = LiquidGlassShapes,
        content = content
    )
}
