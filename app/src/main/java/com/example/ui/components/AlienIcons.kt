package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Bespoke alien starship glyph icon pack (xenotech console aesthetic).
 * All icons use a 24x24 viewport with razor-cut angular silhouettes, orbital nodes,
 * and split energy apertures designed to tint cleanly via Compose [Icon].
 */
object AlienIcons {
    private val ink = SolidColor(Color.White)

    private inline fun glyph(
        name: String,
        autoMirror: Boolean = false,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = "Alien.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror,
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(
        lineWidth: Float = 1.75f,
        alpha: Float = 1f,
        build: PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = ink,
            strokeAlpha = alpha,
            strokeLineWidth = lineWidth,
            strokeLineCap = StrokeCap.Square,
            strokeLineJoin = StrokeJoin.Miter,
            pathBuilder = build,
        )
    }

    private fun ImageVector.Builder.fillPath(
        alpha: Float = 1f,
        fillType: PathFillType = PathFillType.NonZero,
        build: PathBuilder.() -> Unit,
    ) {
        path(
            fill = ink,
            fillAlpha = alpha,
            pathFillType = fillType,
            pathBuilder = build,
        )
    }

    // 1. Datapad (Manuales tab) — chamfered alien monolith slate
    val Datapad: ImageVector by lazy {
        glyph("Datapad") {
            strokePath {
                moveTo(7f, 2.5f); lineTo(15f, 2.5f); lineTo(19.5f, 7f)
                lineTo(19.5f, 19f); lineTo(17f, 21.5f); lineTo(4.5f, 21.5f)
                lineTo(4.5f, 5f); close()
            }
            strokePath(lineWidth = 1.4f) {
                moveTo(14.5f, 2.5f); lineTo(14.5f, 7.5f); lineTo(19.5f, 7.5f)
            }
            fillPath {
                moveTo(8f, 10.5f); lineTo(16f, 10.5f); lineTo(14.8f, 12f); lineTo(8f, 12f); close()
                moveTo(8f, 14f); lineTo(14.5f, 14f); lineTo(13.3f, 15.5f); lineTo(8f, 15.5f); close()
                moveTo(8f, 17.5f); lineTo(11.5f, 17.5f); lineTo(10.5f, 18.9f); lineTo(8f, 18.9f); close()
            }
            fillPath {
                moveTo(8.5f, 6.2f); lineTo(10f, 7.7f); lineTo(8.5f, 9.2f); lineTo(7f, 7.7f); close()
            }
        }
    }

    val DatapadFilled: ImageVector by lazy {
        glyph("DatapadFilled") {
            fillPath(fillType = PathFillType.EvenOdd) {
                moveTo(7f, 2.5f); lineTo(14.8f, 2.5f); lineTo(19.5f, 7.2f)
                lineTo(19.5f, 19f); lineTo(17f, 21.5f); lineTo(4.5f, 21.5f)
                lineTo(4.5f, 5f); close()
                // Cut-out glyph slits
                moveTo(7.5f, 11f); lineTo(16.2f, 11f); lineTo(15f, 12.6f); lineTo(7.5f, 12.6f); close()
                moveTo(7.5f, 14.5f); lineTo(14.2f, 14.5f); lineTo(13f, 16.1f); lineTo(7.5f, 16.1f); close()
                moveTo(8.8f, 5.8f); lineTo(10.6f, 7.6f); lineTo(8.8f, 9.4f); lineTo(7f, 7.6f); close()
            }
        }
    }

