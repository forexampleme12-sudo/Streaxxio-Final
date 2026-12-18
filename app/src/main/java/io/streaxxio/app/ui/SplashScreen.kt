package io.streaxxio.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.ui.text.TextStyle
import io.streaxxio.app.ui.theme.LocalGlass
import kotlinx.coroutines.delay

@Composable
fun SplashOverlay(onFinished: () -> Unit) {
    val glass = LocalGlass.current
    var visible by remember { mutableStateOf(true) }

    // Entrance animation
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.85f) }
    val subtitleOffsetY = remember { Animatable(60f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val logoShadowShift = remember { Animatable(-80f) }

    // Pulse loop for the dynamic shadow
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

    // Final fade out
    val fadeOut = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // 1. Logo + title fade/scale in
        launch {
            alpha.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
        launch {
            scale.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
        }

        // 2. "Designed by RayT" slides up from underneath
        delay(350)
        launch {
            subtitleAlpha.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
        }
        launch {
            subtitleOffsetY.animateTo(0f, tween(650, easing = FastOutSlowInEasing))
        }

        // 3. Dynamic shadow sweep left-to-right
        launch {
            logoShadowShift.animateTo(80f, tween(1600, easing = LinearEasing))
        }

        // 4. Hold briefly then fade whole splash out
        delay(1800)
        fadeOut.animateTo(0f, tween(450, easing = FastOutLinearInEasing))
        visible = false
        onFinished()
    }

    if (!visible) return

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
            // Dynamic glowing shadow behind STREAXXIO
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .width(220.dp)
                        .height(60.dp)
                        .blur(32.dp)
                        .graphicsLayer {
                            translationX = logoShadowShift.value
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
                            start = Offset(logoShadowShift.value - 120f, 0f),
                            end = Offset(logoShadowShift.value + 220f, 120f)
                        )
                    )
                )
            }

            Spacer(Modifier.height(16.dp))

            // "Designed by RayT" coming from underneath
            Text(
                text = "Designed by RayT",
                color = Color(0xFFC9B3FF),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    this.alpha = subtitleAlpha.value
                    this.translationY = subtitleOffsetY.value
                }
            )
        }
    }
}
