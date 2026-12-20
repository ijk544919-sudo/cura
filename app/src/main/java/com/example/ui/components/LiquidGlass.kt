package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassBloomBlue
import com.example.ui.theme.GlassBloomMint
import com.example.ui.theme.GlassBloomPearl
import com.example.ui.theme.GlassCanvasBase
import com.example.ui.theme.GlassEdgeHighlight
import com.example.ui.theme.GlassEdgeShadow
import com.example.ui.theme.GlassFillHigh
import com.example.ui.theme.GlassFillMedium
import com.example.ui.theme.GlassShadowColor

/**
 * Luminous atmospheric porcelain canvas inspired by iOS Liquid Glass.
 * Subtle diffused color blooms sit behind translucent glass surfaces so they refract naturally.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GlassCanvasBase)
            .drawBehind {
                val w = size.width
                val h = size.height
                // Soft glacier blue bloom (top-left)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(GlassBloomBlue.copy(alpha = 0.85f), Color.Transparent),
                        center = Offset(w * 0.14f, h * 0.08f),
                        radius = w.coerceAtLeast(h) * 0.58f
                    ),
                    center = Offset(w * 0.14f, h * 0.08f),
                    radius = w.coerceAtLeast(h) * 0.58f
                )
                // Whisper of fresh mint bloom (top-right)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(GlassBloomMint.copy(alpha = 0.72f), Color.Transparent),
                        center = Offset(w * 0.92f, h * 0.22f),
                        radius = w.coerceAtLeast(h) * 0.50f
                    ),
                    center = Offset(w * 0.92f, h * 0.22f),
                    radius = w.coerceAtLeast(h) * 0.50f
                )
                // Subtle warm pearl bloom (bottom-center)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(GlassBloomPearl.copy(alpha = 0.65f), Color.Transparent),
                        center = Offset(w * 0.45f, h * 0.94f),
                        radius = w.coerceAtLeast(h) * 0.52f
                    ),
                    center = Offset(w * 0.45f, h * 0.94f),
                    radius = w.coerceAtLeast(h) * 0.52f
                )
            },
        content = content
    )
}

/**
 * Reusable frosted Liquid Glass surface modifier with top-to-bottom specular sheen,
 * crisp white rim highlight, and soft diffused elevation shadow.
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(22.dp),
    highOpacity: Boolean = true,
    elevation: Dp = 10.dp
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = shape,
        ambientColor = GlassShadowColor,
        spotColor = GlassShadowColor,
        clip = false
    )
    .clip(shape)
    .background(
        brush = Brush.verticalGradient(
            colors = if (highOpacity) {
                listOf(
                    Color.White.copy(alpha = 0.90f),
                    GlassFillHigh,
                    Color.White.copy(alpha = 0.78f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.80f),
                    GlassFillMedium,
                    Color.White.copy(alpha = 0.64f)
                )
            }
        ),
        shape = shape
    )
    .border(
        width = 1.dp,
        brush = Brush.verticalGradient(
            colors = listOf(
                GlassEdgeHighlight,
                Color.White.copy(alpha = 0.55f),
                GlassEdgeShadow
            )
        ),
        shape = shape
    )