    // 2. Reactor (Estudio tab / AI generation CTA) — starship energy core + flanking diamonds
    val Reactor: ImageVector by lazy {
        glyph("Reactor") {
            strokePath {
                moveTo(12f, 2.2f); lineTo(14.7f, 9.3f); lineTo(21.8f, 12f)
                lineTo(14.7f, 14.7f); lineTo(12f, 21.8f); lineTo(9.3f, 14.7f)
                lineTo(2.2f, 12f); lineTo(9.3f, 9.3f); close()
            }
            fillPath {
                moveTo(12f, 9.2f); lineTo(14.8f, 12f); lineTo(12f, 14.8f); lineTo(9.2f, 12f); close()
                moveTo(19f, 3.2f); lineTo(20.6f, 4.8f); lineTo(19f, 6.4f); lineTo(17.4f, 4.8f); close()
                moveTo(4.8f, 17.6f); lineTo(6.1f, 18.9f); lineTo(4.8f, 20.2f); lineTo(3.5f, 18.9f); close()
            }
        }
    }

    val ReactorFilled: ImageVector by lazy {
        glyph("ReactorFilled") {
            fillPath(fillType = PathFillType.EvenOdd) {
                moveTo(12f, 1.8f); lineTo(14.9f, 9.1f); lineTo(22.2f, 12f)
                lineTo(14.9f, 14.9f); lineTo(12f, 22.2f); lineTo(9.1f, 14.9f)
                lineTo(1.8f, 12f); lineTo(9.1f, 9.1f); close()
                moveTo(12f, 9.1f); lineTo(14.9f, 12f); lineTo(12f, 14.9f); lineTo(9.1f, 12f); close()
            }
            fillPath {
                moveTo(19.1f, 2.8f); lineTo(21f, 4.7f); lineTo(19.1f, 6.6f); lineTo(17.2f, 4.7f); close()
                moveTo(4.8f, 17.4f); lineTo(6.4f, 19f); lineTo(4.8f, 20.6f); lineTo(3.2f, 19f); close()
            }
        }
    }

    // 3. Oculus (JARVIS tab) — angular alien predator optic with slit pupil
    val Oculus: ImageVector by lazy {
        glyph("Oculus") {
            strokePath {
                moveTo(1.8f, 12f); lineTo(7.4f, 6.5f); lineTo(16.6f, 6.5f)
                lineTo(22.2f, 12f); lineTo(16.6f, 17.5f); lineTo(7.4f, 17.5f); close()
            }
            strokePath(lineWidth = 1.35f) {
                moveTo(12f, 3.2f); lineTo(12f, 6.2f)
                moveTo(12f, 17.8f); lineTo(12f, 20.8f)
            }
            fillPath {
                moveTo(12f, 8.2f); lineTo(14.2f, 12f); lineTo(12f, 15.8f); lineTo(9.8f, 12f); close()
            }
            fillPath(alpha = 0.7f) {
                moveTo(4.8f, 12f); lineTo(6.6f, 10.6f); lineTo(6.6f, 13.4f); close()
                moveTo(19.2f, 12f); lineTo(17.4f, 10.6f); lineTo(17.4f, 13.4f); close()
            }
        }
    }

    val OculusFilled: ImageVector by lazy {
        glyph("OculusFilled") {
            fillPath(fillType = PathFillType.EvenOdd) {
                moveTo(1.5f, 12f); lineTo(7.2f, 6f); lineTo(16.8f, 6f)
                lineTo(22.5f, 12f); lineTo(16.8f, 18f); lineTo(7.2f, 18f); close()
                // Inner aperture cut
                moveTo(12f, 7.6f); lineTo(16.2f, 12f); lineTo(12f, 16.4f); lineTo(7.8f, 12f); close()
            }
            fillPath {
                // Predatory vertical slit pupil
                moveTo(12f, 8.6f); lineTo(13.7f, 12f); lineTo(12f, 15.4f); lineTo(10.3f, 12f); close()
                moveTo(10.8f, 2.5f); lineTo(13.2f, 2.5f); lineTo(12f, 4.9f); close()
                moveTo(10.8f, 21.5f); lineTo(13.2f, 21.5f); lineTo(12f, 19.1f); close()
            }
        }
    }

