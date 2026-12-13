package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.GlassBorderBright
import com.example.ui.theme.GlassBorderCyan
import com.example.ui.theme.GlassBorderSoft
import com.example.ui.theme.GlassTintDeep
import com.example.ui.theme.GlassTintLight
import com.example.ui.theme.GlassTintMedium
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.LiquidViolet
import com.example.ui.theme.ObsidianCanvas

/**
 * Ambient luminous prism backdrop behind all Liquid Glass surfaces so frosted
 * cards visibly refract light and depth.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "liquid_glass_aura")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_drift"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianCanvas)
    ) {
        val w = size.width
        val h = size.height

        // Top-left luminous cyan refraction orb
        val orb1Center = Offset(w * (0.14f + 0.12f * drift), h * (0.08f + 0.05f * drift))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    LiquidCyan.copy(alpha = 0.24f),
                    LiquidCyan.copy(alpha = 0.06f),
                    Color.Transparent
                ),
                center = orb1Center,
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = orb1Center
        )

        // Mid-right iridescent violet refraction orb
        val orb2Center = Offset(w * (0.88f - 0.10f * drift), h * (0.34f + 0.08f * drift))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    LiquidViolet.copy(alpha = 0.22f),
                    LiquidViolet.copy(alpha = 0.05f),
                    Color.Transparent
                ),
                center = orb2Center,
                radius = w * 0.78f
            ),
            radius = w * 0.78f,
            center = orb2Center
        )

        // Bottom-left subtle cinema rose-crimson warmth
        val orb3Center = Offset(w * (0.25f + 0.10f * drift), h * (0.84f - 0.06f * drift))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    CinemaCrimson.copy(alpha = 0.16f),
                    CinemaCrimson.copy(alpha = 0.03f),
                    Color.Transparent
                ),
                center = orb3Center,
                radius = w * 0.68f
            ),
            radius = w * 0.68f,
            center = orb3Center
        )
    }
}

/**
 * Refractive Liquid Glass container with diagonal translucent fill and
 * luminous specular rim border.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    accentTint: Color = Color.Transparent,
    borderWidth: Dp = 1.dp,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val fillBrush = Brush.linearGradient(
        colors = listOf(
            if (elevated) Color(0x36FFFFFF) else GlassTintLight,
            if (elevated) Color(0x1EFFFFFF) else GlassTintMedium,
            if (elevated) Color(0x24FFFFFF) else GlassTintDeep
        )
    )

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            GlassBorderBright,
            if (accentTint != Color.Transparent) accentTint.copy(alpha = 0.45f) else GlassBorderCyan,
            GlassBorderSoft
        )
    )

    val baseBackground = if (elevated) Color(0xB80E1424) else Color(0x8A0B101D)

    Box(
        modifier = modifier
            .clip(shape)
            .background(baseBackground)
            .background(fillBrush)
            .then(
                if (accentTint != Color.Transparent) {
                    Modifier.background(
                        Brush.radialGradient(
                            colors = listOf(
                                accentTint.copy(alpha = 0.18f),
                                Color.Transparent
                            )
                        )
                    )
                } else {
                    Modifier
                }
            )
            .border(width = borderWidth, brush = borderBrush, shape = shape)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(contentPadding),
        content = content
    )
}
