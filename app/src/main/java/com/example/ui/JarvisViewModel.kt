package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppTab
import com.example.core.ChapterStatus
import com.example.core.ChatMessage
import com.example.core.EnhanceMode
import com.example.core.JarvisAiEngine
import com.example.core.LayoutOptions
import com.example.core.LibraryBookInfo
import com.example.core.LibraryManager
import com.example.core.ManualChapter
import com.example.core.ManualProject
import com.example.core.ManualRepository
import com.example.core.ManualSource
import com.example.core.ManualTone
import com.example.core.PdfTypesetter
import com.example.core.PipelinePhase
import com.example.core.PipelineState
import com.example.core.Retrieval
import com.example.core.SecondaryAiClient
import com.example.core.SecondaryAiConfig
import com.example.core.SecondaryAiStore
import com.example.core.StudioStep
import com.example.core.VoiceController
import com.example.core.describeFirebaseError
import com.example.core.isFirebaseInitialized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "JarvisViewModel"

data class AppUiState(
    val activeTab: AppTab = AppTab.MANUALS,
    val studioStep: StudioStep = StudioStep.IDEA,
    val manuals: List<ManualProject> = emptyList(),
    val activeManual: ManualProject = ManualProject(),
    val activeChapterIndex: Int = 0,
    val pipeline: PipelineState = PipelineState(),
    val chapterBusyId: String? = null,
    val libraryBooks: List<LibraryBookInfo> = emptyList(),
    val useLibraryInChat: Boolean = true,
    val librarySearchQuery: String = "",
    val librarySearchResults: List<Retrieval.Passage> = emptyList(),
    val libraryBusy: Boolean = false,
    val chatMessages: List<ChatMessage> = emptyList(),
    val chatBusy: Boolean = false,
    val chatStatus: String = "MENTE MAESTRA EN LÍNEA",
    val ttsEnabled: Boolean = true,
    val isListening: Boolean = false,
    val generatedPdfFile: File? = null,
    val generatedPdfPages: Int = 0,
    val pdfPreviewBitmaps: List<Bitmap> = emptyList(),
    val previewPageIndex: Int = 0,
    val snackbarMessage: String? = null,
    val secondaryConfig: SecondaryAiConfig = SecondaryAiConfig(),
    val showAiEngineDialog: Boolean = false,
    val testingSecondary: Boolean = false,
    val secondaryTestStatus: String? = null,
    val secondaryTestSuccess: Boolean? = null,
    val lastUsedEngine: String = "Firebase IA",
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ManualRepository(application)
    private val libraryManager = LibraryManager(application)
    private val secondaryStore = SecondaryAiStore(application)
    private val secondaryClient = SecondaryAiClient()
    private val aiEngine = JarvisAiEngine(secondaryClient)
    private val voice = VoiceController(application)

    private var pipelineJob: Job? = null
    private var chatJob: Job? = null

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    init {
        val loadedManuals = repository.loadManuals()
        val initialManual = loadedManuals.firstOrNull() ?: ManualProject()
        val loadedSecondary = secondaryStore.load()
        val loadedChat = repository.loadChatHistory().ifEmpty {
            listOf(
                ChatMessage(
                    isJarvis = true,
                    text = "Bienvenido. Soy JARVIS 4.0. Puedo investigar un tema en internet, redactar tu manual completo, corregirlo y maquetarlo en PDF profesional automáticamente. ¿Qué manual creamos hoy?",
                ),
            )
        }
        val initialEngineLabel = if (loadedSecondary.isConfigured && loadedSecondary.preferSecondary) {
            loadedSecondary.provider.label
        } else {
            "Firebase IA"
        }
        _uiState.value = AppUiState(
            manuals = loadedManuals,
            activeManual = initialManual,
            libraryBooks = libraryManager.bookInfos(),
            useLibraryInChat = repository.isUseLibraryEnabled(),
            ttsEnabled = repository.isTtsEnabled(),
            chatMessages = loadedChat,
            secondaryConfig = loadedSecondary,
            lastUsedEngine = initialEngineLabel,
        )
    }

    fun openAiEngineDialog() {
        _uiState.update {
            it.copy(
                showAiEngineDialog = true,
                secondaryTestStatus = null,
                secondaryTestSuccess = null,
            )
        }
    }

    fun closeAiEngineDialog() {
        _uiState.update {
            it.copy(
                showAiEngineDialog = false,
                testingSecondary = false,
                secondaryTestStatus = null,
                secondaryTestSuccess = null,
            )
        }
    }

    fun saveSecondaryConfig(config: SecondaryAiConfig) {
        val normalized = config.copy(
            endpoint = config.endpoint.trim(),
            model = config.model.trim(),
            apiKey = config.apiKey.trim(),
            preferSecondary = config.preferSecondary && config.isConfigured,
        )
        secondaryStore.save(normalized)
        val engineLabel = if (normalized.isConfigured && normalized.preferSecondary) {
            normalized.provider.label
        } else {
            "Firebase IA"
        }
        val statusMsg = when {
            normalized.isConfigured && normalized.preferSecondary ->
                "Motor principal cambiado a ${normalized.provider.label}."
            normalized.isConfigured && normalized.autoFallback ->
                "Respaldo automático activado con ${normalized.provider.label}."
            else ->
                "Configuración de motores de IA guardada."
        }
        _uiState.update {
            it.copy(
                secondaryConfig = normalized,
                lastUsedEngine = engineLabel,
                showAiEngineDialog = false,
                testingSecondary = false,
                secondaryTestStatus = null,
                secondaryTestSuccess = null,
                snackbarMessage = statusMsg,
            )
        }
    }

    fun clearSecondaryKey() {
        secondaryStore.clearKey()
        val cleared = secondaryStore.load()
        _uiState.update {
            it.copy(
                secondaryConfig = cleared,
                lastUsedEngine = "Firebase IA",
                secondaryTestStatus = "Clave eliminada del dispositivo.",
                secondaryTestSuccess = null,
            )
        }
    }

    fun testSecondaryConfig(config: SecondaryAiConfig) {
        if (_uiState.value.testingSecondary) return
        _uiState.update {
            it.copy(
                testingSecondary = true,
                secondaryTestStatus = "Probando conexión con ${config.provider.label}...",
                secondaryTestSuccess = null,
            )
        }
        viewModelScope.launch {
            val result = secondaryClient.testConnection(config)
            result.onSuccess { message ->
                _uiState.update {
                    it.copy(
                        testingSecondary = false,
                        secondaryTestStatus = message,
                        secondaryTestSuccess = true,
                    )
                }
            }.onFailure { err ->
                val cleanMsg = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "No se pudo conectar con ${config.provider.label}."
                _uiState.update {
                    it.copy(
                        testingSecondary = false,
                        secondaryTestStatus = cleanMsg,
                        secondaryTestSuccess = false,
                    )
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == AppTab.STUDIO || tab == AppTab.LIBRARY) {
            refreshLibraryBooks()
        }
    }

    fun selectStudioStep(step: StudioStep) {
        _uiState.update { it.copy(studioStep = step) }
        if (step == StudioStep.IDEA) {
            refreshLibraryBooks()
        }
    }

    private fun refreshLibraryBooks() {
        viewModelScope.launch(Dispatchers.IO) {
            val infos = runCatching { libraryManager.bookInfos() }
                .onFailure { Log.e(TAG, "Failed to read local library", it) }
                .getOrNull() ?: return@launch
            _uiState.update { it.copy(libraryBooks = infos) }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    // ---- MANUALS CRUD ----

    fun startNewManual(initialIdea: String = "") {
        if (_uiState.value.pipeline.isRunning) {
            showMessage("Detené la generación actual antes de crear otro manual.")
            return
        }
        val fresh = ManualProject(idea = initialIdea)
        _uiState.update {
            it.copy(
                activeManual = fresh,
                activeChapterIndex = 0,
                studioStep = StudioStep.IDEA,
                activeTab = AppTab.STUDIO,
                pipeline = PipelineState(),
                generatedPdfFile = null,
                pdfPreviewBitmaps = emptyList(),
                previewPageIndex = 0,
            )
        }
    }

    fun openManual(manual: ManualProject) {
        if (_uiState.value.pipeline.isRunning) {
            showMessage("Hay una generación en curso.")
            return
        }
        val targetStep = when {
            manual.isFullyApproved -> StudioStep.LAYOUT
            manual.chapters.isNotEmpty() -> StudioStep.DRAFT
            else -> StudioStep.IDEA
        }
        _uiState.update {
            it.copy(
                activeManual = manual,
                activeChapterIndex = 0,
                studioStep = targetStep,
                activeTab = AppTab.STUDIO,
                pipeline = PipelineState(),
                generatedPdfFile = null,
                pdfPreviewBitmaps = emptyList(),
                previewPageIndex = 0,
            )
        }
    }

    fun duplicateManual(manual: ManualProject) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.duplicateManual(manual)
            val all = repository.loadManuals()
            _uiState.update { it.copy(manuals = all, snackbarMessage = "Manual duplicado.") }
        }
    }

    fun deleteManual(manual: ManualProject) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteManual(manual.id)
            val all = repository.loadManuals()
            _uiState.update { state ->
                val nextActive = if (state.activeManual.id == manual.id) {
                    all.firstOrNull() ?: ManualProject()
                } else state.activeManual
                state.copy(
                    manuals = all,
                    activeManual = nextActive,
                    snackbarMessage = "Manual eliminado.",
                )
            }
        }
    }

    private fun persistActive(updated: ManualProject) {
        val withTime = updated.copy(lastUpdatedAt = System.currentTimeMillis())
        _uiState.update { it.copy(activeManual = withTime) }
        repository.saveManual(withTime)
        _uiState.update { it.copy(manuals = repository.loadManuals()) }
    }

    fun updateManualIdea(idea: String) =
        _uiState.update { it.copy(activeManual = it.activeManual.copy(idea = idea)) }

    fun updateManualTitle(title: String) =
        persistActive(_uiState.value.activeManual.copy(title = title))

    fun updateManualAuthor(author: String) =
        persistActive(_uiState.value.activeManual.copy(author = author))

    fun updateManualAudience(audience: String) =
        persistActive(_uiState.value.activeManual.copy(audience = audience))

    fun updateManualLanguage(language: String) =
        persistActive(_uiState.value.activeManual.copy(language = language))

    fun updateManualTone(tone: ManualTone) =
        persistActive(_uiState.value.activeManual.copy(tone = tone))

    fun updateManualTargetPages(pages: Int) =
        persistActive(_uiState.value.activeManual.copy(targetPages = pages.coerceIn(5, 100)))

    fun updateManualUseLibrary(use: Boolean) {
        runCatching {
            persistActive(_uiState.value.activeManual.copy(useLibrary = use))
        }.onFailure {
            Log.e(TAG, "Failed to save library toggle", it)
            showMessage("No se pudo guardar el ajuste de Biblioteca. Intentá de nuevo.")
            return
        }
        refreshLibraryBooks()
    }

    fun updateLayoutOptions(transform: (LayoutOptions) -> LayoutOptions) {
        val updated = _uiState.value.activeManual.copy(
            layout = transform(_uiState.value.activeManual.layout),
        )
        persistActive(updated)
    }

    // ---- AUTONOMOUS PIPELINE: RESEARCH -> OUTLINE -> WRITE -> PROOFREAD ----

    fun startAutonomousManual() {
        val current = _uiState.value.activeManual
        if (current.idea.isBlank()) {
            showMessage("Escribí de qué trata tu manual para empezar.")
            return
        }
        if (_uiState.value.pipeline.isRunning) return
        val primaryAvailable = isFirebaseInitialized(getApplication())
        val secondaryConfig = _uiState.value.secondaryConfig
        if (!primaryAvailable && !secondaryConfig.isConfigured) {
            val msg = "Firebase no está incluido en este APK y no hay un motor secundario configurado. " +
                "Tocá 'Configurar motor secundario' para usar Groq, OpenRouter, Mistral u otro proveedor HTTPS."
            _uiState.update {
                it.copy(
                    pipeline = PipelineState(
                        isRunning = false,
                        phase = PipelinePhase.ERROR,
                        statusTitle = "Sin motor de IA disponible",
                        errorMessage = msg,
                    ),
                    snackbarMessage = msg,
                )
            }
            return
        }

        pipelineJob = viewModelScope.launch {
            try {
                // Stage 1: Research in internet + local library
                _uiState.update {
                    it.copy(
                        pipeline = PipelineState(
                            isRunning = true,
                            phase = PipelinePhase.RESEARCHING,
                            statusTitle = "Investigando en internet...",
                            statusDetail = "Buscando fuentes confiables y datos clave sobre el tema",
                            progress = 0.08f,
                        ),
                    )
                }

                val libFragments = if (current.useLibrary) {
                    withContext(Dispatchers.IO) {
                        val passages = libraryManager.passages()
                        Retrieval.search(current.idea, passages, limit = 5)
                            .joinToString("\n") { "[${it.book}] ${it.text}" }
                    }
                } else ""

                val onEngineUsed: (String) -> Unit = { engine ->
                    _uiState.update { it.copy(lastUsedEngine = engine) }
                }

                val research = aiEngine.researchTopic(
                    idea = current.idea,
                    audience = current.audience,
                    language = current.language,
                    libraryFragments = libFragments,
                    secondaryConfig = secondaryConfig,
                    isPrimaryAvailable = primaryAvailable,
                    onEngineUsed = onEngineUsed,
                )

                var working = current.copy(
                    researchSummary = research.report,
                    sources = (current.sources + research.sources).distinctBy { it.url },
                )
                withContext(Dispatchers.IO) { persistActive(working) }

                // Stage 2: Build structured editorial outline
                _uiState.update {
                    it.copy(
                        pipeline = PipelineState(
                            isRunning = true,
                            phase = PipelinePhase.OUTLINING,
                            statusTitle = "Diseñando índice editorial...",
                            statusDetail = if (research.sources.isNotEmpty()) {
                                "${research.sources.size} fuentes encontradas · organizando capítulos"
                            } else {
                                "Motor: ${it.lastUsedEngine} · organizando capítulos"
                            },
                            progress = 0.22f,
                        ),
                    )
                }

                val outline = aiEngine.buildOutline(
                    project = working,
                    researchReport = research.report,
                    secondaryConfig = secondaryConfig,
                    isPrimaryAvailable = primaryAvailable,
                    onEngineUsed = onEngineUsed,
                )
                working = working.copy(
                    title = working.title.ifBlank { outline.title },
                    subtitle = outline.subtitle,
                    chapters = outline.chapters,
                    approvedAt = null,
                )
                withContext(Dispatchers.IO) { persistActive(working) }

                val total = working.chapters.size
                // Stage 3: Draft every chapter autonomously with streaming preview
                for (i in 0 until total) {
                    val ch = working.chapters[i]
                    val baseProgress = 0.25f + (i.toFloat() / total) * 0.50f
                    _uiState.update {
                        it.copy(
                            activeChapterIndex = i,
                            pipeline = PipelineState(
                                isRunning = true,
                                phase = PipelinePhase.WRITING_CHAPTER,
                                statusTitle = "Redactando capítulo ${i + 1} de $total",
                                statusDetail = ch.title,
                                currentChapterIndex = i + 1,
                                totalChapters = total,
                                progress = baseProgress,
                                livePreview = "",
                            ),
                        )
                    }

                    val chFragments = if (working.useLibrary) {
                        withContext(Dispatchers.IO) {
                            val passages = libraryManager.passages()
                            Retrieval.search("${working.idea} ${ch.title}", passages, limit = 4)
                                .joinToString("\n") { "[${it.book}] ${it.text}" }
                        }
                    } else ""

                    val draftText = aiEngine.draftChapterStream(
                        project = working,
                        chapterIndex = i,
                        researchReport = research.report,
                        libraryFragments = chFragments,
                        secondaryConfig = secondaryConfig,
                        isPrimaryAvailable = primaryAvailable,
                        onEngineUsed = onEngineUsed,
                    ) { partial ->
                        _uiState.update { st ->
                            st.copy(pipeline = st.pipeline.copy(livePreview = partial))
                        }
                    }

                    val updatedChapters = working.chapters.toMutableList()
                    updatedChapters[i] = ch.copy(body = draftText, status = ChapterStatus.DRAFTED)
                    working = working.copy(chapters = updatedChapters)
                    withContext(Dispatchers.IO) { persistActive(working) }
                }

                // Stage 4: Automatic proofread pass on every chapter
                for (i in 0 until total) {
                    val ch = working.chapters[i]
                    if (ch.body.isBlank()) continue
                    val baseProgress = 0.76f + (i.toFloat() / total) * 0.22f
                    _uiState.update {
                        it.copy(
                            activeChapterIndex = i,
                            pipeline = PipelineState(
                                isRunning = true,
                                phase = PipelinePhase.EDITING_CHAPTER,
                                statusTitle = "Corrección editorial (${i + 1}/$total)",
                                statusDetail = "Revisando ortografía, claridad y consistencia en: ${ch.title}",
                                currentChapterIndex = i + 1,
                                totalChapters = total,
                                progress = baseProgress,
                                livePreview = "",
                            ),
                        )
                    }

                    val polished = aiEngine.enhanceChapter(
                        text = ch.body,
                        mode = EnhanceMode.CORREGIR,
                        language = working.language,
                        secondaryConfig = secondaryConfig,
                        isPrimaryAvailable = primaryAvailable,
                        onEngineUsed = onEngineUsed,
                    )
                    // Keep edited version only if length stays sensible (safety guard from original Autor.kt)
                    if (polished.length in (ch.body.length * 7 / 10)..(ch.body.length * 13 / 10 + 120)) {
                        val updatedChapters = working.chapters.toMutableList()
                        updatedChapters[i] = ch.copy(
                            previousBody = ch.body,
                            body = polished,
                            status = ChapterStatus.EDITED,
                        )
                        working = working.copy(chapters = updatedChapters)
                        withContext(Dispatchers.IO) { persistActive(working) }
                    }
                }

                _uiState.update {
                    it.copy(
                        activeChapterIndex = 0,
                        studioStep = StudioStep.DRAFT,
                        pipeline = PipelineState(
                            isRunning = false,
                            phase = PipelinePhase.READY_FOR_APPROVAL,
                            statusTitle = "Borrador listo para tu aprobación",
                            statusDetail = "${working.chapters.size} capítulos redactados · ${working.totalWords} palabras · ${working.sources.size} fuentes",
                            progress = 1f,
                        ),
                        snackbarMessage = "Borrador terminado. Revisalo y tocá 'Aprobar y maquetar'.",
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update {
                    it.copy(
                        pipeline = PipelineState(
                            isRunning = false,
                            phase = PipelinePhase.IDLE,
                            statusTitle = "Proceso detenido",
                            statusDetail = "Todo lo redactado hasta este punto quedó guardado.",
                        ),
                        snackbarMessage = "Proceso detenido. Lo ya escrito quedó guardado.",
                    )
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Autonomous manual pipeline failed", e)
                val msg = describeFirebaseError(e, "No se pudo completar la generación.")
                _uiState.update {
                    it.copy(
                        pipeline = PipelineState(
                            isRunning = false,
                            phase = PipelinePhase.ERROR,
                            statusTitle = "Se interrumpió el proceso",
                            errorMessage = msg,
                        ),
                        snackbarMessage = msg,
                    )
                }
            }
        }
    }

    fun stopPipeline() {
        pipelineJob?.cancel()
        pipelineJob = null
    }

    // ---- DRAFT REVIEW & CHAPTER ACTIONS ----

    fun selectChapter(index: Int) {
        val size = _uiState.value.activeManual.chapters.size
        if (index in 0 until size) {
            _uiState.update { it.copy(activeChapterIndex = index) }
        }
    }

    fun updateChapterContent(index: Int, title: String, body: String) {
        val manual = _uiState.value.activeManual
        if (index !in manual.chapters.indices) return
        val list = manual.chapters.toMutableList()
        val existing = list[index]
        list[index] = existing.copy(
            title = title,
            body = body,
            status = if (body.isBlank()) ChapterStatus.EMPTY else existing.status.let {
                if (it == ChapterStatus.EMPTY) ChapterStatus.DRAFTED else it
            },
        )
        persistActive(manual.copy(chapters = list, approvedAt = null))
    }

    fun addEmptyChapter() {
        val manual = _uiState.value.activeManual
        val next = manual.chapters + ManualChapter(
            title = "Nuevo capítulo ${manual.chapters.size + 1}",
            status = ChapterStatus.EMPTY,
        )
        persistActive(manual.copy(chapters = next, approvedAt = null))
        _uiState.update { it.copy(activeChapterIndex = next.lastIndex) }
    }

    fun deleteChapter(index: Int) {
        val manual = _uiState.value.activeManual
        if (manual.chapters.size <= 1 || index !in manual.chapters.indices) return
        val list = manual.chapters.toMutableList().apply { removeAt(index) }
        val nextIdx = index.coerceAtMost(list.lastIndex)
        persistActive(manual.copy(chapters = list, approvedAt = null))
        _uiState.update { it.copy(activeChapterIndex = nextIdx) }
    }

    fun toggleChapterApproved(index: Int) {
        val manual = _uiState.value.activeManual
        if (index !in manual.chapters.indices) return
        val list = manual.chapters.toMutableList()
        val ch = list[index]
        val nextStatus = when {
            ch.status == ChapterStatus.APPROVED -> ChapterStatus.EDITED
            ch.body.isNotBlank() -> ChapterStatus.APPROVED
            else -> ChapterStatus.EMPTY
        }
        list[index] = ch.copy(status = nextStatus)
        persistActive(manual.copy(chapters = list))
    }

    fun undoChapterEdit(index: Int) {
        val manual = _uiState.value.activeManual
        if (index !in manual.chapters.indices) return
        val ch = manual.chapters[index]
        val prev = ch.previousBody ?: return
        val list = manual.chapters.toMutableList()
        list[index] = ch.copy(body = prev, previousBody = null, status = ChapterStatus.DRAFTED)
        persistActive(manual.copy(chapters = list))
        showMessage("Se restauró la versión anterior del capítulo.")
    }

    fun enhanceChapter(index: Int, mode: EnhanceMode) {
        val manual = _uiState.value.activeManual
        if (index !in manual.chapters.indices) return
        val ch = manual.chapters[index]
        if (ch.body.isBlank()) {
            showMessage("Este capítulo todavía está vacío.")
            return
        }
        val primaryAvailable = isFirebaseInitialized(getApplication())
        val secondaryConfig = _uiState.value.secondaryConfig
        if (!primaryAvailable && !secondaryConfig.isConfigured) {
            showMessage("No hay un motor de IA disponible. Configurá un motor secundario en la cabecera.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(chapterBusyId = ch.id) }
            try {
                val improved = aiEngine.enhanceChapter(
                    text = ch.body,
                    mode = mode,
                    language = manual.language,
                    secondaryConfig = secondaryConfig,
                    isPrimaryAvailable = primaryAvailable,
                    onEngineUsed = { engine -> _uiState.update { it.copy(lastUsedEngine = engine) } },
                )
                val list = manual.chapters.toMutableList()
                list[index] = ch.copy(
                    previousBody = ch.body,
                    body = improved,
                    status = ChapterStatus.EDITED,
                )
                withContext(Dispatchers.IO) { persistActive(manual.copy(chapters = list)) }
                showMessage("Capítulo actualizado (${mode.label}).")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chapter enhance failed", e)
                showMessage("Error al mejorar capítulo: ${describeFirebaseError(e, "No se pudo conectar con el motor de IA.")}")
            } finally {
                _uiState.update { it.copy(chapterBusyId = null) }
            }
        }
    }

    fun regenerateChapter(index: Int) {
        val manual = _uiState.value.activeManual
        if (index !in manual.chapters.indices) return
        val ch = manual.chapters[index]
        val primaryAvailable = isFirebaseInitialized(getApplication())
        val secondaryConfig = _uiState.value.secondaryConfig
        if (!primaryAvailable && !secondaryConfig.isConfigured) {
            showMessage("No hay un motor de IA disponible. Configurá un motor secundario en la cabecera.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(chapterBusyId = ch.id) }
            try {
                val libFragments = if (manual.useLibrary) {
                    withContext(Dispatchers.IO) {
                        Retrieval.search("${manual.idea} ${ch.title}", libraryManager.passages(), 4)
                            .joinToString("\n") { "[${it.book}] ${it.text}" }
                    }
                } else ""
                val text = aiEngine.draftChapterStream(
                    project = manual,
                    chapterIndex = index,
                    researchReport = manual.researchSummary,
                    libraryFragments = libFragments,
                    secondaryConfig = secondaryConfig,
                    isPrimaryAvailable = primaryAvailable,
                    onEngineUsed = { engine -> _uiState.update { it.copy(lastUsedEngine = engine) } },
                ) {}
                val list = manual.chapters.toMutableList()
                list[index] = ch.copy(
                    previousBody = ch.body.takeIf { it.isNotBlank() },
                    body = text,
                    status = ChapterStatus.DRAFTED,
                )
                withContext(Dispatchers.IO) { persistActive(manual.copy(chapters = list)) }
                showMessage("Capítulo regenerado.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chapter regeneration failed", e)
                showMessage("No se pudo regenerar: ${describeFirebaseError(e, "No se pudo conectar con el motor de IA.")}")
            } finally {
                _uiState.update { it.copy(chapterBusyId = null) }
            }
        }
    }

    fun addSource(title: String, url: String) {
        val cleanUrl = url.trim()
        if (title.isBlank() || !(cleanUrl.startsWith("https://") || cleanUrl.startsWith("http://"))) {
            showMessage("Ingresá un nombre y una URL válida (http:// o https://).")
            return
        }
        val manual = _uiState.value.activeManual
        val updated = manual.copy(
            sources = manual.sources + ManualSource(title = title.trim(), url = cleanUrl, consulted = false),
        )
        persistActive(updated)
        showMessage("Fuente agregada.")
    }

    fun markSourceConsulted(sourceId: String) {
        val manual = _uiState.value.activeManual
        val updated = manual.copy(
            sources = manual.sources.map {
                if (it.id == sourceId) it.copy(consulted = true) else it
            },
        )
        persistActive(updated)
    }

    fun removeSource(sourceId: String) {
        val manual = _uiState.value.activeManual
        persistActive(manual.copy(sources = manual.sources.filterNot { it.id == sourceId }))
    }

    // ---- APPROVAL & AUTOMATIC TYPESETTING ----

    fun approveAllAndTypeset() {
        val manual = _uiState.value.activeManual
        if (manual.chapters.none { it.body.isNotBlank() }) {
            showMessage("Primero generá o escribí contenido en el manual.")
            return
        }
        val approved = manual.copy(
            approvedAt = System.currentTimeMillis(),
            chapters = manual.chapters.map { ch ->
                if (ch.body.isNotBlank()) ch.copy(status = ChapterStatus.APPROVED) else ch
            },
        )
        persistActive(approved)
        _uiState.update { it.copy(studioStep = StudioStep.LAYOUT) }
        generatePdfPreview(approved)
    }

    fun generatePdfPreview(target: ManualProject = _uiState.value.activeManual) {
        if (target.chapters.none { it.body.isNotBlank() }) {
            showMessage("No hay capítulos con texto para maquetar.")
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    pipeline = PipelineState(
                        isRunning = true,
                        phase = PipelinePhase.TYPESETTING,
                        statusTitle = "Maquetando PDF automáticamente...",
                        statusDetail = "Calculando índice real, portada, estilos y numeración",
                        progress = 0.6f,
                    ),
                )
            }
            try {
                val (result, bitmaps) = withContext(Dispatchers.IO) {
                    val typeset = PdfTypesetter.generate(getApplication(), target)
                    val rendered = PdfTypesetter.renderPreviewPages(typeset.file)
                    typeset to rendered
                }
                _uiState.update {
                    it.copy(
                        generatedPdfFile = result.file,
                        generatedPdfPages = result.pageCount,
                        pdfPreviewBitmaps = bitmaps,
                        previewPageIndex = 0,
                        pipeline = PipelineState(
                            isRunning = false,
                            phase = PipelinePhase.COMPLETED,
                            statusTitle = "PDF maquetado (${result.pageCount} páginas)",
                            statusDetail = "Listo para revisar, guardar o compartir.",
                            progress = 1f,
                        ),
                        snackbarMessage = "Manual maquetado: ${result.pageCount} páginas listas.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "PDF typesetting failed", e)
                val msg = e.localizedMessage ?: "Error al generar PDF."
                _uiState.update {
                    it.copy(
                        pipeline = PipelineState(
                            isRunning = false,
                            phase = PipelinePhase.ERROR,
                            statusTitle = "No se pudo maquetar",
                            errorMessage = msg,
                        ),
                        snackbarMessage = msg,
                    )
                }
            }
        }
    }

    fun setPreviewPage(index: Int) {
        val max = (_uiState.value.pdfPreviewBitmaps.size - 1).coerceAtLeast(0)
        _uiState.update { it.copy(previewPageIndex = index.coerceIn(0, max)) }
    }

    fun savePdfToUri(destination: Uri) {
        val source = _uiState.value.generatedPdfFile ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolver = getApplication<Application>().contentResolver
                resolver.openOutputStream(destination)?.use { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                } ?: error("No se pudo escribir en el destino elegido.")
                showMessage("PDF guardado correctamente.")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save PDF", e)
                showMessage("No se pudo guardar el PDF en esa ubicación. Probá elegir otra carpeta.")
            }
        }
    }

    // ---- LIBRARY MANAGEMENT ----

    fun importBooks(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(libraryBusy = true) }
            val report = withContext(Dispatchers.IO) {
                val notes = mutableListOf<String>()
                uris.forEach { uri ->
                    runCatching { libraryManager.add(uri) }
                        .onSuccess { notes.add("Agregado: $it") }
                        .onFailure {
                            Log.e(TAG, "Failed to import book", it)
                            val friendly = when {
                                it is IllegalStateException && !it.message.isNullOrBlank() -> it.message!!
                                else -> "No se pudo leer este archivo. Probá con PDF, EPUB, Word (.docx), ODT o TXT."
                            }
                            notes.add(friendly)
                        }
                }
                notes.joinToString(" · ")
            }
            val updatedInfos = withContext(Dispatchers.IO) { libraryManager.bookInfos() }
            _uiState.update {
                it.copy(
                    libraryBooks = updatedInfos,
                    libraryBusy = false,
                    snackbarMessage = report,
                )
            }
            if (_uiState.value.librarySearchQuery.isNotBlank()) {
                updateLibrarySearch(_uiState.value.librarySearchQuery)
            }
        }
    }

    fun removeBook(bookId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            libraryManager.removeById(bookId)
            val updatedInfos = libraryManager.bookInfos()
            _uiState.update {
                it.copy(
                    libraryBooks = updatedInfos,
                    snackbarMessage = "Manual de referencia eliminado.",
                )
            }
        }
    }

    fun toggleUseLibraryInChat() {
        val next = !_uiState.value.useLibraryInChat
        repository.setUseLibraryEnabled(next)
        _uiState.update { it.copy(useLibraryInChat = next) }
    }

    fun updateLibrarySearch(query: String) {
        _uiState.update { it.copy(librarySearchQuery = query) }
        if (query.trim().length < 3) {
            _uiState.update { it.copy(librarySearchResults = emptyList()) }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val found = Retrieval.search(query, libraryManager.passages(), limit = 5)
            _uiState.update { it.copy(librarySearchResults = found) }
        }
    }

    // ---- JARVIS CHAT & VOICE ----

    fun toggleTts() {
        val next = !_uiState.value.ttsEnabled
        repository.setTtsEnabled(next)
        if (!next) voice.stopAll()
        _uiState.update { it.copy(ttsEnabled = next) }
    }

    fun sendChatMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _uiState.value.chatBusy) return
        val primaryAvailable = isFirebaseInitialized(getApplication())
        val secondaryConfig = _uiState.value.secondaryConfig
        if (!primaryAvailable && !secondaryConfig.isConfigured) {
            showMessage("No hay un motor de IA disponible. Tocá el ícono de ajustes para configurar un motor secundario.")
            openAiEngineDialog()
            return
        }
        val historySnapshot = _uiState.value.chatMessages
        val userMsg = ChatMessage(isJarvis = false, text = prompt)
        val placeholderId = "streaming_${System.currentTimeMillis()}"
        val placeholder = ChatMessage(id = placeholderId, isJarvis = true, text = "...")

        _uiState.update {
            it.copy(
                chatMessages = it.chatMessages + userMsg + placeholder,
                chatBusy = true,
                chatStatus = "INVESTIGANDO Y RAZONANDO...",
            )
        }

        chatJob = viewModelScope.launch {
            var usedEngine = _uiState.value.lastUsedEngine
            try {
                val (libText, consultedBooks) = if (_uiState.value.useLibraryInChat) {
                    withContext(Dispatchers.IO) {
                        val found = Retrieval.search(prompt, libraryManager.passages(), limit = 4)
                        val text = found.joinToString("\n") { "[${it.book}] ${it.text}" }
                        val books = found.map { it.book }.distinct()
                        text to books
                    }
                } else "" to emptyList()

                val reply = aiEngine.streamChat(
                    history = historySnapshot,
                    prompt = prompt,
                    libraryFragments = libText,
                    secondaryConfig = secondaryConfig,
                    isPrimaryAvailable = primaryAvailable,
                    onEngineUsed = { engine ->
                        usedEngine = engine
                        _uiState.update {
                            it.copy(
                                lastUsedEngine = engine,
                                chatStatus = "RESPONDIENDO VÍA ${engine.uppercase()}...",
                            )
                        }
                    },
                ) { partial ->
                    _uiState.update { state ->
                        state.copy(
                            chatMessages = state.chatMessages.map { m ->
                                if (m.id == placeholderId) m.copy(text = partial, consultedBooks = consultedBooks) else m
                            },
                        )
                    }
                }

                val finalReply = reply.ifBlank { "No recibí texto en la respuesta. Probá de nuevo." }
                _uiState.update { state ->
                    val updated = state.chatMessages.map { m ->
                        if (m.id == placeholderId) m.copy(text = finalReply, consultedBooks = consultedBooks) else m
                    }
                    repository.saveChatHistory(updated)
                    state.copy(
                        chatMessages = updated,
                        chatBusy = false,
                        chatStatus = "ACTIVO · ${usedEngine.uppercase()}",
                    )
                }
                if (_uiState.value.ttsEnabled) voice.speak(finalReply)
            } catch (e: CancellationException) {
                _uiState.update { state ->
                    val updated = state.chatMessages.filterNot { it.id == placeholderId && it.text == "..." }
                    state.copy(
                        chatMessages = updated,
                        chatBusy = false,
                        chatStatus = "RESPUESTA DETENIDA",
                    )
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat error", e)
                val errMsg = describeFirebaseError(e, "No pude conectar con el motor de IA.")
                _uiState.update { state ->
                    val updated = state.chatMessages.map { m ->
                        if (m.id == placeholderId) m.copy(text = "Error: $errMsg") else m
                    }
                    state.copy(
                        chatMessages = updated,
                        chatBusy = false,
                        chatStatus = "ERROR DE CONEXIÓN",
                    )
                }
            }
        }
    }

    fun startVoiceListening() {
        voice.stopAll()
        _uiState.update { it.copy(isListening = true, chatStatus = "ESCUCHANDO...") }
        voice.startListening(
            onStatus = { status -> _uiState.update { it.copy(chatStatus = status.uppercase()) } },
            onResult = { spoken ->
                _uiState.update { it.copy(isListening = false, chatStatus = "ENVIANDO...") }
                sendChatMessage(spoken)
            },
            onError = { err ->
                _uiState.update {
                    it.copy(
                        isListening = false,
                        chatStatus = "VOZ DETENIDA",
                        snackbarMessage = err,
                    )
                }
            },
        )
    }

    fun stopVoiceAndChat() {
        voice.stopAll()
        chatJob?.cancel()
        chatJob = null
        _uiState.update {
            it.copy(
                isListening = false,
                chatBusy = false,
                chatStatus = "DETENIDO",
            )
        }
    }

    fun clearChat() {
        stopVoiceAndChat()
        val welcome = listOf(
            ChatMessage(
                isJarvis = true,
                text = "Conversación reiniciada. ¿Qué manual o consulta preparamos ahora?",
            ),
        )
        repository.saveChatHistory(welcome)
        _uiState.update { it.copy(chatMessages = welcome, chatStatus = "MENTE MAESTRA EN LÍNEA") }
    }

    override fun onCleared() {
        pipelineJob?.cancel()
        chatJob?.cancel()
        voice.release()
        super.onCleared()
    }
}
