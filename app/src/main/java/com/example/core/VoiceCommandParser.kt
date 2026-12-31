package com.example.core

import java.text.Normalizer

/** Structured intents recognized from spoken Spanish commands (Alexa phone assistant + chief editor). */
sealed interface VoiceCommand {
    // --- Phone assistant ("Alexa") actions ---
    data object TellTime : VoiceCommand
    data object TellDate : VoiceCommand
    data object TellBattery : VoiceCommand
    data class SetAlarm(val hour: Int, val minute: Int, val label: String) : VoiceCommand
    data class SetTimer(val seconds: Int, val label: String) : VoiceCommand
    data class SearchWeb(val query: String) : VoiceCommand
    data class PlayMedia(val query: String) : VoiceCommand
    data class OpenMaps(val place: String) : VoiceCommand
    data class DialNumber(val number: String) : VoiceCommand
    data class ShareMessage(val text: String) : VoiceCommand
    data class OpenApp(val appName: String) : VoiceCommand

    // --- Chief Editor actions ---
    data class EnhanceCurrentChapter(val mode: EnhanceMode) : VoiceCommand
    data object ReadCurrentChapter : VoiceCommand
    data class AddChapter(val title: String) : VoiceCommand
    data class AppendDictation(val text: String) : VoiceCommand
    data object NextVerifyFlag : VoiceCommand
    data object ManualSummary : VoiceCommand
    data class CreateManual(val idea: String, val autoStart: Boolean) : VoiceCommand
    data class GoToChapter(val index: Int) : VoiceCommand
    data class StepChapter(val delta: Int) : VoiceCommand
    data object ApproveChapter : VoiceCommand
    data object StartGeneration : VoiceCommand
    data object GenerateChapterImages : VoiceCommand
    data object GenerateCurrentImage : VoiceCommand
    data object BuildPdf : VoiceCommand
    data class SendLastChatToEditor(
        val mode: ChatToEditorMode = ChatToEditorMode.APPEND,
        val chapterIndex: Int? = null,
        val newTitle: String = "",
    ) : VoiceCommand

    // --- Navigation & System ---
    data class NavigateTab(val tab: AppTab) : VoiceCommand
    data class OpenStudioStep(val step: StudioStep) : VoiceCommand
    data object StopAll : VoiceCommand
    data object OpenAiSettings : VoiceCommand
    data class ToggleTts(val enabled: Boolean) : VoiceCommand
    data class ToggleAlexaMode(val enabled: Boolean) : VoiceCommand
    data object ReadStatus : VoiceCommand
    data object ClearChat : VoiceCommand
    data object ShowHelp : VoiceCommand
    data class AskJarvis(val prompt: String) : VoiceCommand
}

data class VoiceCommandSample(
    val category: String,
    val phrase: String,
    val description: String,
)

