package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AiSkill
import com.example.core.AiSkillsStore
import com.example.core.AppTab
import com.example.core.ChapterImageEngine
import com.example.core.ChapterImageStyle
import com.example.core.ChapterStatus
import com.example.core.ChatMessage
import com.example.core.ChatToEditorMode
import com.example.core.CloudVoiceKeys
import com.example.core.CustomVoiceConfig
import com.example.core.CustomVoiceStore
import com.example.core.EnhanceMode
import com.example.core.IncomingMessageHub
import com.example.core.InternetResearchClient
import com.example.core.JarvisAiEngine
import com.example.core.LayoutOptions
import com.example.core.LibraryBookInfo
import com.example.core.LibraryManager
import com.example.core.MAX_SKILL_CHARS
import com.example.core.ManualChapter
import com.example.core.ManualExporter
import com.example.core.ManualProject
import com.example.core.ManualRepository
import com.example.core.ManualSource
import com.example.core.ManualTone
import com.example.core.PdfTypesetter
import com.example.core.PhoneAssistantExecutor
import com.example.core.PipelinePhase
import com.example.core.PipelineState
import com.example.core.Retrieval
import com.example.core.SecondaryAiClient
import com.example.core.SecondaryAiConfig
import com.example.core.SecondaryAiStore
import com.example.core.SecondaryProvider
import com.example.core.SkillScope
import com.example.core.StudioStep
import com.example.core.VoiceCommand
import com.example.core.VoiceCommandParser
import com.example.core.VoiceController
import com.example.core.describeAiError
import com.example.core.parseEditorTransferDirective
import com.example.core.parseMarkdownSkill
import com.example.core.suggestChapterTitleFromText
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
    val chapterImageBusyId: String? = null,
    val batchImagesBusy: Boolean = false,
    val selectedImageStyle: ChapterImageStyle = ChapterImageStyle.EDITORIAL,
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
    val alexaModeEnabled: Boolean = false,
    val voiceRms: Float = 0f,
    val voicePartialText: String = "",
    val voiceOverlayVisible: Boolean = false,
    val voiceLastCommand: String? = null,
    val voiceLastReply: String? = null,
    val voiceNeedsLangPackHelp: Boolean = false,
    val voiceNeedsNotificationHelp: Boolean = false,
    val showVoiceHelp: Boolean = false,
    val generatedPdfFile: File? = null,
    val generatedPdfPages: Int = 0,
    val pdfPreviewBitmaps: List<Bitmap> = emptyList(),
    val previewPageIndex: Int = 0,
    val snackbarMessage: String? = null,
    val secondaryConfig: SecondaryAiConfig = SecondaryAiConfig(),
    val savedKeysByFamily: Map<String, String> = emptyMap(),
    val skills: List<AiSkill> = emptyList(),
    val showAiEngineDialog: Boolean = false,
    val testingSecondary: Boolean = false,
    val secondaryTestStatus: String? = null,
    val secondaryTestSuccess: Boolean? = null,
    val lastUsedEngine: String = "Groq",
    val customVoiceConfig: CustomVoiceConfig = CustomVoiceConfig(),
    val testingCustomVoice: Boolean = false,
    val customVoiceTestStatus: String? = null,
    val customVoiceTestSuccess: Boolean? = null,
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ManualRepository(application)
    private val libraryManager = LibraryManager(application)
    private val secondaryStore = SecondaryAiStore(application)
    private val customVoiceStore = CustomVoiceStore(application)
    private val skillsStore = AiSkillsStore(application)
    private val secondaryClient = SecondaryAiClient()
    private val aiEngine = JarvisAiEngine(secondaryClient)
    private val imageEngine = ChapterImageEngine(application, secondaryClient)
    private val internetClient = InternetResearchClient(application)
    private val voice = VoiceController(application)

    private var pipelineJob: Job? = null
    private var chatJob: Job? = null

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    init {
        val loadedManuals = repository.loadManuals()
        val initialManual = loadedManuals.firstOrNull() ?: ManualProject()
        val loadedConfig = secondaryStore.load()
        val loadedKeys = secondaryStore.loadKeysByFamily()
        val loadedSkills = skillsStore.load()
        val loadedVoiceConfig = customVoiceStore.load()
        secondaryClient.attachKeyStore(secondaryStore)
        voice.attachCloudKeysProvider {
            val keys = secondaryStore.loadKeysByFamily()
            val current = _uiState.value.secondaryConfig
            val geminiModel = if (current.provider.family == "GEMINI" && current.model.isNotBlank()) {
                current.model
            } else {
                SecondaryProvider.GEMINI_FLASH.defaultModel
            }
            CloudVoiceKeys(
                groqKey = keys["GROQ"].orEmpty(),
                geminiKey = keys["GEMINI"].orEmpty(),
                geminiModel = geminiModel,
            )
        }
        voice.attachCustomVoiceProvider { _uiState.value.customVoiceConfig }
        val loadedChat = repository.loadChatHistory().ifEmpty {
            listOf(
                ChatMessage(
                    isJarvis = true,
                    text = "Bienvenido. Soy JARVIS 4.0. Podés usar Groq Gratis (sin tarjeta) o tu clave de Gemini para redactar manuales sin límite de palabras, retomar donde quedaron y maquetar el PDF automáticamente. ¿Qué manual creamos hoy?",
                ),
            )
        }
        _uiState.value = AppUiState(
            manuals = loadedManuals,
            activeManual = initialManual,
            libraryBooks = libraryManager.bookInfos(),
            useLibraryInChat = repository.isUseLibraryEnabled(),
            ttsEnabled = repository.isTtsEnabled(),
            chatMessages = loadedChat,
            chatStatus = if (loadedConfig.isConfigured) {
                "ACTIVO · ${loadedConfig.provider.shortLabel.uppercase()}"
            } else {
                "CONFIGURÁ TU CLAVE DE IA"
            },
            secondaryConfig = loadedConfig,
            savedKeysByFamily = loadedKeys,
            skills = loadedSkills,
            lastUsedEngine = loadedConfig.provider.label,
            customVoiceConfig = loadedVoiceConfig,
        )
    }

    fun openAiEngineDialog() {
        _uiState.update {
            it.copy(
                showAiEngineDialog = true,
                secondaryTestStatus = null,
                secondaryTestSuccess = null,
                customVoiceTestStatus = null,
                customVoiceTestSuccess = null,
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
                testingCustomVoice = false,
                customVoiceTestStatus = null,
                customVoiceTestSuccess = null,
            )
        }
    }

    fun saveCustomVoiceConfig(config: CustomVoiceConfig) {
        val clean = config.copy(
            endpoint = config.cleanEndpoint,
            apiKey = config.cleanApiKey,
            voiceId = config.voiceId.trim(),
            model = config.model.trim(),
            speed = config.speed.coerceIn(0.7f, 1.4f),
        )
        customVoiceStore.save(clean)
        val msg = when {
            clean.enabled && clean.isConfigured ->
                "Voz personalizada (${clean.provider.shortLabel}) guardada."
            clean.enabled ->
                "Configuración guardada. Completa la URL HTTPS para activarla."
            else -> "Usando la voz integrada del teléfono."
        }
        _uiState.update {
            it.copy(
                customVoiceConfig = clean,
                showAiEngineDialog = false,
                testingCustomVoice = false,
                customVoiceTestStatus = null,
                customVoiceTestSuccess = null,
                snackbarMessage = msg,
            )
        }
    }

    fun clearCustomVoiceConfig() {
        customVoiceStore.clear()
        _uiState.update {
            it.copy(
                customVoiceConfig = CustomVoiceConfig(),
                testingCustomVoice = false,
                customVoiceTestStatus = "Voz personalizada restablecida. Usando voz del teléfono.",
                customVoiceTestSuccess = null,
            )
        }
    }

    fun testCustomVoiceConfig(config: CustomVoiceConfig) {
        if (_uiState.value.testingCustomVoice) return
        _uiState.update {
            it.copy(
                testingCustomVoice = true,
                customVoiceTestStatus = "Generando muestra con ${config.provider.shortLabel}...",
                customVoiceTestSuccess = null,
            )
        }
        viewModelScope.launch {
            val result = voice.synthesizeCustomSample(
                config = config,
                text = "Hola, soy JARVIS. Mi voz personalizada está conectada y lista.",
            )
            val file = result.getOrNull()
            if (file != null) {
                voice.playAudioFile(file)
                _uiState.update {
                    it.copy(
                        testingCustomVoice = false,
                        customVoiceTestStatus = "Reproduciendo muestra desde ${config.provider.shortLabel}.",
                        customVoiceTestSuccess = true,
                    )
                }
            } else {
                val err = result.exceptionOrNull()?.message ?: "No se pudo conectar con el servidor de voz."
                _uiState.update {
                    it.copy(
                        testingCustomVoice = false,
                        customVoiceTestStatus = err,
                        customVoiceTestSuccess = false,
                    )
                }
            }
        }
    }

    fun saveSecondaryConfig(config: SecondaryAiConfig) {
        val normalized = config.copy(
            endpoint = config.endpoint.trim(),
            model = config.model.trim(),
            apiKey = config.apiKey.trim(),
            autoFallback = false,
            preferSecondary = config.isConfigured,
        )
        secondaryStore.save(normalized)
        val refreshedKeys = secondaryStore.loadKeysByFamily()
        val statusMsg = if (normalized.isConfigured) {
            "${normalized.provider.shortLabel} configurado (${normalized.model})."
        } else {
            "Configuración guardada. Falta la clave API de ${normalized.provider.shortLabel}."
        }
        _uiState.update {
            it.copy(
                secondaryConfig = normalized,
                savedKeysByFamily = refreshedKeys,
                lastUsedEngine = normalized.provider.label,
                chatStatus = if (normalized.isConfigured) {
                    "ACTIVO · ${normalized.provider.shortLabel.uppercase()}"
                } else {
                    "CONFIGURÁ TU CLAVE DE IA"
                },
                showAiEngineDialog = false,
                testingSecondary = false,
                secondaryTestStatus = null,
                secondaryTestSuccess = null,
                snackbarMessage = statusMsg,
            )
        }
    }

    fun clearSecondaryKey(family: String = _uiState.value.secondaryConfig.provider.family) {
        secondaryStore.clearKey(family)
        val cleared = secondaryStore.load()
        val refreshedKeys = secondaryStore.loadKeysByFamily()
        _uiState.update {
            it.copy(
                secondaryConfig = cleared,
                savedKeysByFamily = refreshedKeys,
                chatStatus = if (cleared.isConfigured) {
                    "ACTIVO · ${cleared.provider.shortLabel.uppercase()}"
                } else {
                    "CONFIGURÁ TU CLAVE DE IA"
                },
                secondaryTestStatus = "Clave de ${if (family == "GEMINI") "Gemini" else "Groq"} eliminada del dispositivo.",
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

    // ---- AI SKILLS ----

    private fun updateSkills(next: List<AiSkill>, notice: String? = null) {
        skillsStore.save(next)
        _uiState.update {
            it.copy(
                skills = next,
                snackbarMessage = notice ?: it.snackbarMessage,
            )
        }
    }

    fun toggleSkill(skillId: String) {
        val next = _uiState.value.skills.map { skill ->
            if (skill.id == skillId) skill.copy(enabled = !skill.enabled) else skill
        }
        updateSkills(next)
    }

    fun addCustomSkill(name: String, instructions: String, scope: SkillScope) {
        val cleanName = name.trim()
        val cleanInst = instructions.trim().take(MAX_SKILL_CHARS)
        if (cleanName.isBlank() || cleanInst.isBlank()) {
            showMessage("Escribí un nombre y las instrucciones de la habilidad.")
            return
        }
        val created = AiSkill(
            name = cleanName,
            description = if (scope == SkillScope.CHAT_ONLY) "Solo chat" else "Chat y manuales",
            instructions = cleanInst,
            scope = scope,
            isBuiltIn = false,
            enabled = true,
        )
        updateSkills(_uiState.value.skills + created, notice = "Habilidad \"$cleanName\" agregada.")
    }

    fun updateCustomSkill(skillId: String, name: String, instructions: String, scope: SkillScope) {
        val cleanName = name.trim()
        val cleanInst = instructions.trim().take(MAX_SKILL_CHARS)
        if (cleanName.isBlank() || cleanInst.isBlank()) {
            showMessage("Escribí un nombre y las instrucciones de la habilidad.")
            return
        }
        val next = _uiState.value.skills.map { skill ->
            if (skill.id == skillId && !skill.isBuiltIn) {
                skill.copy(
                    name = cleanName,
                    description = if (scope == SkillScope.CHAT_ONLY) "Solo chat" else "Chat y manuales",
                    instructions = cleanInst,
                    scope = scope,
                )
            } else {
                skill
            }
        }
        updateSkills(next, notice = "Habilidad \"$cleanName\" actualizada.")
    }

    fun deleteCustomSkill(skillId: String) {
        val next = _uiState.value.skills.filterNot { !it.isBuiltIn && it.id == skillId }
        updateSkills(next, notice = "Habilidad eliminada.")
    }

    fun importSkillsFromMarkdown(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val (parsedList, errors) = withContext(Dispatchers.IO) {
                val resolver = getApplication<Application>().contentResolver
                val imported = mutableListOf<AiSkill>()
                val errorNotes = mutableListOf<String>()

                uris.forEach { uri ->
                    runCatching {
                        val fileName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { cursor ->
                                if (cursor.moveToFirst()) {
                                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                    if (idx >= 0) cursor.getString(idx) else null
                                } else null
                            }
                            ?: uri.lastPathSegment
                            ?: "habilidad.md"

                        val bytes = resolver.openInputStream(uri)?.use { stream ->
                            val buffer = java.io.ByteArrayOutputStream()
                            val chunk = ByteArray(4096)
                            var total = 0
                            while (true) {
                                val read = stream.read(chunk)
                                if (read <= 0) break
                                total += read
                                if (total > 512 * 1024) {
                                    error("El archivo \"$fileName\" supera 512 KB.")
                                }
                                buffer.write(chunk, 0, read)
                            }
                            buffer.toByteArray()
                        } ?: error("No se pudo abrir \"$fileName\".")

                        // Reject obvious binary files (NUL bytes)
                        if (bytes.any { it == 0.toByte() }) {
                            error("\"$fileName\" no es un archivo Markdown válido.")
                        }
                        val text = bytes.toString(Charsets.UTF_8)
                        parseMarkdownSkill(text, fileName)
                            ?: error("\"$fileName\" está vacío o no tiene instrucciones.")
                    }.onSuccess { skill ->
                        imported.add(skill)
                    }.onFailure { err ->
                        Log.w(TAG, "Skill import failed", err)
                        errorNotes.add(err.message ?: "Error al leer el archivo.")
                    }
                }
                imported to errorNotes
            }

            if (parsedList.isEmpty()) {
                showMessage(errors.firstOrNull() ?: "No se pudo importar ninguna habilidad .md.")
                return@launch
            }

            // Merge: if a custom skill with the same name exists, update it in place
            val current = _uiState.value.skills.toMutableList()
            var addedCount = 0
            var updatedCount = 0
            parsedList.forEach { incoming ->
                val existingIdx = current.indexOfFirst {
                    !it.isBuiltIn && it.name.equals(incoming.name, ignoreCase = true)
                }
                if (existingIdx >= 0) {
                    current[existingIdx] = incoming.copy(id = current[existingIdx].id, enabled = true)
                    updatedCount++
                } else {
                    current.add(incoming)
                    addedCount++
                }
            }
            val notice = buildString {
                if (parsedList.size == 1) {
                    val verb = if (updatedCount > 0) "actualizada" else "cargada"
                    append("Habilidad \"${parsedList.first().name}\" $verb desde .md.")
                } else {
                    val parts = buildList {
                        if (addedCount > 0) add("$addedCount nueva(s)")
                        if (updatedCount > 0) add("$updatedCount actualizada(s)")
                    }
                    append("Habilidades .md: ${parts.joinToString(", ")}.")
                }
                if (errors.isNotEmpty()) append(" (${errors.size} omitida(s))")
            }
            updateSkills(current, notice = notice)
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
        persistActive(_uiState.value.activeManual.copy(targetPages = pages.coerceAtLeast(0)))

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
        if (current.idea.isBlank() && current.chapters.isEmpty()) {
            showMessage("Escribí de qué trata tu manual para empezar.")
            return
        }
        if (_uiState.value.pipeline.isRunning) return
        val aiConfig = _uiState.value.secondaryConfig
        val activeSkills = _uiState.value.skills
        if (!aiConfig.isConfigured) {
            val msg = "Configurá tu clave gratis de Groq o Gemini para generar o retomar este manual."
            _uiState.update {
                it.copy(
                    pipeline = PipelineState(
                        isRunning = false,
                        phase = PipelinePhase.ERROR,
                        statusTitle = "Motor de IA sin configurar",
                        errorMessage = msg,
                    ),
                    snackbarMessage = msg,
                )
            }
            return
        }

        pipelineJob = viewModelScope.launch {
            try {
                var working = current
                val isResuming = working.researchSummary.isNotBlank() || working.chapters.isNotEmpty()

                // Stage 1: Research (skip if already generated for this manual)
                if (working.researchSummary.isBlank()) {
                    _uiState.update {
                        it.copy(
                            pipeline = PipelineState(
                                isRunning = true,
                                phase = PipelinePhase.RESEARCHING,
                                statusTitle = "Preparando base de investigación...",
                                statusDetail = "Organizando principios, buenas prácticas y puntos clave",
                                progress = 0.08f,
                            ),
                        )
                    }

                    val libFragments = if (working.useLibrary) {
                        withContext(Dispatchers.IO) {
                            val passages = libraryManager.passages()
                            Retrieval.search(working.idea, passages, limit = 5)
                                .joinToString("\n") { "[${it.book}] ${it.text}" }
                        }
                    } else ""

                    val research = aiEngine.researchTopic(
                        idea = working.idea,
                        audience = working.audience,
                        language = working.language,
                        libraryFragments = libFragments,
                        config = aiConfig,
                        skills = activeSkills,
                    )

                    working = working.copy(
                        researchSummary = research.report,
                        sources = (working.sources + research.sources).distinctBy { it.url },
                    )
                    withContext(Dispatchers.IO) { persistActive(working) }
                }

                // Stage 2: Build structured editorial outline (skip if already generated)
                if (working.chapters.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            pipeline = PipelineState(
                                isRunning = true,
                                phase = PipelinePhase.OUTLINING,
                                statusTitle = if (isResuming) {
                                    "Retomando: diseñando índice editorial..."
                                } else {
                                    "Diseñando índice editorial..."
                                },
                                statusDetail = "Motor: ${aiConfig.provider.label} · organizando capítulos",
                                progress = 0.22f,
                            ),
                        )
                    }

                    val outline = aiEngine.buildOutline(
                        project = working,
                        researchReport = working.researchSummary,
                        config = aiConfig,
                        skills = activeSkills,
                    )
                    working = working.copy(
                        title = working.title.ifBlank { outline.title },
                        subtitle = outline.subtitle,
                        chapters = outline.chapters,
                        approvedAt = null,
                    )
                    withContext(Dispatchers.IO) { persistActive(working) }
                }

                val total = working.chapters.size
                // Stage 3: Draft ONLY empty chapters, remembering headings from already-written chapters
                for (i in 0 until total) {
                    val ch = working.chapters[i]
                    if (ch.body.isNotBlank()) continue

                    val baseProgress = 0.25f + (i.toFloat() / total) * 0.50f
                    _uiState.update {
                        it.copy(
                            activeChapterIndex = i,
                            pipeline = PipelineState(
                                isRunning = true,
                                phase = PipelinePhase.WRITING_CHAPTER,
                                statusTitle = if (isResuming) {
                                    "Retomando capítulo ${i + 1} de $total"
                                } else {
                                    "Redactando capítulo ${i + 1} de $total"
                                },
                                statusDetail = "${ch.title} · memoria de subtítulos activa",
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
                        researchReport = working.researchSummary,
                        libraryFragments = chFragments,
                        config = aiConfig,
                        skills = activeSkills,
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

                // Stage 4: Proofread ONLY chapters not yet EDITED or APPROVED
                for (i in 0 until total) {
                    val ch = working.chapters[i]
                    if (ch.body.isBlank() ||
                        ch.status == ChapterStatus.EDITED ||
                        ch.status == ChapterStatus.APPROVED
                    ) {
                        continue
                    }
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
                        config = aiConfig,
                        skills = activeSkills,
                    )
                    // Keep edited version as long as it didn't collapse to a tiny fragment (no upper word cap)
                    val updatedChapters = working.chapters.toMutableList()
                    if (polished.length >= ch.body.length * 6 / 10) {
                        updatedChapters[i] = ch.copy(
                            previousBody = ch.body,
                            body = polished,
                            status = ChapterStatus.EDITED,
                        )
                    } else {
                        updatedChapters[i] = ch.copy(status = ChapterStatus.EDITED)
                    }
                    working = working.copy(chapters = updatedChapters)
                    withContext(Dispatchers.IO) { persistActive(working) }
                }

                _uiState.update {
                    it.copy(
                        activeChapterIndex = 0,
                        studioStep = StudioStep.DRAFT,
                        pipeline = PipelineState(
                            isRunning = false,
                            phase = PipelinePhase.READY_FOR_APPROVAL,
                            statusTitle = "Borrador listo para tu aprobación",
                            statusDetail = "${working.chapters.size} capítulos redactados · ${working.totalWords} palabras",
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
                            statusDetail = "Todo lo redactado quedó guardado. Al volver a tocar el botón retomará desde aquí.",
                        ),
                        snackbarMessage = "Proceso detenido. Podés retomarlo cuando quieras.",
                    )
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Autonomous manual pipeline failed", e)
                val msg = describeAiError(e, "No se pudo completar la generación.")
                _uiState.update {
                    it.copy(
                        pipeline = PipelineState(
                            isRunning = false,
                            phase = PipelinePhase.ERROR,
                            statusTitle = "Se interrumpió el proceso (avance guardado)",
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

    fun moveChapter(index: Int, delta: Int) {
        val manual = _uiState.value.activeManual
        val target = index + delta
        if (index !in manual.chapters.indices || target !in manual.chapters.indices) return
        val list = manual.chapters.toMutableList()
        val moved = list.removeAt(index)
        list.add(target, moved)
        persistActive(manual.copy(chapters = list, approvedAt = null))
        _uiState.update {
            it.copy(
                activeChapterIndex = target,
                pdfPreviewBitmaps = emptyList(),
                generatedPdfPages = 0,
            )
        }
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
        val aiConfig = _uiState.value.secondaryConfig
        if (!aiConfig.isConfigured) {
            showMessage("Configurá tu clave gratis de Groq o Gemini en los ajustes de IA.")
            openAiEngineDialog()
            return
        }
        val activeSkills = _uiState.value.skills
        viewModelScope.launch {
            _uiState.update { it.copy(chapterBusyId = ch.id) }
            try {
                val improved = aiEngine.enhanceChapter(
                    text = ch.body,
                    mode = mode,
                    language = manual.language,
                    config = aiConfig,
                    skills = activeSkills,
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
                showMessage("Error al mejorar capítulo: ${describeAiError(e, "No se pudo conectar con ${aiConfig.provider.shortLabel}.")}")
            } finally {
                _uiState.update { it.copy(chapterBusyId = null) }
            }
        }
    }

    fun regenerateChapter(index: Int) {
        val manual = _uiState.value.activeManual
        if (index !in manual.chapters.indices) return
        val ch = manual.chapters[index]
        val aiConfig = _uiState.value.secondaryConfig
        if (!aiConfig.isConfigured) {
            showMessage("Configurá tu clave gratis de Groq o Gemini en los ajustes de IA.")
            openAiEngineDialog()
            return
        }
        val activeSkills = _uiState.value.skills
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
                    config = aiConfig,
                    skills = activeSkills,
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
                showMessage("No se pudo regenerar: ${describeAiError(e, "No se pudo conectar con ${aiConfig.provider.shortLabel}.")}")
            } finally {
                _uiState.update { it.copy(chapterBusyId = null) }
            }
        }
    }

    fun selectImageStyle(style: ChapterImageStyle) {
        _uiState.update { it.copy(selectedImageStyle = style) }
    }

    fun generateChapterImage(index: Int) {
        val state = _uiState.value
        val manual = state.activeManual
        if (index !in manual.chapters.indices || state.chapterImageBusyId != null || state.batchImagesBusy) return
        val ch = manual.chapters[index]
        val style = state.selectedImageStyle
        val aiConfig = state.secondaryConfig.takeIf { it.isConfigured }
        viewModelScope.launch {
            _uiState.update { it.copy(chapterImageBusyId = ch.id) }
            try {
                val path = imageEngine.generateChapterImage(manual, ch, style, aiConfig)
                val latest = _uiState.value.activeManual
                val list = latest.chapters.toMutableList()
                val targetIdx = list.indexOfFirst { it.id == ch.id }
                if (targetIdx >= 0) {
                    list[targetIdx] = list[targetIdx].copy(imagePath = path)
                    withContext(Dispatchers.IO) { persistActive(latest.copy(chapters = list)) }
                }
                showMessage("Imagen generada para «${ch.title.ifBlank { "Capítulo ${index + 1}" }}».")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chapter image generation failed", e)
                showMessage(e.localizedMessage ?: "No se pudo generar la imagen.")
            } finally {
                _uiState.update { it.copy(chapterImageBusyId = null) }
            }
        }
    }

    fun generateAllChapterImages() {
        val state = _uiState.value
        val manual = state.activeManual
        if (state.batchImagesBusy || state.chapterImageBusyId != null || manual.chapters.isEmpty()) return
        val pendingIds = manual.chapters.filter { !it.hasImage }.map { it.id }
        if (pendingIds.isEmpty()) {
            showMessage("Todos los capítulos ya tienen imagen.")
            return
        }
        val style = state.selectedImageStyle
        val aiConfig = state.secondaryConfig.takeIf { it.isConfigured }
        viewModelScope.launch {
            _uiState.update { it.copy(batchImagesBusy = true) }
            var okCount = 0
            try {
                for (chId in pendingIds) {
                    val currentManual = _uiState.value.activeManual
                    val idx = currentManual.chapters.indexOfFirst { it.id == chId }
                    if (idx < 0) continue
                    val ch = currentManual.chapters[idx]
                    _uiState.update { it.copy(chapterImageBusyId = ch.id) }
                    try {
                        val path = imageEngine.generateChapterImage(currentManual, ch, style, aiConfig)
                        val latest = _uiState.value.activeManual
                        val list = latest.chapters.toMutableList()
                        val targetIdx = list.indexOfFirst { it.id == ch.id }
                        if (targetIdx >= 0) {
                            list[targetIdx] = list[targetIdx].copy(imagePath = path)
                            withContext(Dispatchers.IO) { persistActive(latest.copy(chapters = list)) }
                        }
                        okCount++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Batch image failed for ${ch.title}: ${e.message}")
                    }
                }
                if (okCount == pendingIds.size) {
                    showMessage("¡Listo! Se generaron $okCount ilustraciones.")
                } else if (okCount > 0) {
                    showMessage("Se generaron $okCount de ${pendingIds.size} imágenes. Podés reintentar las faltantes.")
                } else {
                    showMessage("No se pudieron generar las imágenes. Revisá tu conexión.")
                }
            } finally {
                _uiState.update { it.copy(chapterImageBusyId = null, batchImagesBusy = false) }
            }
        }
    }

    fun removeChapterImage(index: Int) {
        val manual = _uiState.value.activeManual
        if (index !in manual.chapters.indices) return
        val ch = manual.chapters[index]
        imageEngine.deleteImage(ch.imagePath)
        val list = manual.chapters.toMutableList()
        list[index] = ch.copy(imagePath = null)
        persistActive(manual.copy(chapters = list))
        showMessage("Imagen eliminada del capítulo.")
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

    fun saveMarkdownToUri(destination: Uri) {
        val manual = _uiState.value.activeManual
        if (manual.chapters.isEmpty()) {
            showMessage("Todavía no hay capítulos para exportar.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val markdown = ManualExporter.toMarkdown(manual)
                val resolver = getApplication<Application>().contentResolver
                resolver.openOutputStream(destination)?.use { out ->
                    out.write(markdown.toByteArray(Charsets.UTF_8))
                } ?: error("No se pudo escribir en el destino elegido.")
                showMessage("Manual exportado en formato Markdown (.md).")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to export Markdown", e)
                showMessage("No se pudo guardar el archivo Markdown en esa ubicación.")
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

    fun sendChatMessage(rawPrompt: String, keepVoiceOverlay: Boolean = false) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _uiState.value.chatBusy) return

        // Instant wake-check / greeting / chat-to-editor handling (zero latency, works offline too)
        val directCmd = VoiceCommandParser.parse(prompt)
        if (directCmd is VoiceCommand.SendLastChatToEditor) {
            val userMsg = ChatMessage(isJarvis = false, text = prompt)
            val resultText = sendLastChatToEditor(
                mode = directCmd.mode,
                chapterIndex = directCmd.chapterIndex,
                newTitle = directCmd.newTitle,
                navigateToEditor = true,
            )
            val jarvisConfirm = ChatMessage(isJarvis = true, text = resultText)
            _uiState.update { state ->
                val updated = state.chatMessages + userMsg + jarvisConfirm
                repository.saveChatHistory(updated)
                state.copy(
                    chatMessages = updated,
                    chatStatus = "TRANSFERIDO AL EDITOR",
                    voiceLastReply = if (keepVoiceOverlay) resultText else state.voiceLastReply,
                )
            }
            if (_uiState.value.ttsEnabled) voice.speak(resultText)
            return
        }
        if (directCmd is VoiceCommand.Greeting && !keepVoiceOverlay) {
            val userMsg = ChatMessage(isJarvis = false, text = prompt)
            val jarvisConfirm = ChatMessage(isJarvis = true, text = directCmd.reply)
            _uiState.update { state ->
                val updated = state.chatMessages + userMsg + jarvisConfirm
                repository.saveChatHistory(updated)
                state.copy(
                    chatMessages = updated,
                    chatStatus = "JARVIS 4.0 · EN LÍNEA",
                )
            }
            if (_uiState.value.ttsEnabled) voice.speak(directCmd.reply)
            return
        }
        if (directCmd is VoiceCommand.CheckWeather || directCmd is VoiceCommand.ResearchInternet) {
            val userMsg = ChatMessage(isJarvis = false, text = prompt)
            _uiState.update { state ->
                val updated = state.chatMessages + userMsg
                repository.saveChatHistory(updated)
                state.copy(
                    chatMessages = updated,
                    chatBusy = true,
                    chatStatus = if (directCmd is VoiceCommand.CheckWeather) "CONSULTANDO CLIMA..." else "INVESTIGANDO EN INTERNET...",
                )
            }
            chatJob?.cancel()
            chatJob = viewModelScope.launch {
                val res = when (directCmd) {
                    is VoiceCommand.CheckWeather -> internetClient.fetchWeather(directCmd.city, directCmd.tomorrow)
                    is VoiceCommand.ResearchInternet -> internetClient.researchTopic(directCmd.query)
                    else -> Result.failure(IllegalStateException("Consulta no soportada."))
                }
                val answer = res.fold(
                    onSuccess = { lookup ->
                        if (lookup.sourceName.isNotBlank() && !lookup.sourceUrl.isNullOrBlank()) {
                            "${lookup.summary}\n\nFuente: ${lookup.sourceName} (${lookup.sourceUrl})"
                        } else {
                            lookup.summary
                        }
                    },
                    onFailure = { it.message ?: "No pude consultar esa información en este momento." },
                )
                val spoken = res.fold(
                    onSuccess = { it.summary },
                    onFailure = { it.message ?: "No pude consultar esa información en este momento." },
                )
                val jarvisReply = ChatMessage(isJarvis = true, text = answer)
                _uiState.update { state ->
                    val updated = state.chatMessages + jarvisReply
                    repository.saveChatHistory(updated)
                    state.copy(
                        chatMessages = updated,
                        chatBusy = false,
                        chatStatus = if (directCmd is VoiceCommand.CheckWeather) "CLIMA EN VIVO" else "INVESTIGACIÓN LISTA",
                        voiceLastReply = if (keepVoiceOverlay) spoken else state.voiceLastReply,
                    )
                }
                if (_uiState.value.ttsEnabled) voice.speak(spoken)
            }
            return
        }
        if (!keepVoiceOverlay && (
                directCmd is VoiceCommand.ReadMessages ||
                    directCmd is VoiceCommand.ReplyMessage ||
                    directCmd is VoiceCommand.ShowAlarms ||
                    directCmd is VoiceCommand.DismissAlarm ||
                    directCmd is VoiceCommand.SetAlarm ||
                    directCmd is VoiceCommand.SetTimer
                )
        ) {
            val ctx = getApplication<Application>()
            val reply = when (directCmd) {
                is VoiceCommand.ReadMessages -> {
                    if (!IncomingMessageHub.isPermissionGranted(ctx)) {
                        "Para leer y contestar tus mensajes, activa el acceso a notificaciones en la consola de voz."
                    } else {
                        IncomingMessageHub.buildUnreadSummary()
                    }
                }
                is VoiceCommand.ReplyMessage -> {
                    if (!IncomingMessageHub.isPermissionGranted(ctx)) {
                        "Primero activa el acceso a notificaciones para que pueda contestar tus mensajes."
                    } else {
                        val target = IncomingMessageHub.findTarget(directCmd.senderQuery)
                        if (target == null) {
                            "No encontré ningún mensaje reciente para contestar."
                        } else {
                            IncomingMessageHub.replyTo(ctx, target, directCmd.replyText)
                                .getOrElse { it.message ?: "No pude enviar la respuesta." }
                        }
                    }
                }
                is VoiceCommand.ShowAlarms -> PhoneAssistantExecutor.showAlarms(ctx)
                is VoiceCommand.DismissAlarm -> PhoneAssistantExecutor.dismissAlarm(ctx, directCmd.label)
                is VoiceCommand.SetAlarm -> PhoneAssistantExecutor.setAlarm(ctx, directCmd.hour, directCmd.minute, directCmd.label)
                is VoiceCommand.SetTimer -> PhoneAssistantExecutor.setTimer(ctx, directCmd.seconds, directCmd.label)
                else -> ""
            }
            val userMsg = ChatMessage(isJarvis = false, text = prompt)
            val jarvisConfirm = ChatMessage(isJarvis = true, text = reply)
            _uiState.update { state ->
                val updated = state.chatMessages + userMsg + jarvisConfirm
                repository.saveChatHistory(updated)
                state.copy(
                    chatMessages = updated,
                    chatStatus = "ASISTENTE ACTIVO",
                )
            }
            if (_uiState.value.ttsEnabled) voice.speak(reply)
            return
        }

        val aiConfig = _uiState.value.secondaryConfig
        if (!aiConfig.isConfigured) {
            val msg = "Configurá tu clave gratis de Groq o Gemini para conversar con la IA."
            if (keepVoiceOverlay) {
                _uiState.update {
                    it.copy(
                        voiceLastCommand = "FALTA CLAVE IA",
                        voiceLastReply = msg,
                        snackbarMessage = msg,
                    )
                }
                if (_uiState.value.ttsEnabled) voice.speak(msg)
            } else {
                showMessage(msg)
            }
            openAiEngineDialog()
            return
        }
        val activeSkills = _uiState.value.skills
        val historySnapshot = _uiState.value.chatMessages
        val activeManualSnapshot = _uiState.value.activeManual
        val activeChIdxSnapshot = _uiState.value.activeChapterIndex
        val manualContext = buildString {
            append("Manual activo: \"${activeManualSnapshot.displayTitle}\". ")
            if (activeManualSnapshot.chapters.isEmpty()) {
                append("Todavía no tiene capítulos.")
            } else {
                val safeIdx = activeChIdxSnapshot.coerceIn(0, activeManualSnapshot.chapters.lastIndex)
                append("Capítulo activo: ${safeIdx + 1} (\"${activeManualSnapshot.chapters[safeIdx].title}\"). ")
                append("Capítulos: ")
                append(
                    activeManualSnapshot.chapters.mapIndexed { idx, ch ->
                        "${idx + 1}. ${ch.title}"
                    }.joinToString("; "),
                )
            }
        }
        val userMsg = ChatMessage(isJarvis = false, text = prompt)
        val placeholderId = "streaming_${System.currentTimeMillis()}"
        val placeholder = ChatMessage(id = placeholderId, isJarvis = true, text = "...")

        _uiState.update {
            it.copy(
                chatMessages = it.chatMessages + userMsg + placeholder,
                chatBusy = true,
                chatStatus = "RAZONANDO VÍA ${aiConfig.provider.shortLabel.uppercase()}...",
                voiceLastCommand = if (keepVoiceOverlay) "PENSANDO..." else it.voiceLastCommand,
                voiceLastReply = if (keepVoiceOverlay) "Consultando a ${aiConfig.provider.shortLabel}..." else it.voiceLastReply,
            )
        }

        chatJob = viewModelScope.launch {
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
                    config = aiConfig,
                    skills = activeSkills,
                    activeManualContext = manualContext,
                ) { partial ->
                    _uiState.update { state ->
                        state.copy(
                            chatMessages = state.chatMessages.map { m ->
                                if (m.id == placeholderId) m.copy(text = partial, consultedBooks = consultedBooks) else m
                            },
                        )
                    }
                }

                val rawReply = reply.ifBlank { "No recibí texto en la respuesta. Probá de nuevo." }
                val parsed = parseEditorTransferDirective(rawReply)
                val finalReply = parsed.visibleText.ifBlank { rawReply }
                var transferBadge: String? = null
                var transferNotice: String? = null

                parsed.editorTransfer?.let { directive ->
                    transferNotice = sendTextToEditor(
                        text = directive.content,
                        mode = directive.mode,
                        targetChapterIndex = directive.chapterIndex,
                        newChapterTitle = directive.title,
                        sourceMessageId = null,
                        navigateToEditor = false,
                    )
                    transferBadge = buildEditorBadge(directive.mode, directive.chapterIndex)
                }

                _uiState.update { state ->
                    val updated = state.chatMessages.map { m ->
                        if (m.id == placeholderId) {
                            m.copy(
                                text = finalReply,
                                consultedBooks = consultedBooks,
                                sentToEditorLabel = transferBadge ?: m.sentToEditorLabel,
                            )
                        } else m
                    }
                    repository.saveChatHistory(updated)
                    state.copy(
                        chatMessages = updated,
                        chatBusy = false,
                        chatStatus = if (transferBadge != null) {
                            "ENVIADO · $transferBadge"
                        } else {
                            "ACTIVO · ${aiConfig.provider.shortLabel.uppercase()}"
                        },
                        voiceLastCommand = if (keepVoiceOverlay) {
                            if (transferBadge != null) "ENVIADO · $transferBadge" else "JARVIS · ${aiConfig.provider.shortLabel.uppercase()}"
                        } else state.voiceLastCommand,
                        voiceLastReply = if (keepVoiceOverlay) finalReply else state.voiceLastReply,
                        snackbarMessage = transferNotice ?: state.snackbarMessage,
                    )
                }
                val shouldContinueVoice = keepVoiceOverlay &&
                    _uiState.value.alexaModeEnabled &&
                    _uiState.value.voiceOverlayVisible
                if (_uiState.value.ttsEnabled) {
                    val spokenText = if (transferNotice != null) {
                        "$transferNotice. $finalReply"
                    } else finalReply
                    voice.speak(spokenText) {
                        if (shouldContinueVoice && _uiState.value.voiceOverlayVisible && _uiState.value.alexaModeEnabled) {
                            startVoiceListening()
                        }
                    }
                } else if (shouldContinueVoice) {
                    startVoiceListening()
                }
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
                val errMsg = describeAiError(e, "No pude conectar con ${aiConfig.provider.shortLabel}.")
                _uiState.update { state ->
                    val updated = state.chatMessages.map { m ->
                        if (m.id == placeholderId) m.copy(text = "Error: $errMsg") else m
                    }
                    state.copy(
                        chatMessages = updated,
                        chatBusy = false,
                        chatStatus = "ERROR DE CONEXIÓN",
                        voiceLastCommand = if (keepVoiceOverlay) "ERROR DE CONEXIÓN" else state.voiceLastCommand,
                        voiceLastReply = if (keepVoiceOverlay) errMsg else state.voiceLastReply,
                    )
                }
                if (keepVoiceOverlay && _uiState.value.ttsEnabled) {
                    voice.speak(errMsg)
                }
            }
        }
    }

    // ---- CHAT -> EDITOR BRIDGE ----

    private fun buildEditorBadge(mode: ChatToEditorMode, targetIndex: Int?): String {
        val manual = _uiState.value.activeManual
        return when (mode) {
            ChatToEditorMode.RESEARCH -> "INVESTIGACIÓN"
            ChatToEditorMode.NEW_CHAPTER -> "CAP. ${manual.chapters.size.coerceAtLeast(1)}"
            ChatToEditorMode.APPEND, ChatToEditorMode.REPLACE -> {
                if (manual.chapters.isEmpty()) "CAP. 1"
                else {
                    val safe = (targetIndex ?: _uiState.value.activeChapterIndex)
                        .coerceIn(0, manual.chapters.lastIndex)
                    "CAP. ${safe + 1}"
                }
            }
        }
    }

    fun sendTextToEditor(
        text: String,
        mode: ChatToEditorMode,
        targetChapterIndex: Int? = null,
        newChapterTitle: String = "",
        sourceMessageId: String? = null,
        navigateToEditor: Boolean = true,
    ): String {
        val payload = text.trim()
        if (payload.isEmpty()) {
            showMessage("No hay contenido para enviar al editor.")
            return "No hay contenido para enviar al editor."
        }
        val manual = _uiState.value.activeManual
        var destinationIndex = _uiState.value.activeChapterIndex
        var destinationStep = StudioStep.DRAFT
        val badgeLabel: String
        val notice: String

        val updatedManual = when (mode) {
            ChatToEditorMode.RESEARCH -> {
                destinationStep = StudioStep.IDEA
                badgeLabel = "INVESTIGACIÓN"
                val mergedNotes = if (manual.researchSummary.isBlank()) {
                    payload
                } else {
                    "${manual.researchSummary.trim()}\n\n$payload"
                }
                notice = "Información guardada en notas de investigación."
                manual.copy(researchSummary = mergedNotes)
            }
            ChatToEditorMode.NEW_CHAPTER -> {
                val resolvedTitle = newChapterTitle.trim().ifBlank { suggestChapterTitleFromText(payload) }
                val newChapter = ManualChapter(
                    title = resolvedTitle,
                    body = payload,
                    status = ChapterStatus.EDITED,
                )
                val nextChapters = manual.chapters + newChapter
                destinationIndex = nextChapters.lastIndex
                badgeLabel = "CAP. ${destinationIndex + 1}"
                notice = "Nuevo capítulo creado: \"$resolvedTitle\" (Cap. ${destinationIndex + 1})."
                manual.copy(chapters = nextChapters, approvedAt = null)
            }
            ChatToEditorMode.APPEND -> {
                if (manual.chapters.isEmpty()) {
                    val resolvedTitle = newChapterTitle.trim().ifBlank { suggestChapterTitleFromText(payload) }
                    val newChapter = ManualChapter(
                        title = resolvedTitle,
                        body = payload,
                        status = ChapterStatus.EDITED,
                    )
                    destinationIndex = 0
                    badgeLabel = "CAP. 1"
                    notice = "Texto enviado al nuevo capítulo 1: \"$resolvedTitle\"."
                    manual.copy(chapters = listOf(newChapter), approvedAt = null)
                } else {
                    val safeIdx = (targetChapterIndex ?: _uiState.value.activeChapterIndex)
                        .coerceIn(0, manual.chapters.lastIndex)
                    val ch = manual.chapters[safeIdx]
                    val nextBody = if (ch.body.isBlank()) payload else "${ch.body.trim()}\n\n$payload"
                    val list = manual.chapters.toMutableList()
                    list[safeIdx] = ch.copy(
                        previousBody = ch.body,
                        body = nextBody,
                        status = ChapterStatus.EDITED,
                    )
                    destinationIndex = safeIdx
                    badgeLabel = "CAP. ${safeIdx + 1}"
                    notice = "Texto agregado al capítulo ${safeIdx + 1} (\"${ch.title}\")."
                    manual.copy(chapters = list, approvedAt = null)
                }
            }
            ChatToEditorMode.REPLACE -> {
                if (manual.chapters.isEmpty()) {
                    val resolvedTitle = newChapterTitle.trim().ifBlank { suggestChapterTitleFromText(payload) }
                    val newChapter = ManualChapter(
                        title = resolvedTitle,
                        body = payload,
                        status = ChapterStatus.EDITED,
                    )
                    destinationIndex = 0
                    badgeLabel = "CAP. 1"
                    notice = "Texto guardado en el capítulo 1: \"$resolvedTitle\"."
                    manual.copy(chapters = listOf(newChapter), approvedAt = null)
                } else {
                    val safeIdx = (targetChapterIndex ?: _uiState.value.activeChapterIndex)
                        .coerceIn(0, manual.chapters.lastIndex)
                    val ch = manual.chapters[safeIdx]
                    val list = manual.chapters.toMutableList()
                    list[safeIdx] = ch.copy(
                        previousBody = ch.body,
                        body = payload,
                        status = ChapterStatus.EDITED,
                    )
                    destinationIndex = safeIdx
                    badgeLabel = "CAP. ${safeIdx + 1}"
                    notice = "Capítulo ${safeIdx + 1} (\"${ch.title}\") actualizado desde el chat."
                    manual.copy(chapters = list, approvedAt = null)
                }
            }
        }

        persistActive(updatedManual)
        _uiState.update { state ->
            val updatedMsgs = if (sourceMessageId != null) {
                state.chatMessages.map { m ->
                    if (m.id == sourceMessageId) m.copy(sentToEditorLabel = badgeLabel) else m
                }.also { repository.saveChatHistory(it) }
            } else {
                state.chatMessages
            }
            state.copy(
                chatMessages = updatedMsgs,
                activeTab = if (navigateToEditor) AppTab.STUDIO else state.activeTab,
                studioStep = if (navigateToEditor) destinationStep else state.studioStep,
                activeChapterIndex = destinationIndex,
                pdfPreviewBitmaps = emptyList(),
                generatedPdfPages = 0,
                snackbarMessage = notice,
            )
        }
        return notice
    }

    fun sendLastChatToEditor(
        mode: ChatToEditorMode,
        chapterIndex: Int? = null,
        newTitle: String = "",
        navigateToEditor: Boolean = true,
    ): String {
        val candidate = _uiState.value.chatMessages.lastOrNull { m ->
            m.isJarvis && m.text.isNotBlank() && m.text != "..." && !m.text.startsWith("Error:")
        } ?: _uiState.value.chatMessages.lastOrNull { m ->
            !m.isJarvis && m.text.isNotBlank()
        }
        if (candidate == null) {
            val msg = "Todavía no hay una respuesta en el chat para enviar al editor."
            showMessage(msg)
            return msg
        }
        return sendTextToEditor(
            text = candidate.text,
            mode = mode,
            targetChapterIndex = chapterIndex,
            newChapterTitle = newTitle,
            sourceMessageId = candidate.id,
            navigateToEditor = navigateToEditor,
        )
    }

    fun openEditorFromBadge(label: String) {
        val manual = _uiState.value.activeManual
        if (label.contains("INVESTIGACIÓN", ignoreCase = true)) {
            _uiState.update { it.copy(activeTab = AppTab.STUDIO, studioStep = StudioStep.IDEA) }
            return
        }
        val num = Regex("(\\d+)").find(label)?.groupValues?.get(1)?.toIntOrNull()
        val idx = if (num != null && manual.chapters.isNotEmpty()) {
            (num - 1).coerceIn(0, manual.chapters.lastIndex)
        } else {
            _uiState.value.activeChapterIndex.coerceIn(0, manual.chapters.lastIndex.coerceAtLeast(0))
        }
        _uiState.update {
            it.copy(
                activeTab = AppTab.STUDIO,
                studioStep = StudioStep.DRAFT,
                activeChapterIndex = idx,
            )
        }
    }

    fun startVoiceListening(fromGlobalHud: Boolean = true) {
        voice.stopAll()
        _uiState.update {
            it.copy(
                isListening = true,
                voiceRms = 0f,
                voicePartialText = "",
                voiceOverlayVisible = fromGlobalHud || it.voiceOverlayVisible,
                voiceLastCommand = null,
                voiceNeedsLangPackHelp = false,
                showVoiceHelp = false,
                chatStatus = "ESCUCHANDO...",
            )
        }
        voice.startListening(
            onStatus = { status ->
                _uiState.update { it.copy(chatStatus = status.uppercase()) }
            },
            onPartial = { partial ->
                _uiState.update { it.copy(voicePartialText = partial) }
            },
            onRms = { rms ->
                _uiState.update { it.copy(voiceRms = rms) }
            },
            onResult = { spoken ->
                _uiState.update {
                    it.copy(
                        isListening = false,
                        voiceRms = 0f,
                        voicePartialText = spoken,
                    )
                }
                handleVoiceCommand(spoken)
            },
            onError = { err, needsHelp, isQuietTimeout ->
                _uiState.update { state ->
                    val suppressSnackbar = needsHelp || (isQuietTimeout && state.alexaModeEnabled)
                    state.copy(
                        isListening = false,
                        voiceRms = 0f,
                        voiceLastCommand = when {
                            needsHelp -> "VOZ DEL SISTEMA LISTA"
                            isQuietTimeout && state.alexaModeEnabled -> "MODO ALEXA · EN ESPERA"
                            else -> "VOZ EN ESPERA"
                        },
                        voiceLastReply = err,
                        voiceNeedsLangPackHelp = needsHelp,
                        chatStatus = if (isQuietTimeout || needsHelp) "ESPERANDO VOZ" else "VOZ DETENIDA",
                        snackbarMessage = if (suppressSnackbar) null else err,
                    )
                }
            },
        )
    }

    fun buildSystemSpeechIntent(): android.content.Intent = voice.buildSystemSpeechIntent()

    fun handleSystemSpeechResult(spokenText: String) {
        val clean = spokenText.trim()
        if (clean.isBlank()) return
        _uiState.update {
            it.copy(
                isListening = false,
                voiceRms = 0f,
                voiceOverlayVisible = true,
                voicePartialText = clean,
                voiceNeedsLangPackHelp = false,
                showVoiceHelp = false,
            )
        }
        handleVoiceCommand(clean)
    }

    fun openVoiceLanguageSettings() {
        voice.openVoiceSettings()
    }

    fun openNotificationAccessSettings() {
        val ctx = getApplication<Application>()
        if (!IncomingMessageHub.openAccessSettings(ctx)) {
            showMessage("No se pudo abrir la configuración de notificaciones del teléfono.")
        } else {
            _uiState.update { it.copy(voiceNeedsNotificationHelp = false) }
        }
    }

    fun executeQuickVoiceCommand(phrase: String) {
        _uiState.update {
            it.copy(
                voiceOverlayVisible = true,
                voicePartialText = phrase,
                showVoiceHelp = false,
                voiceNeedsLangPackHelp = false,
                voiceNeedsNotificationHelp = false,
            )
        }
        handleVoiceCommand(phrase)
    }

    fun openVoiceHelp() {
        _uiState.update { it.copy(voiceOverlayVisible = true, showVoiceHelp = true) }
    }

    fun dismissVoiceOverlay() {
        _uiState.update {
            it.copy(
                voiceOverlayVisible = false,
                voicePartialText = "",
                voiceLastCommand = null,
                voiceLastReply = null,
                voiceNeedsLangPackHelp = false,
                voiceNeedsNotificationHelp = false,
                voiceRms = 0f,
                showVoiceHelp = false,
            )
        }
    }

    fun toggleAlexaMode() {
        val next = !_uiState.value.alexaModeEnabled
        _uiState.update { it.copy(alexaModeEnabled = next) }
        if (next) {
            confirmVoiceAction(
                badge = "MODO ALEXA ACTIVO",
                spokenReply = "Modo Alexa activado. Te escucho después de cada respuesta.",
                keepOpen = true,
                autoListenNext = true,
            )
        } else {
            voice.stopAll()
            _uiState.update {
                it.copy(
                    isListening = false,
                    voiceLastCommand = "MODO ALEXA DESACTIVADO",
                    voiceLastReply = "Modo manos libres desactivado.",
                    snackbarMessage = "Modo Alexa desactivado.",
                )
            }
        }
    }

    private fun confirmVoiceAction(
        badge: String,
        spokenReply: String,
        keepOpen: Boolean = false,
        autoListenNext: Boolean = false,
        allowAlexaContinue: Boolean = true,
    ) {
        _uiState.update {
            it.copy(
                voiceLastCommand = badge,
                voiceLastReply = spokenReply,
                voiceOverlayVisible = keepOpen || it.voiceOverlayVisible,
                chatStatus = badge.uppercase(),
                snackbarMessage = spokenReply,
            )
        }
        val shouldContinue = allowAlexaContinue && (autoListenNext || _uiState.value.alexaModeEnabled)
        val callback: (() -> Unit)? = if (shouldContinue) {
            {
                if (_uiState.value.voiceOverlayVisible && (autoListenNext || _uiState.value.alexaModeEnabled)) {
                    startVoiceListening()
                }
            }
        } else null
        if (_uiState.value.ttsEnabled) {
            voice.speak(spokenReply, onDone = callback)
        } else {
            callback?.invoke()
        }
    }

    fun handleVoiceCommand(rawText: String) {
        val ctx = getApplication<Application>()
        when (val cmd = VoiceCommandParser.parse(rawText)) {
            // --- Alexa phone assistant commands ---
            is VoiceCommand.TellTime -> {
                confirmVoiceAction("HORA ACTUAL", PhoneAssistantExecutor.getCurrentTimeSpeech(), keepOpen = true)
            }
            is VoiceCommand.TellDate -> {
                confirmVoiceAction("FECHA ACTUAL", PhoneAssistantExecutor.getCurrentDateSpeech(), keepOpen = true)
            }
            is VoiceCommand.TellBattery -> {
                confirmVoiceAction("BATERÍA", PhoneAssistantExecutor.getBatterySpeech(ctx), keepOpen = true)
            }
            is VoiceCommand.SetAlarm -> {
                confirmVoiceAction("ALARMA", PhoneAssistantExecutor.setAlarm(ctx, cmd.hour, cmd.minute, cmd.label))
            }
            is VoiceCommand.ShowAlarms -> {
                confirmVoiceAction("MIS ALARMAS", PhoneAssistantExecutor.showAlarms(ctx))
            }
            is VoiceCommand.DismissAlarm -> {
                confirmVoiceAction("DESACTIVAR ALARMA", PhoneAssistantExecutor.dismissAlarm(ctx, cmd.label))
            }
            is VoiceCommand.SetTimer -> {
                confirmVoiceAction("TEMPORIZADOR", PhoneAssistantExecutor.setTimer(ctx, cmd.seconds, cmd.label))
            }
            is VoiceCommand.ReadMessages -> {
                if (!IncomingMessageHub.isPermissionGranted(ctx)) {
                    _uiState.update { it.copy(voiceNeedsNotificationHelp = true) }
                    confirmVoiceAction(
                        badge = "ACCESO A MENSAJES",
                        spokenReply = "Activa el acceso a notificaciones para que pueda leer y contestar tus mensajes de WhatsApp, SMS o Telegram.",
                        keepOpen = true,
                        autoListenNext = false,
                        allowAlexaContinue = false,
                    )
                } else {
                    _uiState.update { it.copy(voiceNeedsNotificationHelp = false) }
                    confirmVoiceAction("MENSAJES", IncomingMessageHub.buildUnreadSummary(), keepOpen = true)
                }
            }
            is VoiceCommand.ReplyMessage -> {
                if (!IncomingMessageHub.isPermissionGranted(ctx)) {
                    _uiState.update { it.copy(voiceNeedsNotificationHelp = true) }
                    confirmVoiceAction(
                        badge = "ACCESO A MENSAJES",
                        spokenReply = "Para contestar tus mensajes directamente, activa el acceso a notificaciones con el botón de abajo.",
                        keepOpen = true,
                        autoListenNext = false,
                        allowAlexaContinue = false,
                    )
                } else {
                    _uiState.update { it.copy(voiceNeedsNotificationHelp = false) }
                    val target = IncomingMessageHub.findTarget(cmd.senderQuery)
                    if (target == null) {
                        val fallback = if (cmd.senderQuery.isNullOrBlank()) {
                            "No tengo mensajes recientes pendientes para responder."
                        } else {
                            "No encontré un mensaje reciente de ${cmd.senderQuery}. Te abro el selector para compartirlo."
                        }
                        if (!cmd.senderQuery.isNullOrBlank()) {
                            PhoneAssistantExecutor.shareQuickMessage(ctx, cmd.replyText)
                        }
                        confirmVoiceAction("MENSAJES", fallback, keepOpen = true)
                    } else {
                        val msg = IncomingMessageHub.replyTo(ctx, target, cmd.replyText)
                            .getOrElse { it.message ?: "No pude enviar la respuesta directa." }
                        confirmVoiceAction("RESPUESTA ENVIADA", msg, keepOpen = true)
                    }
                }
            }
            is VoiceCommand.CheckWeather -> {
                _uiState.update {
                    it.copy(
                        voiceOverlayVisible = true,
                        voiceLastCommand = "CONSULTANDO CLIMA...",
                        voiceLastReply = "Revisando el pronóstico en vivo...",
                        voiceNeedsNotificationHelp = false,
                        chatStatus = "CONSULTANDO CLIMA...",
                    )
                }
                chatJob?.cancel()
                chatJob = viewModelScope.launch {
                    val result = internetClient.fetchWeather(cmd.city, cmd.tomorrow)
                    val badge = if (result.isSuccess) "CLIMA EN VIVO" else "CLIMA"
                    val spoken = result.fold(
                        onSuccess = { it.summary },
                        onFailure = { it.message ?: "No pude obtener el clima ahora mismo." },
                    )
                    confirmVoiceAction(badge, spoken, keepOpen = true)
                }
            }
            is VoiceCommand.ResearchInternet -> {
                _uiState.update {
                    it.copy(
                        voiceOverlayVisible = true,
                        voiceLastCommand = "INVESTIGANDO...",
                        voiceLastReply = "Consultando internet sobre ${cmd.query}...",
                        voiceNeedsNotificationHelp = false,
                        chatStatus = "INVESTIGANDO EN INTERNET...",
                    )
                }
                chatJob?.cancel()
                chatJob = viewModelScope.launch {
                    val result = internetClient.researchTopic(cmd.query)
                    val spoken = result.fold(
                        onSuccess = { it.summary },
                        onFailure = { err ->
                            PhoneAssistantExecutor.searchWeb(ctx, cmd.query)
                            err.message ?: "Abrí una búsqueda en Google para ${cmd.query}."
                        },
                    )
                    val badge = if (result.isSuccess) result.getOrNull()?.title?.uppercase()?.take(24) ?: "INTERNET" else "BÚSQUEDA WEB"
                    confirmVoiceAction(badge, spoken, keepOpen = true)
                }
            }
            is VoiceCommand.SearchWeb -> {
                confirmVoiceAction("BÚSQUEDA WEB", PhoneAssistantExecutor.searchWeb(ctx, cmd.query))
            }
            is VoiceCommand.PlayMedia -> {
                confirmVoiceAction("REPRODUCCIÓN", PhoneAssistantExecutor.playMedia(ctx, cmd.query))
            }
            is VoiceCommand.OpenMaps -> {
                confirmVoiceAction("MAPA", PhoneAssistantExecutor.openMaps(ctx, cmd.place))
            }
            is VoiceCommand.DialNumber -> {
                confirmVoiceAction("TELÉFONO", PhoneAssistantExecutor.openDialer(ctx, cmd.number))
            }
            is VoiceCommand.ShareMessage -> {
                confirmVoiceAction("MENSAJE", PhoneAssistantExecutor.shareQuickMessage(ctx, cmd.text))
            }
            is VoiceCommand.OpenApp -> {
                confirmVoiceAction("APLICACIÓN", PhoneAssistantExecutor.openApp(ctx, cmd.appName))
            }
            // --- Chief Editor commands ---
            is VoiceCommand.EnhanceCurrentChapter -> {
                val active = _uiState.value.activeManual
                val idx = _uiState.value.activeChapterIndex
                if (idx !in active.chapters.indices || active.chapters[idx].body.isBlank()) {
                    confirmVoiceAction("SIN TEXTO", "El capítulo actual está vacío para editar.")
                } else {
                    _uiState.update { it.copy(activeTab = AppTab.STUDIO, studioStep = StudioStep.DRAFT) }
                    enhanceChapter(idx, cmd.mode)
                    confirmVoiceAction("EDITOR · ${cmd.mode.label.uppercase()}", "Aplicando ${cmd.mode.label.lowercase()} al capítulo ${idx + 1}.")
                }
            }
            is VoiceCommand.ReadCurrentChapter -> {
                val active = _uiState.value.activeManual
                val idx = _uiState.value.activeChapterIndex
                if (idx !in active.chapters.indices || active.chapters[idx].body.isBlank()) {
                    confirmVoiceAction("SIN TEXTO", "No hay contenido en el capítulo actual para leer.")
                } else {
                    val ch = active.chapters[idx]
                    _uiState.update { it.copy(activeTab = AppTab.STUDIO, studioStep = StudioStep.DRAFT, ttsEnabled = true) }
                    repository.setTtsEnabled(true)
                    confirmVoiceAction("LEYENDO CAP. ${idx + 1}", "${ch.title}. ${ch.body}", keepOpen = true)
                }
            }
            is VoiceCommand.AddChapter -> {
                val manual = _uiState.value.activeManual
                val newTitle = cmd.title.ifBlank { "Nuevo capítulo ${manual.chapters.size + 1}" }
                val next = manual.chapters + ManualChapter(title = newTitle, status = ChapterStatus.EMPTY)
                persistActive(manual.copy(chapters = next, approvedAt = null))
                _uiState.update {
                    it.copy(
                        activeTab = AppTab.STUDIO,
                        studioStep = StudioStep.DRAFT,
                        activeChapterIndex = next.lastIndex,
                    )
                }
                confirmVoiceAction("NUEVO CAPÍTULO", "Capítulo agregado: $newTitle.")
            }
            is VoiceCommand.AppendDictation -> {
                val manual = _uiState.value.activeManual
                if (manual.chapters.isEmpty()) {
                    val next = listOf(ManualChapter(title = "Notas dictadas", body = cmd.text, status = ChapterStatus.EDITED))
                    persistActive(manual.copy(chapters = next, approvedAt = null))
                    _uiState.update { it.copy(activeTab = AppTab.STUDIO, studioStep = StudioStep.DRAFT, activeChapterIndex = 0) }
                    confirmVoiceAction("NOTA GUARDADA", "Anotado en un nuevo capítulo.")
                } else {
                    val idx = _uiState.value.activeChapterIndex.coerceIn(0, manual.chapters.lastIndex)
                    val ch = manual.chapters[idx]
                    val updatedBody = if (ch.body.isBlank()) cmd.text else "${ch.body.trim()}\n\n${cmd.text}"
                    val list = manual.chapters.toMutableList()
                    list[idx] = ch.copy(previousBody = ch.body, body = updatedBody, status = ChapterStatus.EDITED)
                    persistActive(manual.copy(chapters = list, approvedAt = null))
                    _uiState.update { it.copy(activeTab = AppTab.STUDIO, studioStep = StudioStep.DRAFT, activeChapterIndex = idx) }
                    confirmVoiceAction("DICTADO AGREGADO", "Nota agregada al capítulo ${idx + 1}.")
                }
            }
            is VoiceCommand.NextVerifyFlag -> {
                val manual = _uiState.value.activeManual
                val flagged = manual.chapters.indices.filter { manual.chapters[it].verifyFlags > 0 }
                if (flagged.isEmpty()) {
                    confirmVoiceAction("SIN PENDIENTES", "Excelente. No quedan datos marcados por verificar.")
                } else {
                    val current = _uiState.value.activeChapterIndex
                    val target = flagged.firstOrNull { it > current } ?: flagged.first()
                    _uiState.update {
                        it.copy(
                            activeTab = AppTab.STUDIO,
                            studioStep = StudioStep.DRAFT,
                            activeChapterIndex = target,
                        )
                    }
                    val count = manual.chapters[target].verifyFlags
                    confirmVoiceAction("VERIFICAR · CAP. ${target + 1}", "Capítulo ${target + 1} tiene $count dato(s) por verificar.")
                }
            }
            is VoiceCommand.ManualSummary -> {
                val m = _uiState.value.activeManual
                val summary = if (m.chapters.isEmpty()) {
                    "No hay capítulos en el manual activo todavía."
                } else {
                    "${m.displayTitle}: ${m.chapters.size} capítulos, ${m.totalWords} palabras, aproximadamente ${m.estimatedPages} páginas, ${m.illustratedChapters} imágenes y ${m.totalVerifyFlags} datos por verificar."
                }
                confirmVoiceAction("RESUMEN DEL MANUAL", summary, keepOpen = true)
            }
            // --- System & Navigation commands ---
            is VoiceCommand.StopAll -> {
                stopPipeline()
                stopVoiceAndChat()
                _uiState.update { it.copy(alexaModeEnabled = false) }
                confirmVoiceAction("SISTEMAS DETENIDOS", "Sistemas detenidos, a la orden.")
            }
            is VoiceCommand.ToggleAlexaMode -> {
                _uiState.update { it.copy(alexaModeEnabled = cmd.enabled) }
                if (cmd.enabled) {
                    confirmVoiceAction("MODO ALEXA ACTIVO", "Modo Alexa activado. Te escucho después de cada respuesta.", keepOpen = true, autoListenNext = true)
                } else {
                    confirmVoiceAction("MODO ALEXA APAGADO", "Modo manos libres desactivado.")
                }
            }
            is VoiceCommand.ToggleTts -> {
                repository.setTtsEnabled(cmd.enabled)
                _uiState.update { it.copy(ttsEnabled = cmd.enabled) }
                if (!cmd.enabled) {
                    voice.stopAll()
                    _uiState.update {
                        it.copy(
                            voiceLastCommand = "VOZ SILENCIADA",
                            snackbarMessage = "Respuestas por voz silenciadas.",
                        )
                    }
                } else {
                    confirmVoiceAction("VOZ ACTIVADA", "Síntesis de voz en línea.")
                }
            }
            is VoiceCommand.ReadStatus -> {
                val s = _uiState.value
                val engine = if (s.secondaryConfig.isConfigured) {
                    "motor ${s.secondaryConfig.provider.shortLabel} en línea"
                } else {
                    "sin clave de IA configurada"
                }
                val active = s.activeManual
                val manualDetail = if (active.chapters.isNotEmpty()) {
                    " El manual activo tiene ${active.chapters.size} capítulos, ${active.totalWords} palabras y ${active.illustratedChapters} imágenes."
                } else ""
                val report = "Reporte de estado: $engine. Tienes ${s.manuals.size} manuales guardados y ${s.libraryBooks.size} documentos en la biblioteca.$manualDetail"
                confirmVoiceAction("REPORTE DE ESTADO", report, keepOpen = true)
            }
            is VoiceCommand.ShowHelp -> {
                _uiState.update { it.copy(voiceOverlayVisible = true, showVoiceHelp = true, voiceLastCommand = "ÓRDENES · ALEXA Y EDITOR") }
                if (_uiState.value.ttsEnabled) {
                    voice.speak("Puedes pedir la hora, batería, alarmas, temporizadores, mapas, abrir apps, o editar tus manuales diciendo corrige este capítulo, lee el capítulo, anota una nota o maquetar PDF.")
                }
            }
            is VoiceCommand.ClearChat -> {
                clearChat()
                confirmVoiceAction("CHAT REINICIADO", "Conversación reiniciada.")
            }
            is VoiceCommand.OpenAiSettings -> {
                dismissVoiceOverlay()
                openAiEngineDialog()
                if (_uiState.value.ttsEnabled) voice.speak("Abriendo configuración de motores de inteligencia artificial.")
            }
            is VoiceCommand.NavigateTab -> {
                selectTab(cmd.tab)
                confirmVoiceAction("MÓDULO · ${cmd.tab.label.uppercase()}", "Abriendo ${cmd.tab.label}.")
            }
            is VoiceCommand.OpenStudioStep -> {
                _uiState.update { it.copy(activeTab = AppTab.STUDIO, studioStep = cmd.step) }
                confirmVoiceAction("ESTUDIO · ${cmd.step.label.uppercase()}", "Pasando a ${cmd.step.label}.")
            }
            is VoiceCommand.GoToChapter -> {
                val total = _uiState.value.activeManual.chapters.size
                if (total == 0) {
                    confirmVoiceAction("SIN CAPÍTULOS", "El manual actual todavía no tiene capítulos.")
                } else {
                    val safe = cmd.index.coerceIn(0, total - 1)
                    _uiState.update {
                        it.copy(
                            activeTab = AppTab.STUDIO,
                            studioStep = StudioStep.DRAFT,
                            activeChapterIndex = safe,
                        )
                    }
                    confirmVoiceAction("CAPÍTULO ${safe + 1}", "Mostrando capítulo ${safe + 1}.")
                }
            }
            is VoiceCommand.StepChapter -> {
                val total = _uiState.value.activeManual.chapters.size
                if (total == 0) {
                    confirmVoiceAction("SIN CAPÍTULOS", "El manual actual todavía no tiene capítulos.")
                } else {
                    val next = (_uiState.value.activeChapterIndex + cmd.delta).coerceIn(0, total - 1)
                    _uiState.update {
                        it.copy(
                            activeTab = AppTab.STUDIO,
                            studioStep = StudioStep.DRAFT,
                            activeChapterIndex = next,
                        )
                    }
                    confirmVoiceAction("CAPÍTULO ${next + 1}", "Pasando al capítulo ${next + 1}.")
                }
            }
            is VoiceCommand.ApproveChapter -> {
                val idx = _uiState.value.activeChapterIndex
                val total = _uiState.value.activeManual.chapters.size
                if (idx in 0 until total) {
                    val ch = _uiState.value.activeManual.chapters[idx]
                    if (ch.status != ChapterStatus.APPROVED && ch.body.isNotBlank()) {
                        toggleChapterApproved(idx)
                    }
                    confirmVoiceAction("CAPÍTULO APROBADO", "Capítulo ${idx + 1} aprobado.")
                } else {
                    confirmVoiceAction("SIN CAPÍTULO", "No hay un capítulo activo para aprobar.")
                }
            }
            is VoiceCommand.CreateManual -> {
                startNewManual(cmd.idea)
                if (cmd.autoStart && _uiState.value.secondaryConfig.isConfigured) {
                    confirmVoiceAction("INICIANDO MANUAL", "A la orden. Creando e investigando el manual sobre ${cmd.idea}.")
                    startAutonomousManual()
                } else if (cmd.idea.isNotBlank()) {
                    confirmVoiceAction("MANUAL CREADO", "Manual preparado sobre ${cmd.idea}. Configura tu IA o pulsa investigar para comenzar.")
                } else {
                    confirmVoiceAction("NUEVO MANUAL", "Abriendo el estudio para tu nuevo manual.")
                }
            }
            is VoiceCommand.StartGeneration -> {
                _uiState.update { it.copy(activeTab = AppTab.STUDIO, studioStep = StudioStep.IDEA) }
                if (!_uiState.value.secondaryConfig.isConfigured) {
                    openAiEngineDialog()
                    confirmVoiceAction("FALTA CLAVE IA", "Primero configura tu clave gratis de Groq o Gemini.")
                } else {
                    confirmVoiceAction("GENERACIÓN ACTIVA", "Iniciando secuencia de investigación y redacción.")
                    startAutonomousManual()
                }
            }
            is VoiceCommand.GenerateChapterImages -> {
                _uiState.update { it.copy(activeTab = AppTab.STUDIO, studioStep = StudioStep.DRAFT) }
                confirmVoiceAction("ILUSTRANDO MANUAL", "Generando ilustraciones para los capítulos pendientes.")
                generateAllChapterImages()
            }
            is VoiceCommand.GenerateCurrentImage -> {
                val idx = _uiState.value.activeChapterIndex
                _uiState.update { it.copy(activeTab = AppTab.STUDIO, studioStep = StudioStep.DRAFT) }
                confirmVoiceAction("ILUSTRANDO CAPÍTULO", "Generando imagen para el capítulo ${idx + 1}.")
                generateChapterImage(idx)
            }
            is VoiceCommand.BuildPdf -> {
                if (_uiState.value.activeManual.chapters.none { it.body.isNotBlank() }) {
                    confirmVoiceAction("BORRADOR VACÍO", "Todavía no hay capítulos redactados para maquetar el PDF.")
                } else {
                    _uiState.update { it.copy(activeTab = AppTab.STUDIO, studioStep = StudioStep.LAYOUT) }
                    confirmVoiceAction("MAQUETANDO PDF", "A la orden. Compilando y maquetando tu manual en PDF.")
                    approveAllAndTypeset()
                }
            }
            is VoiceCommand.SendLastChatToEditor -> {
                val msg = sendLastChatToEditor(
                    mode = cmd.mode,
                    chapterIndex = cmd.chapterIndex,
                    newTitle = cmd.newTitle,
                    navigateToEditor = true,
                )
                confirmVoiceAction("ENVIADO AL EDITOR", msg)
            }
            is VoiceCommand.Greeting -> {
                if (cmd.isFarewell) {
                    _uiState.update { it.copy(alexaModeEnabled = false) }
                    confirmVoiceAction(
                        badge = "EN ESPERA",
                        spokenReply = cmd.reply,
                        keepOpen = true,
                        autoListenNext = false,
                        allowAlexaContinue = false,
                    )
                } else {
                    // Auto-activate hands-free conversation so user can speak naturally right after greeting/wake check
                    _uiState.update { it.copy(alexaModeEnabled = true) }
                    confirmVoiceAction(
                        badge = "JARVIS · EN LÍNEA",
                        spokenReply = cmd.reply,
                        keepOpen = true,
                        autoListenNext = true,
                    )
                }
            }
            is VoiceCommand.AskJarvis -> {
                // Stay right inside the floating Voice HUD and converse naturally like Alexa / any AI
                _uiState.update {
                    it.copy(
                        voiceOverlayVisible = true,
                        voicePartialText = cmd.prompt,
                        voiceLastCommand = "PENSANDO...",
                        showVoiceHelp = false,
                    )
                }
                sendChatMessage(cmd.prompt, keepVoiceOverlay = true)
            }
        }
    }

    fun stopVoiceAndChat() {
        voice.stopAll()
        chatJob?.cancel()
        chatJob = null
        _uiState.update {
            it.copy(
                isListening = false,
                voiceRms = 0f,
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
