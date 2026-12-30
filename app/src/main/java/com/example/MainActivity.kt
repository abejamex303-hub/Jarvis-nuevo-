package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Psychology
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
import androidx.compose.runtime.remember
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
import com.example.core.configureAppCheck
import com.example.core.isFirebaseInitialized
import com.example.ui.JarvisViewModel
import com.example.ui.components.AiEngineDialog
import com.example.ui.components.AmbientEditorialBackdrop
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

        // Configure Firebase App Check with launch intent before UI or ViewModels.
        configureAppCheck(this, intent)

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

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) vm.startVoiceListening()
        else vm.showMessage("Se necesita permiso de micrófono para dictar por voz.")
    }

    val requestVoice: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) vm.startVoiceListening()
        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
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
                            NavigationRail(containerColor = Color(0xE60A0D13)) {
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

                        val primaryAvailable = remember(context) { isFirebaseInitialized(context) }
                        val engineBadge = when {
                            state.secondaryConfig.isConfigured && state.secondaryConfig.preferSecondary ->
                                "IA · ${state.secondaryConfig.provider.shortLabel.uppercase()}"
                            state.secondaryConfig.isConfigured && state.secondaryConfig.autoFallback ->
                                "IA · DUAL"
                            primaryAvailable -> "EN LÍNEA"
                            else -> "CONFIG. IA"
                        }
                        val engineUsesSecondary = state.secondaryConfig.isConfigured &&
                            (state.secondaryConfig.preferSecondary || state.secondaryConfig.autoFallback)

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
                                    onToggleApproveChapter = { vm.toggleChapterApproved(it) },
                                    onEnhanceChapter = { i, m -> vm.enhanceChapter(i, m) },
                                    onRegenerateChapter = { vm.regenerateChapter(it) },
                                    onUndoChapter = { vm.undoChapterEdit(it) },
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
                                )
                                AppTab.JARVIS -> JarvisChatScreen(
                                    messages = state.chatMessages,
                                    chatStatus = state.chatStatus,
                                    chatBusy = state.chatBusy,
                                    isListening = state.isListening,
                                    ttsEnabled = state.ttsEnabled,
                                    useLibrary = state.useLibraryInChat,
                                    libraryCount = state.libraryBooks.size,
                                    onSendMessage = { vm.sendChatMessage(it) },
                                    onStartVoice = requestVoice,
                                    onStopAll = { vm.stopVoiceAndChat() },
                                    onToggleTts = { vm.toggleTts() },
                                    onToggleLibrary = { vm.toggleUseLibraryInChat() },
                                    onOpenAiSettings = { vm.openAiEngineDialog() },
                                    onClearChat = { vm.clearChat() },
                                    onCreateManualFromIdea = { vm.startNewManual(it) },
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
                    if (state.showAiEngineDialog) {
                        AiEngineDialog(
                            initialConfig = state.secondaryConfig,
                            primaryAvailable = remember(context) { isFirebaseInitialized(context) },
                            testing = state.testingSecondary,
                            testStatus = state.secondaryTestStatus,
                            testSuccess = state.secondaryTestSuccess,
                            onDismiss = { vm.closeAiEngineDialog() },
                            onTest = { vm.testSecondaryConfig(it) },
                            onSave = { vm.saveSecondaryConfig(it) },
                            onClearKey = { vm.clearSecondaryKey() },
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
            .shadow(18.dp, shape, spotColor = EditorialGold.copy(alpha = 0.25f))
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF0151B26), Color(0xFA090C11)),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(GlassTopHighlight, GlassBottomFade)),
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
                            if (selected) EditorialGold.copy(alpha = 0.16f) else Color.Transparent,
                        )
                        .clickable { onSelectTab(tab) }
                        .testTag("nav_${tab.name}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(2.dp)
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
        AppTab.MANUALS -> if (selected) Icons.Filled.Description else Icons.Outlined.Description
        AppTab.STUDIO -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
        AppTab.JARVIS -> if (selected) Icons.Filled.Psychology else Icons.Outlined.Psychology
        AppTab.LIBRARY -> if (selected) Icons.AutoMirrored.Filled.MenuBook else Icons.AutoMirrored.Outlined.MenuBook
    }
    Icon(
        imageVector = icon,
        contentDescription = tab.label,
        tint = tint,
        modifier = Modifier.size(21.dp),
    )
}
