package com.example.core

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Spanish Speech-to-Text (live partials & RMS meter) and Iron Man-cadence TTS with completion callback. */
class VoiceController(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingOnDone: (() -> Unit)? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                val locale = Locale.forLanguageTag("es-MX")
                val result = engine.setLanguage(locale)
                if (result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    val offlineVoice = engine.voices?.firstOrNull { voice ->
                        voice.locale.language == "es" &&
                            !voice.features.contains(TextToSpeech.Engine.KEY_FEATURE_NETWORK_SYNTHESIS)
                    }
                    if (offlineVoice != null) engine.voice = offlineVoice
                    engine.setPitch(0.94f)
                    engine.setSpeechRate(1.03f)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) = Unit
                        override fun onDone(utteranceId: String?) {
                            val cb = pendingOnDone
                            pendingOnDone = null
                            if (cb != null) mainHandler.post(cb)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            pendingOnDone = null
                        }
                    })
                    ttsReady = true
                }
            }
        }
    }

    fun speak(text: String, onDone: (() -> Unit)? = null) {
        if (!ttsReady) {
            onDone?.invoke()
            return
        }
        val clean = text
            .replace(Regex("[#*>`_]+"), " ")
            .replace(Regex("\\[VERIFICAR[^\\]]*\\]"), "")
            .trim()
            .take(1800)
        if (clean.isNotEmpty()) {
            pendingOnDone = onDone
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "jarvis_speech_${System.currentTimeMillis()}")
        } else {
            onDone?.invoke()
        }
    }

    fun stopAll() {
        pendingOnDone = null
        tts?.stop()
        runCatching { speechRecognizer?.cancel() }
    }

    fun startListening(
        onStatus: (String) -> Unit,
        onPartial: (String) -> Unit = {},
        onRms: (Float) -> Unit = {},
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Este dispositivo no tiene un servicio de reconocimiento de voz disponible.")
            return
        }
        try {
            speechRecognizer?.destroy()
            speechRecognizer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = onStatus("Escuchando...")
                override fun onBeginningOfSpeech() = onStatus("Capturando tu orden...")
                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    onRms(normalized)
                }
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() {
                    onRms(0f)
                    onStatus("Procesando orden...")
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!partial.isNullOrBlank()) onPartial(partial)
                }
                override fun onEvent(eventType: Int, params: Bundle?) = Unit

                override fun onError(error: Int) {
                    onRms(0f)
                    val message = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                        -> "No te escuché. Intentá de nuevo."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Falta permiso de micrófono."
                        12, 13 ->
                            "Instalá el paquete de voz en español para usarlo sin internet."
                        else -> "No se pudo reconocer la voz (código $error)."
                    }
                    onError(message)
                }

                override fun onResults(results: Bundle?) {
                    onRms(0f)
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!spoken.isNullOrBlank()) {
                        onResult(spoken)
                    } else {
                        onError("No se detectó texto.")
                    }
                }
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            onRms(0f)
            onError("No se pudo iniciar el micrófono: ${e.message}")
        }
    }

    fun release() {
        pendingOnDone = null
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
