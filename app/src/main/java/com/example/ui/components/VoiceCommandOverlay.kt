package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.VoiceCommandParser
import com.example.ui.theme.ApprovedLime
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldBright
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.EditorialGoldOn
import com.example.ui.theme.GlassBottomFade
import com.example.ui.theme.GlassTopHighlight
import com.example.ui.theme.OverlordCrimson
import com.example.ui.theme.ResearchCyan
import com.example.ui.theme.SurfaceCardSolid

/**
 * Floating alien-starship reactor mic orb accessible from every screen.
 * Pulses subtly when idle and flares vigorously when actively capturing voice.
 */
@Composable
fun VoiceOrbFab(
    isListening: Boolean,
    voiceRms: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulse by rememberInfiniteTransition(label = "voice_orb_idle").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orb_pulse",
    )
    val smoothRms by animateFloatAsState(
        targetValue = voiceRms,
        animationSpec = tween(90),
        label = "orb_rms",
    )
    val activeAccent = if (isListening) OverlordCrimson else EditorialGold
    val sizeDp = 56.dp

    Box(
        modifier = modifier
            .size(sizeDp)
            .shadow(
                elevation = if (isListening) 20.dp else 14.dp,
                shape = CircleShape,
                spotColor = activeAccent,
            )
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = if (isListening) {
                        listOf(OverlordCrimson, Color(0xFF3A111C))
                    } else {
                        listOf(Color(0xFF142730), Color(0xFF0A1419))
                    },
                ),
            )
            .border(
                width = 1.6.dp,
                brush = Brush.linearGradient(
                    listOf(
                        activeAccent.copy(alpha = 0.7f + 0.3f * pulse),
                        ResearchCyan.copy(alpha = 0.55f + 0.3f * smoothRms),
                    ),
                ),
                shape = CircleShape,
            )
            .clickable { onClick() }
            .testTag("global_voice_orb_fab"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(sizeDp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val baseR = size.minDimension * 0.38f
            val boost = if (isListening) smoothRms * 5.dp.toPx() else pulse * 2.dp.toPx()
            drawCircle(
                color = activeAccent.copy(alpha = if (isListening) 0.55f else 0.25f),
                radius = baseR + boost,
                center = c,
                style = Stroke(width = 1.4.dp.toPx()),
            )
        }
        Icon(
            imageVector = if (isListening) AlienIcons.HaltCore else AlienIcons.CommsMic,
            contentDescription = if (isListening) "Detener voz" else "Orden de voz a JARVIS",
            tint = if (isListening) Color.White else EditorialGoldBright,
            modifier = Modifier.size(24.dp),
        )
    }
}

/**
 * Iron Man-style floating alien voice command HUD panel with audio-reactive orbital rings,
 * live partial transcript, quick-tap voice command chips, and full command directory.
 */