    // 4. Archive (Biblioteca tab) — twin splayed alien crystal data-monoliths
    val Archive: ImageVector by lazy {
        glyph("Archive") {
            strokePath {
                moveTo(2.5f, 5.2f); lineTo(9.2f, 3.6f); lineTo(12f, 6.2f)
                lineTo(12f, 20.5f); lineTo(9.2f, 18.2f); lineTo(2.5f, 19.6f); close()
            }
            strokePath {
                moveTo(21.5f, 5.2f); lineTo(14.8f, 3.6f); lineTo(12f, 6.2f)
                lineTo(12f, 20.5f); lineTo(14.8f, 18.2f); lineTo(21.5f, 19.6f); close()
            }
            fillPath {
                moveTo(5.2f, 9f); lineTo(9.6f, 8f); lineTo(9.6f, 9.6f); lineTo(5.2f, 10.6f); close()
                moveTo(5.2f, 13f); lineTo(9.6f, 12f); lineTo(9.6f, 13.6f); lineTo(5.2f, 14.6f); close()
                moveTo(18.8f, 9f); lineTo(14.4f, 8f); lineTo(14.4f, 9.6f); lineTo(18.8f, 10.6f); close()
                moveTo(18.8f, 13f); lineTo(14.4f, 12f); lineTo(14.4f, 13.6f); lineTo(18.8f, 14.6f); close()
            }
        }
    }

    val ArchiveFilled: ImageVector by lazy {
        glyph("ArchiveFilled") {
            fillPath(fillType = PathFillType.EvenOdd) {
                moveTo(2.2f, 4.9f); lineTo(9.2f, 3.2f); lineTo(11.3f, 5.3f)
                lineTo(11.3f, 20.7f); lineTo(9.1f, 18.5f); lineTo(2.2f, 20f); close()
                moveTo(4.7f, 8.9f); lineTo(9.2f, 7.8f); lineTo(9.2f, 9.5f); lineTo(4.7f, 10.6f); close()
                moveTo(4.7f, 13.1f); lineTo(9.2f, 12f); lineTo(9.2f, 13.7f); lineTo(4.7f, 14.8f); close()
            }
            fillPath(fillType = PathFillType.EvenOdd) {
                moveTo(21.8f, 4.9f); lineTo(14.8f, 3.2f); lineTo(12.7f, 5.3f)
                lineTo(12.7f, 20.7f); lineTo(14.9f, 18.5f); lineTo(21.8f, 20f); close()
                moveTo(19.3f, 8.9f); lineTo(14.8f, 7.8f); lineTo(14.8f, 9.5f); lineTo(19.3f, 10.6f); close()
                moveTo(19.3f, 13.1f); lineTo(14.8f, 12f); lineTo(14.8f, 13.7f); lineTo(19.3f, 14.8f); close()
            }
        }
    }

    // 5. Calibration (Tune / AI engine settings) — conduit rails with diamond sliders
    val Calibration: ImageVector by lazy {
        glyph("Calibration") {
            strokePath(lineWidth = 1.65f) {
                moveTo(3f, 6.2f); lineTo(21f, 6.2f)
                moveTo(3f, 12f); lineTo(21f, 12f)
                moveTo(3f, 17.8f); lineTo(21f, 17.8f)
            }
            fillPath {
                moveTo(8.5f, 3.4f); lineTo(11.3f, 6.2f); lineTo(8.5f, 9f); lineTo(5.7f, 6.2f); close()
                moveTo(16f, 9.2f); lineTo(18.8f, 12f); lineTo(16f, 14.8f); lineTo(13.2f, 12f); close()
                moveTo(10f, 15f); lineTo(12.8f, 17.8f); lineTo(10f, 20.6f); lineTo(7.2f, 17.8f); close()
            }
        }
    }

