package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.R
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.OverlordCrimson

/** Animated watchful crimson eye with pulsing aura and active sonar rings. */
@Composable
fun OjoVigilante(
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    accentColor: Color = OverlordCrimson,
) {
    val description = stringResource(R.string.cd_jarvis_eye)
    val transition = rememberInfiniteTransition(label = "jarvis_eye_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.58f,
        targetValue = if (isActive) 1.15f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isActive) 650 else 1600,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val ripple by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ripple",
    )

    Canvas(
        modifier = modifier.semantics { contentDescription = description },
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = (size.height * 0.43f).coerceAtMost(size.width * 0.16f)

        if (isActive) {
            val ringRadius = r * (1.2f + ripple * 1.9f)
            drawCircle(
                color = accentColor.copy(alpha = (1f - ripple) * 0.45f),
                radius = ringRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 2f),
            )
        }

        // Layered ambient halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.42f * pulse.coerceAtMost(1f)),
                    accentColor.copy(alpha = 0.08f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = r * 2.4f,
            ),
            radius = r * 2.4f,
            center = Offset(cx, cy),
        )

        val eyePath = Path().apply {
            moveTo(cx - r * 2.65f, cy)
            quadraticTo(cx, cy - r * 1.62f, cx + r * 2.65f, cy)
            quadraticTo(cx, cy + r * 1.62f, cx - r * 2.65f, cy)
            close()
        }

        // Dark filled eye socket
        drawPath(
            path = eyePath,
            color = ObsidianCanvas.copy(alpha = 0.85f),
        )
        drawPath(
            path = eyePath,
            color = accentColor,
            style = Stroke(width = r * 0.12f),
        )

        val irisRadius = r * 0.82f
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color.White,
                    (0.32f * pulse).coerceIn(0.15f, 0.72f) to accentColor,
                    1f to accentColor.copy(alpha = 0f),
                ),
                center = Offset(cx, cy),
                radius = irisRadius,
            ),
            radius = irisRadius,
            center = Offset(cx, cy),
        )

        // Vertical slit pupil
        drawOval(
            color = ObsidianCanvas,
            topLeft = Offset(cx - r * 0.095f, cy - r * 0.54f),
            size = Size(r * 0.19f, r * 1.08f),
        )

        // Crisp specular highlight dot
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = r * 0.12f,
            center = Offset(cx - r * 0.24f, cy - r * 0.22f),
        )
    }
}
