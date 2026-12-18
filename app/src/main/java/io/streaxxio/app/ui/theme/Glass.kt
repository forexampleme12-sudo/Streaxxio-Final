package io.streaxxio.app.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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

/**
 * Liquid-glass surface: frosted tint, animated specular sweep, refraction border.
 * The frosted backdrop is faked with a translucent gradient tint so the surface
 * works on every API level (no RenderEffect required below Android 12).
 */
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
                tween(4600, easing = LinearEasing),
                RepeatMode.Restart
            ),
            label = "sweep"
        ).value
    } else {
        -1.2f
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        glass.tint,
                        glass.tint.copy(alpha = glass.tint.alpha * 0.55f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        glass.stroke.copy(alpha = glass.stroke.alpha * borderAlpha),
                        glass.stroke.copy(alpha = glass.stroke.alpha * 0.35f * borderAlpha),
                        glass.stroke.copy(alpha = glass.stroke.alpha * 0.8f * borderAlpha)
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
                    val grad = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (glass.isDark) 0.06f else 0.30f),
                            Color.Transparent
                        ),
                        startX = x - w * 0.35f,
                        endX = x + w * 0.35f
                    )
                    drawRect(grad)
                }
                drawLine(
                    color = Color.White.copy(alpha = if (glass.isDark) 0.10f else 0.5f),
                    start = Offset(size.width * 0.12f, 0.5f),
                    end = Offset(size.width * 0.88f, 0.5f),
                    strokeWidth = 1.5f
                )
            },
        content = content
    )
}
