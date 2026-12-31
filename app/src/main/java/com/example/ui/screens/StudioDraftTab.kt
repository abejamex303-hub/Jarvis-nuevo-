package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.core.ChapterImageStyle
import com.example.core.ChapterStatus
import com.example.core.EnhanceMode
import com.example.core.ManualProject
import java.io.File
import com.example.ui.components.AlienIcons
import com.example.ui.components.ApprovalPill
import com.example.ui.components.EditorialCard
import com.example.ui.components.FormattedManualPreview
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.ApprovedLime
import com.example.ui.theme.ApprovedLimeContainer
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.OverlordCrimson
import com.example.ui.theme.ResearchCyan
import com.example.ui.theme.SurfaceOutline
import com.example.ui.theme.VerifyAmber
import com.example.ui.theme.VerifyAmberContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioDraftTab(
    manual: ManualProject,
    activeChapterIndex: Int,
    chapterBusyId: String?,
    chapterImageBusyId: String? = null,
    batchImagesBusy: Boolean = false,
    selectedImageStyle: ChapterImageStyle = ChapterImageStyle.EDITORIAL,
    onSelectImageStyle: (ChapterImageStyle) -> Unit = {},
    onGenerateChapterImage: (Int) -> Unit = {},
    onGenerateAllChapterImages: () -> Unit = {},
    onRemoveChapterImage: (Int) -> Unit = {},
    onSelectChapter: (Int) -> Unit,
    onUpdateChapter: (Int, String, String) -> Unit,
    onAddChapter: () -> Unit,
    onDeleteChapter: (Int) -> Unit,
    onMoveChapter: (Int, Int) -> Unit = { _, _ -> },
    onCopiedNotice: (String) -> Unit = {},
    onToggleApproveChapter: (Int) -> Unit,
    onEnhanceChapter: (Int, EnhanceMode) -> Unit,
    onRegenerateChapter: (Int) -> Unit,
    onUndoChapter: (Int) -> Unit,
    onAddSource: (String, String) -> Unit,
    onOpenUrl: (String, String?) -> Unit,
    onRemoveSource: (String) -> Unit,
    onApproveAllAndTypeset: () -> Unit,
    onGoToIdea: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    if (manual.chapters.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            EditorialCard {
                Column(
                    modifier = Modifier.padding(26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Todavía no hay borrador",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Contame tu idea en el paso 1 para que JARVIS investigue y redacte todos los capítulos automáticamente.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    GradientPrimaryButton(
                        text = "IR A IDEA Y REDACCIÓN",
                        onClick = onGoToIdea,
                    )
                }
            }
        }
        return
    }

    val safeIndex = activeChapterIndex.coerceIn(0, manual.chapters.lastIndex)
    val chapter = manual.chapters[safeIndex]
    val isBusy = chapterBusyId == chapter.id
    var isEditingText by remember(chapter.id) { mutableStateOf(false) }
    var newSourceTitle by remember { mutableStateOf("") }
    var newSourceUrl by remember { mutableStateOf("") }
    val approvalProgress = (manual.approvedChapters.toFloat() / manual.chapters.size.coerceAtLeast(1)).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Editorial approval meter & main CTA
        item {
            EditorialCard(
                borderColor = if (manual.isFullyApproved) ApprovedLime else EditorialGold,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Progreso de aprobación",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${manual.approvedChapters} de ${manual.chapters.size} capítulos",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (manual.isFullyApproved) ApprovedLime else EditorialGold,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { approvalProgress },
                            color = if (manual.isFullyApproved) ApprovedLime else EditorialGold,
                            trackColor = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CutCornerShape(2.dp)),
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusBadge(
                            text = "${manual.totalWords} PALABRAS (~${manual.estimatedPages} PÁGS.)",
                            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                            contentColor = ResearchCyan,
                        )
                        StatusBadge(
                            text = "${manual.sources.size} FUENTES",
                            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        StatusBadge(
                            text = "${manual.illustratedChapters}/${manual.chapters.size} IMÁGENES",
                            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                            contentColor = if (manual.illustratedChapters == manual.chapters.size) ApprovedLime else EditorialGold,
                        )
                        if (manual.totalVerifyFlags > 0) {
                            StatusBadge(
                                text = "${manual.totalVerifyFlags} [VERIFICAR]",
                                containerColor = VerifyAmberContainer,
                                contentColor = VerifyAmber,
                            )
                        }
                    }
                    val missingImages = manual.chapters.count { !it.hasImage }
                    OutlinedButton(
                        onClick = onGenerateAllChapterImages,
                        enabled = !batchImagesBusy && chapterImageBusyId == null && missingImages > 0,
                        border = BorderStroke(1.dp, EditorialGold.copy(alpha = if (missingImages > 0) 0.7f else 0.25f)),
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_all_chapter_images_button"),
                    ) {
                        if (batchImagesBusy) {
                            CircularProgressIndicator(
                                color = EditorialGold,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(
                                imageVector = AlienIcons.HoloImage,
                                contentDescription = null,
                                tint = if (missingImages > 0) EditorialGold else ApprovedLime,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                batchImagesBusy -> "GENERANDO ILUSTRACIONES..."
                                missingImages > 0 -> "ILUSTRAR CAPÍTULOS ($missingImages PEND. · GRATIS)"
                                else -> "TODOS LOS CAPÍTULOS ILUSTRADOS"
                            },
                            color = if (missingImages > 0) EditorialGold else ApprovedLime,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    GradientPrimaryButton(
                        text = "APROBAR Y MAQUETAR MANUAL",
                        icon = AlienIcons.HoloScroll,
                        enabled = manual.chapters.any { it.body.isNotBlank() },
                        colors = listOf(Color(0xFF6EF5C8), ApprovedLime, Color(0xFF159E70)),
                        contentColor = Color(0xFF021A12),
                        onClick = onApproveAllAndTypeset,
                        modifier = Modifier.testTag("approve_and_typeset_button"),
                    )
                }
            }
        }

        // [VERIFICAR] jump scanner banner
        if (manual.totalVerifyFlags > 0) {
            item {
                val flaggedIndices = manual.chapters.indices.filter { manual.chapters[it].verifyFlags > 0 }
                val nextFlagged = flaggedIndices.firstOrNull { it > safeIndex } ?: flaggedIndices.firstOrNull() ?: safeIndex
                Surface(
                    shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 3.dp, bottomStart = 3.dp),
                    color = VerifyAmberContainer,
                    border = BorderStroke(1.dp, VerifyAmber.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectChapter(nextFlagged) }
                        .testTag("jump_verify_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = AlienIcons.AlertPrism,
                            contentDescription = null,
                            tint = VerifyAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${manual.totalVerifyFlags} dato(s) [VERIFICAR] en ${flaggedIndices.size} cap(s). Toca para ir al Cap. ${nextFlagged + 1}.",
                            style = MaterialTheme.typography.labelMedium,
                            color = VerifyAmber,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = AlienIcons.VectorForward,
                            contentDescription = null,
                            tint = VerifyAmber,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // Chapter selector row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                manual.chapters.forEachIndexed { idx, ch ->
                    val selected = idx == safeIndex
                    val color = when (ch.status) {
                        ChapterStatus.APPROVED -> ApprovedLime
                        ChapterStatus.EDITED -> ResearchCyan
                        ChapterStatus.DRAFTED -> EditorialGold
                        ChapterStatus.EMPTY -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectChapter(idx) },
                        label = { Text("Cap. ${idx + 1}") },
                        leadingIcon = {
                            if (ch.status == ChapterStatus.APPROVED) {
                                Icon(
                                    imageVector = AlienIcons.SealCheck,
                                    contentDescription = null,
                                    tint = ApprovedLime,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CutCornerShape(2.dp))
                                        .background(color),
                                )
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = color.copy(alpha = 0.22f),
                            selectedLabelColor = color,
                        ),
                    )
                }
                OutlinedButton(
                    onClick = onAddChapter,
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Capítulo")
                }
            }
        }

        // Active chapter review / edit card
        item {
            EditorialCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionEyebrow(
                            text = "CAPÍTULO ${safeIndex + 1} · ${chapter.wordCount} PAL.",
                            accent = EditorialGold,
                            modifier = Modifier.weight(1f),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (manual.chapters.size > 1) {
                                IconButton(
                                    onClick = { onMoveChapter(safeIndex, -1) },
                                    enabled = safeIndex > 0,
                                    modifier = Modifier.testTag("move_chapter_up_button"),
                                ) {
                                    Icon(
                                        imageVector = AlienIcons.VectorUp,
                                        contentDescription = "Subir capítulo",
                                        tint = if (safeIndex > 0) ResearchCyan else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveChapter(safeIndex, 1) },
                                    enabled = safeIndex < manual.chapters.lastIndex,
                                    modifier = Modifier.testTag("move_chapter_down_button"),
                                ) {
                                    Icon(
                                        imageVector = AlienIcons.VectorDown,
                                        contentDescription = "Bajar capítulo",
                                        tint = if (safeIndex < manual.chapters.lastIndex) ResearchCyan else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (chapter.body.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString("${chapter.title}\n\n${chapter.body}"))
                                        onCopiedNotice("Capítulo ${safeIndex + 1} copiado al portapapeles.")
                                    },
                                    modifier = Modifier.testTag("copy_chapter_button"),
                                ) {
                                    Icon(
                                        imageVector = AlienIcons.Clone,
                                        contentDescription = "Copiar capítulo",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            if (chapter.previousBody != null) {
                                IconButton(onClick = { onUndoChapter(safeIndex) }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Undo,
                                        contentDescription = stringResource(R.string.cd_undo_edit),
                                        tint = ResearchCyan,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            IconButton(onClick = { isEditingText = !isEditingText }) {
                                Icon(
                                    imageVector = if (isEditingText) Icons.Outlined.Visibility else Icons.Outlined.Edit,
                                    contentDescription = if (isEditingText) "Ver vista previa" else "Editar capítulo",
                                    tint = EditorialGold,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (manual.chapters.size > 1) {
                                IconButton(onClick = { onDeleteChapter(safeIndex) }) {
                                    Icon(
                                        imageVector = AlienIcons.Purge,
                                        contentDescription = "Borrar capítulo",
                                        tint = OverlordCrimson,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (isEditingText) {
                        OutlinedTextField(
                            value = chapter.title,
                            onValueChange = { onUpdateChapter(safeIndex, it, chapter.body) },
                            label = { Text("Título del capítulo") },
                            singleLine = true,
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = chapter.body,
                            onValueChange = { onUpdateChapter(safeIndex, chapter.title, it) },
                            label = { Text("Contenido (##, -, 1., > TIP:, > IMPORTANTE:)") },
                            minLines = 10,
                            maxLines = 30,
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 240.dp),
                        )
                    } else {
                        Text(
                            text = chapter.title.ifBlank { "Capítulo ${safeIndex + 1}" },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (chapter.objective.isNotBlank()) {
                            Surface(
                                shape = CutCornerShape(8.dp),
                                color = ResearchCyan.copy(alpha = 0.08f),
                                border = BorderStroke(0.75.dp, ResearchCyan.copy(alpha = 0.3f)),
                            ) {
                                Text(
                                    text = "Objetivo: ${chapter.objective}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ResearchCyan,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }

                        // Chapter Illustration Generator & Preview (free, zero API key required)
                        val isImageBusy = chapterImageBusyId == chapter.id
                        val imgFile = chapter.imagePath?.let { File(it) }?.takeIf { it.exists() }
                        val context = LocalContext.current
                        Surface(
                            shape = CutCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                            border = BorderStroke(0.9.dp, if (imgFile != null) EditorialGold.copy(alpha = 0.6f) else SurfaceOutline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "ILUSTRACIÓN DEL CAPÍTULO (GRATIS)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EditorialGold,
                                    )
                                    if (imgFile != null && !isImageBusy) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { onGenerateChapterImage(safeIndex) },
                                                modifier = Modifier.testTag("regenerate_chapter_image_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Refresh,
                                                    contentDescription = "Regenerar imagen",
                                                    tint = ResearchCyan,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            IconButton(
                                                onClick = { onRemoveChapterImage(safeIndex) },
                                                modifier = Modifier.testTag("delete_chapter_image_button"),
                                            ) {
                                                Icon(
                                                    imageVector = AlienIcons.Purge,
                                                    contentDescription = "Eliminar imagen",
                                                    tint = OverlordCrimson,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                if (imgFile != null) {
                                    val stamp = imgFile.lastModified()
                                    val request = remember(imgFile.absolutePath, stamp) {
                                        ImageRequest.Builder(context)
                                            .data(imgFile)
                                            .memoryCacheKey("${imgFile.absolutePath}_$stamp")
                                            .diskCacheKey("${imgFile.absolutePath}_$stamp")
                                            .build()
                                    }
                                    AsyncImage(
                                        model = request,
                                        contentDescription = "Ilustración del capítulo ${safeIndex + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                            .clip(CutCornerShape(6.dp)),
                                    )
                                }
                                if (isImageBusy) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(vertical = 4.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            color = EditorialGold,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = "Creando ilustración con motor gratis...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EditorialGold,
                                        )
                                    }
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        ChapterImageStyle.entries.forEach { st ->
                                            FilterChip(
                                                selected = selectedImageStyle == st,
                                                onClick = { onSelectImageStyle(st) },
                                                label = { Text(st.label, style = MaterialTheme.typography.labelSmall) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = EditorialGold.copy(alpha = 0.22f),
                                                    selectedLabelColor = EditorialGold,
                                                ),
                                            )
                                        }
                                    }
                                    if (imgFile == null) {
                                        OutlinedButton(
                                            onClick = { onGenerateChapterImage(safeIndex) },
                                            enabled = !batchImagesBusy && chapterImageBusyId == null,
                                            border = BorderStroke(1.dp, EditorialGold.copy(alpha = 0.7f)),
                                            shape = CutCornerShape(8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("generate_chapter_image_button"),
                                        ) {
                                            Icon(
                                                imageVector = AlienIcons.HoloImage,
                                                contentDescription = null,
                                                tint = EditorialGold,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "GENERAR IMAGEN DEL CAPÍTULO",
                                                color = EditorialGold,
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (isBusy) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 12.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = EditorialGold,
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                                Text(
                                    text = "JARVIS está mejorando este capítulo...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = EditorialGold,
                                )
                            }
                        } else if (chapter.body.isBlank()) {
                            Text(
                                text = "Capítulo vacío. Tocá 'Regenerar' o el ícono de lápiz para redactarlo.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            FormattedManualPreview(text = chapter.body)
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        EnhanceMode.entries.forEach { mode ->
                            OutlinedButton(
                                onClick = { onEnhanceChapter(safeIndex, mode) },
                                enabled = !isBusy && chapter.body.isNotBlank(),
                                border = BorderStroke(1.dp, SurfaceOutline),
                                shape = CutCornerShape(8.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(mode.label, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        OutlinedButton(
                            onClick = { onRegenerateChapter(safeIndex) },
                            enabled = !isBusy,
                            border = BorderStroke(1.dp, ResearchCyan.copy(alpha = 0.6f)),
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = null,
                                tint = ResearchCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Regenerar", color = ResearchCyan, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Button(
                        onClick = { onToggleApproveChapter(safeIndex) },
                        enabled = chapter.body.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (chapter.status == ChapterStatus.APPROVED) {
                                ApprovedLimeContainer
                            } else {
                                MaterialTheme.colorScheme.background.copy(alpha = 0.65f)
                            },
                            contentColor = if (chapter.status == ChapterStatus.APPROVED) {
                                ApprovedLime
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (chapter.status == ChapterStatus.APPROVED) ApprovedLime else SurfaceOutline,
                        ),
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Icon(
                            imageVector = AlienIcons.SealCheck,
                            contentDescription = stringResource(R.string.cd_approve_chapter),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (chapter.status == ChapterStatus.APPROVED) {
                                "CAPÍTULO APROBADO"
                            } else {
                                "MARCAR CAPÍTULO COMO APROBADO"
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }

        // Sources & Research panel
        item {
            EditorialCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SectionEyebrow(
                        text = "FUENTES E INVESTIGACIÓN",
                        accent = ResearchCyan,
                        trailing = "${manual.sources.size} registradas",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val q = manual.displayTitle
                                onOpenUrl("https://scholar.google.com/scholar?q=" + android.net.Uri.encode(q), null)
                            },
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Icon(AlienIcons.Scanner, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Scholar", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                val q = "${manual.displayTitle} (site:gob.mx OR site:unam.mx OR site:inegi.org.mx OR site:scielo.org.mx)"
                                onOpenUrl("https://www.google.com/search?q=" + android.net.Uri.encode(q), null)
                            },
                            shape = CutCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Oficiales", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    manual.sources.forEach { src ->
                        Surface(
                            shape = CutCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, SurfaceOutline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenUrl(src.url, src.id) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CutCornerShape(8.dp))
                                        .background(ResearchCyan.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = src.title.firstOrNull()?.uppercase() ?: "F",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ResearchCyan,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = src.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = src.url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ResearchCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { onRemoveSource(src.id) }) {
                                    Icon(
                                        imageVector = AlienIcons.Purge,
                                        contentDescription = stringResource(R.string.cd_delete_source),
                                        tint = OverlordCrimson,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = newSourceTitle,
                        onValueChange = { newSourceTitle = it },
                        label = { Text("Agregar fuente (nombre / institución)") },
                        singleLine = true,
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newSourceUrl,
                        onValueChange = { newSourceUrl = it },
                        label = { Text("URL (https://...)") },
                        singleLine = true,
                        shape = CutCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        onClick = {
                            onAddSource(newSourceTitle, newSourceUrl)
                            newSourceTitle = ""
                            newSourceUrl = ""
                        },
                        enabled = newSourceTitle.isNotBlank() && newSourceUrl.isNotBlank(),
                        modifier = Modifier
                            .align(Alignment.End)
                            .height(48.dp),
                    ) {
                        Text("REGISTRAR FUENTE", style = MaterialTheme.typography.labelLarge, color = EditorialGold)
                    }
                }
            }
        }
    }
}
