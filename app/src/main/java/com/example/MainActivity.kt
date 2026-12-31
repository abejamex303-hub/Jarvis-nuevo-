package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AppTab
import com.example.core.BookText
import com.example.ui.JarvisViewModel
import com.example.ui.components.AiEngineDialog
import com.example.ui.components.AlienIcons
import com.example.ui.components.AmbientEditorialBackdrop
import com.example.ui.components.VoiceCommandOverlay
import com.example.ui.components.VoiceOrbFab
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.JarvisChatScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.GlassBottomFade
import com.example.ui.theme.GlassTopHighlight
import com.example.ui.theme.JarvisTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContent {
            JarvisTheme {
                JarvisApp()
            }
        }
    }
}

@Composable
private fun JarvisApp(vm: JarvisViewModel = viewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearSnackbar()
    }

    BackHandler(enabled = state.activeTab != AppTab.MANUALS) {
        vm.selectTab(AppTab.MANUALS)
    }

    val openBooksLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        vm.importBooks(uris)
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null) vm.savePdfToUri(uri)
    }

    val saveMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown"),
    ) { uri ->
        if (uri != null) vm.saveMarkdownToUri(uri)
    }

    var pendingEnableAlexa by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val enableAlexa = pendingEnableAlexa
        pendingEnableAlexa = false
        if (granted) {
            if (enableAlexa) vm.toggleAlexaMode()
            else vm.startVoiceListening()
        } else {
            vm.showMessage("Se necesita permiso de micrófono para usar voz y modo Alexa.")
        }
    }

    val systemSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                vm.handleSystemSpeechResult(spoken)
            }
        }
    }

    val requestVoice: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) vm.startVoiceListening()
        else {
            pendingEnableAlexa = false
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val requestToggleAlexa: () -> Unit = {
        if (state.alexaModeEnabled) {
            vm.toggleAlexaMode()
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) vm.toggleAlexaMode()
            else {
                pendingEnableAlexa = true
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val launchSystemMic: () -> Unit = {
        runCatching {
            systemSpeechLauncher.launch(vm.buildSystemSpeechIntent())
        }.onFailure {
            vm.showMessage("Este dispositivo no tiene un diálogo de voz del sistema disponible.")
        }
    }

    val openExternalUrl: (String, String?) -> Unit = { url, sourceId ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
            if (sourceId != null) vm.markSourceConsulted(sourceId)
        }.onFailure {
            vm.showMessage("No se pudo abrir el enlace en el navegador.")
        }
    }

    val sharePdf: () -> Unit = {
        val file = state.generatedPdfFile
        if (file == null || !file.exists()) {
            vm.showMessage("Primero genera el PDF para compartirlo.")
        } else {
            runCatching {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file,
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, state.activeManual.displayTitle)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Compartir manual PDF"))
            }.onFailure {
                vm.showMessage("No se pudo compartir el PDF: ${it.localizedMessage}")
            }
        }
    }

    AmbientEditorialBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 680.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (useRail) 12.dp else 82.dp),
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useRail) {
                            NavigationRail(containerColor = Color(0xEB071014)) {
                                AppTab.entries.forEach { tab ->
                                    val selected = state.activeTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { vm.selectTab(tab) },
                                        icon = { TabIcon(tab, selected) },
                                        label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("rail_${tab.name}"),
                                    )
                                }
                            }
                        }

                        val primaryAvailable = state.secondaryConfig.isConfigured
                        val engineBadge = if (primaryAvailable) {
                            "IA · ${state.secondaryConfig.provider.shortLabel.uppercase()}"
                        } else {
                            "CONFIG. IA"
                        }
                        val engineUsesSecondary = primaryAvailable

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (state.activeTab) {
                                AppTab.MANUALS -> HomeScreen(
                                    manuals = state.manuals,
                                    libraryCount = state.libraryBooks.size,
                                    activeEngineBadge = engineBadge,
                                    engineUsesSecondary = engineUsesSecondary,
                                    primaryAvailable = primaryAvailable,
                                    onOpenAiSettings = { vm.openAiEngineDialog() },
                                    onCreateManual = { vm.startNewManual(it) },
                                    onOpenManual = { vm.openManual(it) },
                                    onDuplicateManual = { vm.duplicateManual(it) },
                                    onDeleteManual = { vm.deleteManual(it) },
                                    onOpenLibrary = { vm.selectTab(AppTab.LIBRARY) },
                                )
                                AppTab.STUDIO -> StudioScreen(
                                    state = state,
                                    onSelectStep = { vm.selectStudioStep(it) },
                                    onIdeaChange = { vm.updateManualIdea(it) },
                                    onTitleChange = { vm.updateManualTitle(it) },
                                    onAuthorChange = { vm.updateManualAuthor(it) },
                                    onAudienceChange = { vm.updateManualAudience(it) },
                                    onLanguageChange = { vm.updateManualLanguage(it) },
                                    onToneChange = { vm.updateManualTone(it) },
                                    onTargetPagesChange = { vm.updateManualTargetPages(it) },
                                    onUseLibraryChange = { vm.updateManualUseLibrary(it) },
                                    onStartAutonomous = { vm.startAutonomousManual() },
                                    onStopPipeline = { vm.stopPipeline() },
                                    onOpenAiSettings = { vm.openAiEngineDialog() },
                                    onSelectChapter = { vm.selectChapter(it) },
                                    onUpdateChapter = { i, t, b -> vm.updateChapterContent(i, t, b) },
                                    onAddChapter = { vm.addEmptyChapter() },
                                    onDeleteChapter = { vm.deleteChapter(it) },
                                    onMoveChapter = { idx, delta -> vm.moveChapter(idx, delta) },
                                    onCopiedNotice = { vm.showMessage(it) },
                                    onToggleApproveChapter = { vm.toggleChapterApproved(it) },
                                    onEnhanceChapter = { i, m -> vm.enhanceChapter(i, m) },
                                    onRegenerateChapter = { vm.regenerateChapter(it) },
                                    onUndoChapter = { vm.undoChapterEdit(it) },
                                    onSelectImageStyle = { vm.selectImageStyle(it) },
                                    onGenerateChapterImage = { vm.generateChapterImage(it) },
                                    onGenerateAllChapterImages = { vm.generateAllChapterImages() },
                                    onRemoveChapterImage = { vm.removeChapterImage(it) },
                                    onAddSource = { t, u -> vm.addSource(t, u) },
                                    onOpenUrl = openExternalUrl,
                                    onRemoveSource = { vm.removeSource(it) },
                                    onApproveAllAndTypeset = { vm.approveAllAndTypeset() },
                                    onUpdateLayout = { vm.updateLayoutOptions(it) },
                                    onGeneratePdf = { vm.generatePdfPreview() },
                                    onPrevPage = { vm.setPreviewPage(state.previewPageIndex - 1) },
                                    onNextPage = { vm.setPreviewPage(state.previewPageIndex + 1) },
                                    onSavePdf = {
                                        val fileName = "JARVIS_${BookText.safeName(state.activeManual.displayTitle)}.pdf"
                                        savePdfLauncher.launch(fileName)
                                    },
                                    onSharePdf = sharePdf,
                                    onSaveMarkdown = {
                                        val fileName = "JARVIS_${BookText.safeName(state.activeManual.displayTitle)}.md"
                                        saveMarkdownLauncher.launch(fileName)
                                    },
                                )
                                AppTab.JARVIS -> JarvisChatScreen(
                                    messages = state.chatMessages,
                                    chatStatus = state.chatStatus,
                                    chatBusy = state.chatBusy,
                                    isListening = state.isListening,
                                    ttsEnabled = state.ttsEnabled,
                                    useLibrary = state.useLibraryInChat,
                                    libraryCount = state.libraryBooks.size,
                                    activeManualTitle = state.activeManual.displayTitle,
                                    activeManualChapters = state.activeManual.chapters,
                                    activeChapterIndex = state.activeChapterIndex,
                                    onSendMessage = { vm.sendChatMessage(it) },
                                    onStartVoice = requestVoice,
                                    onStopAll = { vm.stopVoiceAndChat() },
                                    onToggleTts = { vm.toggleTts() },
                                    onToggleLibrary = { vm.toggleUseLibraryInChat() },
                                    onOpenAiSettings = { vm.openAiEngineDialog() },
                                    onClearChat = { vm.clearChat() },
                                    onCreateManualFromIdea = { vm.startNewManual(it) },
                                    onSendToEditor = { msgId, text, mode, chIdx, newTitle ->
                                        vm.sendTextToEditor(
                                            text = text,
                                            mode = mode,
                                            targetChapterIndex = chIdx,
                                            newChapterTitle = newTitle,
                                            sourceMessageId = msgId,
                                            navigateToEditor = true,
                                        )
                                    },
                                    onOpenEditorFromBadge = { vm.openEditorFromBadge(it) },
                                    onCopiedNotice = { vm.showMessage(it) },
                                )
                                AppTab.LIBRARY -> LibraryScreen(
                                    books = state.libraryBooks,
                                    libraryBusy = state.libraryBusy,
                                    searchQuery = state.librarySearchQuery,
                                    searchResults = state.librarySearchResults,
                                    onImportBooks = {
                                        openBooksLauncher.launch(
                                            arrayOf(
                                                "application/pdf",
                                                "application/epub+zip",
                                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                "application/vnd.oasis.opendocument.text",
                                                "text/*",
                                            ),
                                        )
                                    },
                                    onRemoveBook = { vm.removeBook(it) },
                                    onSearchChange = { vm.updateLibrarySearch(it) },
                                )
                            }
                        }
                    }

                    // Floating translucent glass dock navigation bar
                    if (!useRail) {
                        FloatingGlassNavBar(
                            activeTab = state.activeTab,
                            onSelectTab = { vm.selectTab(it) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }

                    // Global Iron Man voice command orb (available on every tab except when HUD is open)
                    if (!state.voiceOverlayVisible && state.activeTab != AppTab.JARVIS) {
                        VoiceOrbFab(
                            isListening = state.isListening,
                            voiceRms = state.voiceRms,
                            onClick = {
                                if (state.isListening) vm.stopVoiceAndChat()
                                else requestVoice()
                            },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .navigationBarsPadding()
                                .padding(
                                    end = 18.dp,
                                    bottom = if (useRail) 20.dp else 86.dp,
                                ),
                        )
                    }

                    // Floating Iron Man alien voice command HUD
                    VoiceCommandOverlay(
                        visible = state.voiceOverlayVisible,
                        isListening = state.isListening,
                        isThinking = state.chatBusy && state.voiceOverlayVisible,
                        alexaModeEnabled = state.alexaModeEnabled,
                        voiceRms = state.voiceRms,
                        partialText = state.voicePartialText,
                        lastCommandBadge = state.voiceLastCommand,
                        lastReply = state.voiceLastReply,
                        needsLangPackHelp = state.voiceNeedsLangPackHelp,
                        needsNotificationHelp = state.voiceNeedsNotificationHelp,
                        showHelp = state.showVoiceHelp,
                        onStartListening = requestVoice,
                        onStopListening = { vm.stopVoiceAndChat() },
                        onToggleAlexaMode = requestToggleAlexa,
                        onUseSystemMic = launchSystemMic,
                        onOpenAiSettings = {
                            vm.dismissVoiceOverlay()
                            vm.openAiEngineDialog()
                        },
                        onOpenNotificationAccess = { vm.openNotificationAccessSettings() },
                        onOpenVoiceSettings = { vm.openVoiceLanguageSettings() },
                        onRunQuickCommand = { vm.executeQuickVoiceCommand(it) },
                        onToggleHelp = {
                            if (state.showVoiceHelp) vm.startVoiceListening()
                            else vm.openVoiceHelp()
                        },
                        onDismiss = { vm.dismissVoiceOverlay() },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(
                                start = 14.dp,
                                end = 14.dp,
                                bottom = if (useRail) 16.dp else 84.dp,
                            ),
                    )
                    if (state.showAiEngineDialog) {
                        AiEngineDialog(
                            initialConfig = state.secondaryConfig,
                            savedKeysByFamily = state.savedKeysByFamily,
                            skills = state.skills,
                            testing = state.testingSecondary,
                            testStatus = state.secondaryTestStatus,
                            testSuccess = state.secondaryTestSuccess,
                            onDismiss = { vm.closeAiEngineDialog() },
                            onTest = { vm.testSecondaryConfig(it) },
                            onSave = { vm.saveSecondaryConfig(it) },
                            onClearKey = { vm.clearSecondaryKey(it) },
                            onToggleSkill = { vm.toggleSkill(it) },
                            onAddSkill = { n, i, s -> vm.addCustomSkill(n, i, s) },
                            onUpdateSkill = { id, n, i, s -> vm.updateCustomSkill(id, n, i, s) },
                            onDeleteSkill = { vm.deleteCustomSkill(it) },
                            onImportSkillMarkdown = { vm.importSkillsFromMarkdown(it) },
                            customVoiceConfig = state.customVoiceConfig,
                            testingCustomVoice = state.testingCustomVoice,
                            customVoiceTestStatus = state.customVoiceTestStatus,
                            customVoiceTestSuccess = state.customVoiceTestSuccess,
                            onTestCustomVoice = { vm.testCustomVoiceConfig(it) },
                            onSaveCustomVoice = { vm.saveCustomVoiceConfig(it) },
                            onClearCustomVoice = { vm.clearCustomVoiceConfig() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingGlassNavBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = CutCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .shadow(22.dp, shape, spotColor = EditorialGold.copy(alpha = 0.50f))
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF20D2028), Color(0xFA040B0E)),
                ),
            )
            .border(
                width = 1.1.dp,
                brush = Brush.verticalGradient(listOf(GlassTopHighlight, EditorialGold.copy(alpha = 0.55f), GlassBottomFade)),
                shape = shape,
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val pillShape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp, topEnd = 2.dp, bottomStart = 2.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(pillShape)
                        .background(
                            if (selected) EditorialGold.copy(alpha = 0.2f) else Color.Transparent,
                        )
                        .clickable { onSelectTab(tab) }
                        .testTag("nav_${tab.name}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(2.5.dp)
                            .background(if (selected) EditorialGold else Color.Transparent),
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.weight(1f),
                    ) {
                        TabIcon(
                            tab = tab,
                            selected = selected,
                            tint = if (selected) EditorialGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) EditorialGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIcon(tab: AppTab, selected: Boolean, tint: Color = EditorialGold) {
    val icon = when (tab) {
        AppTab.MANUALS -> if (selected) AlienIcons.DatapadFilled else AlienIcons.Datapad
        AppTab.STUDIO -> if (selected) AlienIcons.ReactorFilled else AlienIcons.Reactor
        AppTab.JARVIS -> if (selected) AlienIcons.OculusFilled else AlienIcons.Oculus
        AppTab.LIBRARY -> if (selected) AlienIcons.ArchiveFilled else AlienIcons.Archive
    }
    Icon(
        imageVector = icon,
        contentDescription = tab.label,
        tint = tint,
        modifier = Modifier.size(22.dp),
    )
}
