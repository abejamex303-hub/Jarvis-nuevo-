package com.example.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private const val TAG = "VoiceController"

private const val ERR_SERVER_DISCONNECTED = 11
private const val ERR_LANG_NOT_SUPPORTED = 12
private const val ERR_LANG_UNAVAILABLE = 13
private const val ERR_CANNOT_CHECK_SUPPORT = 14

/**
 * Resilient Spanish Speech-to-Text + TTS controller for JARVIS Alexa Mode.
 *
 * Strategy to avoid the Android "install Spanish language pack" error:
 * 1. Try the system default SpeechRecognizer first without forcing a mismatched region tag
 *    (avoids ERROR_LANGUAGE_UNAVAILABLE / ERROR_SERVER_DISCONNECTED on Android 12-16).
 * 2. Fall back across ranked RecognitionService providers with a brief reset delay
 *    to avoid ERROR_RECOGNIZER_BUSY / ERROR_CLIENT.
 * 3. Cache whichever `(service, locale)` actually returns speech so subsequent
 *    hands-free Alexa turns start instantly with zero errors.
 * 4. If native SpeechRecognizer fails with missing-language/service errors and a Groq
 *    or Gemini key is configured, transparently switch to cloud AudioRecord transcription
 *    (Groq Whisper with Gemini multimodal audio fallback).
 */
