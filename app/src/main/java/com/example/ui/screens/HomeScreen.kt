package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.ManualProject
import com.example.ui.components.AlienIcons
import com.example.ui.components.ApprovalPill
import com.example.ui.components.CyberWarlordCrest
import com.example.ui.components.EditorialCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.OjoVigilante
import com.example.ui.components.PresetCoverThumbnail
import com.example.ui.components.SectionEyebrow
import com.example.ui.theme.ApprovedLime
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.GlassBottomFade
import com.example.ui.theme.GlassTopHighlight
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.OverlordCrimson
import com.example.ui.theme.ResearchCyan
import com.example.ui.theme.SurfaceCardSolid
import com.example.ui.theme.VerifyAmber

private val StarterIdeas = listOf(
    "Manual práctico de primeros auxilios en el hogar",
    "Guía paso a paso de atención al cliente para negocios locales",
    "Manual básico de finanzas personales y presupuesto mensual",
    "Guía de higiene y cuidado preventivo para consultorios",
)

@Composable
fun HomeScreen(
    manuals: List<ManualProject>,
    libraryCount: Int,
    activeEngineBadge: String = "EN LÍNEA",
    engineUsesSecondary: Boolean = false,
    primaryAvailable: Boolean = true,
    onOpenAiSettings: () -> Unit = {},
    onCreateManual: (String) -> Unit,
    onOpenManual: (ManualProject) -> Unit,
    onDuplicateManual: (ManualProject) -> Unit,
    onDeleteManual: (ManualProject) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredManuals = remember(manuals, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) manuals
        else manuals.filter { m ->
            m.displayTitle.lowercase().contains(q) ||
                m.idea.lowercase().contains(q) ||
                m.chapters.any { it.title.lowercase().contains(q) }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Sleek editorial masthead
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CyberWarlordCrest(modifier = Modifier.size(34.dp))
                        Column {
                            Text(
                                text = "JARVIS 4.0",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "IA DE NAVE ALIENÍGENA · ENLACE ORBITAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = EditorialGold,
                            )
                        }
                    }
                    val badgeColor = when {
                        engineUsesSecondary -> ResearchCyan
                        primaryAvailable -> ApprovedLime
                        else -> OverlordCrimson
                    }
                    Surface(
                        shape = CutCornerShape(5.dp),
                        color = badgeColor.copy(alpha = 0.12f),
                        border = BorderStroke(0.8.dp, badgeColor.copy(alpha = 0.48f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CutCornerShape(5.dp))
                            .clickable { onOpenAiSettings() }
                            .testTag("open_ai_settings_badge"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CutCornerShape(2.dp))
                                    .background(badgeColor),
                            )
                            Text(
                                text = activeEngineBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                maxLines = 1,
                            )
                            Icon(
                                imageVector = AlienIcons.Calibration,
                                contentDescription = "Configurar motores de IA",
                                tint = badgeColor,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            // Armored Cyber-AI Hero Showcase
            item {
                val heroShape = CutCornerShape(topStart = 20.dp, bottomEnd = 20.dp, topEnd = 4.dp, bottomStart = 4.dp)
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_alien_bridge_hero_1798687844630)
                } else {
                    null
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(heroShape)
                        .background(SurfaceCardSolid)
                        .border(
                            width = 1.2.dp,
                            brush = Brush.linearGradient(
                                listOf(EditorialGold.copy(alpha = 0.9f), GlassTopHighlight, OverlordCrimson.copy(alpha = 0.45f)),
                            ),
                            shape = heroShape,
                        )
                        .drawWithContent {
                            drawContent()
                            val len = 18.dp.toPx()
                            val w = 2.5.dp.toPx()
                            drawLine(EditorialGold, Offset(size.width - len, 2f), Offset(size.width - 2f, 2f), w)
                            drawLine(EditorialGold, Offset(size.width - 2f, 2f), Offset(size.width - 2f, len), w)
                            drawLine(OverlordCrimson.copy(alpha = 0.9f), Offset(2f, size.height - len), Offset(2f, size.height - 2f), w)
                            drawLine(OverlordCrimson.copy(alpha = 0.9f), Offset(2f, size.height - 2f), Offset(len, size.height - 2f), w)
                        },
                ) {
                    AsyncImage(
                        model = R.drawable.img_alien_bridge_hero_1798687844630,
                        contentDescription = "Puente de mando de la nave alienígena JARVIS 4.0",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        ObsidianCanvas.copy(alpha = 0.96f),
                                        ObsidianCanvas.copy(alpha = 0.82f),
                                        ObsidianCanvas.copy(alpha = 0.22f),
                                    ),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Tus ideas,\nhechas manual.",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Investigo fuentes reales, redacto cada capítulo y lo maqueto en PDF profesional listo para revisar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HeroChip("Búsqueda Web", ResearchCyan)
                            HeroChip("Índice Real", EditorialGold)
                            HeroChip("PDF Pro", OverlordCrimson)
                        }
                        Spacer(Modifier.height(2.dp))
                        GradientPrimaryButton(
                            text = "Crear manual autónomo",
                            icon = AlienIcons.ReactorFilled,
                            onClick = { onCreateManual("") },
                            modifier = Modifier.testTag("create_manual_cta"),
                        )
                    }
                }
            }

            if (manuals.isEmpty()) {
                // Alien starship orbital telemetry strip
                item {
                    val linkOk = primaryAvailable || engineUsesSecondary
                    val linkColor = if (linkOk) EditorialGold else OverlordCrimson
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TelemetryCell(
                            label = "MANUALES",
                            value = "${manuals.size}",
                            accent = EditorialGold,
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryCell(
                            label = "ARCHIVOS",
                            value = "$libraryCount",
                            accent = ResearchCyan,
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryCell(
                            label = "ENLACE",
                            value = if (linkOk) "ESTABLE" else "PENDIENTE",
                            accent = linkColor,
                            modifier = Modifier.weight(1.25f),
                        )
                    }
                }

                // Connected 4-stage visual pipeline timeline
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionEyebrow("FLUJO AUTÓNOMO", accent = ResearchCyan)
                        EditorialCard(cornerRadius = 18.dp) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TimelineNode(AlienIcons.OrbitalScan, "Investiga", ResearchCyan, Modifier.weight(1f))
                                TimelineConnector()
                                TimelineNode(AlienIcons.GlyphStylus, "Redacta", EditorialGold, Modifier.weight(1f))
                                TimelineConnector()
                                TimelineNode(AlienIcons.SealCheck, "Apruebas", ApprovedLime, Modifier.weight(1f))
                                TimelineConnector()
                                TimelineNode(AlienIcons.HoloScroll, "Maqueta", OverlordCrimson, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Library shortcut card
            item {
                EditorialCard(
                    cornerRadius = 18.dp,
                    modifier = Modifier
                        .clickable { onOpenLibrary() }
                        .testTag("home_library_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CutCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(ResearchCyan.copy(alpha = 0.22f), ResearchCyan.copy(alpha = 0.06f)),
                                    ),
                                )
                                .border(0.9.dp, ResearchCyan.copy(alpha = 0.5f), CutCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = AlienIcons.Archive,
                                contentDescription = null,
                                tint = ResearchCyan,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (libraryCount == 0) {
                                    "Tu biblioteca está lista"
                                } else {
                                    "$libraryCount documento(s) indexados"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Importa PDF, Word, EPUB o TXT como base de referencia.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = AlienIcons.VectorForward,
                            contentDescription = null,
                            tint = ResearchCyan,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Publishing Shelf or Numbered Starter Ideas
            item {
                SectionEyebrow(
                    text = if (manuals.isEmpty()) "IDEAS PARA EMPEZAR" else "TU ESTANTERÍA",
                    accent = EditorialGold,
                    trailing = if (manuals.isNotEmpty()) "${filteredManuals.size} / ${manuals.size} manual(es)" else "Toca una para iniciar",
                )
            }

            if (manuals.size >= 2) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(AlienIcons.Scanner, contentDescription = null, tint = ResearchCyan) },
                        label = { Text("Filtrar manuales por título o tema") },
                        singleLine = true,
                        shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp, topEnd = 2.dp, bottomStart = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_manuals_search_input"),
                    )
                }
            }

            if (manuals.isEmpty()) {
                itemsIndexed(StarterIdeas) { index, idea ->
                    EditorialCard(
                        cornerRadius = 16.dp,
                        modifier = Modifier.clickable { onCreateManual(idea) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(
                                text = "0${index + 1}",
                                style = MaterialTheme.typography.titleLarge,
                                color = EditorialGold.copy(alpha = 0.85f),
                            )
                            Text(
                                text = idea,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = AlienIcons.VectorForward,
                                contentDescription = null,
                                tint = EditorialGold.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            } else if (filteredManuals.isEmpty()) {
                item {
                    EditorialCard(cornerRadius = 16.dp) {
                        Text(
                            text = "Ningún manual coincide con \"$searchQuery\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            } else {
                itemsIndexed(filteredManuals, key = { _, m -> m.id }) { _, manual ->
                    var showMenu by remember(manual.id) { mutableStateOf(false) }
                    val progress = if (manual.chapters.isNotEmpty()) {
                        (manual.approvedChapters.toFloat() / manual.chapters.size).coerceIn(0f, 1f)
                    } else 0f
                    EditorialCard(
                        cornerRadius = 20.dp,
                        modifier = Modifier
                            .clickable { onOpenManual(manual) }
                            .testTag("manual_card_${manual.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            PresetCoverThumbnail(
                                preset = manual.layout.preset,
                                pageEstimate = manual.estimatedPages,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Text(
                                        text = manual.displayTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    ApprovalPill(isApproved = manual.isFullyApproved)
                                }
                                val imgLabel = if (manual.illustratedChapters > 0) {
                                    " · ${manual.illustratedChapters}/${manual.chapters.size} img"
                                } else ""
                                Text(
                                    text = "${manual.chapters.size} caps.$imgLabel · ${manual.totalWords} pal. · ${manual.layout.preset.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (manual.chapters.isNotEmpty()) {
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        color = if (manual.isFullyApproved) ApprovedLime else EditorialGold,
                                        trackColor = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(CutCornerShape(2.dp)),
                                    )
                                }
                                if (manual.totalVerifyFlags > 0) {
                                    Text(
                                        text = "${manual.totalVerifyFlags} dato(s) [VERIFICAR]",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VerifyAmber,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = CutCornerShape(6.dp),
                                        color = EditorialGold.copy(alpha = 0.16f),
                                        border = BorderStroke(0.8.dp, EditorialGold.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { onOpenManual(manual) },
                                    ) {
                                        Text(
                                            text = if (manual.isFullyApproved) "Ver PDF" else "Revisar",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EditorialGold,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        )
                                    }
                                    Box {
                                        IconButton(onClick = { showMenu = true }) {
                                            Icon(
                                                imageVector = Icons.Outlined.MoreVert,
                                                contentDescription = "Más opciones del manual",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = showMenu,
                                            onDismissRequest = { showMenu = false },
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Duplicar manual") },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = AlienIcons.Clone,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                },
                                                onClick = {
                                                    showMenu = false
                                                    onDuplicateManual(manual)
                                                },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Eliminar manual", color = OverlordCrimson) },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = AlienIcons.Purge,
                                                        contentDescription = null,
                                                        tint = OverlordCrimson,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                },
                                                onClick = {
                                                    showMenu = false
                                                    onDeleteManual(manual)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroChip(text: String, color: Color) {
    Surface(
        shape = CutCornerShape(4.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(0.8.dp, color.copy(alpha = 0.52f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun TimelineNode(
    icon: ImageVector,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val nodeShape = CutCornerShape(10.dp)
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(nodeShape)
                .background(color.copy(alpha = 0.14f))
                .border(1.dp, color.copy(alpha = 0.6f), nodeShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun TelemetryCell(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val cellShape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp, topEnd = 2.dp, bottomStart = 2.dp)
    Box(
        modifier = modifier
            .clip(cellShape)
            .background(SurfaceCardSolid.copy(alpha = 0.86f))
            .border(0.9.dp, accent.copy(alpha = 0.42f), cellShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CutCornerShape(2.dp))
                        .background(accent),
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TimelineConnector() {
    Box(
        modifier = Modifier
            .width(12.dp)
            .height(1.5.dp)
            .background(EditorialGold.copy(alpha = 0.45f)),
    )
}
