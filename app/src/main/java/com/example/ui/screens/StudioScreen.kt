package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ChapterImageStyle
import com.example.core.EnhanceMode
import com.example.core.LayoutOptions
import com.example.core.ManualTone
import com.example.core.StudioStep
import com.example.ui.AppUiState
import com.example.ui.theme.ApprovedLime
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldBright
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.EditorialGoldOn
import com.example.ui.theme.GlassBottomFade
import com.example.ui.theme.GlassTopHighlight
import com.example.ui.theme.SurfaceCardSolid

@Composable
fun StudioScreen(
    state: AppUiState,
    onSelectStep: (StudioStep) -> Unit,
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
    onSelectImageStyle: (ChapterImageStyle) -> Unit = {},
    onGenerateChapterImage: (Int) -> Unit = {},
    onGenerateAllChapterImages: () -> Unit = {},
    onRemoveChapterImage: (Int) -> Unit = {},
    onAddSource: (String, String) -> Unit,
    onOpenUrl: (String, String?) -> Unit,
    onRemoveSource: (String) -> Unit,
    onApproveAllAndTypeset: () -> Unit,
    onUpdateLayout: ((LayoutOptions) -> LayoutOptions) -> Unit,
    onGeneratePdf: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit,
    onSaveMarkdown: () -> Unit = {},
) {
    val hasDraft = state.activeManual.chapters.any { it.body.isNotBlank() }
    val hasPdf = state.pdfPreviewBitmaps.isNotEmpty()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            // Sleek glassmorphic pill stepper with completion dots
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                val containerShape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 3.dp, bottomStart = 3.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(containerShape)
                        .background(SurfaceCardSolid.copy(alpha = 0.94f))
                        .border(
                            1.dp,
                            Brush.verticalGradient(listOf(GlassTopHighlight, GlassBottomFade)),
                            containerShape,
                        )
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StudioStep.entries.forEachIndexed { idx, step ->
                        val selected = state.studioStep == step
                        val completed = (step == StudioStep.IDEA && state.activeManual.idea.isNotBlank()) ||
                            (step == StudioStep.DRAFT && hasDraft) ||
                            (step == StudioStep.LAYOUT && hasPdf)
                        val textColor by animateColorAsState(
                            targetValue = if (selected) EditorialGoldOn else MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "step_text",
                        )
                        val pillShape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp, topEnd = 2.dp, bottomStart = 2.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(pillShape)
                                .background(
                                    if (selected) {
                                        Brush.horizontalGradient(listOf(EditorialGoldBright, EditorialGold, EditorialGoldDeep))
                                    } else {
                                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                    },
                                )
                                .clickable { onSelectStep(step) }
                                .testTag("studio_step_${step.name}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (!selected && completed) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CutCornerShape(1.dp))
                                            .background(ApprovedLime),
                                    )
                                }
                                Text(
                                    text = "${idx + 1}. ${step.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = textColor,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            when (state.studioStep) {
                StudioStep.IDEA -> StudioIdeaTab(
                    manual = state.activeManual,
                    pipeline = state.pipeline,
                    libraryCount = state.libraryBooks.size,
                    onIdeaChange = onIdeaChange,
                    onTitleChange = onTitleChange,
                    onAuthorChange = onAuthorChange,
                    onAudienceChange = onAudienceChange,
                    onLanguageChange = onLanguageChange,
                    onToneChange = onToneChange,
                    onTargetPagesChange = onTargetPagesChange,
                    onUseLibraryChange = onUseLibraryChange,
                    onStartAutonomous = onStartAutonomous,
                    onStopPipeline = onStopPipeline,
                    onOpenAiSettings = onOpenAiSettings,
                    onOpenChapter = { idx ->
                        onSelectChapter(idx)
                        onSelectStep(StudioStep.DRAFT)
                    },
                )
                StudioStep.DRAFT -> StudioDraftTab(
                    manual = state.activeManual,
                    activeChapterIndex = state.activeChapterIndex,
                    chapterBusyId = state.chapterBusyId,
                    chapterImageBusyId = state.chapterImageBusyId,
                    batchImagesBusy = state.batchImagesBusy,
                    selectedImageStyle = state.selectedImageStyle,
                    onSelectImageStyle = onSelectImageStyle,
                    onGenerateChapterImage = onGenerateChapterImage,
                    onGenerateAllChapterImages = onGenerateAllChapterImages,
                    onRemoveChapterImage = onRemoveChapterImage,
                    onSelectChapter = onSelectChapter,
                    onUpdateChapter = onUpdateChapter,
                    onAddChapter = onAddChapter,
                    onDeleteChapter = onDeleteChapter,
                    onMoveChapter = onMoveChapter,
                    onCopiedNotice = onCopiedNotice,
                    onToggleApproveChapter = onToggleApproveChapter,
                    onEnhanceChapter = onEnhanceChapter,
                    onRegenerateChapter = onRegenerateChapter,
                    onUndoChapter = onUndoChapter,
                    onAddSource = onAddSource,
                    onOpenUrl = onOpenUrl,
                    onRemoveSource = onRemoveSource,
                    onApproveAllAndTypeset = onApproveAllAndTypeset,
                    onGoToIdea = { onSelectStep(StudioStep.IDEA) },
                )
                StudioStep.LAYOUT -> StudioLayoutTab(
                    manual = state.activeManual,
                    pipeline = state.pipeline,
                    pdfPages = state.pdfPreviewBitmaps,
                    pdfPageCount = state.generatedPdfPages,
                    previewPageIndex = state.previewPageIndex,
                    onUpdateLayout = onUpdateLayout,
                    onGeneratePdf = onGeneratePdf,
                    onPrevPage = onPrevPage,
                    onNextPage = onNextPage,
                    onSavePdf = onSavePdf,
                    onSharePdf = onSharePdf,
                    onSaveMarkdown = onSaveMarkdown,
                )
            }
        }
    }
}
