package com.example.core

import java.util.UUID

enum class AppTab(val label: String) {
    MANUALS("Manuales"),
    STUDIO("Estudio"),
    JARVIS("JARVIS"),
    LIBRARY("Biblioteca"),
}

enum class StudioStep(val label: String) {
    IDEA("Idea"),
    DRAFT("Borrador"),
    LAYOUT("Maquetación"),
}

enum class ManualTone(val label: String, val instruction: String) {
    DIDACTICO(
        label = "Didáctico",
        instruction = "Tono claro, cercano y pedagógico, explicando cada término técnico con ejemplos cotidianos.",
    ),
    PASO_A_PASO(
        label = "Paso a paso",
        instruction = "Enfoque práctico de guía operativa con listas numeradas, listas de verificación y errores frecuentes a evitar.",
    ),
    TECNICO_CLARO(
        label = "Técnico claro",
        instruction = "Preciso, riguroso y profesional pero accesible para lectores que no son especialistas.",
    ),
    EJECUTIVO(
        label = "Ejecutivo",
        instruction = "Directo, sintético y orientado a decisiones rápidas, destacando hallazgos clave y conclusiones.",
    ),
}

enum class ChapterStatus {
    EMPTY,
    DRAFTED,
    EDITED,
    APPROVED,
}

enum class LayoutPreset(
    val label: String,
    val subtitle: String,
    val pageBgHex: Long,
    val coverBgHex: Long,
    val primaryHex: Long,
    val accentHex: Long,
    val inkHex: Long,
    val mutedHex: Long,
    val tipBgHex: Long,
    val warnBgHex: Long,
) {
    TECNICO(
        label = "Manual Técnico",
        subtitle = "Azul pizarra y cian, ideal para guías profesionales y procedimientos.",
        pageBgHex = 0xFFFFFFFF,
        coverBgHex = 0xFF0F1E36,
        primaryHex = 0xFF0F2B46,
        accentHex = 0xFF0099A8,
        inkHex = 0xFF1A2230,
        mutedHex = 0xFF5D6B7E,
        tipBgHex = 0xFFEAF7F9,
        warnBgHex = 0xFFFFF3E6,
    ),
    DIDACTICO(
        label = "Guía Didáctica",
        subtitle = "Verde bosque y ámbar cálido, lectura amigable para capacitación.",
        pageBgHex = 0xFFFFFDF8,
        coverBgHex = 0xFF143D2D,
        primaryHex = 0xFF1A4D38,
        accentHex = 0xFFD98A1C,
        inkHex = 0xFF1E2621,
        mutedHex = 0xFF5D6B62,
        tipBgHex = 0xFFEDF7F0,
        warnBgHex = 0xFFFFF5E2,
    ),
    OVERLORD(
        label = "Edición Overlord",
        subtitle = "Firma visual JARVIS 4.0 con portada violeta profundo, oro y carmesí.",
        pageBgHex = 0xFFFAF8FD,
        coverBgHex = 0xFF1B0C34,
        primaryHex = 0xFF28104E,
        accentHex = 0xFFC71F4A,
        inkHex = 0xFF1E162B,
        mutedHex = 0xFF63577A,
        tipBgHex = 0xFFF2ECFA,
        warnBgHex = 0xFFFFEEF2,
    ),
    MINIMALISTA(
        label = "Clásico Impresión",
        subtitle = "Blanco y carbón de alto contraste, optimizado para imprimir en B/N.",
        pageBgHex = 0xFFFFFFFF,
        coverBgHex = 0xFF1C1C1E,
        primaryHex = 0xFF1C1C1E,
        accentHex = 0xFF55555B,
        inkHex = 0xFF1F1F22,
        mutedHex = 0xFF66666E,
        tipBgHex = 0xFFF3F3F5,
        warnBgHex = 0xFFEFEFF2,
    ),
    XENOTECH(
        label = "Nave Alienígena",
        subtitle = "Portada obsidiana-teal y bio-esmeralda con páginas limpias para impresión.",
        pageBgHex = 0xFFF7FCFA,
        coverBgHex = 0xFF040C10,
        primaryHex = 0xFF0A2A33,
        accentHex = 0xFF00B88A,
        inkHex = 0xFF102026,
        mutedHex = 0xFF4D6B73,
        tipBgHex = 0xFFE4F7F2,
        warnBgHex = 0xFFFFECF1,
    ),
}

enum class PageSizeOption(val label: String, val widthPt: Int, val heightPt: Int) {
    LETTER("Carta (8.5 × 11 in)", 612, 792),
    A4("A4 (210 × 297 mm)", 595, 842),
}