object VoiceCommandParser {
    val quickSamples: List<VoiceCommandSample> = listOf(
        // Phone assistant ("Alexa")
        VoiceCommandSample("TELÉFONO", "¿Qué hora es?", "Te dice la hora actual en voz alta"),
        VoiceCommandSample("TELÉFONO", "¿Cuánta batería tengo?", "Lee el porcentaje real y si está cargando"),
        VoiceCommandSample("TELÉFONO", "Pon una alarma a las 7:30", "Crea una alarma real en tu reloj"),
        VoiceCommandSample("TELÉFONO", "Temporizador de 5 minutos", "Activa una cuenta regresiva real"),
        VoiceCommandSample("TELÉFONO", "Reproduce rock en YouTube", "Abre música o YouTube con tu búsqueda"),
        VoiceCommandSample("TELÉFONO", "Busca en internet ...", "Lanza una búsqueda real en Google"),
        VoiceCommandSample("TELÉFONO", "Llévame a ...", "Abre Google Maps con indicaciones"),
        VoiceCommandSample("TELÉFONO", "Abre WhatsApp / cámara / ajustes", "Inicia cualquier app instalada"),
        VoiceCommandSample("TELÉFONO", "Llama al 5551234", "Abre el marcador con el número listo"),
        VoiceCommandSample("TELÉFONO", "Manda mensaje que diga ...", "Prepara el texto para compartir"),
        // Chief Editor
        VoiceCommandSample("EDITOR", "Corrige este capítulo", "Revisa ortografía, estilo y gramática con IA"),
        VoiceCommandSample("EDITOR", "Simplifica este capítulo", "Reescribe en lenguaje más claro y directo"),
        VoiceCommandSample("EDITOR", "Amplía este capítulo", "Agrega ejemplos prácticos y lista de verificación"),
        VoiceCommandSample("EDITOR", "Lee este capítulo", "Narra el capítulo activo en voz alta"),
        VoiceCommandSample("EDITOR", "Anota: ...", "Dicta y agrega un párrafo al capítulo actual"),
        VoiceCommandSample("EDITOR", "Manda esto al editor", "Envía la última respuesta del chat al manual"),
        VoiceCommandSample("EDITOR", "Nuevo capítulo sobre ...", "Crea un capítulo con ese título"),
        VoiceCommandSample("EDITOR", "Siguiente verificar", "Salta al próximo dato [VERIFICAR]"),
        VoiceCommandSample("EDITOR", "Resumen del manual", "Reporta capítulos, palabras, páginas e imágenes"),
        VoiceCommandSample("EDITOR", "Ilustrar capítulos", "Genera imágenes gratis para el manual"),
        VoiceCommandSample("EDITOR", "Maquetar PDF", "Aprueba y genera tu PDF listo para imprimir"),
        // System
        VoiceCommandSample("SISTEMA", "Activar modo Alexa", "Escucha continua manos libres tras cada respuesta"),
        VoiceCommandSample("SISTEMA", "Estado del sistema", "Diagnóstico hablado de IA, manuales y biblioteca"),
        VoiceCommandSample("SISTEMA", "Detener", "Cancela escucha, lectura o generación en curso"),
    )

    private val numberWords = mapOf(
        "uno" to 1, "primero" to 1, "primer" to 1,
        "dos" to 2, "segundo" to 2,
        "tres" to 3, "tercero" to 3, "tercer" to 3,
        "cuatro" to 4, "cuarto" to 4,
        "cinco" to 5, "quinto" to 5,
        "seis" to 6, "sexto" to 6,
        "siete" to 7, "septimo" to 7,
        "ocho" to 8, "octavo" to 8,
        "nueve" to 9, "noveno" to 9,
        "diez" to 10, "decimo" to 10,
        "quince" to 15, "veinte" to 20, "treinta" to 30,
    )

