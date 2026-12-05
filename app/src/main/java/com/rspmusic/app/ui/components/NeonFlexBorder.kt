package com.rspmusic.app.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

@Composable
fun NeonFlexBorder(
    enabled: Boolean,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val visibilityAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "neonVisibilityAlpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "neonPulseTransition")
    val pulseFactor by infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "neonPulseFactor"
    )

    val activePulse = if (isPlaying) pulseFactor else 0.72f
    val primaryColor = MaterialTheme.colorScheme.primary
    val highlightColor = MaterialTheme.colorScheme.secondary

    val glowPaint = remember {
        Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        content()

        if (visibilityAlpha > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val inset = 2.dp.toPx()
                val cornerRadiusPx = 28.dp.toPx()
                val baseGlowWidth = (6.dp.toPx()) * (0.85f + 0.35f * activePulse)
                val blurRadius = (18.dp.toPx()) * (0.8f + 0.4f * activePulse)

                val glowColor = primaryColor.copy(alpha = (0.78f * activePulse * visibilityAlpha).coerceIn(0f, 1f))
                val coreColor = highlightColor.copy(alpha = (0.95f * visibilityAlpha).coerceIn(0f, 1f))

                drawIntoCanvas { canvas ->
                    glowPaint.color = glowColor.toArgb()
                    glowPaint.strokeWidth = baseGlowWidth
                    glowPaint.maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)

                    canvas.nativeCanvas.drawRoundRect(
                        inset,
                        inset,
                        size.width - inset,
                        size.height - inset,
                        cornerRadiusPx,
                        cornerRadiusPx,
                        glowPaint
                    )
                }

                // Crisp inner neon filament tube
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.9f * visibilityAlpha),
                            coreColor,
                            primaryColor.copy(alpha = 0.9f * visibilityAlpha)
                        )
                    ),
                    topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(
                        width = (size.width - inset * 2f).coerceAtLeast(0f),
                        height = (size.height - inset * 2f).coerceAtLeast(0f)
                    ),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerRadiusPx, cornerRadiusPx),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 2.2.dp.toPx()
                    )
                )

                // Subtle edge vignette glow along top & bottom bezels
                val edgeAlpha = 0.14f * activePulse * visibilityAlpha
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = edgeAlpha),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = 32.dp.toPx()
                    ),
                    size = androidx.compose.ui.geometry.Size(size.width, 32.dp.toPx())
                )
            }
        }
    }
}
