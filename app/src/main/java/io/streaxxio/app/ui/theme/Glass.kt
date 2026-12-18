package io.streaxxio.app.ui.theme

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

@Composable
fun LiquidBackground(content: @Composable BoxScope.() -> Unit) {
    val glass = LocalGlass.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = if (glass.isDark) listOf(
                        Color(0xFF2A1B4E),
                        Color(0xFF0B0A12),
                        Color(0xFF06050A)
                    ) else listOf(
                        Color(0xFFEDE7FF),
                        Color(0xFFF7F6FB),
                        Color(0xFFFFFFFF)
                    ),
                    radius = 1200f
                )
            ),
        content = content
    )
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    animated: Boolean = true,
    borderAlpha: Float = 1f,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val glass = LocalGlass.current
    val transition = rememberInfiniteTransition(label = "glass")
    val rawSweep = if (animated) {
        transition.animateFloat(
            initialValue = -1.2f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                tween(3800, easing = LinearEasing),
                RepeatMode.Restart
            ),
            label = "sweep"
        ).value
    } else -1.2f

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        glass.tint,
                        glass.tint.copy(alpha = glass.tint.alpha * 0.75f)
                    )
                )
            )
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(
                        glass.stroke.copy(alpha = glass.stroke.alpha * borderAlpha),
                        Color.Transparent,
                        glass.stroke.copy(alpha = glass.stroke.alpha * 0.6f * borderAlpha)
                    )
                ),
                shape = shape
            )
            .drawWithContent {
                drawContent()
                val sweep = rawSweep
                if (sweep > -1.1f && sweep < 1.5f) {
                    val w = size.width
                    val x = w * sweep
                    drawRect(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (glass.isDark) 0.12f else 0.35f),
                                Color.Transparent
                            ),
                            startX = x - w * 0.35f,
                            endX = x + w * 0.35f
                        )
                    )
                }
                drawLine(
                    color = Color.White.copy(alpha = if (glass.isDark) 0.18f else 0.65f),
                    start = Offset(size.width * 0.12f, 0.5f),
                    end = Offset(size.width * 0.88f, 0.5f),
                    strokeWidth = 1.5f
                )
            },
        content = content
    )
}