    fun parse(rawText: String): VoiceCommand {
        val original = rawText.trim()
        val norm = normalize(original)
        if (norm.isEmpty()) return VoiceCommand.ShowHelp

        val strippedOriginal = original
            .replaceFirst(
                Regex("^(?i)(oye|hey|ok|okay|hola|escucha|por favor)?\\s*(jarvis|yarvis|harvis|alexa|computadora|sistema|nave)[,.:;!¡¿?\\s-]*"),
                "",
            )
            .trim()
            .ifBlank { original }
        val cmd = normalize(strippedOriginal)

        // 1. Stop / cancel
        if (matchesAny(cmd, "detener", "detente", "para", "parar", "alto", "cancelar", "cancela", "aborta", "abortar", "basta", "stop")) {
            return VoiceCommand.StopAll
        }

        // 2. Alexa continuous hands-free mode
        if (cmd.contains("desactivar modo alexa") || cmd.contains("apagar modo alexa") ||
            cmd.contains("salir de modo alexa") || cmd.contains("quitar modo alexa")
        ) {
            return VoiceCommand.ToggleAlexaMode(enabled = false)
        }
        if (cmd.contains("modo alexa") || cmd.contains("escucha continua") || cmd.contains("manos libres")) {
            return VoiceCommand.ToggleAlexaMode(enabled = true)
        }

        // 3. TTS toggle
        if (cmd.contains("silenciar") || cmd.contains("sin voz") ||
            cmd.contains("desactivar voz") || cmd.contains("apagar voz") ||
            cmd == "silencio" || cmd == "callate"
        ) {
            return VoiceCommand.ToggleTts(enabled = false)
        }
        if (cmd.contains("activar voz") || cmd.contains("encender voz") ||
            cmd.contains("con voz") || cmd == "habla" || cmd == "hablame"
        ) {
            return VoiceCommand.ToggleTts(enabled = true)
        }

        // 4. Time, date, battery ("Alexa" essentials)
        if (cmd.contains("que hora es") || cmd.contains("dime la hora") || cmd == "hora") {
            return VoiceCommand.TellTime
        }
        if (cmd.contains("que fecha es") || cmd.contains("que dia es") || cmd.contains("fecha de hoy") || cmd == "fecha") {
            return VoiceCommand.TellDate
        }
        if (cmd.contains("bateria") || cmd.contains("cuanta carga")) {
            return VoiceCommand.TellBattery
        }

        // 5. Alarm parser ("pon una alarma a las 7 y media", "alarma 8:15", "despiértame a las 6")
        if (cmd.contains("alarma") || cmd.contains("despiertame")) {
            parseAlarmTime(cmd)?.let { (h, m) ->
                return VoiceCommand.SetAlarm(h, m, "Alarma JARVIS")
            }
        }

        // 6. Timer parser ("temporizador de 5 minutos", "cuenta atras de 30 segundos", "cronometro 1 hora")
        if (cmd.contains("temporizador") || cmd.contains("cuenta atras") ||
            cmd.contains("cuenta regresiva") || cmd.contains("timer")
        ) {
            parseTimerSeconds(cmd)?.let { secs ->
                return VoiceCommand.SetTimer(secs, "Temporizador JARVIS")
            }
        }

        // 7. Quick message share
        val msgRegex = Regex("(?i)^(?:manda|mandar|envia|enviar|escribe)\\s+(?:un\\s+)?mensaje(?:\\s+(?:que\\s+diga|diciendo))?[:\\s]+(.+)$")
        msgRegex.find(strippedOriginal)?.let { m ->
            val body = m.groupValues[1].trim()
            if (body.isNotBlank()) return VoiceCommand.ShareMessage(body)
        }

        // 8. Dial phone number (safe ACTION_DIAL)
        val dialRegex = Regex("^(?:llama|llamar|marca|marcar|telefonica)\\s+(?:a|al|el numero)?\\s*([0-9\\s+*-]{4,})$")
        dialRegex.matchEntire(cmd)?.let { m ->
            val number = m.groupValues[1].replace(" ", "")
            if (number.any { it.isDigit() }) return VoiceCommand.DialNumber(number)
        }

        // 9. Maps / directions
        val mapsRegex = Regex("(?i)^(?:llevame|como llegar|ruta|ubicacion|buscar en el mapa|mapa)\\s+(?:a|al|a la|de|del|en)?\\s*(.+)$")
        if (cmd.contains("llevame") || cmd.contains("como llegar") || cmd.contains("en el mapa") || cmd.contains("donde queda")) {
            mapsRegex.find(strippedOriginal)?.let { m ->
                val place = m.groupValues[1].replace(Regex("(?i)\\s*en\\s+el\\s+mapa$"), "").trim()
                if (place.isNotBlank()) return VoiceCommand.OpenMaps(place)
            }
            val whereRegex = Regex("(?i)(?:donde queda|donde esta)\\s+(.+)$")
            whereRegex.find(strippedOriginal)?.let { m ->
                return VoiceCommand.OpenMaps(m.groupValues[1].trim())
            }
        }

        // 10. Play music / YouTube
        val mediaRegex = Regex("(?i)^(?:reproduce|reproducir|pon|poner|ponme|escuchar|toca)\\s+(?:musica\\s+de\\s+|la\\s+cancion\\s+|el\\s+video\\s+de\\s+)?(.+?)(?:\\s+en\\s+(?:youtube|spotify|musica))?$")
        if (cmd.startsWith("reproduce") || cmd.startsWith("reproducir") ||
            cmd.contains("en youtube") || cmd.contains("en spotify") ||
            cmd.startsWith("pon musica") || cmd.startsWith("ponme ")
        ) {
            mediaRegex.find(strippedOriginal)?.let { m ->
                val query = m.groupValues[1].trim()
                if (query.isNotBlank()) return VoiceCommand.PlayMedia(query)
            }
        }

        // 11. Web search
        val webRegex = Regex("(?i)^(?:busca|buscar|googlea|investiga en google)\\s+(?:en\\s+(?:internet|google|la web)\\s+)?(.+)$")
        if (cmd.startsWith("busca en internet") || cmd.startsWith("buscar en internet") ||
            cmd.startsWith("busca en google") || cmd.startsWith("googlea") ||
            cmd.startsWith("busca en la web")
        ) {
            webRegex.find(strippedOriginal)?.let { m ->
                val q = m.groupValues[1].trim()
                if (q.isNotBlank()) return VoiceCommand.SearchWeb(q)
            }
        }

        // 12. System diagnostic & help & clear
        if (cmd.contains("resumen del manual") || cmd.contains("cuantas palabras") || cmd.contains("estadisticas del manual")) {
            return VoiceCommand.ManualSummary
        }
        if (cmd.contains("estado del sistema") || cmd.contains("reporte") ||
            cmd.contains("diagnostico") || cmd.contains("status") ||
            cmd.contains("como estamos") || cmd == "estado" || cmd == "informe"
        ) {
            return VoiceCommand.ReadStatus
        }
        if (cmd.contains("comandos") || cmd.contains("ordenes") ||
            cmd.contains("ayuda de voz") || cmd.contains("que puedes hacer") || cmd == "ayuda"
        ) {
            return VoiceCommand.ShowHelp
        }
        if (cmd.contains("limpiar chat") || cmd.contains("borrar chat") ||
            cmd.contains("reiniciar chat") || cmd.contains("nueva conversacion")
        ) {
            return VoiceCommand.ClearChat
        }
        if (cmd.contains("configurar ia") || cmd.contains("ajustes de ia") ||
            cmd.contains("configuracion de ia") || cmd.contains("clave api") ||
            cmd.contains("api key") || cmd.contains("cambiar modelo") ||
            cmd.contains("configurar groq") || cmd.contains("configurar gemini") ||
            cmd.contains("abrir ajustes")
        ) {
            return VoiceCommand.OpenAiSettings
        }

        // 13. Chief Editor commands (send chat to editor, enhance, read, dictate, add chapter, verify jump)
        parseSendChatToEditor(cmd, strippedOriginal)?.let { return it }
        if (cmd.contains("corrige") || cmd.contains("corregir") || cmd.contains("ortografia") || cmd.contains("revisa el estilo")) {
            return VoiceCommand.EnhanceCurrentChapter(EnhanceMode.CORREGIR)
        }
        if (cmd.contains("simplifica") || cmd.contains("simplificar") || cmd.contains("mas facil") || cmd.contains("mas claro")) {
            return VoiceCommand.EnhanceCurrentChapter(EnhanceMode.SIMPLIFICAR)
        }
        if (cmd.contains("amplia") || cmd.contains("ampliar") || cmd.contains("mas ejemplos") || cmd.contains("agrega ejemplos")) {
            return VoiceCommand.EnhanceCurrentChapter(EnhanceMode.AMPLIAR)
        }
        if (cmd.contains("lee este capitulo") || cmd.contains("leeme el capitulo") ||
            cmd.contains("lee el capitulo") || cmd.contains("leer capitulo")
        ) {
            return VoiceCommand.ReadCurrentChapter
        }
        if (cmd.contains("siguiente verificar") || cmd.contains("revisa los verificar") ||
            cmd.contains("ir a verificar") || cmd.contains("datos por verificar")
        ) {
            return VoiceCommand.NextVerifyFlag
        }
        val dictateRegex = Regex("(?i)^(?:anota|anotar|agrega nota|dicta|dictar|escribe en el capitulo|agrega al capitulo)(?:\\s+en\\s+este\\s+capitulo)?[:\\s]+(.+)$")
        dictateRegex.find(strippedOriginal)?.let { m ->
            val note = m.groupValues[1].trim()
            if (note.isNotBlank()) return VoiceCommand.AppendDictation(note)
        }
        val addChRegex = Regex("(?i)^(?:agrega|agregar|crea|crear|nuevo|anade)\\s+(?:un\\s+)?cap[ií]tulo(?:\\s+(?:sobre|de|llamado|titulado))?\\s*(.*)$")
        if (addChRegex.matches(strippedOriginal)) {
            val title = addChRegex.find(strippedOriginal)?.groupValues?.get(1)?.trim().orEmpty()
            return VoiceCommand.AddChapter(title)
        }

        // 14. Create a new manual
        val createRegex = Regex(
            "^(?:crea|crear|haceme|haz|genera|generar|escribe|escribir|redacta|redactar|inicia|iniciar|nuevo|nueva)\\s+(?:un\\s+)?(?:nuevo\\s+)?(?:manual|libro|guia)(?:\\s+(?:de|sobre|acerca de|para|titulado))?\\s*(.*)$",
        )
        if (createRegex.matches(cmd)) {
            val topicOriginal = strippedOriginal.replaceFirst(
                Regex("(?i)^(?:crea|crear|haceme|haz|genera|generar|escribe|escribir|redacta|redactar|inicia|iniciar|nuevo|nueva)\\s+(?:un\\s+)?(?:nuevo\\s+)?(?:manual|libro|guía|guia)(?:\\s+(?:de|sobre|acerca de|para|titulado))?\\s*"),
                "",
            ).trim()
            return VoiceCommand.CreateManual(idea = topicOriginal, autoStart = topicOriginal.length >= 6)
        }

        // 15. Build PDF & illustrations
        if (cmd.contains("maquetar") || cmd.contains("generar pdf") || cmd.contains("crear pdf") ||
            cmd.contains("exportar pdf") || cmd.contains("hacer pdf") || cmd.contains("armar pdf") ||
            cmd.contains("aprobar todo") || cmd.contains("compilar pdf")
        ) {
            return VoiceCommand.BuildPdf
        }
        if (cmd.contains("ilustrar capitulos") || cmd.contains("generar todas las imagenes") ||
            cmd.contains("ilustra todos") || cmd.contains("crear imagenes") ||
            cmd.contains("todas las imagenes") || cmd.contains("ilustrar todo") || cmd.contains("ilustrar manual")
        ) {
            return VoiceCommand.GenerateChapterImages
        }
        if (cmd.contains("ilustrar") || cmd.contains("generar imagen") ||
            cmd.contains("crear imagen") || cmd.contains("imagen del capitulo") ||
            cmd.contains("haz una imagen") || cmd.contains("dibuja este capitulo")
        ) {
            return VoiceCommand.GenerateCurrentImage
        }
        if (cmd.contains("retomar") || cmd.contains("continuar manual") ||
            cmd.contains("seguir escribiendo") || cmd.contains("iniciar generacion") ||
            cmd.contains("empezar generacion") || cmd.contains("investigar y escribir") ||
            cmd.contains("escribe el manual") || cmd.contains("redacta el manual")
        ) {
            return VoiceCommand.StartGeneration
        }
        if (cmd.contains("aprobar capitulo") || cmd.contains("aprueba capitulo") ||
            cmd.contains("aprobar este capitulo") || cmd.contains("capitulo aprobado")
        ) {
            return VoiceCommand.ApproveChapter
        }

        // 16. Chapter navigation
        if (cmd.contains("siguiente capitulo") || cmd.contains("capitulo siguiente") || cmd.contains("proximo capitulo")) {
            return VoiceCommand.StepChapter(1)
        }
        if (cmd.contains("capitulo anterior") || cmd.contains("anterior capitulo")) {
            return VoiceCommand.StepChapter(-1)
        }
        val chRegex = Regex("^(?:ir al |abrir |ver |mostrar |salta al |saltar al )?capitulo\\s+([a-z0-9]+)$")
        chRegex.matchEntire(cmd)?.let { m ->
            val token = m.groupValues[1]
            val num = token.toIntOrNull() ?: numberWords[token]
            if (num != null && num >= 1) return VoiceCommand.GoToChapter(num - 1)
        }

        // 17. Studio step & app tab navigation
        if (cmd == "idea" || cmd.contains("ir a idea") || cmd.contains("abrir idea") || cmd.contains("paso idea")) {
            return VoiceCommand.OpenStudioStep(StudioStep.IDEA)
        }
        if (cmd == "borrador" || cmd.contains("abrir borrador") || cmd.contains("ir a borrador") ||
            cmd.contains("ver capitulos") || cmd.contains("abrir capitulos")
        ) {
            return VoiceCommand.OpenStudioStep(StudioStep.DRAFT)
        }
        if (cmd == "maquetacion" || cmd.contains("abrir maquetacion") || cmd.contains("ir a maquetacion") ||
            cmd.contains("ver diseno") || cmd.contains("ver vista previa")
        ) {
            return VoiceCommand.OpenStudioStep(StudioStep.LAYOUT)
        }
        if (matchesNav(cmd, "biblioteca", "archivos", "boveda", "referencias", "libros")) {
            return VoiceCommand.NavigateTab(AppTab.LIBRARY)
        }
        if (matchesNav(cmd, "estudio", "taller", "editor")) {
            return VoiceCommand.NavigateTab(AppTab.STUDIO)
        }
        if (matchesNav(cmd, "manuales", "inicio", "portada", "home", "estanteria")) {
            return VoiceCommand.NavigateTab(AppTab.MANUALS)
        }
        if (matchesNav(cmd, "chat", "conversacion", "consola")) {
            return VoiceCommand.NavigateTab(AppTab.JARVIS)
        }

        // 18. Open installed Android app ("Abre WhatsApp", "Abre cámara", "Abre YouTube")
        val openAppRegex = Regex("(?i)^(?:abre|abrir|inicia|iniciar|lanza|ejecuta)\\s+(?:la\\s+app\\s+(?:de\\s+)?|la\\s+|el\\s+)?([a-zA-Z0-9áéíóúÁÉÍÓÚñÑ\\s]{2,32})$")
        openAppRegex.matchEntire(strippedOriginal)?.let { m ->
            val appName = m.groupValues[1].trim()
            if (appName.isNotBlank()) return VoiceCommand.OpenApp(appName)
        }

        // Default: send open question straight to JARVIS AI
        return VoiceCommand.AskJarvis(strippedOriginal)
    }