    // 6. OrbitalScan (Investiga / web research) — alien planetoid + orbital ring
    val OrbitalScan: ImageVector by lazy {
        glyph("OrbitalScan") {
            strokePath(lineWidth = 1.6f) {
                moveTo(12f, 5.2f); lineTo(17.8f, 8.6f); lineTo(17.8f, 15.4f)
                lineTo(12f, 18.8f); lineTo(6.2f, 15.4f); lineTo(6.2f, 8.6f); close()
            }
            strokePath(lineWidth = 1.55f) {
                moveTo(2.4f, 15.6f)
                curveTo(1.2f, 11.8f, 5.2f, 7.6f, 11.4f, 5.8f)
                curveTo(17.6f, 4f, 22.8f, 5.6f, 21.6f, 9.4f)
                curveTo(20.6f, 12.6f, 17.2f, 15.6f, 12.8f, 17.2f)
            }
            fillPath {
                moveTo(12f, 9.4f); lineTo(14.4f, 12f); lineTo(12f, 14.6f); lineTo(9.6f, 12f); close()
                moveTo(19.6f, 3.6f); lineTo(21f, 5f); lineTo(19.6f, 6.4f); lineTo(18.2f, 5f); close()
            }
        }
    }

    // 7. GlyphStylus (Redacta) — plasma blade stylus over alien bars
    val GlyphStylus: ImageVector by lazy {
        glyph("GlyphStylus") {
            strokePath {
                moveTo(17.2f, 3f); lineTo(21f, 6.8f); lineTo(10.5f, 17.3f)
                lineTo(6.2f, 18.2f); lineTo(7.1f, 13.9f); close()
            }
            fillPath {
                moveTo(3f, 5.5f); lineTo(10.8f, 5.5f); lineTo(9.5f, 7.2f); lineTo(3f, 7.2f); close()
                moveTo(3f, 9.8f); lineTo(8.2f, 9.8f); lineTo(6.9f, 11.5f); lineTo(3f, 11.5f); close()
                moveTo(4f, 20f); lineTo(20.5f, 20f); lineTo(19f, 21.7f); lineTo(4f, 21.7f); close()
            }
        }
    }

    // 8. SealCheck (Apruebas / verified) — hexagonal xenotech shield + crisp check-bolt
    val SealCheck: ImageVector by lazy {
        glyph("SealCheck") {
            strokePath {
                moveTo(12f, 2.3f); lineTo(20f, 6.9f); lineTo(20f, 17.1f)
                lineTo(12f, 21.7f); lineTo(4f, 17.1f); lineTo(4f, 6.9f); close()
            }
            strokePath(lineWidth = 2.0f) {
                moveTo(8f, 12.4f); lineTo(10.8f, 15.2f); lineTo(16.4f, 8.8f)
            }
        }
    }

    // 9. HoloScroll (Maqueta / PDF schematic) — beveled alien slate with prism seal
    val HoloScroll: ImageVector by lazy {
        glyph("HoloScroll") {
            strokePath {
                moveTo(5f, 2.6f); lineTo(14.5f, 2.6f); lineTo(19.6f, 7.7f)
                lineTo(19.6f, 19.2f); lineTo(17.4f, 21.4f); lineTo(5f, 21.4f); close()
            }
            fillPath {
                moveTo(12f, 9.2f); lineTo(15.6f, 12.8f); lineTo(12f, 16.4f); lineTo(8.4f, 12.8f); close()
                moveTo(8f, 18f); lineTo(16.2f, 18f); lineTo(15.2f, 19.4f); lineTo(8f, 19.4f); close()
            }
            fillPath(alpha = 0.7f) {
                moveTo(14f, 2.6f); lineTo(14f, 8.2f); lineTo(19.6f, 8.2f); close()
            }
        }
    }

    // 10. VectorForward (ArrowForward) — twin alien chevron thruster
    val VectorForward: ImageVector by lazy {
        glyph("VectorForward", autoMirror = true) {
            strokePath(lineWidth = 2.0f) {
                moveTo(4f, 12f); lineTo(16.8f, 12f)
                moveTo(11.8f, 5.5f); lineTo(19.2f, 12f); lineTo(11.8f, 18.5f)
            }
            fillPath {
                moveTo(4f, 9.2f); lineTo(7.4f, 12f); lineTo(4f, 14.8f); close()
            }
        }
    }

