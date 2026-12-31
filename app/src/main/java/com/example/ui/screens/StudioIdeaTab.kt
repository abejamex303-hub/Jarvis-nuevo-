package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ManualProject
import com.example.core.ManualTone
import com.example.core.PipelinePhase
import com.example.core.PipelineState
import com.example.ui.components.AlienIcons
import com.example.ui.components.EditorialCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.OjoVigilante
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.OverlordCrimson
import com.example.ui.theme.OverlordCrimsonContainer
import com.example.ui.theme.ResearchCyan
import com.example.ui.theme.ResearchCyanContainer
import com.example.ui.theme.SurfaceOutline
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioIdeaTab(
    manual: ManualProject,
    pipeline: PipelineState,
    libraryCount: Int,
    onIdeaChange: (String) -> Unit,
    onTitleChange: (String) -> Unit,
    onAuthorChange: (String) -> Unit,
    onAudienceChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onToneChange: (ManualTone) -> Unit,
    onTargetPagesChange: (Int) -> Unit,
    onUseLibraryChange: (Boolean) -> Unit,
    onStartAutonomous: () -> Unit,
    onStopPipeline: () -> Unit,
    onOpenAiSettings: () -> Unit = {},
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Dramatic live AI research & writing console
        item {
            AnimatedVisibility(visible = pipeline.isRunning || pipeline.phase == PipelinePhase.ERROR) {
                EditorialCard(
                    borderColor = if (pipeline.phase == PipelinePhase.ERROR) OverlordCrimson else ResearchCyan,
                    containerColor = if (pipeline.phase == PipelinePhase.ERROR) {
                        OverlordCrimsonContainer
                    } else {
                        ResearchCyanContainer
                    },
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OjoVigilante(
                                    isActive = pipeline.isRunning,
                                    modifier = Modifier.size(width = 44.dp, height = 26.dp),
                                )
                                StatusBadge(
                                    text = if (pipeline.isRunning) "TRABAJANDO" else "ATENCIÓN",
                                    containerColor = if (pipeline.isRunning) EditorialGold else OverlordCrimson,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                            if (pipeline.isRunning) {
                                Text(
                                    text = "${(pipeline.progress * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EditorialGold,
                                )
                            }
                        }
                        Text(
                            text = pipeline.statusTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = pipeline.errorMessage ?: pipeline.statusDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (pipeline.isRunning) {
                            LinearProgressIndicator(
                                progress = { pipeline.progress.coerceIn(0.05f, 1f) },
                                color = EditorialGold,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CutCornerShape(2.dp)),
                            )
                            if (pipeline.livePreview.isNotBlank()) {
                                Surface(
                                    shape = CutCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.82f),
                                    border = BorderStroke(1.dp, SurfaceOutline),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = pipeline.livePreview.takeLast(320),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 6,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onStopPipeline,
                                border = BorderStroke(1.dp, OverlordCrimson),
                                shape = CutCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("stop_pipeline_button"),
                            ) {
                                Icon(
                                    imageVector = AlienIcons.HaltCore,
                                    contentDescription = null,
                                    tint = OverlordCrimson,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "DETENER Y GUARDAR AVANCE",
                                    color = OverlordCrimson,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        } else if (pipeline.phase == PipelinePhase.ERROR) {
                            OutlinedButton(
                                onClick = onOpenAiSettings,
                                border = BorderStroke(1.dp, ResearchCyan),
                                shape = CutCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("studio_open_ai_settings_button"),
                            ) {
                                Icon(
                                    imageVector = AlienIcons.Calibration,
                                    contentDescription = null,
                                    tint = ResearchCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "CONFIGURAR IA (GROQ GRATIS / GEMINI)",
                                    color = ResearchCyan,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            EditorialCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SectionEyebrow("¿DE QUÉ TRATA TU MANUAL?", accent = EditorialGold)
                    OutlinedTextField(
                        value = manual.idea,
                        onValueChange = onIdeaChange,
                        enabled = !pipeline.isRunning,
                        label = { Text("Describe tu tema o problema a resolver") },
                        placeholder = { Text("Ej: Manual práctico de podología preventiva, protocolos de higiene y atención inicial al paciente.") },
                        minLines = 3,
                        maxLines = 6,
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 104.dp)
                            .testTag("manual_idea_input"),
                    )
                    OutlinedTextField(
                        value = manual.title,
                        onValueChange = onTitleChange,
                        enabled = !pipeline.isRunning,
                        label = { Text("Título (opcional — JARVIS lo sugiere)") },
                        singleLine = true,
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = manual.author,
                            onValueChange = onAuthorChange,
                            enabled = !pipeline.isRunning,
                            label = { Text("Tu nombre") },
                            singleLine = true,
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = manual.language,
                            onValueChange = onLanguageChange,
                            enabled = !pipeline.isRunning,
                            label = { Text("Idioma") },
                            singleLine = true,
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = manual.audience,
                        onValueChange = onAudienceChange,
                        enabled = !pipeline.isRunning,
                        label = { Text("Público objetivo") },
                        singleLine = true,
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item {
            EditorialCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SectionEyebrow("ESTILO Y EXTENSIÓN", accent = ResearchCyan)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ManualTone.entries.forEach { tone ->
                            FilterChip(
                                selected = manual.tone == tone,
                                onClick = { if (!pipeline.isRunning) onToneChange(tone) },
                                label = { Text(tone.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EditorialGold.copy(alpha = 0.2f),
                                    selectedLabelColor = EditorialGold,
                                ),
                            )
                        }
                    }
                    Text(
                        text = manual.tone.instruction,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(2.dp))
                    val isUnlimited = manual.targetPages <= 0
                    val suggestedCaps = if (isUnlimited) 0 else (manual.targetPages / 4).coerceAtLeast(1)
                    var pageText by remember(manual.id, manual.targetPages) {
                        mutableStateOf(if (isUnlimited) "" else manual.targetPages.toString())
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Límite de páginas",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        StatusBadge(
                            text = if (isUnlimited) {
                                "SIN LÍMITE · AUTO"
                            } else {
                                "${manual.targetPages} PÁGS · ~$suggestedCaps CAPS"
                            },
                            containerColor = EditorialGold.copy(alpha = 0.14f),
                            contentColor = EditorialGold,
                        )
                    }
                    Text(
                        text = if (isUnlimited) {
                            "Sin límite: JARVIS decide la cantidad de páginas y capítulos que tu tema necesite."
                        } else {
                            "Meta elegida por ti: escribe cualquier número de páginas o toca \"Sin límite\"."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = isUnlimited,
                            onClick = { if (!pipeline.isRunning) onTargetPagesChange(0) },
                            label = { Text("Sin límite") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EditorialGold.copy(alpha = 0.2f),
                                selectedLabelColor = EditorialGold,
                            ),
                            modifier = Modifier.testTag("pages_unlimited_chip"),
                        )
                        listOf(10, 20, 50, 100, 200).forEach { preset ->
                            FilterChip(
                                selected = manual.targetPages == preset,
                                onClick = { if (!pipeline.isRunning) onTargetPagesChange(preset) },
                                label = { Text("$preset") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ResearchCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = ResearchCyan,
                                ),
                                modifier = Modifier.testTag("pages_preset_$preset"),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val next = (manual.targetPages - 5).coerceAtLeast(1)
                                onTargetPagesChange(next)
                            },
                            enabled = !pipeline.isRunning && manual.targetPages > 1,
                            shape = CutCornerShape(8.dp),
                            border = BorderStroke(1.dp, SurfaceOutline),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("pages_minus_button"),
                        ) {
                            Text("-5", color = MaterialTheme.colorScheme.onSurface)
                        }
                        OutlinedTextField(
                            value = pageText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(4)
                                pageText = digits
                                val parsed = digits.toIntOrNull()
                                if (digits.isEmpty()) {
                                    onTargetPagesChange(0)
                                } else if (parsed != null && parsed >= 0) {
                                    onTargetPagesChange(parsed)
                                }
                            },
                            enabled = !pipeline.isRunning,
                            label = { Text("Páginas (libre)") },
                            placeholder = { Text("Sin límite") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_pages_input"),
                        )
                        OutlinedButton(
                            onClick = {
                                val base = if (manual.targetPages <= 0) 0 else manual.targetPages
                                onTargetPagesChange(base + 5)
                            },
                            enabled = !pipeline.isRunning,
                            shape = CutCornerShape(8.dp),
                            border = BorderStroke(1.dp, SurfaceOutline),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("pages_plus_button"),
                        ) {
                            Text("+5", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = AlienIcons.Archive,
                                contentDescription = null,
                                tint = ResearchCyan,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    text = "Usar mis manuales de Biblioteca",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "$libraryCount archivo(s) disponibles",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = manual.useLibrary,
                            onCheckedChange = onUseLibraryChange,
                            enabled = !pipeline.isRunning,
                        )
                    }
                }
            }
        }

        item {
            val hasProgress = manual.researchSummary.isNotBlank() || manual.chapters.isNotEmpty()
            val pendingDrafts = manual.chapters.count { it.body.isBlank() }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientPrimaryButton(
                    text = when {
                        !hasProgress -> "INVESTIGAR Y ESCRIBIR BORRADOR"
                        pendingDrafts > 0 -> "RETOMAR GENERACIÓN ($pendingDrafts PEND.)"
                        else -> "REVISAR Y COMPLETAR MANUAL"
                    },
                    icon = AlienIcons.ReactorFilled,
                    enabled = !pipeline.isRunning && (manual.idea.isNotBlank() || manual.chapters.isNotEmpty()),
                    onClick = onStartAutonomous,
                    modifier = Modifier.testTag("start_autonomous_button"),
                )
                if (hasProgress) {
                    Text(
                        text = "Memoria activa: retoma donde quedó sin repetir la investigación ni los capítulos ya escritos. Para cambiar la idea, creá un manual nuevo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