    private fun parseSendChatToEditor(cmd: String, original: String): VoiceCommand.SendLastChatToEditor? {
        val actionVerbs = listOf(
            "manda", "mandar", "mandalo", "mandala", "envia", "enviar", "envialo", "enviala",
            "pasa", "pasar", "pasalo", "pasala", "guarda", "guardar", "guardalo", "guardala",
            "lleva", "llevar", "llevalo", "copia", "copiar", "agrega", "agregar", "inserta", "insertar",
            "mete", "pon", "poner", "ponlo", "ponla", "convierte",
        )
        val hasAction = actionVerbs.any { cmd == it || cmd.startsWith("$it ") }
        val targetIsEditor = cmd.contains("al editor") || cmd.contains("en el editor") ||
            cmd.contains("al manual") || cmd.contains("en el manual") ||
            cmd.contains("como nuevo capitulo") || cmd.contains("como capitulo") ||
            cmd.contains("a un nuevo capitulo") || cmd.contains("al capitulo") ||
            cmd.contains("en el capitulo") || cmd.contains("a investigacion") ||
            cmd.contains("notas de investigacion")
        val refersToLast = cmd.contains("esto") || cmd.contains("eso") ||
            cmd.contains("respuesta") || cmd.contains("ultimo") || cmd.contains("ultima") ||
            cmd.contains("mensaje") || cmd.contains("texto") || cmd.contains("informacion") ||
            cmd.contains("mandalo") || cmd.contains("mandala") || cmd.contains("envialo") ||
            cmd.contains("enviala") || cmd.contains("pasalo") || cmd.contains("pasala") ||
            cmd.contains("guardalo") || cmd.contains("guardala") || cmd.contains("llevalo") ||
            cmd.contains("ponlo") || cmd.contains("ponla") || cmd.contains("al editor") ||
            cmd.contains("en el editor")

        val replaceMatch = cmd.contains("reemplaza el capitulo") && (cmd.contains("con esto") || cmd.contains("con eso") || cmd.contains("respuesta"))
        if (replaceMatch) {
            return VoiceCommand.SendLastChatToEditor(mode = ChatToEditorMode.REPLACE)
        }
        if (!hasAction || !targetIsEditor || !refersToLast) return null

        if (cmd.contains("investigacion")) {
            return VoiceCommand.SendLastChatToEditor(mode = ChatToEditorMode.RESEARCH)
        }
        if (cmd.contains("nuevo capitulo") || cmd.contains("como capitulo")) {
            val titleMatch = Regex("(?i)(?:llamado|titulado|sobre|de)\\s+(.+)$").find(original)
            val title = titleMatch?.groupValues?.get(1)?.trim().orEmpty()
            return VoiceCommand.SendLastChatToEditor(
                mode = ChatToEditorMode.NEW_CHAPTER,
                newTitle = title,
            )
        }
        val chapterMatch = Regex("capitulo\\s+([a-z0-9]+)").find(cmd)
        val chIdx = chapterMatch?.groupValues?.get(1)?.let { token ->
            token.toIntOrNull() ?: numberWords[token]
        }?.takeIf { it >= 1 }?.minus(1)

        val mode = if (cmd.contains("reemplaza")) ChatToEditorMode.REPLACE else ChatToEditorMode.APPEND
        return VoiceCommand.SendLastChatToEditor(mode = mode, chapterIndex = chIdx)
    }