    // 11. Transmit (Send) — alien starship interceptor dart
    val Transmit: ImageVector by lazy {
        glyph("Transmit", autoMirror = true) {
            fillPath {
                moveTo(2.4f, 4.2f); lineTo(22f, 12f); lineTo(2.4f, 19.8f)
                lineTo(6.2f, 12f); close()
            }
            fillPath(alpha = 0.5f) {
                moveTo(7.4f, 11.1f); lineTo(15.6f, 12f); lineTo(7.4f, 12.9f); close()
            }
        }
    }

    // 12. CommsMic (Mic) — floating diamond voice core + angular acoustic brackets
    val CommsMic: ImageVector by lazy {
        glyph("CommsMic") {
            fillPath {
                moveTo(12f, 3f); lineTo(15.8f, 8.6f); lineTo(12f, 14.2f); lineTo(8.2f, 8.6f); close()
            }
            strokePath(lineWidth = 1.65f) {
                moveTo(4.8f, 9.2f); lineTo(6.2f, 15.2f); lineTo(12f, 18f)
                lineTo(17.8f, 15.2f); lineTo(19.2f, 9.2f)
                moveTo(12f, 18f); lineTo(12f, 21.4f)
                moveTo(8f, 21.4f); lineTo(16f, 21.4f)
            }
        }
    }

    // 13. HaltCore (StopCircle) — octagonal shield with plasma abort diamond
    val HaltCore: ImageVector by lazy {
        glyph("HaltCore") {
            strokePath {
                moveTo(8.1f, 2.5f); lineTo(15.9f, 2.5f); lineTo(21.5f, 8.1f)
                lineTo(21.5f, 15.9f); lineTo(15.9f, 21.5f); lineTo(8.1f, 21.5f)
                lineTo(2.5f, 15.9f); lineTo(2.5f, 8.1f); close()
            }
            fillPath {
                moveTo(12f, 7.6f); lineTo(16.4f, 12f); lineTo(12f, 16.4f); lineTo(7.6f, 12f); close()
            }
        }
    }

    // 14. SignalOn / SignalOff (VolumeUp / VolumeOff) — alien sonic pyramid
    val SignalOn: ImageVector by lazy {
        glyph("SignalOn", autoMirror = true) {
            fillPath {
                moveTo(3f, 9f); lineTo(6.6f, 9f); lineTo(12f, 4.2f)
                lineTo(12f, 19.8f); lineTo(6.6f, 15f); lineTo(3f, 15f); close()
            }
            strokePath(lineWidth = 1.7f) {
                moveTo(15.2f, 8.5f); lineTo(17.6f, 12f); lineTo(15.2f, 15.5f)
                moveTo(18.2f, 5.2f); lineTo(21.6f, 12f); lineTo(18.2f, 18.8f)
            }
        }
    }

    val SignalOff: ImageVector by lazy {
        glyph("SignalOff", autoMirror = true) {
            fillPath {
                moveTo(3f, 9f); lineTo(6.6f, 9f); lineTo(12f, 4.2f)
                lineTo(12f, 19.8f); lineTo(6.6f, 15f); lineTo(3f, 15f); close()
            }
            strokePath(lineWidth = 1.85f) {
                moveTo(15.4f, 8.8f); lineTo(21f, 15.2f)
                moveTo(21f, 8.8f); lineTo(15.4f, 15.2f)
            }
        }
    }