enum class EnhanceMode(val label: String, val instruction: String) {
    CORREGIR(
        label = "Corregir",
        instruction = "Corregí ortografía, gramática, acentuación y puntuación sin cambiar el sentido ni agregar datos inventados. Conservá la estructura (##, listas, > TIP:, > IMPORTANTE:) y las marcas [VERIFICAR].",
    ),
    SIMPLIFICAR(
        label = "Simplificar",
        instruction = "Reescribí el capítulo en lenguaje más sencillo y claro para alguien sin experiencia previa. Conservá los datos reales, la estructura y cualquier marca [VERIFICAR].",
    ),
    AMPLIAR(
        label = "Más ejemplos",
        instruction = "Ampliá el capítulo agregando ejemplos prácticos reales o situaciones concretas de aplicación y una lista corta de verificación al final. No inventes citas ni cifras; marcá [VERIFICAR] si algo necesita confirmación.",
    ),
}

data class ManualSource(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val consulted: Boolean = false,
)

data class ManualChapter(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val objective: String = "",
    val body: String = "",
    val previousBody: String? = null,
    val status: ChapterStatus = ChapterStatus.EMPTY,
    val imagePath: String? = null,
) {
    val wordCount: Int get() = BookText.countWords(body)
    val verifyFlags: Int get() = BookText.countVerifyFlags(body)
    val hasImage: Boolean get() = !imagePath.isNullOrBlank()
}

data class LayoutOptions(
    val preset: LayoutPreset = LayoutPreset.TECNICO,
    val pageSize: PageSizeOption = PageSizeOption.LETTER,
    val includeCover: Boolean = true,
    val includeToc: Boolean = true,
    val includeCallouts: Boolean = true,
    val includeSources: Boolean = true,
    val includeEditorialSummary: Boolean = true,
    val includeChapterImages: Boolean = true,
)

data class ManualProject(
    val id: String = UUID.randomUUID().toString(),
    val idea: String = "",
    val title: String = "",
    val subtitle: String = "",
    val author: String = "",
    val audience: String = "Principiantes y público general",
    val language: String = "Español de México",
    val tone: ManualTone = ManualTone.DIDACTICO,
    val targetPages: Int = 20,
    val useLibrary: Boolean = true,
    val researchSummary: String = "",
    val chapters: List<ManualChapter> = emptyList(),
    val sources: List<ManualSource> = emptyList(),
    val layout: LayoutOptions = LayoutOptions(),
    val approvedAt: Long? = null,
    val lastUpdatedAt: Long = System.currentTimeMillis(),
) {
    val totalWords: Int get() = chapters.sumOf { it.wordCount }
    val estimatedPages: Int get() = BookText.estimatePages(totalWords)
    val totalVerifyFlags: Int get() = chapters.sumOf { it.verifyFlags }
    val draftedChapters: Int get() = chapters.count { it.body.isNotBlank() }
    val approvedChapters: Int get() = chapters.count { it.status == ChapterStatus.APPROVED }
    val illustratedChapters: Int get() = chapters.count { it.hasImage }
    val isReadyForApproval: Boolean get() = chapters.isNotEmpty() && draftedChapters == chapters.size
    val isFullyApproved: Boolean get() = chapters.isNotEmpty() && approvedChapters == chapters.size
    val displayTitle: String
        get() = title.ifBlank { idea.take(48).ifBlank { "Manual sin título" } }
}

data class LibraryBookInfo(
    val id: String,
    val title: String,
    val wordCount: Int,
    val chunkCount: Int,
)

enum class ChatToEditorMode(val label: String) {
    APPEND("Agregar al capítulo"),
    NEW_CHAPTER("Nuevo capítulo"),
    REPLACE("Reemplazar capítulo"),
    RESEARCH("Notas de investigación"),
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isJarvis: Boolean,
    val text: String,
    val consultedBooks: List<String> = emptyList(),
    val sentToEditorLabel: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
)

enum class PipelinePhase {
    IDLE,
    RESEARCHING,
    OUTLINING,
    WRITING_CHAPTER,
    EDITING_CHAPTER,
    READY_FOR_APPROVAL,
    TYPESETTING,
    COMPLETED,
    ERROR,
}

data class PipelineState(
    val isRunning: Boolean = false,
    val phase: PipelinePhase = PipelinePhase.IDLE,
    val statusTitle: String = "",
    val statusDetail: String = "",
    val currentChapterIndex: Int = 0,
    val totalChapters: Int = 0,
    val progress: Float = 0f,
    val livePreview: String = "",
    val errorMessage: String? = null,
)
