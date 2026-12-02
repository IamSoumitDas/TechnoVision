package com.soumit.technovision.ui.common

import androidx.compose.animation.core.FastOutSlowInEasing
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
    val diamondScale: Float
    val diamondRotation: Float

    if (isAnimating) {
        val infiniteTransition = rememberInfiniteTransition(label = "tv_logo_pulse")
        val animatedScale by infiniteTransition.animateFloat(
            initialValue = 0.86f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "diamond_scale"
        )
        val animatedRotation by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 90f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "diamond_rotation"
        )
        diamondScale = animatedScale
        diamondRotation = animatedRotation
    } else {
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

            // Floating T crossbar
            drawRoundRect(
                color = tColor,
                topLeft = Offset(sx(29f), sy(29.5f)),
                size = Size(50f * scale, 6.8f * scale),
                cornerRadius = CornerRadius(3.4f * scale, 3.4f * scale)
            )

            // Short T vertical stem
            drawRoundRect(
                color = tColor,
                topLeft = Offset(sx(50.9f), sy(33f)),
                size = Size(6.2f * scale, 14.5f * scale),
                cornerRadius = CornerRadius(3.1f * scale, 3.1f * scale)
            )

            // Outer V frame
            val vPath = Path().apply {
                moveTo(sx(33f), sy(41.5f))
                lineTo(sx(54f), sy(79f))
                lineTo(sx(75f), sy(41.5f))
            }
            drawPath(
                path = vPath,
                color = vColor,
                style = Stroke(
                    width = 6.8f * scale,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Center Vision diamond node
            val center = Offset(sx(54f), sy(54.5f))
            val diamond = Path().apply {
                moveTo(sx(54f), sy(49.5f))
                lineTo(sx(59f), sy(54.5f))
                lineTo(sx(54f), sy(59.5f))
                lineTo(sx(49f), sy(54.5f))
                close()
            }
            withTransform({
                rotate(degrees = diamondRotation, pivot = center)
                scale(scaleX = diamondScale, scaleY = diamondScale, pivot = center)
            }) {
                drawPath(path = diamond, color = nodeColor)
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