    // 15. Purge (DeleteOutline / DeleteSweep) — chamfered disintegration chamber
    val Purge: ImageVector by lazy {
        glyph("Purge") {
            strokePath {
                moveTo(4f, 6.2f); lineTo(20f, 6.2f)
                moveTo(8.5f, 3.2f); lineTo(15.5f, 3.2f); lineTo(16.8f, 6.2f)
                moveTo(6f, 6.2f); lineTo(7.4f, 20.8f); lineTo(16.6f, 20.8f); lineTo(18f, 6.2f)
            }
            strokePath(lineWidth = 1.6f) {
                moveTo(10.2f, 10f); lineTo(10.6f, 17.2f)
                moveTo(13.8f, 10f); lineTo(13.4f, 17.2f)
            }
        }
    }

    // 16. Clone (ContentCopy) — twin staggered hex monoliths
    val Clone: ImageVector by lazy {
        glyph("Clone") {
            strokePath {
                moveTo(9f, 6.6f); lineTo(14.6f, 3.4f); lineTo(20.2f, 6.6f)
                lineTo(20.2f, 14f); lineTo(14.6f, 17.2f); lineTo(9f, 14f); close()
            }
            strokePath(lineWidth = 1.65f) {
                moveTo(13.4f, 18.8f); lineTo(9.4f, 21.1f); lineTo(3.8f, 17.9f)
                lineTo(3.8f, 10.5f); lineTo(7.2f, 8.6f)
            }
        }
    }

    // 17. BeamUpload (UploadFile) — tractor-beam upward arrow into alien dock
    val BeamUpload: ImageVector by lazy {
        glyph("BeamUpload") {
            strokePath(lineWidth = 1.9f) {
                moveTo(12f, 16.2f); lineTo(12f, 4.4f)
                moveTo(7.2f, 9.4f); lineTo(12f, 3.8f); lineTo(16.8f, 9.4f)
            }
            strokePath {
                moveTo(3.4f, 15.6f); lineTo(5.8f, 20.4f); lineTo(18.2f, 20.4f); lineTo(20.6f, 15.6f)
            }
            fillPath {
                moveTo(10.5f, 17.4f); lineTo(13.5f, 17.4f); lineTo(12f, 19f); close()
            }
        }
    }

    // 18. Scanner (Search) — hexagonal targeting reticle lens
    val Scanner: ImageVector by lazy {
        glyph("Scanner") {
            strokePath {
                moveTo(10.4f, 3f); lineTo(16.8f, 6.7f); lineTo(16.8f, 14.1f)
                lineTo(10.4f, 17.8f); lineTo(4f, 14.1f); lineTo(4f, 6.7f); close()
            }
            strokePath(lineWidth = 2.0f) {
                moveTo(15.6f, 15.6f); lineTo(20.8f, 20.8f)
            }
            fillPath {
                moveTo(10.4f, 8f); lineTo(12.8f, 10.4f); lineTo(10.4f, 12.8f); lineTo(8f, 10.4f); close()
            }
        }
    }

    // 19. HoloImage (Image) — chamfered viewport with alien peaks + orbital moon
    val HoloImage: ImageVector by lazy {
        glyph("HoloImage") {
            strokePath {
                moveTo(5.5f, 3.4f); lineTo(20.8f, 3.4f); lineTo(20.8f, 18.2f)
                lineTo(18.4f, 20.6f); lineTo(3.2f, 20.6f); lineTo(3.2f, 5.7f); close()
            }
            fillPath {
                moveTo(5.8f, 17.8f); lineTo(10.4f, 10.8f); lineTo(13.6f, 15.2f)
                lineTo(15.8f, 12.6f); lineTo(18.6f, 17.8f); close()
                moveTo(16.4f, 6.4f); lineTo(18.2f, 8.2f); lineTo(16.4f, 10f); lineTo(14.6f, 8.2f); close()
            }
        }
    }