class VoiceController(private val context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsHasSpanish = false
    private var speechRecognizer: SpeechRecognizer? = null
    private val cloudTranscriber = CloudVoiceTranscriber(appContext)
    private val customVoiceClient = CustomVoiceClient()
    private val voiceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaPlayer: MediaPlayer? = null
    private var activeTempAudioFile: File? = null
    private var activeCustomSpeakJob: Job? = null
    private var speakSession = 0

    private var pendingOnDone: (() -> Unit)? = null
    private var pendingUtteranceId: String? = null
    private var ttsWatchdogRunnable: Runnable? = null

    private var activeListenSession = 0
    private var cloudKeysProvider: () -> CloudVoiceKeys = { CloudVoiceKeys() }
    private var customVoiceProvider: () -> CustomVoiceConfig = { CustomVoiceConfig() }
    private var cachedWorkingTarget: ListenTarget? = null
    private var preferCloudStt = false

    private data class ListenTarget(
        val component: ComponentName?,
        val languageTag: String?,
    )

    init {
        initTts()
    }

    fun attachCloudKeysProvider(provider: () -> CloudVoiceKeys) {
        cloudKeysProvider = provider
    }

    fun attachCustomVoiceProvider(provider: () -> CustomVoiceConfig) {
        customVoiceProvider = provider
    }

    fun hasCloudVoiceKeys(): Boolean = cloudKeysProvider().hasAny

    private fun initTts() {
        tts = TextToSpeech(appContext) { status ->
            if (status != TextToSpeech.SUCCESS) {
                ttsReady = false
                return@TextToSpeech
            }
            val engine = tts ?: return@TextToSpeech
            val candidates = buildTtsLocales()
            var pickedSpanish = false

            for (locale in candidates) {
                val res = runCatching { engine.setLanguage(locale) }
                    .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                if (res != TextToSpeech.LANG_MISSING_DATA &&
                    res != TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    val spanishVoices = runCatching {
                        engine.voices?.filter { it.locale?.language.equals("es", ignoreCase = true) }.orEmpty()
                    }.getOrDefault(emptyList())
                    val bestVoice = spanishVoices.firstOrNull { voice ->
                        val features = runCatching { voice.features }.getOrNull().orEmpty()
                        !features.contains(TextToSpeech.Engine.KEY_FEATURE_NETWORK_SYNTHESIS) &&
                            voice.locale?.country.equals(locale.country, ignoreCase = true)
                    } ?: spanishVoices.firstOrNull { voice ->
                        val features = runCatching { voice.features }.getOrNull().orEmpty()
                        !features.contains(TextToSpeech.Engine.KEY_FEATURE_NETWORK_SYNTHESIS)
                    } ?: spanishVoices.firstOrNull()
                    if (bestVoice != null) {
                        runCatching { engine.voice = bestVoice }
                    }
                    pickedSpanish = true
                    break
                }
            }

            // Keep TTS alive with the device default if no local Spanish voice exists
            // so JARVIS still responds verbally instead of blocking Alexa mode.
            if (!pickedSpanish) {
                runCatching { engine.setLanguage(Locale.getDefault()) }
            }

            ttsHasSpanish = pickedSpanish
            runCatching { engine.setPitch(0.95f) }
            runCatching { engine.setSpeechRate(1.03f) }
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    if (utteranceId == null || utteranceId == pendingUtteranceId) {
                        firePendingDone()
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (utteranceId == null || utteranceId == pendingUtteranceId) {
                        firePendingDone()
                    }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    if (utteranceId == null || utteranceId == pendingUtteranceId) {
                        firePendingDone()
                    }
                }
            })
            ttsReady = true
        }
    }

    private fun cancelTtsWatchdog() {
        ttsWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        ttsWatchdogRunnable = null
    }

    private fun scheduleTtsWatchdog() {
        cancelTtsWatchdog()
        val runnable = object : Runnable {
            override fun run() {
                if (pendingOnDone == null) return
                val stillSpeaking = runCatching { tts?.isSpeaking == true }.getOrDefault(false)
                if (!stillSpeaking) {
                    firePendingDone()
                } else {
                    mainHandler.postDelayed(this, 550L)
                }
            }
        }
        ttsWatchdogRunnable = runnable
        // Grace period so TTS has time to spin up audio output before polling isSpeaking
        mainHandler.postDelayed(runnable, 1400L)
    }

    private fun firePendingDone() {
        cancelTtsWatchdog()
        val cb = pendingOnDone
        pendingOnDone = null
        pendingUtteranceId = null
        if (cb != null) {
            // Brief breather after TTS finishes so the microphone does not capture speaker echo
            mainHandler.postDelayed(cb, 320L)
        }
    }

    private fun buildTtsLocales(): List<Locale> {
        val list = mutableListOf<Locale>()
        val device = Locale.getDefault()
        if (device.language.equals("es", ignoreCase = true)) {
            list += device
        }
        list += Locale.forLanguageTag("es-MX")
        list += Locale.forLanguageTag("es-ES")
        list += Locale.forLanguageTag("es-US")
        list += Locale.forLanguageTag("es")
        return list.distinctBy { it.toLanguageTag() }
    }

    @Suppress("DEPRECATION")
    private fun queryRecognitionComponents(): List<ComponentName?> {
        val resolved = runCatching {
            val intent = Intent(RecognitionService.SERVICE_INTERFACE)
            val pm = appContext.packageManager
            val services = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                pm.queryIntentServices(intent, 0)
            }
            services.mapNotNull { info ->
                val si = info.serviceInfo ?: return@mapNotNull null
                if (si.packageName == appContext.packageName) return@mapNotNull null
                ComponentName(si.packageName, si.name)
            }
        }.getOrDefault(emptyList())

        fun priority(pkg: String): Int = when {
            pkg == "com.google.android.googlequicksearchbox" -> 0
            pkg.contains("voicesearch", ignoreCase = true) -> 1
            pkg == "com.google.android.tts" || pkg == "com.google.android.as" -> 4
            else -> 2
        }

        val sorted = resolved
            .distinctBy { "${it.packageName}/${it.className}" }
            .sortedBy { priority(it.packageName) }

        val result = mutableListOf<ComponentName?>()
        // System default recognizer first (most reliable on Android 12-16)
        if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
            result += null
        }
        // Cloud-capable services next (e.g. Google App)
        sorted.filter { priority(it.packageName) <= 2 }.forEach { result += it }
        // On-device-only services last (com.google.android.tts / com.google.android.as)
        sorted.filter { priority(it.packageName) >= 4 }.forEach { result += it }
        return result.distinct()
    }

    private fun buildListenTargets(): List<ListenTarget> {
        val targets = mutableListOf<ListenTarget>()
        val device = Locale.getDefault()
        val deviceIsSpanish = device.language.equals("es", ignoreCase = true)
        val primaryLocales = buildList<String?> {
            if (deviceIsSpanish) {
                add(null)
                add(device.toLanguageTag())
            } else {
                add("es-MX")
                add("es-ES")
                add(null)
            }
            add("es-US")
        }.distinct()

        val compactLocales = buildList<String?> {
            add(null)
            if (deviceIsSpanish) {
                add("es-MX")
            } else {
                add("es-ES")
            }
        }.distinct()

        cachedWorkingTarget?.let { targets += it }

        val components = queryRecognitionComponents()
        components.forEachIndexed { idx, comp ->
            val localesForService = if (idx == 0) primaryLocales else compactLocales
            localesForService.forEach { loc ->
                targets += ListenTarget(component = comp, languageTag = loc)
            }
        }
        return targets.distinct().take(6)
    }

    val needsSpanishTtsPack: Boolean
        get() = ttsReady && !ttsHasSpanish

    private fun releaseMediaPlayer() {
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
        activeTempAudioFile?.let { file ->
            runCatching { if (file.exists()) file.delete() }
        }
        activeTempAudioFile = null
    }

    fun playAudioFile(file: File, onDone: (() -> Unit)? = null) {
        mainHandler.post {
            stopSpeechOnly()
            val mySession = ++speakSession
            pendingOnDone = onDone
            try {
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    setDataSource(file.absolutePath)
                    setOnCompletionListener {
                        if (mySession == speakSession) {
                            releaseMediaPlayer()
                            firePendingDone()
                        }
                    }
                    setOnErrorListener { _, _, _ ->
                        if (mySession == speakSession) {
                            releaseMediaPlayer()
                            firePendingDone()
                        }
                        true
                    }
                    prepare()
                    start()
                }
                mediaPlayer = player
                activeTempAudioFile = file
            } catch (e: Exception) {
                Log.w(TAG, "MediaPlayer failed for custom voice: ${e.message}")
                releaseMediaPlayer()
                runCatching { if (file.exists()) file.delete() }
                firePendingDone()
            }
        }
    }

    private fun stopSpeechOnly() {
        speakSession++
        activeCustomSpeakJob?.cancel()
        activeCustomSpeakJob = null
        pendingOnDone = null
        pendingUtteranceId = null
        cancelTtsWatchdog()
        releaseMediaPlayer()
        runCatching { tts?.stop() }
    }

    suspend fun synthesizeCustomSample(config: CustomVoiceConfig, text: String): Result<File> =
        customVoiceClient.synthesizeToFile(
            config = config,
            text = text,
            cacheDir = File(appContext.cacheDir, "custom_tts"),
        )

    fun speak(text: String, onDone: (() -> Unit)? = null) {
        val clean = text
            .replace(Regex("[#*>`_]+"), " ")
            .replace(Regex("\\[VERIFICAR[^\\]]*]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(1800)
        if (clean.isEmpty()) {
            if (onDone != null) mainHandler.post(onDone)
            return
        }

        val customConfig = customVoiceProvider()
        if (customConfig.enabled && customConfig.isConfigured) {
            stopSpeechOnly()
            val mySession = ++speakSession
            pendingOnDone = onDone
            activeCustomSpeakJob = voiceScope.launch {
                val result = customVoiceClient.synthesizeToFile(
                    config = customConfig,
                    text = clean,
                    cacheDir = File(appContext.cacheDir, "custom_tts"),
                )
                mainHandler.post {
                    if (mySession != speakSession) {
                        result.getOrNull()?.let { f -> runCatching { f.delete() } }
                        return@post
                    }
                    val audioFile = result.getOrNull()
                    if (audioFile != null) {
                        playAudioFile(audioFile, onDone = onDone)
                    } else {
                        Log.w(
                            TAG,
                            "Custom voice failed (${result.exceptionOrNull()?.message}); falling back to Android TTS.",
                        )
                        speakWithSystemTts(clean, onDone)
                    }
                }
            }
            return
        }

        speakWithSystemTts(clean, onDone)
    }

    private fun speakWithSystemTts(clean: String, onDone: (() -> Unit)?) {
        if (!ttsReady || tts == null) {
            if (onDone != null) mainHandler.postDelayed(onDone, 220L)
            return
        }
        val uttId = "jarvis_speech_${System.currentTimeMillis()}"
        pendingOnDone = onDone
        pendingUtteranceId = uttId
        val res = runCatching {
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, uttId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (res == TextToSpeech.ERROR) {
            firePendingDone()
        } else if (onDone != null) {
            scheduleTtsWatchdog()
        }
    }

    fun stopAll() {
        activeListenSession++
        mainHandler.removeCallbacksAndMessages(null)
        cloudTranscriber.cancel()
        stopSpeechOnly()
        runCatching { speechRecognizer?.cancel() }
    }

    /**
     * When using cloud Whisper transcription, lets the user tap stop to immediately
     * transcribe what they already said instead of discarding the clip.
     */
    fun stopListeningOnly() {
        if (cloudTranscriber.isRecording()) {
            cloudTranscriber.stopAndTranscribe()
        } else {
            activeListenSession++
            runCatching { speechRecognizer?.stopListening() }
        }
    }

    fun isUsingCloudWhisper(): Boolean = cloudTranscriber.isRecording()

    fun startListening(
        onStatus: (String) -> Unit,
        onPartial: (String) -> Unit = {},
        onRms: (Float) -> Unit = {},
        onResult: (String) -> Unit,
        onError: (message: String, needsLanguagePackHelp: Boolean, isQuietTimeout: Boolean) -> Unit,
    ) {
        val sessionId = ++activeListenSession
        cloudTranscriber.cancel()

        // If native SpeechRecognizer already failed for lack of a Spanish pack and user has Groq
        // or Gemini key configured, go straight to cloud transcription for smooth Alexa Mode.
        if (preferCloudStt && hasCloudVoiceKeys()) {
            startCloudStt(sessionId, onStatus, onRms, onResult, onError)
            return
        }

        val targets = buildListenTargets()
        if (targets.isEmpty()) {
            if (hasCloudVoiceKeys()) {
                preferCloudStt = true
                startCloudStt(sessionId, onStatus, onRms, onResult, onError)
            } else {
                onError(
                    "Usa el micrófono del sistema o agrega una clave gratis de Groq o Gemini para manos libres.",
                    true,
                    false,
                )
            }
            return
        }

        val hadExistingRecognizer = speechRecognizer != null
        val startBlock = {
            attemptListen(
                sessionId = sessionId,
                targets = targets,
                attemptIndex = 0,
                sawLangMissing = false,
                onStatus = onStatus,
                onPartial = onPartial,
                onRms = onRms,
                onResult = onResult,
                onError = onError,
            )
        }
        if (hadExistingRecognizer) {
            mainHandler.postDelayed(startBlock, 90L)
        } else {
            startBlock()
        }
    }

    private fun startCloudStt(
        sessionId: Int,
        onStatus: (String) -> Unit,
        onRms: (Float) -> Unit,
        onResult: (String) -> Unit,
        onError: (message: String, needsLanguagePackHelp: Boolean, isQuietTimeout: Boolean) -> Unit,
    ) {
        val keys = cloudKeysProvider()
        if (!keys.hasAny) {
            preferCloudStt = false
            onError(
                "Usa el micrófono del sistema o agrega una clave gratis de Groq o Gemini para manos libres.",
                true,
                false,
            )
            return
        }
        cloudTranscriber.start(
            keys = keys,
            onStatus = { status ->
                if (sessionId == activeListenSession) onStatus(status)
            },
            onRms = { rms ->
                if (sessionId == activeListenSession) onRms(rms)
            },
            onResult = { text ->
                if (sessionId == activeListenSession) onResult(text)
            },
            onNoMatch = {
                if (sessionId == activeListenSession) {
                    onError("No te escuché bien. Toca el núcleo o habla de nuevo.", false, true)
                }
            },
            onError = { msg ->
                if (sessionId == activeListenSession) {
                    if (msg.contains("inválida", ignoreCase = true)) {
                        preferCloudStt = false
                    }
                    onError(msg, false, false)
                }
            },
        )
    }

    private fun attemptListen(
        sessionId: Int,
        targets: List<ListenTarget>,
        attemptIndex: Int,
        sawLangMissing: Boolean,
        onStatus: (String) -> Unit,
        onPartial: (String) -> Unit,
        onRms: (Float) -> Unit,
        onResult: (String) -> Unit,
        onError: (message: String, needsLanguagePackHelp: Boolean, isQuietTimeout: Boolean) -> Unit,
    ) {
        if (sessionId != activeListenSession) return
        val target = targets.getOrNull(attemptIndex) ?: return

        try {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = if (target.component != null) {
                SpeechRecognizer.createSpeechRecognizer(appContext, target.component)
            } else {
                SpeechRecognizer.createSpeechRecognizer(appContext)
            }
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (sessionId == activeListenSession) onStatus("Escuchando...")
                }

                override fun onBeginningOfSpeech() {
                    if (sessionId == activeListenSession) onStatus("Te escucho...")
                }

                override fun onRmsChanged(rmsdB: Float) {
                    if (sessionId != activeListenSession) return
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    onRms(normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    if (sessionId != activeListenSession) return
                    onRms(0f)
                    onStatus("Procesando...")
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (sessionId != activeListenSession) return
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!partial.isNullOrBlank()) {
                        cachedWorkingTarget = target
                        onPartial(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit

                override fun onError(error: Int) {
                    if (sessionId != activeListenSession) return
                    onRms(0f)

                    val isLangError = error == ERR_LANG_NOT_SUPPORTED ||
                        error == ERR_LANG_UNAVAILABLE ||
                        error == ERR_CANNOT_CHECK_SUPPORT
                    val isServiceError = error == SpeechRecognizer.ERROR_AUDIO ||
                        error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_SERVER ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                        error == SpeechRecognizer.ERROR_NETWORK ||
                        error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                        error == SpeechRecognizer.ERROR_TOO_MANY_REQUESTS ||
                        error == ERR_SERVER_DISCONNECTED
                    val nextSawLangMissing = sawLangMissing || isLangError
                    Log.w(
                        TAG,
                        "SpeechRecognizer error=$error service=${target.component?.packageName ?: "default"} lang=${target.languageTag ?: "default"}",
                    )

                    // Clear cached target if it started failing
                    if (cachedWorkingTarget == target && (isLangError || isServiceError)) {
                        cachedWorkingTarget = null
                    }

                    // If we already hit a language/service error and have Groq or Gemini configured,
                    // switch straight to cloud transcription after at most one local retry so it feels instant.
                    if ((isLangError || isServiceError) && hasCloudVoiceKeys() && attemptIndex >= 1) {
                        Log.i(TAG, "Switching to cloud voice fallback (error=$error)")
                        if (nextSawLangMissing) preferCloudStt = true
                        startCloudStt(sessionId, onStatus, onRms, onResult, onError)
                        return
                    }

                    val canRetryNext = (isLangError || isServiceError) && attemptIndex + 1 < targets.size
                    if (canRetryNext) {
                        val delayMs = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 260L else 130L
                        mainHandler.postDelayed({
                            attemptListen(
                                sessionId = sessionId,
                                targets = targets,
                                attemptIndex = attemptIndex + 1,
                                sawLangMissing = nextSawLangMissing,
                                onStatus = onStatus,
                                onPartial = onPartial,
                                onRms = onRms,
                                onResult = onResult,
                                onError = onError,
                            )
                        }, delayMs)
                        return
                    }

                    if ((nextSawLangMissing || isServiceError) && hasCloudVoiceKeys()) {
                        Log.i(TAG, "Switching to cloud voice fallback at end of targets (error=$error)")
                        if (nextSawLangMissing) preferCloudStt = true
                        startCloudStt(sessionId, onStatus, onRms, onResult, onError)
                        return
                    }

                    val isQuietTimeout = error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    val needsPack = (nextSawLangMissing || isServiceError) && !isQuietTimeout &&
                        error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS &&
                        error != SpeechRecognizer.ERROR_NETWORK &&
                        error != SpeechRecognizer.ERROR_NETWORK_TIMEOUT
                    val message = when {
                        isQuietTimeout -> "No te escuché bien. Toca el núcleo o habla de nuevo."
                        error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Falta permiso de micrófono."
                        error == SpeechRecognizer.ERROR_NETWORK ||
                            error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Sin conexión para reconocimiento de voz en línea. Revisa tu red."
                        needsPack ->
                            "Usa el micrófono del sistema o configura Groq/Gemini gratis para manos libres."
                        else -> "No se pudo reconocer la voz. Toca para intentar de nuevo."
                    }
                    onError(message, needsPack, isQuietTimeout)
                }

                override fun onResults(results: Bundle?) {
                    if (sessionId != activeListenSession) return
                    onRms(0f)
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!spoken.isNullOrBlank()) {
                        cachedWorkingTarget = target
                        onResult(spoken)
                    } else {
                        onError("No se detectó voz. Intenta de nuevo.", false, true)
                    }
                }
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
                if (target.languageTag != null) {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, target.languageTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, target.languageTag)
                }
            }
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            if (attemptIndex + 1 < targets.size) {
                mainHandler.postDelayed({
                    attemptListen(
                        sessionId = sessionId,
                        targets = targets,
                        attemptIndex = attemptIndex + 1,
                        sawLangMissing = sawLangMissing,
                        onStatus = onStatus,
                        onPartial = onPartial,
                        onRms = onRms,
                        onResult = onResult,
                        onError = onError,
                    )
                }, 130L)
            } else if (hasCloudVoiceKeys()) {
                preferCloudStt = true
                startCloudStt(sessionId, onStatus, onRms, onResult, onError)
            } else {
                onRms(0f)
                onError("Usa el micrófono del sistema o configura Groq/Gemini gratis para manos libres.", true, false)
            }
        }
    }

    fun buildSystemSpeechIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
        )
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Habla con JARVIS...")
    }

    fun openVoiceSettings() {
        val voiceInputIntent = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ttsIntent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching { appContext.startActivity(voiceInputIntent) }.isSuccess
        if (!launched) {
            runCatching { appContext.startActivity(ttsIntent) }
        }
    }

    fun release() {
        activeListenSession++
        mainHandler.removeCallbacksAndMessages(null)
        cloudTranscriber.cancel()
        stopSpeechOnly()
        voiceScope.cancel()
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
