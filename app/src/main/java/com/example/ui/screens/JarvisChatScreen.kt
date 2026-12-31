package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ChatMessage
import com.example.core.ChatToEditorMode
import com.example.core.ManualChapter
import com.example.ui.components.AlienIcons
import com.example.ui.components.OjoVigilante
import com.example.ui.components.SendToEditorDialog
import com.example.ui.theme.ApprovedLime
import com.example.ui.theme.ArmorDisabledBorder
import com.example.ui.theme.ArmorDisabledBottom
import com.example.ui.theme.ArmorDisabledInk
import com.example.ui.theme.ArmorDisabledTop
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldBright
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.EditorialGoldOn
import com.example.ui.theme.GlassBottomFade
import com.example.ui.theme.GlassTopHighlight
import com.example.ui.theme.OverlordCrimson
import com.example.ui.theme.ResearchCyan
import com.example.ui.theme.SurfaceCardSolid

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun JarvisChatScreen(
    messages: List<ChatMessage>,
    chatStatus: String,
    chatBusy: Boolean,
    isListening: Boolean,
    ttsEnabled: Boolean,
    useLibrary: Boolean,
    libraryCount: Int,
    activeManualTitle: String = "Manual sin título",
    activeManualChapters: List<ManualChapter> = emptyList(),
    activeChapterIndex: Int = 0,
    onSendMessage: (String) -> Unit,
    onStartVoice: () -> Unit,
    onStopAll: () -> Unit,
    onToggleTts: () -> Unit,
    onToggleLibrary: () -> Unit,
    onOpenAiSettings: () -> Unit = {},
    onClearChat: () -> Unit,
    onCreateManualFromIdea: (String) -> Unit,
    onSendToEditor: (messageId: String, text: String, mode: ChatToEditorMode, chapterIndex: Int?, newTitle: String) -> Unit = { _, _, _, _, _ -> },
    onOpenEditorFromBadge: (String) -> Unit = {},
    onCopiedNotice: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var inputText by remember { mutableStateOf("") }
    var messageForEditor by remember { mutableStateOf<ChatMessage?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(bottom = 86.dp),
        ) {
            // Command Deck Floating Mecha Visor Header
            val deckShape = CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp, topEnd = 4.dp, bottomStart = 4.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(deckShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                SurfaceCardSolid.copy(alpha = 0.94f),
                                Color(0xF0040B0E),
                            ),
                        ),
                    )
                    .border(
                        1.dp,
                        Brush.linearGradient(
                            listOf(EditorialGold.copy(alpha = 0.65f), GlassTopHighlight, GlassBottomFade),
                        ),
                        deckShape,
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(onClick = onToggleTts) {
                            Icon(
                                imageVector = if (ttsEnabled) AlienIcons.SignalOn else AlienIcons.SignalOff,
                                contentDescription = if (ttsEnabled) "Silenciar voz" else "Activar voz",
                                tint = if (ttsEnabled) ResearchCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        OjoVigilante(
                            isActive = chatBusy || isListening,
                            modifier = Modifier.size(width = 132.dp, height = 52.dp),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onOpenAiSettings,
                                modifier = Modifier.testTag("chat_ai_settings_button"),
                            ) {
                                Icon(
                                    imageVector = AlienIcons.Calibration,
                                    contentDescription = "Configurar motores de IA",
                                    tint = EditorialGold,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(onClick = onClearChat) {
                                Icon(
                                    imageVector = AlienIcons.Purge,
                                    contentDescription = stringResource(R.string.cd_clear_chat),
                                    tint = OverlordCrimson,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = chatStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (chatBusy || isListening) EditorialGoldBright else ResearchCyan,
                    )
                    FilterChip(
                        selected = useLibrary,
                        onClick = onToggleLibrary,
                        leadingIcon = {
                            Icon(
                                imageVector = AlienIcons.Archive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = {
                            Text(
                                text = if (useLibrary) "Biblioteca activa ($libraryCount)" else "Sin Biblioteca",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ResearchCyan.copy(alpha = 0.16f),
                            selectedLabelColor = ResearchCyan,
                        ),
                    )
                }
            }

            // Transcript
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(messages, key = { it.id }) { msg ->
                    val bubbleShape = CutCornerShape(
                        topStart = if (msg.isJarvis) 2.dp else 14.dp,
                        topEnd = if (msg.isJarvis) 14.dp else 2.dp,
                        bottomStart = 4.dp,
                        bottomEnd = 12.dp,
                    )
                    val borderBrush = if (msg.isJarvis) {
                        Brush.verticalGradient(
                            listOf(EditorialGold.copy(alpha = 0.6f), ResearchCyan.copy(alpha = 0.3f)),
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(ResearchCyan.copy(alpha = 0.55f), GlassTopHighlight),
                        )
                    }
                    val bgBrush = if (msg.isJarvis) {
                        Brush.verticalGradient(listOf(Color(0xF20D232A), Color(0xF2040B0E)))
                    } else {
                        Brush.verticalGradient(listOf(Color(0xF20E1D29), Color(0xF2060F16)))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isJarvis) Arrangement.Start else Arrangement.End,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .clip(bubbleShape)
                                .background(bgBrush)
                                .border(1.dp, borderBrush, bubbleShape)
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = {
                                        clipboard.setText(AnnotatedString(msg.text))
                                        onCopiedNotice("Mensaje copiado al portapapeles.")
                                    },
                                ),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CutCornerShape(1.dp))
                                            .background(if (msg.isJarvis) EditorialGold else ResearchCyan),
                                    )
                                    Text(
                                        text = if (msg.isJarvis) "JARVIS 4.0" else "OPERADOR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (msg.isJarvis) EditorialGoldBright else ResearchCyan,
                                    )
                                }
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (msg.consultedBooks.isNotEmpty()) {
                                    Text(
                                        text = "Consultado: ${msg.consultedBooks.joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ApprovedLime,
                                    )
                                }
                                val canSendToEditor = msg.text.isNotBlank() &&
                                    msg.text != "..." &&
                                    !msg.text.startsWith("Error:")
                                if (canSendToEditor || msg.sentToEditorLabel != null) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        if (canSendToEditor) {
                                            TextButton(
                                                onClick = { messageForEditor = msg },
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                                modifier = Modifier.testTag("chat_send_to_editor_${msg.id}"),
                                            ) {
                                                Icon(
                                                    AlienIcons.GlyphStylus,
                                                    contentDescription = null,
                                                    tint = ResearchCyan,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = "Enviar al editor",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ResearchCyan,
                                                )
                                            }
                                        }
                                        val sentLabel = msg.sentToEditorLabel
                                        if (!sentLabel.isNullOrBlank()) {
                                            TextButton(
                                                onClick = { onOpenEditorFromBadge(sentLabel) },
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                                modifier = Modifier.testTag("chat_open_editor_badge_${msg.id}"),
                                            ) {
                                                Icon(
                                                    AlienIcons.SealCheck,
                                                    contentDescription = null,
                                                    tint = ApprovedLime,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = "ENVIADO · $sentLabel",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ApprovedLime,
                                                )
                                            }
                                        }
                                        if (!msg.isJarvis && msg.text.length >= 12) {
                                            TextButton(
                                                onClick = { onCreateManualFromIdea(msg.text) },
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                            ) {
                                                Icon(
                                                    AlienIcons.ReactorFilled,
                                                    contentDescription = null,
                                                    tint = EditorialGold,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = "Convertir en manual",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EditorialGold,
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

            // Sleek armored command composer
            Surface(
                shape = CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp, topEnd = 4.dp, bottomStart = 4.dp),
                color = SurfaceCardSolid.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, GlassTopHighlight),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Preguntá o dictá tu idea...") },
                        minLines = 1,
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input"),
                    )
                    if (chatBusy || isListening) {
                        IconButton(
                            onClick = onStopAll,
                            modifier = Modifier.testTag("chat_stop_button"),
                        ) {
                            Icon(
                                imageVector = AlienIcons.HaltCore,
                                contentDescription = stringResource(R.string.cd_stop_action),
                                tint = OverlordCrimson,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onStartVoice,
                            modifier = Modifier.testTag("chat_mic_button"),
                        ) {
                            Icon(
                                imageVector = AlienIcons.CommsMic,
                                contentDescription = stringResource(R.string.cd_voice_input),
                                tint = ResearchCyan,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    val canSend = !chatBusy && inputText.isNotBlank()
                    val sendShape = CutCornerShape(10.dp)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .then(
                                if (canSend) Modifier.shadow(8.dp, sendShape, spotColor = EditorialGold)
                                else Modifier,
                            )
                            .clip(sendShape)
                            .background(
                                if (canSend) {
                                    Brush.linearGradient(listOf(EditorialGoldBright, EditorialGold, EditorialGoldDeep))
                                } else {
                                    Brush.linearGradient(listOf(ArmorDisabledTop, ArmorDisabledBottom))
                                },
                            )
                            .border(
                                0.8.dp,
                                if (canSend) Color.White.copy(alpha = 0.4f) else ArmorDisabledBorder,
                                sendShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        IconButton(
                            onClick = {
                                if (canSend) {
                                    val text = inputText
                                    inputText = ""
                                    onSendMessage(text)
                                }
                            },
                            enabled = canSend,
                            modifier = Modifier.testTag("chat_send_button"),
                        ) {
                            Icon(
                                imageVector = AlienIcons.Transmit,
                                contentDescription = stringResource(R.string.cd_send_message),
                                tint = if (canSend) EditorialGoldOn else ArmorDisabledInk,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        val targetMessage = messageForEditor
        if (targetMessage != null) {
            SendToEditorDialog(
                manualTitle = activeManualTitle,
                chapters = activeManualChapters,
                initialChapterIndex = activeChapterIndex,
                messageText = targetMessage.text,
                onDismiss = { messageForEditor = null },
                onConfirm = { mode, chIdx, newTitle ->
                    onSendToEditor(targetMessage.id, targetMessage.text, mode, chIdx, newTitle)
                    messageForEditor = null
                },
            )
        }
    }
}