    private fun parseAlarmTime(cmd: String): Pair<Int, Int>? {
        val hm = Regex("(\\d{1,2})\\s*[:h]\\s*(\\d{2})").find(cmd)
        if (hm != null) {
            var h = hm.groupValues[1].toInt()
            val m = hm.groupValues[2].toInt().coerceIn(0, 59)
            if (cmd.contains("tarde") || cmd.contains("noche") || cmd.contains("pm")) {
                if (h in 1..11) h += 12
            }
            return h.coerceIn(0, 23) to m
        }
        val simple = Regex("(?:a las|las|para las)?\\s*(\\d{1,2})(?:\\s+y\\s+(media|cuarto|\\d{1,2}))?").find(cmd)
        if (simple != null) {
            var h = simple.groupValues[1].toInt()
            val minToken = simple.groupValues[2]
            val m = when (minToken) {
                "media" -> 30
                "cuarto" -> 15
                else -> minToken.toIntOrNull() ?: 0
            }.coerceIn(0, 59)
            if (cmd.contains("tarde") || cmd.contains("noche") || cmd.contains("pm")) {
                if (h in 1..11) h += 12
            }
            return h.coerceIn(0, 23) to m
        }
        return null
    }

    private fun parseTimerSeconds(cmd: String): Int? {
        val m = Regex("(\\d{1,3}|uno|dos|tres|cuatro|cinco|diez|quince|veinte|treinta)\\s*(horas?|hrs?|minutos?|mins?|segundos?|segs?)").find(cmd)
            ?: return null
        val qty = m.groupValues[1].toIntOrNull() ?: numberWords[m.groupValues[1]] ?: return null
        val unit = m.groupValues[2]
        return when {
            unit.startsWith("h") -> qty * 3600
            unit.startsWith("m") -> qty * 60
            else -> qty
        }
    }

    private fun matchesAny(cmd: String, vararg exacts: String): Boolean =
        exacts.any { cmd == it || cmd.startsWith("$it ") }

    private fun matchesNav(cmd: String, vararg nouns: String): Boolean {
        val prefixes = listOf("", "ir a ", "ir al ", "ir a la ", "abrir ", "abre ", "abre la ", "ve a ", "muestra ", "mostrar ")
        return nouns.any { noun -> prefixes.any { p -> cmd == "$p$noun" } }
    }

    private fun normalize(text: String): String {
        val nfd = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        return nfd
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s:*+-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
