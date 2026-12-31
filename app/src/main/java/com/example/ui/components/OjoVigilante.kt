package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.R
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.OverlordCrimson
import com.example.ui.theme.SurfaceOutlineBright
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Animated alien starship AI optic core (bio-plasma radar visor) with:
 * - Predatory autonomous eye saccades (darts, locks on, sweeps)
 * - Touch-tracking lock-on when dragged or tapped inside the visor
 * - Rotating HUD targeting reticle and anamorphic crimson laser flare
 */
@Composable
fun OjoVigilante(
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    accentColor: Color = EditorialGold,
) {
    val description = stringResource(R.string.cd_jarvis_eye)
    val transition = rememberInfiniteTransition(label = "mecha_optic_core")

    val pulse by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = if (isActive) 1.2f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isActive) 520 else 1550,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val reticleAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isActive) 2800 else 9500,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "reticle_angle",
    )
    val ripple by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ripple",
    )

    // Normalized gaze coordinates in [-1f, 1f]
    val gazeX = remember { Animatable(0f) }
    val gazeY = remember { Animatable(0f) }
    var touchTarget by remember { mutableStateOf<Offset?>(null) }

    // Smooth lock-on when user taps/drags the visor, otherwise predatory autonomous saccades
    LaunchedEffect(isActive, touchTarget) {
        val manual = touchTarget
        if (manual != null) {
            launch { gazeX.animateTo(manual.x, spring(stiffness = Spring.StiffnessMediumLow)) }
            launch { gazeY.animateTo(manual.y, spring(stiffness = Spring.StiffnessMediumLow)) }
            delay(1600L)
            touchTarget = null
            return@LaunchedEffect
        }

        // Scripted robotic scanning sequence: lock -> hold -> dart -> return center
        val sequence = if (isActive) {
            listOf(
                Triple(-0.82f, -0.18f, 340L),
                Triple(0.84f, 0.14f, 280L),
                Triple(0.0f, -0.22f, 240L),
                Triple(-0.68f, 0.2f, 300L),
                Triple(0.72f, -0.15f, 260L),
                Triple(0.0f, 0.0f, 420L),
            )
        } else {
            listOf(
                Triple(-0.75f, 0.05f, 1450L),
                Triple(-0.75f, 0.05f, 950L),
                Triple(0.0f, 0.0f, 1150L),
                Triple(0.78f, -0.14f, 1300L),
                Triple(0.78f, -0.14f, 1050L),
                Triple(0.32f, 0.18f, 900L),
                Triple(0.0f, 0.0f, 1700L),
            )
        }
        var idx = 0
        while (true) {
            val (tx, ty, holdMs) = sequence[idx % sequence.size]
            val moveSpec = spring<Float>(
                dampingRatio = if (isActive) 0.72f else 0.85f,
                stiffness = if (isActive) 420f else 190f,
            )
            launch { gazeX.animateTo(tx, moveSpec) }
            launch { gazeY.animateTo(ty, moveSpec) }
            delay(holdMs)
            idx++
        }
    }

    Canvas(
        modifier = modifier
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull()
                        if (change != null && change.pressed && size.width > 0 && size.height > 0) {
                            val nx = ((change.position.x / size.width) * 2f - 1f).coerceIn(-1f, 1f)
                            val ny = ((change.position.y / size.height) * 2f - 1f).coerceIn(-1f, 1f)
                            touchTarget = Offset(nx, ny)
                        }
                    }
                }
            },
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = (size.height * 0.44f).coerceAtMost(size.width * 0.17f)

        // Pupil position tracks gaze inside the visor slit
        val irisOffsetX = gazeX.value * r * 1.18f
        val irisOffsetY = gazeY.value * r * 0.18f
        val irisX = cx + irisOffsetX
        val irisY = cy + irisOffsetY

        // Reactor crimson ambient glow centered softly with gaze
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = (0.48f * pulse).coerceAtMost(0.68f)),
                    accentColor.copy(alpha = 0.10f),
                    Color.Transparent,
                ),
                center = Offset(cx + irisOffsetX * 0.35f, cy + irisOffsetY * 0.35f),
                radius = r * 2.75f,
            ),
            radius = r * 2.75f,
            center = Offset(cx + irisOffsetX * 0.35f, cy + irisOffsetY * 0.35f),
        )

        // Active sonar targeting wave
        if (isActive) {
            val waveR = r * (1.25f + ripple * 2.15f)
            drawCircle(
                color = accentColor.copy(alpha = (1f - ripple) * 0.55f),
                radius = waveR,
                center = Offset(cx, cy),
                style = Stroke(width = 2f),
            )
        }

        // Rotating outer alien orbital ring & counter-rotating inner containment arcs
        rotate(degrees = reticleAngle, pivot = Offset(cx, cy)) {
            val arcR = r * 1.56f
            val arcSize = Size(arcR * 2f, arcR * 2f)
            val topLeft = Offset(cx - arcR, cy - arcR)
            val stroke = Stroke(width = (r * 0.085f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
            val arcColor = if (isActive) accentColor.copy(alpha = 0.92f) else accentColor.copy(alpha = 0.48f)
            drawArc(arcColor, startAngle = 10f, sweepAngle = 68f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            drawArc(arcColor, startAngle = 130f, sweepAngle = 68f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            drawArc(arcColor, startAngle = 250f, sweepAngle = 68f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
        }
        // Counter-rotating radar sweep arc
        rotate(degrees = -reticleAngle * 1.4f, pivot = Offset(cx, cy)) {
            val innerR = r * 1.24f
            drawArc(
                color = OverlordCrimson.copy(alpha = if (isActive) 0.72f else 0.34f),
                startAngle = 0f,
                sweepAngle = 52f,
                useCenter = false,
                topLeft = Offset(cx - innerR, cy - innerR),
                size = Size(innerR * 2f, innerR * 2f),
                style = Stroke(width = (r * 0.06f).coerceAtLeast(1.1f), cap = StrokeCap.Round),
            )
            drawArc(
                color = SurfaceOutlineBright.copy(alpha = 0.52f),
                startAngle = 180f,
                sweepAngle = 58f,
                useCenter = false,
                topLeft = Offset(cx - innerR, cy - innerR),
                size = Size(innerR * 2f, innerR * 2f),
                style = Stroke(width = (r * 0.05f).coerceAtLeast(1.0f), cap = StrokeCap.Round),
            )
        }

        // Outer angular armored alien lens housing
        val w = r * 2.85f
        val h = r * 0.92f
        val bevel = r * 0.52f
        val housingPath = Path().apply {
            moveTo(cx - w, cy - h * 0.06f)
            lineTo(cx - w + bevel, cy - h)
            lineTo(cx + w - bevel, cy - h)
            lineTo(cx + w, cy - h * 0.06f)
            lineTo(cx + w - bevel * 1.2f, cy + h * 0.86f)
            lineTo(cx, cy + h * 1.15f)
            lineTo(cx - w + bevel * 1.2f, cy + h * 0.86f)
            close()
        }

        drawPath(
            path = housingPath,
            color = ObsidianCanvas.copy(alpha = 0.95f),
        )
        drawPath(
            path = housingPath,
            brush = Brush.horizontalGradient(
                listOf(
                    SurfaceOutlineBright.copy(alpha = 0.72f),
                    accentColor,
                    SurfaceOutlineBright.copy(alpha = 0.72f),
                ),
            ),
            style = Stroke(width = (r * 0.11f).coerceAtLeast(1.5f)),
        )

        // Alien holographic plasma slit visor
        val sw = r * 2.3f
        val slitPath = Path().apply {
            moveTo(cx - sw, cy - r * 0.28f)
            lineTo(cx - r * 0.42f, cy - r * 0.46f)
            lineTo(cx, cy - r * 0.22f)
            lineTo(cx + r * 0.42f, cy - r * 0.46f)
            lineTo(cx + sw, cy - r * 0.28f)
            lineTo(cx + sw * 0.86f, cy + r * 0.28f)
            lineTo(cx, cy + r * 0.56f)
            lineTo(cx - sw * 0.86f, cy + r * 0.28f)
            close()
        }
        drawPath(
            path = slitPath,
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0f to Color.Transparent,
                    0.2f to accentColor.copy(alpha = 0.42f),
                    0.5f to accentColor.copy(alpha = (0.88f * pulse).coerceAtMost(1f)),
                    0.8f to accentColor.copy(alpha = 0.42f),
                    1f to Color.Transparent,
                ),
            ),
        )

        // Moving iris core, mechanical crimson pupil shutter, and spark clipped cleanly inside the visor slit
        val coreThreatColor = OverlordCrimson
        clipPath(slitPath) {
            val coreR = r * 0.64f
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to Color.White,
                        (0.32f * pulse).coerceIn(0.2f, 0.6f) to coreThreatColor,
                        0.72f to accentColor,
                        1f to Color.Transparent,
                    ),
                    center = Offset(irisX, irisY),
                    radius = coreR * 1.55f,
                ),
                radius = coreR * 1.55f,
                center = Offset(irisX, irisY),
            )

            // Angular mechanical pupil shutter
            val pupilPath = Path().apply {
                moveTo(irisX, irisY - r * 0.48f)
                lineTo(irisX + r * 0.14f, irisY)
                lineTo(irisX, irisY + r * 0.48f)
                lineTo(irisX - r * 0.14f, irisY)
                close()
            }
            drawPath(pupilPath, color = ObsidianCanvas)

            // Crisp white optical spark
            drawCircle(
                color = Color.White,
                radius = (r * 0.1f).coerceAtLeast(1.4f),
                center = Offset(irisX - r * 0.08f, irisY - r * 0.12f),
            )
        }

        // Sharp angular crown brow peak reinforcing the villain silhouette
        val browPeak = Path().apply {
            moveTo(cx - r * 0.95f, cy - h * 0.96f)
            lineTo(cx, cy - h * 0.56f)
            lineTo(cx + r * 0.95f, cy - h * 0.96f)
        }
        drawPath(
            path = browPeak,
            color = accentColor.copy(alpha = 0.9f),
            style = Stroke(width = (r * 0.1f).coerceAtLeast(1.4f), cap = StrokeCap.Square),
        )

        // Horizontal anamorphic laser flare sweeping with the iris
        val flareHalfW = r * (2.05f + if (isActive) 0.55f * pulse else 0.12f)
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, accentColor, coreThreatColor, Color.White, coreThreatColor, accentColor, Color.Transparent),
                startX = irisX - flareHalfW,
                endX = irisX + flareHalfW,
            ),
            start = Offset((irisX - flareHalfW).coerceAtLeast(cx - w * 1.05f), irisY),
            end = Offset((irisX + flareHalfW).coerceAtMost(cx + w * 1.05f), irisY),
            strokeWidth = (r * 0.14f).coerceAtLeast(1.9f),
            cap = StrokeCap.Round,
        )
    }
}