@Composable
fun VoiceCommandOverlay(
    visible: Boolean,
    isListening: Boolean,
    isThinking: Boolean = false,
    alexaModeEnabled: Boolean = false,
    voiceRms: Float,
    partialText: String,
    lastCommandBadge: String?,
    lastReply: String? = null,
    needsLangPackHelp: Boolean = false,
    needsNotificationHelp: Boolean = false,
    showHelp: Boolean,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onToggleAlexaMode: () -> Unit = {},
    onUseSystemMic: () -> Unit = {},
    onOpenAiSettings: () -> Unit = {},
    onOpenNotificationAccess: () -> Unit = {},
    onOpenVoiceSettings: () -> Unit = {},
    onRunQuickCommand: (String) -> Unit,
    onToggleHelp: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + slideInVertically(tween(240)) { it / 2 },
        exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 2 },
        modifier = modifier,
    ) {
        val hudShape = CutCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .shadow(26.dp, hudShape, spotColor = EditorialGold.copy(alpha = 0.5f))
                .clip(hudShape)
                .background(
                    Brush.verticalGradient(
                        listOf(SurfaceCardSolid.copy(alpha = 0.98f), Color(0xFA0A1318)),
                    ),
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            if (isListening) OverlordCrimson.copy(alpha = 0.8f) else EditorialGold.copy(alpha = 0.85f),
                            GlassTopHighlight,
                            GlassBottomFade,
                        ),
                    ),
                    shape = hudShape,
                )
                .padding(16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CutCornerShape(2.dp))
                                .background(if (isListening) OverlordCrimson else EditorialGold),
                        )
                        Text(
                            text = when {
                                isListening -> "JARVIS · ESCUCHANDO ORDEN"
                                lastCommandBadge != null -> lastCommandBadge
                                else -> "CONSOLA DE VOZ · JARVIS 4.0"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isListening) OverlordCrimson else EditorialGold,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onToggleHelp) {
                            Icon(
                                imageVector = AlienIcons.AlertPrism,
                                contentDescription = "Ver órdenes de voz",
                                tint = ResearchCyan,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                if (isListening) onStopListening()
                                onDismiss()
                            },
                            modifier = Modifier.testTag("voice_hud_close_button"),
                        ) {
                            Icon(
                                imageVector = AlienIcons.HaltCore,
                                contentDescription = "Cerrar consola de voz",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Audio-reactive alien reactor ring visualizer
                if (!showHelp) {
                    AlienVoiceReactor(
                        isListening = isListening,
                        voiceRms = voiceRms,
                        onTap = { if (isListening) onStopListening() else onStartListening() },
                    )
                }

                // Live partial transcript or prompt
                Text(
                    text = when {
                        partialText.isNotBlank() -> "\"$partialText\""
                        isThinking -> "Procesando tu consulta..."
                        isListening -> "Habla libremente: \"JARVIS, ¿estás despierto?\", \"Hola\", \"¿Qué hora es?\" o cualquier pregunta..."
                        else -> "Toca el núcleo, di \"Hola JARVIS\" o elige una orden rápida."
                    },
                    style = if (partialText.isNotBlank()) {
                        MaterialTheme.typography.titleSmall
                    } else {
                        MaterialTheme.typography.bodySmall
                    },
                    color = if (partialText.isNotBlank()) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )

                // Live JARVIS spoken response card (Alexa / AI chat feedback right inside the HUD)
                if (!showHelp && !lastReply.isNullOrBlank()) {
                    Surface(
                        shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 4.dp, bottomStart = 4.dp),
                        color = ResearchCyan.copy(alpha = 0.09f),
                        border = BorderStroke(0.9.dp, ResearchCyan.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = lastReply,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        )
                    }
                }

                // Fallback helpers ONLY if all background Spanish speech recognizers are unavailable
                if (needsLangPackHelp && !showHelp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onUseSystemMic,
                            border = BorderStroke(1.dp, ResearchCyan.copy(alpha = 0.85f)),
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("use_system_mic_button"),
                        ) {
                            Icon(AlienIcons.CommsMic, contentDescription = null, tint = ResearchCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Usar micrófono del sistema", color = ResearchCyan, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = onOpenAiSettings,
                            border = BorderStroke(1.dp, EditorialGold.copy(alpha = 0.8f)),
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("voice_open_ai_settings_button"),
                        ) {
                            Icon(AlienIcons.ReactorFilled, contentDescription = null, tint = EditorialGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Configurar IA gratis (voz en nube)", color = EditorialGold, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = onOpenVoiceSettings,
                            border = BorderStroke(0.8.dp, GlassTopHighlight),
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_voice_settings_button"),
                        ) {
                            Icon(AlienIcons.Calibration, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Ajustes de voz del teléfono", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // One-tap notification access helper when reading/replying to messages
                if (needsNotificationHelp && !showHelp) {
                    OutlinedButton(
                        onClick = onOpenNotificationAccess,
                        border = BorderStroke(1.dp, ResearchCyan.copy(alpha = 0.85f)),
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_notification_access_button"),
                    ) {
                        Icon(AlienIcons.SignalOn, contentDescription = null, tint = ResearchCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Activar acceso a mensajes", color = ResearchCyan, style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Modo Alexa hands-free continuous toggle pill
                Surface(
                    shape = CutCornerShape(8.dp),
                    color = if (alexaModeEnabled) EditorialGold.copy(alpha = 0.16f) else Color(0xFF0D181E),
                    border = BorderStroke(
                        1.dp,
                        if (alexaModeEnabled) EditorialGold else ResearchCyan.copy(alpha = 0.4f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleAlexaMode() }
                        .testTag("toggle_alexa_mode_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CutCornerShape(2.dp))
                                    .background(if (alexaModeEnabled) EditorialGold else MaterialTheme.colorScheme.onSurfaceVariant),
                            )
                            Text(
                                text = "MODO ALEXA · MANOS LIBRES",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (alexaModeEnabled) EditorialGoldBright else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = if (alexaModeEnabled) "ACTIVO" else "DESACTIVADO",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (alexaModeEnabled) EditorialGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Quick tap command chips (Alexa phone + Chief Editor)
                if (!showHelp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "¿Cómo está el clima?",
                            "Ver mis alarmas",
                            "Lee mis mensajes",
                            "¿Qué hora es?",
                            "Batería",
                            "Temporizador de 5 minutos",
                            "Corrige este capítulo",
                            "Lee este capítulo",
                            "Manda esto al editor",
                            "Resumen del manual",
                            "Siguiente verificar",
                            "Ilustrar capítulos",
                            "Maquetar PDF",
                        ).forEach { phrase ->
                            Surface(
                                shape = CutCornerShape(8.dp),
                                color = ResearchCyan.copy(alpha = 0.12f),
                                border = BorderStroke(0.8.dp, ResearchCyan.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .clickable { onRunQuickCommand(phrase) }
                                    .testTag("quick_voice_${phrase.replace(" ", "_")}"),
                            ) {
                                Text(
                                    text = phrase,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ResearchCyan,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                } else {
                    // Full voice commands reference directory
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        VoiceCommandParser.quickSamples.forEach { sample ->
                            Surface(
                                shape = CutCornerShape(8.dp),
                                color = Color(0xFF0D181E),
                                border = BorderStroke(0.7.dp, EditorialGold.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (!sample.phrase.contains("...")) {
                                            onRunQuickCommand(sample.phrase.substringBefore(" /"))
                                        }
                                    },
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "\"${sample.phrase}\"",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = EditorialGoldBright,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = sample.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when (sample.category) {
                                                "TELÉFONO" -> ResearchCyan
                                                "INTERNET" -> ApprovedLime
                                                "EDITOR" -> EditorialGold
                                                else -> OverlordCrimson
                                            },
                                        )
                                    }
                                    Text(
                                        text = sample.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom action button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isListening) {
                        OutlinedButton(
                            onClick = onStopListening,
                            border = BorderStroke(1.dp, OverlordCrimson),
                            shape = CutCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("voice_hud_stop_button"),
                        ) {
                            Icon(AlienIcons.HaltCore, contentDescription = null, tint = OverlordCrimson, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("DETENER ESCUCHA", color = OverlordCrimson, style = MaterialTheme.typography.labelMedium)
                        }
                    } else {
                        GradientPrimaryButton(
                            text = "HABLAR A JARVIS",
                            icon = AlienIcons.CommsMic,
                            onClick = onStartListening,
                            colors = listOf(EditorialGoldBright, EditorialGold, EditorialGoldDeep),
                            contentColor = EditorialGoldOn,
                            modifier = Modifier.testTag("voice_hud_listen_button"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlienVoiceReactor(
    isListening: Boolean,
    voiceRms: Float,
    onTap: () -> Unit,
) {
    val spin by rememberInfiniteTransition(label = "voice_reactor_spin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isListening) 2600 else 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spin_deg",
    )
    val smoothRms by animateFloatAsState(
        targetValue = voiceRms,
        animationSpec = tween(80),
        label = "reactor_rms",
    )
    val accent = if (isListening) OverlordCrimson else EditorialGold

    Box(
        modifier = Modifier
            .size(92.dp)
            .clip(CircleShape)
            .clickable { onTap() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(92.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val baseR = size.minDimension * 0.34f
            val wave = if (isListening) smoothRms * 12.dp.toPx() else 2.dp.toPx()

            // Outer audio-reactive shock ring
            drawCircle(
                color = accent.copy(alpha = if (isListening) 0.22f + smoothRms * 0.35f else 0.16f),
                radius = baseR + wave,
                center = c,
                style = Stroke(width = 2.dp.toPx()),
            )
            // Rotating segmented alien arc 1
            val r1 = baseR + 4.dp.toPx()
            drawArc(
                color = ResearchCyan.copy(alpha = 0.85f),
                startAngle = spin,
                sweepAngle = 78f,
                useCenter = false,
                topLeft = Offset(c.x - r1, c.y - r1),
                size = Size(r1 * 2f, r1 * 2f),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Square),
            )
            drawArc(
                color = ResearchCyan.copy(alpha = 0.85f),
                startAngle = spin + 180f,
                sweepAngle = 78f,
                useCenter = false,
                topLeft = Offset(c.x - r1, c.y - r1),
                size = Size(r1 * 2f, r1 * 2f),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Square),
            )
            // Counter-rotating inner plasma arc
            val r2 = baseR - 5.dp.toPx()
            drawArc(
                color = accent,
                startAngle = -spin * 1.4f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(c.x - r2, c.y - r2),
                size = Size(r2 * 2f, r2 * 2f),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Square),
            )
            // Glowing core sphere
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, accent, accent.copy(alpha = 0.15f)),
                    center = c,
                    radius = baseR * 0.62f + smoothRms * 4.dp.toPx(),
                ),
                radius = baseR * 0.62f + smoothRms * 4.dp.toPx(),
                center = c,
            )
        }
        Icon(
            imageVector = if (isListening) AlienIcons.HaltCore else AlienIcons.CommsMic,
            contentDescription = if (isListening) "Escuchando" else "Toca para hablar",
            tint = if (isListening) Color.White else EditorialGoldOn,
            modifier = Modifier.size(20.dp),
        )
    }
}
