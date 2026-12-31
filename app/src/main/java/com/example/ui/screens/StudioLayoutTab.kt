package com.example.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NavigateBefore
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.LayoutOptions
import com.example.core.LayoutPreset
import com.example.core.ManualProject
import com.example.core.PageSizeOption
import com.example.core.PipelineState
import com.example.ui.components.AlienIcons
import com.example.ui.components.EditorialCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.ApprovedLime
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.ResearchCyan
import com.example.ui.theme.SurfaceOutline

@Composable
fun StudioLayoutTab(
    manual: ManualProject,
    pipeline: PipelineState,
    pdfPages: List<Bitmap>,
    pdfPageCount: Int,
    previewPageIndex: Int,
    onUpdateLayout: ((LayoutOptions) -> LayoutOptions) -> Unit,
    onGeneratePdf: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit,
    onSaveMarkdown: () -> Unit = {},
) {
    val options = manual.layout

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            EditorialCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SectionEyebrow("ESTILO DE MAQUETACIÓN", accent = EditorialGold)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LayoutPreset.entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEach { preset ->
                                    val selected = options.preset == preset
                                    val cardShape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 3.dp, bottomStart = 3.dp)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(cardShape)
                                            .background(
                                                if (selected) EditorialGold.copy(alpha = 0.12f)
                                                else MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                                            )
                                            .border(
                                                width = if (selected) 1.8.dp else 1.dp,
                                                color = if (selected) EditorialGold else SurfaceOutline,
                                                shape = cardShape,
                                            )
                                            .clickable { onUpdateLayout { it.copy(preset = preset) } }
                                            .testTag("preset_${preset.name}"),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            // Miniature Cover + Open Interior Page Spread!
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(54.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                // Cover miniature
                                                Box(
                                                    modifier = Modifier
                                                        .weight(0.95f)
                                                        .fillMaxHeight()
                                                        .shadow(4.dp, CutCornerShape(4.dp))
                                                        .clip(CutCornerShape(4.dp))
                                                        .background(Color(preset.coverBgHex)),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(6.dp)
                                                            .fillMaxHeight()
                                                            .background(Color(preset.accentHex)),
                                                    )
                                                    Column(
                                                        modifier = Modifier.padding(start = 10.dp, top = 12.dp, end = 6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(4.dp)
                                                                .background(Color.White.copy(alpha = 0.9f)),
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth(0.65f)
                                                                .height(2.5.dp)
                                                                .background(Color(preset.accentHex)),
                                                        )
                                                    }
                                                }
                                                // Interior page miniature
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1.05f)
                                                        .fillMaxHeight()
                                                        .shadow(4.dp, CutCornerShape(4.dp))
                                                        .clip(CutCornerShape(4.dp))
                                                        .background(Color(preset.pageBgHex)),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(3.dp)
                                                            .background(Color(preset.accentHex)),
                                                    )
                                                    Column(
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 9.dp),
                                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth(0.6f)
                                                                .height(3.dp)
                                                                .background(Color(preset.primaryHex)),
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(2.dp)
                                                                .background(Color(preset.mutedHex).copy(alpha = 0.45f)),
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth(0.9f)
                                                                .height(2.dp)
                                                                .background(Color(preset.mutedHex).copy(alpha = 0.35f)),
                                                        )
                                                        Spacer(Modifier.height(2.dp))
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(10.dp)
                                                                .clip(CutCornerShape(2.dp))
                                                                .background(Color(preset.tipBgHex)),
                                                        )
                                                    }
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = preset.label,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = if (selected) EditorialGold else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                )
                                                if (selected) {
                                                    Icon(
                                                        imageVector = AlienIcons.SealCheck,
                                                        contentDescription = null,
                                                        tint = EditorialGold,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                            Text(
                                                text = preset.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PageSizeOption.entries.forEach { size ->
                            FilterChip(
                                selected = options.pageSize == size,
                                onClick = { onUpdateLayout { it.copy(pageSize = size) } },
                                label = { Text(size.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ResearchCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = ResearchCyan,
                                ),
                            )
                        }
                    }

                    LayoutToggleRow("Portada profesional", options.includeCover) { checked ->
                        onUpdateLayout { it.copy(includeCover = checked) }
                    }
                    LayoutToggleRow("Tabla de contenidos con páginas reales", options.includeToc) { checked ->
                        onUpdateLayout { it.copy(includeToc = checked) }
                    }
                    LayoutToggleRow("Cajas destacadas (TIP / IMPORTANTE)", options.includeCallouts) { checked ->
                        onUpdateLayout { it.copy(includeCallouts = checked) }
                    }
                    LayoutToggleRow("Ilustraciones de capítulos", options.includeChapterImages) { checked ->
                        onUpdateLayout { it.copy(includeChapterImages = checked) }
                    }
                    LayoutToggleRow("Resumen de control editorial", options.includeEditorialSummary) { checked ->
                        onUpdateLayout { it.copy(includeEditorialSummary = checked) }
                    }
                    LayoutToggleRow("Sección de fuentes y referencias", options.includeSources) { checked ->
                        onUpdateLayout { it.copy(includeSources = checked) }
                    }

                    GradientPrimaryButton(
                        text = if (pipeline.isRunning) {
                            "MAQUETANDO PDF..."
                        } else if (pdfPages.isEmpty()) {
                            "MAQUETAR PDF AHORA"
                        } else {
                            "ACTUALIZAR MAQUETACIÓN PDF"
                        },
                        icon = AlienIcons.ReactorFilled,
                        enabled = !pipeline.isRunning && manual.chapters.any { it.body.isNotBlank() },
                        onClick = onGeneratePdf,
                        modifier = Modifier.testTag("generate_pdf_button"),
                    )

                    OutlinedButton(
                        onClick = onSaveMarkdown,
                        enabled = manual.chapters.any { it.body.isNotBlank() },
                        border = BorderStroke(1.dp, ResearchCyan.copy(alpha = 0.7f)),
                        shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp, topEnd = 2.dp, bottomStart = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_markdown_button"),
                    ) {
                        Icon(
                            imageVector = AlienIcons.MarkdownDoc,
                            contentDescription = "Exportar Markdown",
                            tint = ResearchCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "EXPORTAR MARKDOWN (.MD)",
                            color = ResearchCyan,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }

        if (pdfPages.isNotEmpty()) {
            item {
                val safePage = previewPageIndex.coerceIn(0, pdfPages.lastIndex)
                val bitmap = pdfPages[safePage]
                EditorialCard(borderColor = ApprovedLime) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionEyebrow("VISTA PREVIA DEL MANUAL", accent = ApprovedLime, modifier = Modifier.weight(1f))
                            StatusBadge(
                                text = "PÁG. ${safePage + 1} / $pdfPageCount",
                                containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
                                contentColor = EditorialGold,
                            )
                        }

                        // Obsidian steel studio bay around the physical paper sheet
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(10.dp))
                                .background(Color(0xFF040A0D))
                                .border(1.dp, SurfaceOutline, CutCornerShape(10.dp))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = CutCornerShape(2.dp),
                                color = Color.White,
                                shadowElevation = 14.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(bitmap.width.toFloat() / bitmap.height.toFloat()),
                            ) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "Vista previa página ${safePage + 1}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = onPrevPage, enabled = safePage > 0) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.NavigateBefore,
                                    contentDescription = stringResource(R.string.cd_prev_page),
                                    tint = if (safePage > 0) EditorialGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "Página ${safePage + 1} de ${pdfPages.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            IconButton(onClick = onNextPage, enabled = safePage < pdfPages.lastIndex) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.NavigateNext,
                                    contentDescription = stringResource(R.string.cd_next_page),
                                    tint = if (safePage < pdfPages.lastIndex) EditorialGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            GradientPrimaryButton(
                                text = "GUARDAR PDF",
                                icon = AlienIcons.DownloadBeam,
                                onClick = onSavePdf,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_pdf_button"),
                            )
                            OutlinedButton(
                                onClick = onSharePdf,
                                border = BorderStroke(1.2.dp, ResearchCyan),
                                shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp, topEnd = 2.dp, bottomStart = 2.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("share_pdf_button"),
                            ) {
                                Icon(
                                    AlienIcons.RelayShare,
                                    contentDescription = stringResource(R.string.cd_share_pdf),
                                    tint = ResearchCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("COMPARTIR", color = ResearchCyan, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LayoutToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
