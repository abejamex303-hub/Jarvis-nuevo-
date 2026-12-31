package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Tune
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ChapterStatus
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
import com.example.ui.theme.AccessibleUiFamily
import com.example.ui.theme.ApprovedLime
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialSerifFamily
import com.example.ui.theme.OverlordCrimson
import com.example.ui.theme.OverlordCrimsonContainer
import com.example.ui.theme.ResearchCyan
import com.example.ui.theme.ResearchCyanContainer
import com.example.ui.theme.SurfaceOutline
import com.example.ui.theme.VerifyAmber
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
    onOpenChapter: (Int) -> Unit = {},
) {
    var showManualSettings by remember(manual.id) { mutableStateOf(false) }
    val isUnlimited = manual.targetPages <= 0
    val suggestedCaps = if (isUnlimited) 0 else (manual.targetPages / 4).coerceAtLeast(1)
    var pageText by remember(manual.id, manual.targetPages) {
        mutableStateOf(if (isUnlimited) "" else manual.targetPages.toString())
    }
    val hasProgress = manual.researchSummary.isNotBlank() || manual.chapters.isNotEmpty()
    val pendingDrafts = manual.chapters.count { it.body.isBlank() }
    val settingsSummary = buildString {
        append(manual.tone.label)
        append(" · ")
        append(if (isUnlimited) "Extensión libre" else "${manual.targetPages} págs.")
        if (manual.useLibrary && libraryCount > 0) {
            append(" · Biblioteca ($libraryCount)")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Editorial Idea Sheet — hero input front and center in JARVIS dark glass frame
        item {
            EditorialCard(
                borderColor = EditorialGold.copy(alpha = 0.72f),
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
                        SectionEyebrow("Mesa editorial · Idea", accent = EditorialGold)
                        if (manual.idea.isNotBlank()) {
                            Text(
                                text = "${manual.idea.trim().split(Regex("\\s+")).size} pal.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        text = "¿Qué manual quieres crear hoy?",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = EditorialSerifFamily,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedTextField(
                        value = manual.idea,
                        onValueChange = onIdeaChange,
                        enabled = !pipeline.isRunning,
                        placeholder = {
                            Text(
                                text = "Describe tu tema, público o problema a resolver...",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = AccessibleUiFamily,
                                ),
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = EditorialSerifFamily,
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
                        ),
                        minLines = 4,
                        maxLines = 8,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 132.dp)
                            .testTag("manual_idea_input"),
                    )

                    // Collapsible "Ajustes del manual" keeps the sheet calm and uncluttered
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.45f),
                        border = BorderStroke(0.9.dp, SurfaceOutline.copy(alpha = 0.85f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showManualSettings = !showManualSettings }
                            .testTag("toggle_manual_settings_button"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = null,
                                    tint = ResearchCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column {
                                    Text(
                                        text = "Ajustes del manual",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = AccessibleUiFamily,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = settingsSummary,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = AccessibleUiFamily,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (showManualSettings) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (showManualSettings) "Ocultar ajustes" else "Mostrar ajustes",
                                tint = ResearchCyan,
                            )
                        }
                    }

                    AnimatedVisibility(visible = showManualSettings) {
                        Column(
                            modifier = Modifier.padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedTextField(
                                value = manual.title,
                                onValueChange = onTitleChange,
                                enabled = !pipeline.isRunning,
                                label = { Text("Título (opcional, JARVIS lo sugiere)") },
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp),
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
                                    label = { Text("Autor") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = manual.language,
                                    onValueChange = onLanguageChange,
                                    enabled = !pipeline.isRunning,
                                    label = { Text("Idioma") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            OutlinedTextField(
                                value = manual.audience,
                                onValueChange = onAudienceChange,
                                enabled = !pipeline.isRunning,
                                label = { Text("Público objetivo") },
                                singleLine = true,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Text(
                                text = "Tono editorial",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = AccessibleUiFamily,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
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
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = AccessibleUiFamily,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Extensión",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = AccessibleUiFamily,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                StatusBadge(
                                    text = if (isUnlimited) {
                                        "Sin límite"
                                    } else {
                                        "${manual.targetPages} págs · ~$suggestedCaps caps"
                                    },
                                    containerColor = EditorialGold.copy(alpha = 0.14f),
                                    contentColor = EditorialGold,
                                )
                            }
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
                                    shape = RoundedCornerShape(8.dp),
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
                                    label = { Text("Páginas") },
                                    placeholder = { Text("Sin límite") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(8.dp),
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
                                    shape = RoundedCornerShape(8.dp),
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
                                            text = "Usar mi Biblioteca",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = AccessibleUiFamily,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "$libraryCount archivo(s) disponibles",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = AccessibleUiFamily,
                                            ),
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
            }
        }

        // Primary action button (signature JARVIS glowing emerald gradient)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientPrimaryButton(
                    text = when {
                        !hasProgress -> "Investigar y escribir borrador"
                        pendingDrafts > 0 -> "Retomar generación ($pendingDrafts pend.)"
                        else -> "Revisar y completar manual"
                    },
                    icon = AlienIcons.ReactorFilled,
                    enabled = !pipeline.isRunning && (manual.idea.isNotBlank() || manual.chapters.isNotEmpty()),
                    onClick = onStartAutonomous,
                    modifier = Modifier.testTag("start_autonomous_button"),
                )
                if (hasProgress) {
                    Text(
                        text = "Memoria activa: retoma donde quedó sin repetir capítulos ya escritos.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = AccessibleUiFamily,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Live progress + Chapter Checklist Index (signature hybrid: compact OjoVigilante + editorial TOC)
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
                        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                                    modifier = Modifier.size(width = 40.dp, height = 24.dp),
                                )
                                StatusBadge(
                                    text = if (pipeline.isRunning) "Trabajando" else "Atención",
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
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = EditorialSerifFamily,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = pipeline.errorMessage ?: pipeline.statusDetail,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = AccessibleUiFamily,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (pipeline.isRunning) {
                            LinearProgressIndicator(
                                progress = { pipeline.progress.coerceIn(0.05f, 1f) },
                                color = EditorialGold,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                            )
                            if (pipeline.livePreview.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                                    border = BorderStroke(1.dp, SurfaceOutline),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = pipeline.livePreview.takeLast(280),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = EditorialSerifFamily,
                                            lineHeight = 20.sp,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 5,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onStopPipeline,
                                border = BorderStroke(1.dp, OverlordCrimson),
                                shape = RoundedCornerShape(8.dp),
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
                                    text = "Detener y guardar avance",
                                    color = OverlordCrimson,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = AccessibleUiFamily,
                                    ),
                                )
                            }
                        } else if (pipeline.phase == PipelinePhase.ERROR) {
                            OutlinedButton(
                                onClick = onOpenAiSettings,
                                border = BorderStroke(1.dp, ResearchCyan),
                                shape = RoundedCornerShape(8.dp),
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
                                    text = "Configurar IA",
                                    color = ResearchCyan,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = AccessibleUiFamily,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Distinctive Editorial Chapter Index Checklist (live statuses: Pendiente / Escribiendo / Revisar / Aprobado)
        if (manual.chapters.isNotEmpty()) {
            item {
                val activeWriteIdx = manual.chapters.indexOfFirst { it.body.isBlank() }
                EditorialCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionEyebrow("Índice del manual", accent = ResearchCyan)
                            Text(
                                text = "${manual.approvedChapters}/${manual.chapters.size} aprobados",
                                style = MaterialTheme.typography.labelSmall,
                                color = EditorialGold,
                            )
                        }
                        manual.chapters.forEachIndexed { idx, ch ->
                            val isWritingNow = pipeline.isRunning && idx == activeWriteIdx
                            val (statusLabel, statusColor) = when {
                                isWritingNow -> "Escribiendo" to ResearchCyan
                                ch.status == ChapterStatus.APPROVED -> "Aprobado" to ApprovedLime
                                ch.status == ChapterStatus.DRAFTED || ch.status == ChapterStatus.EDITED -> "Revisar" to VerifyAmber
                                else -> "Pendiente" to MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !pipeline.isRunning) { onOpenChapter(idx) }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CutCornerShape(2.dp))
                                        .background(statusColor),
                                )
                                Text(
                                    text = "${idx + 1}. ${ch.title.ifBlank { "Capítulo ${idx + 1}" }}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = EditorialSerifFamily,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AccessibleUiFamily,
                                    ),
                                    color = statusColor,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
