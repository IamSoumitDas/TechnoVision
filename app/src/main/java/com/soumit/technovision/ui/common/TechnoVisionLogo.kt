package com.soumit.technovision.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.soumit.technovision.ui.theme.TechnoVisionTheme
import kotlin.math.abs

/**
 * Dynamic-color Techno Vision brand mark (TV Prism + Vision Node).
 * Automatically adapts to Material You dynamic colors, Light/Dark themes,
 * and Offline Lockdown (warm terracotta/amber) color schemes.
 */
@Composable
fun TechnoVisionLogo(
    modifier: Modifier = Modifier,
    showBadge: Boolean = true,
    badgeShape: Shape = MaterialTheme.shapes.extraLarge,
    isAnimating: Boolean = false,
    contentDescription: String? = null,
    badgeColor: Color = MaterialTheme.colorScheme.primaryContainer,
    vColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    tColor: Color = MaterialTheme.colorScheme.primary,
    nodeColor: Color = MaterialTheme.colorScheme.tertiary
) {
    val tAlpha: Float
    val tScaleX: Float
    val vAlpha: Float
    val diamondAlpha: Float
    val diamondScale: Float
    val diamondRotation: Float

    if (isAnimating) {
        val infiniteTransition = rememberInfiniteTransition(label = "tv_logo_prism_wave")
        val phase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_phase"
        )

        fun pulseWindow(center: Float, width: Float = 0.28f): Float {
            val dist = abs(phase - center).let { d -> minOf(d, 1f - d) }
            return (1f - (dist / width)).coerceIn(0f, 1f)
        }

        val tBoost = pulseWindow(0.18f)
        val vBoost = pulseWindow(0.45f)
        val dBoost = pulseWindow(0.72f)

        tAlpha = 0.45f + 0.55f * tBoost
        tScaleX = 1f + 0.05f * tBoost
        vAlpha = 0.45f + 0.55f * vBoost
        diamondAlpha = 0.55f + 0.45f * dBoost
        diamondScale = 0.92f + 0.28f * dBoost
        diamondRotation = dBoost * 45f
    } else {
        tAlpha = 1f
        tScaleX = 1f
        vAlpha = 1f
        diamondAlpha = 1f
        diamondScale = 1f
        diamondRotation = 0f
    }

    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            this.role = Role.Image
        }
    } else {
        Modifier
    }

    val containerModifier = if (showBadge) {
        modifier
            .then(semanticsModifier)
            .clip(badgeShape)
            .background(badgeColor)
    } else {
        modifier.then(semanticsModifier)
    }

    val vPath = remember { Path() }
    val diamondPath = remember { Path() }

    Box(
        modifier = containerModifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Map the 68x68 inner region ([20..88]) of the 108x108 adaptive canvas into this box
            val viewportSpan = if (showBadge) 78f else 58f
            val scale = size.minDimension / viewportSpan
            val offset = -((108f - viewportSpan) / 2f) * scale

            fun sx(x: Float): Float = (x * scale) + offset
            fun sy(y: Float): Float = (y * scale) + offset

            val effectiveTColor = tColor.copy(alpha = tColor.alpha * tAlpha)
            withTransform({
                scale(scaleX = tScaleX, scaleY = 1f, pivot = Offset(sx(54f), sy(33f)))
            }) {
                // Floating T crossbar
                drawRoundRect(
                    color = effectiveTColor,
                    topLeft = Offset(sx(29f), sy(29.5f)),
                    size = Size(50f * scale, 6.8f * scale),
                    cornerRadius = CornerRadius(3.4f * scale, 3.4f * scale)
                )

                // Short T vertical stem
                drawRoundRect(
                    color = effectiveTColor,
                    topLeft = Offset(sx(50.9f), sy(33f)),
                    size = Size(6.2f * scale, 14.5f * scale),
                    cornerRadius = CornerRadius(3.1f * scale, 3.1f * scale)
                )
            }

            // Outer V frame
            vPath.reset()
            vPath.moveTo(sx(33f), sy(41.5f))
            vPath.lineTo(sx(54f), sy(79f))
            vPath.lineTo(sx(75f), sy(41.5f))
            drawPath(
                path = vPath,
                color = vColor.copy(alpha = vColor.alpha * vAlpha),
                style = Stroke(
                    width = 6.8f * scale,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Center Vision diamond node
            val center = Offset(sx(54f), sy(54.5f))
            diamondPath.reset()
            diamondPath.moveTo(sx(54f), sy(49.5f))
            diamondPath.lineTo(sx(59f), sy(54.5f))
            diamondPath.lineTo(sx(54f), sy(59.5f))
            diamondPath.lineTo(sx(49f), sy(54.5f))
            diamondPath.close()
            withTransform({
                rotate(degrees = diamondRotation, pivot = center)
                scale(scaleX = diamondScale, scaleY = diamondScale, pivot = center)
            }) {
                drawPath(
                    path = diamondPath,
                    color = nodeColor.copy(alpha = nodeColor.alpha * diamondAlpha)
                )
            }
        }
    }
}

@Preview(name = "Logo - Light / Dark / Offline", showBackground = true)
@Composable
fun TechnoVisionLogoPreview() {
    Surface {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TechnoVisionTheme(darkTheme = false, dynamicColor = false, isOnline = true) {
                TechnoVisionLogo(modifier = Modifier.size(76.dp))
            }
            TechnoVisionTheme(darkTheme = true, dynamicColor = false, isOnline = true) {
                TechnoVisionLogo(modifier = Modifier.size(76.dp))
            }
            TechnoVisionTheme(darkTheme = false, dynamicColor = false, isOnline = false) {
                TechnoVisionLogo(modifier = Modifier.size(76.dp))
            }
        }
    }
}

@Preview(name = "Logo - Prism Wave Animated", showBackground = true, widthDp = 220, heightDp = 220)
@Composable
fun TechnoVisionLogoAnimatedPreview() {
    TechnoVisionTheme(darkTheme = false, dynamicColor = false, isOnline = true) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(contentAlignment = Alignment.Center) {
                TechnoVisionLogo(
                    modifier = Modifier.size(80.dp),
                    isAnimating = true
                )
            }
        }
    }
}
