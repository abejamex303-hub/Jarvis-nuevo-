package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.ChatToEditorMode
import com.example.core.ManualChapter
import com.example.core.suggestChapterTitleFromText
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldOn
import com.example.ui.theme.GlassTopHighlight
import com.example.ui.theme.OverlordCrimson
import com.example.ui.theme.ResearchCyan
import com.example.ui.theme.SurfaceCardSolid

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SendToEditorDialog(
    manualTitle: String,
    chapters: List<ManualChapter>,
    initialChapterIndex: Int,
    messageText: String,
    onDismiss: () -> Unit,
    onConfirm: (mode: ChatToEditorMode, chapterIndex: Int?, newTitle: String) -> Unit,
) {
    val defaultMode = if (chapters.isEmpty()) ChatToEditorMode.NEW_CHAPTER else ChatToEditorMode.APPEND
    var selectedMode by remember { mutableStateOf(defaultMode) }
    var selectedChapterIdx by remember {
        mutableIntStateOf(initialChapterIndex.coerceIn(0, (chapters.size - 1).coerceAtLeast(0)))
    }
    var newTitle by remember(messageText) { mutableStateOf(suggestChapterTitleFromText(messageText)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = CutCornerShape(topStart = 20.dp, bottomEnd = 20.dp, topEnd = 6.dp, bottomStart = 6.dp),
            color = SurfaceCardSolid,
            border = BorderStroke(1.dp, GlassTopHighlight),
            tonalElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .heightIn(max = 620.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = AlienIcons.GlyphStylus,
                        contentDescription = null,
                        tint = EditorialGold,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ENVIAR AL EDITOR",
                            style = MaterialTheme.typography.titleMedium,
                            color = EditorialGold,
                        )
                        Text(
                            text = "Manual activo: $manualTitle",
                            style = MaterialTheme.typography.bodySmall,
                            color = ResearchCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Compact preview of content being transferred
                Surface(
                    shape = CutCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, ResearchCyan.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = messageText.trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp),
                    )
                }

                Text(
                    text = "DESTINO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ChatToEditorMode.entries.forEach { mode ->
                        val enabled = if (mode == ChatToEditorMode.APPEND || mode == ChatToEditorMode.REPLACE) {
                            chapters.isNotEmpty()
                        } else true
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { if (enabled) selectedMode = mode },
                            enabled = enabled,
                            label = {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EditorialGold.copy(alpha = 0.2f),
                                selectedLabelColor = EditorialGold,
                            ),
                            modifier = Modifier.testTag("send_mode_${mode.name.lowercase()}"),
                        )
                    }
                }

                if (selectedMode == ChatToEditorMode.NEW_CHAPTER) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Título del nuevo capítulo") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("send_new_chapter_title"),
                    )
                }

                if ((selectedMode == ChatToEditorMode.APPEND || selectedMode == ChatToEditorMode.REPLACE) &&
                    chapters.isNotEmpty()
                ) {
                    Text(
                        text = if (selectedMode == ChatToEditorMode.REPLACE) {
                            "CAPÍTULO A REEMPLAZAR (puedes deshacer luego)"
                        } else {
                            "CAPÍTULO DESTINO"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectedMode == ChatToEditorMode.REPLACE) OverlordCrimson else ResearchCyan,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        chapters.forEachIndexed { idx, ch ->
                            val label = "${idx + 1}. ${ch.title}".let {
                                if (it.length > 26) it.take(24) + "…" else it
                            }
                            FilterChip(
                                selected = selectedChapterIdx == idx,
                                onClick = { selectedChapterIdx = idx },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ResearchCyan.copy(alpha = 0.18f),
                                    selectedLabelColor = ResearchCyan,
                                ),
                                modifier = Modifier.testTag("send_target_chapter_$idx"),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Cancelar")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val chIdx = when (selectedMode) {
                                ChatToEditorMode.APPEND, ChatToEditorMode.REPLACE -> selectedChapterIdx
                                else -> null
                            }
                            onConfirm(selectedMode, chIdx, newTitle)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EditorialGold,
                            contentColor = EditorialGoldOn,
                        ),
                        shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp, topEnd = 3.dp, bottomStart = 3.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("confirm_send_to_editor_button"),
                    ) {
                        Icon(
                            imageVector = AlienIcons.Transmit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("ENVIAR")
                    }
                }
            }
        }
    }
}