    // 20. DownloadBeam (Download) — downward energy drop arrow locked to dock
    val DownloadBeam: ImageVector by lazy {
        glyph("DownloadBeam") {
            strokePath(lineWidth = 1.9f) {
                moveTo(12f, 3.2f); lineTo(12f, 15f)
                moveTo(7.2f, 10.6f); lineTo(12f, 15.8f); lineTo(16.8f, 10.6f)
            }
            strokePath {
                moveTo(3.4f, 16.2f); lineTo(5.8f, 20.6f); lineTo(18.2f, 20.6f); lineTo(20.6f, 16.2f)
            }
        }
    }

    // 21. RelayShare (Share) — tri-node quantum relay
    val RelayShare: ImageVector by lazy {
        glyph("RelayShare") {
            strokePath(lineWidth = 1.6f) {
                moveTo(7.6f, 10.6f); lineTo(15.6f, 5.8f)
                moveTo(7.6f, 13.4f); lineTo(15.6f, 18.2f)
            }
            fillPath {
                moveTo(5.6f, 8.8f); lineTo(8.8f, 12f); lineTo(5.6f, 15.2f); lineTo(2.4f, 12f); close()
                moveTo(17.8f, 2.2f); lineTo(20.8f, 5.2f); lineTo(17.8f, 8.2f); lineTo(14.8f, 5.2f); close()
                moveTo(17.8f, 15.8f); lineTo(20.8f, 18.8f); lineTo(17.8f, 21.8f); lineTo(14.8f, 18.8f); close()
            }
        }
    }

    // 22. VectorUp / VectorDown — angular thruster reorder chevrons
    val VectorUp: ImageVector by lazy {
        glyph("VectorUp") {
            strokePath(lineWidth = 2.0f) {
                moveTo(5.5f, 15.2f); lineTo(12f, 8.2f); lineTo(18.5f, 15.2f)
            }
            fillPath {
                moveTo(12f, 12.6f); lineTo(14.2f, 15.2f); lineTo(9.8f, 15.2f); close()
            }
        }
    }

    val VectorDown: ImageVector by lazy {
        glyph("VectorDown") {
            strokePath(lineWidth = 2.0f) {
                moveTo(5.5f, 8.8f); lineTo(12f, 15.8f); lineTo(18.5f, 8.8f)
            }
            fillPath {
                moveTo(12f, 11.4f); lineTo(14.2f, 8.8f); lineTo(9.8f, 8.8f); close()
            }
        }
    }

    // 23. AlertPrism — alien warning delta for [VERIFICAR] scanner
    val AlertPrism: ImageVector by lazy {
        glyph("AlertPrism") {
            strokePath(lineWidth = 1.8f) {
                moveTo(12f, 2.8f); lineTo(21.4f, 19.8f); lineTo(2.6f, 19.8f); close()
            }
            fillPath {
                moveTo(11f, 8.8f); lineTo(13f, 8.8f); lineTo(12.6f, 14.2f); lineTo(11.4f, 14.2f); close()
                moveTo(12f, 15.4f); lineTo(13.4f, 16.8f); lineTo(12f, 18.2f); lineTo(10.6f, 16.8f); close()
            }
        }
    }

    // 24. MarkdownDoc — angular alien data tablet for Markdown (.md) export
    val MarkdownDoc: ImageVector by lazy {
        glyph("MarkdownDoc") {
            strokePath {
                moveTo(4f, 4.5f); lineTo(17.5f, 4.5f); lineTo(20.5f, 7.5f)
                lineTo(20.5f, 19.5f); lineTo(6.5f, 19.5f); lineTo(3.5f, 16.5f); lineTo(3.5f, 5f); close()
            }
            strokePath(lineWidth = 1.7f) {
                moveTo(7f, 15.2f); lineTo(7f, 9f); lineTo(9.6f, 12.2f); lineTo(12.2f, 9f); lineTo(12.2f, 15.2f)
                moveTo(16.2f, 9f); lineTo(16.2f, 14.8f)
                moveTo(14.3f, 12.9f); lineTo(16.2f, 15f); lineTo(18.1f, 12.9f)
            }
        }
    }
}
