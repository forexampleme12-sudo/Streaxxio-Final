package io.streaxxio.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashOverlay(onFinished: () -> Unit) {
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.85f) }
    val subtitleOffsetY = remember { Animatable(60f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val shadowShift = remember { Animatable(-80f) }
    val fadeOut = remember { Animatable(1f) }

    val infinite = rememberInfiniteTransition(label = "shadow_pulse")
    val pulse by infinite.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
        launch { scale.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
        delay(350)
        launch { subtitleAlpha.animateTo(1f, tween(550, easing = FastOutSlowInEasing)) }
        launch { subtitleOffsetY.animateTo(0f, tween(650, easing = FastOutSlowInEasing)) }
        launch { shadowShift.animateTo(80f, tween(1600, easing = LinearEasing)) }
        delay(1800)
        fadeOut.animateTo(0f, tween(450, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = fadeOut.value }
            .background(
                Brush.radialGradient(
                    listOf(
                        Color(0xFF24174A),
                        Color(0xFF0B0A12),
                        Color(0xFF05040A)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                this.alpha = alpha.value
                this.scaleX = scale.value
                this.scaleY = scale.value
            }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .width(220.dp)
                        .height(60.dp)
                        .blur(32.dp)
                        .graphicsLayer {
                            translationX = shadowShift.value
                            this.alpha = 0.55f * pulse
                        }
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color(0xFF9D6BFF),
                                    Color(0xFFC9B3FF),
                                    Color(0xFF9D6BFF),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Text(
                    text = "STREAXXIO",
                    style = TextStyle(
                        fontSize = 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 4.sp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White,
                                Color(0xFFD8C8FF),
                                Color(0xFF9D6BFF),
                                Color.White
                            ),
                            start = Offset(shadowShift.value - 120f, 0f),
                            end = Offset(shadowShift.value + 220f, 120f)
                        )
                    )
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "Designed by RayT",
                color = Color(0xFFC9B3FF),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.5.sp,
                modifier = Modifier.graphicsLayer {
                    this.alpha = subtitleAlpha.value
                    this.translationY = subtitleOffsetY.value
                }
            )
        }
    }
}
