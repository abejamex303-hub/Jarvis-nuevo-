package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.math.sqrt

private const val TAG = "CloudVoiceTranscriber"
private const val GROQ_TRANSCRIBE_URL = "https://api.groq.com/openai/v1/audio/transcriptions"
private const val GROQ_WHISPER_MODEL = "whisper-large-v3-turbo"
private const val SAMPLE_RATE = 16_000
private const val MAX_RECORD_MS = 16_000L
private const val NO_SPEECH_TIMEOUT_MS = 7_500L
private const val TRAILING_SILENCE_MS = 1_300L
private const val MIN_SPEECH_BYTES = SAMPLE_RATE * 2 / 4 // ~250ms minimum speech buffer

data class CloudVoiceKeys(
    val groqKey: String = "",
    val geminiKey: String = "",
    val geminiModel: String = SecondaryProvider.GEMINI_FLASH.defaultModel,
) {
    val cleanGroqKey: String
        get() = groqKey.trim().removePrefix("Bearer ").removePrefix("bearer ").replace(Regex("\\s+"), "")

    val cleanGeminiKey: String
        get() = geminiKey.trim().removePrefix("Bearer ").removePrefix("bearer ").replace(Regex("\\s+"), "")

    val hasAny: Boolean
        get() = cleanGroqKey.isNotBlank() || cleanGeminiKey.isNotBlank()
}

/**
 * Records Spanish speech via AudioRecord and transcribes it through Groq Whisper
 * and/or Gemini multimodal audio when the Android device lacks a working Spanish
 * SpeechRecognizer pack.
 */
class CloudVoiceTranscriber(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val activeFlag = AtomicBoolean(false)
    private val forceStopFlag = AtomicBoolean(false)

    @Volatile
    private var workerSession = 0

    fun isRecording(): Boolean = activeFlag.get()

    fun stopAndTranscribe() {
        if (activeFlag.get()) {
            forceStopFlag.set(true)
        }
    }

    fun cancel() {
        workerSession++
        activeFlag.set(false)
        forceStopFlag.set(false)
    }

    @SuppressLint("MissingPermission")
    fun start(
        keys: CloudVoiceKeys,
        onStatus: (String) -> Unit,
        onRms: (Float) -> Unit,
        onResult: (String) -> Unit,
        onNoMatch: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!keys.hasAny) {
            mainHandler.post { onError("Configura una clave gratis de Groq o Gemini para voz en la nube.") }
            return
        }

        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            mainHandler.post { onError("Falta permiso de micrófono.") }
            return
        }

        cancel()
        val sessionId = ++workerSession
        activeFlag.set(true)
        forceStopFlag.set(false)

        thread(name = "jarvis_cloud_stt_$sessionId", isDaemon = true) {
            var recorder: AudioRecord? = null
            try {
                val minBuf = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
                if (minBuf <= 0) {
                    postIfActive(sessionId) { onError("No se pudo inicializar el micrófono.") }
                    return@thread
                }
                val bufferSize = (minBuf * 2).coerceAtLeast(SAMPLE_RATE / 2)
                recorder = createRecorder(bufferSize)
                if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                    postIfActive(sessionId) { onError("El micrófono no está disponible en este momento.") }
                    return@thread
                }

                val pcmStream = ByteArrayOutputStream(SAMPLE_RATE * 2 * 6)
                val readBuffer = ShortArray(1024)
                val byteBuffer = ByteArray(readBuffer.size * 2)

                recorder.startRecording()
                postIfActive(sessionId) { onStatus("Escuchando...") }

                val startMs = System.currentTimeMillis()
                var lastSpeechMs = startMs
                var lastRmsPostMs = 0L
                var speechStarted = false
                var loudFrames = 0
                var ambientFloor = 0.024f
                var calibrationFrames = 0
                var ambientSum = 0f

                while (sessionId == workerSession && activeFlag.get()) {
                    val readCount = recorder.read(readBuffer, 0, readBuffer.size)
                    if (readCount <= 0) {
                        if (readCount == AudioRecord.ERROR_INVALID_OPERATION ||
                            readCount == AudioRecord.ERROR_BAD_VALUE
                        ) {
                            break
                        }
                        continue
                    }

                    // Convert ShortArray -> little-endian PCM16 ByteArray and compute RMS
                    var sumSq = 0.0
                    for (i in 0 until readCount) {
                        val s = readBuffer[i]
                        val v = s / 32768.0
                        sumSq += v * v
                        val byteIdx = i * 2
                        byteBuffer[byteIdx] = (s.toInt() and 0xFF).toByte()
                        byteBuffer[byteIdx + 1] = ((s.toInt() ushr 8) and 0xFF).toByte()
                    }
                    pcmStream.write(byteBuffer, 0, readCount * 2)

                    val rmsRaw = sqrt(sumSq / readCount).toFloat()
                    val now = System.currentTimeMillis()
                    val elapsed = now - startMs

                    if (elapsed < 300L && !speechStarted) {
                        ambientSum += rmsRaw
                        calibrationFrames++
                        ambientFloor = (ambientSum / calibrationFrames).coerceIn(0.010f, 0.10f)
                    }

                    val speechThreshold = (ambientFloor * 2.0f).coerceIn(0.016f, 0.18f)
                    val normalizedRms = ((rmsRaw - ambientFloor * 0.5f) / 0.18f).coerceIn(0f, 1f)
                    if (now - lastRmsPostMs >= 65L) {
                        lastRmsPostMs = now
                        postIfActive(sessionId) { onRms(normalizedRms) }
                    }

                    if (rmsRaw >= speechThreshold) {
                        loudFrames++
                        lastSpeechMs = now
                        if (!speechStarted && loudFrames >= 2) {
                            speechStarted = true
                            postIfActive(sessionId) { onStatus("Te escucho...") }
                        }
                    } else if (!speechStarted) {
                        loudFrames = 0
                    }

                    val userStopped = forceStopFlag.get()
                    val trailingSilence = speechStarted && (now - lastSpeechMs >= TRAILING_SILENCE_MS)
                    val noSpeechTimeout = !speechStarted && (elapsed >= NO_SPEECH_TIMEOUT_MS)
                    val hitMaxLength = elapsed >= MAX_RECORD_MS

                    if (userStopped || trailingSilence || noSpeechTimeout || hitMaxLength) {
                        break
                    }
                }

                runCatching { recorder.stop() }
                postIfActive(sessionId) { onRms(0f) }

                if (sessionId != workerSession || !activeFlag.get()) return@thread

                val pcmBytes = pcmStream.toByteArray()
                if ((!speechStarted && !forceStopFlag.get()) || pcmBytes.size < MIN_SPEECH_BYTES) {
                    activeFlag.set(false)
                    postIfActive(sessionId) { onNoMatch() }
                    return@thread
                }

                postIfActive(sessionId) { onStatus("Procesando voz...") }
                val wavBytes = wrapPcmAsWav(pcmBytes, SAMPLE_RATE, 1, 16)
                val transcript = transcribeWithFallback(keys, wavBytes)

                activeFlag.set(false)
                if (sessionId != workerSession) return@thread

                if (transcript.isNotBlank()) {
                    postIfActive(sessionId) { onResult(transcript) }
                } else {
                    postIfActive(sessionId) { onNoMatch() }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Cloud voice transcription error", e)
                activeFlag.set(false)
                postIfActive(sessionId) {
                    onRms(0f)
                    onError(e.message ?: "No se pudo transcribir el audio.")
                }
            } finally {
                runCatching { recorder?.release() }
                if (sessionId == workerSession) {
                    activeFlag.set(false)
                    forceStopFlag.set(false)
                }
            }
        }
    }

    private fun transcribeWithFallback(keys: CloudVoiceKeys, wavBytes: ByteArray): String {
        val errors = mutableListOf<String>()

        val groqKey = keys.cleanGroqKey
        if (groqKey.isNotBlank()) {
            try {
                return uploadToGroqWhisper(groqKey, wavBytes)
            } catch (e: Exception) {
                Log.w(TAG, "Groq Whisper failed: ${e.message}")
                errors += e.message ?: "Error en Groq Whisper"
            }
        }

        val geminiKey = keys.cleanGeminiKey
        if (geminiKey.isNotBlank()) {
            try {
                return uploadToGeminiAudio(geminiKey, keys.geminiModel, wavBytes)
            } catch (e: Exception) {
                Log.w(TAG, "Gemini audio transcription failed: ${e.message}")
                errors += e.message ?: "Error en voz de Gemini"
            }
        }

        throw IllegalStateException(
            errors.lastOrNull() ?: "No se pudo transcribir el audio.",
        )
    }

    @SuppressLint("MissingPermission")
    private fun createRecorder(bufferSize: Int): AudioRecord? {
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.DEFAULT,
        )
        for (source in sources) {
            val candidate = runCatching {
                AudioRecord(
                    source,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate
            }
            runCatching { candidate?.release() }
        }
        return null
    }

    private fun postIfActive(sessionId: Int, block: () -> Unit) {
        if (sessionId != workerSession) return
        mainHandler.post {
            if (sessionId == workerSession) block()
        }
    }

    private fun wrapPcmAsWav(pcm: ByteArray, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val totalDataLen = pcm.size + 36
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcm.size)
        }.array()
        return ByteArray(header.size + pcm.size).also { out ->
            System.arraycopy(header, 0, out, 0, header.size)
            System.arraycopy(pcm, 0, out, header.size, pcm.size)
        }
    }

    private fun uploadToGroqWhisper(apiKey: String, wavBytes: ByteArray): String {
        val boundary = "----JarvisBoundary${UUID.randomUUID().toString().replace("-", "")}"
        val lineEnd = "\r\n"
        val conn = (URL(GROQ_TRANSCRIBE_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 30_000
            doOutput = true
            useCaches = false
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }

        try {
            DataOutputStream(conn.outputStream).use { out ->
                fun writeField(name: String, value: String) {
                    out.writeBytes("--$boundary$lineEnd")
                    out.writeBytes("Content-Disposition: form-data; name=\"$name\"$lineEnd$lineEnd")
                    out.write(value.toByteArray(Charsets.UTF_8))
                    out.writeBytes(lineEnd)
                }

                writeField("model", GROQ_WHISPER_MODEL)
                writeField("language", "es")
                writeField("response_format", "json")
                writeField("temperature", "0")

                out.writeBytes("--$boundary$lineEnd")
                out.writeBytes(
                    "Content-Disposition: form-data; name=\"file\"; filename=\"voice.wav\"$lineEnd",
                )
                out.writeBytes("Content-Type: audio/wav$lineEnd$lineEnd")
                out.write(wavBytes)
                out.writeBytes(lineEnd)
                out.writeBytes("--$boundary--$lineEnd")
                out.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
            }.orEmpty()

            if (code !in 200..299) {
                val detail = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }?.take(100)
                throw IllegalStateException(
                    when (code) {
                        401, 403 -> "Clave de Groq inválida para reconocimiento de voz."
                        429 -> "Límite temporal alcanzado en voz de Groq."
                        else -> detail ?: "Error al transcribir audio (HTTP $code)."
                    },
                )
            }

            return JSONObject(body).optString("text").trim()
        } finally {
            conn.disconnect()
        }
    }

    private fun uploadToGeminiAudio(apiKey: String, preferredModel: String, wavBytes: ByteArray): String {
        val candidates = listOf(
            preferredModel.trim().takeIf { it.startsWith("gemini", ignoreCase = true) },
            SecondaryProvider.GEMINI_FLASH.defaultModel,
            "gemini-2.0-flash",
        ).filterNotNull().distinct()

        val audioBase64 = Base64.encodeToString(wavBytes, Base64.NO_WRAP)
        var lastError: String? = null

        for (model in candidates) {
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", apiKey)
            }
            try {
                val payload = JSONObject().apply {
                    put(
                        "contents",
                        JSONArray().put(
                            JSONObject().put(
                                "parts",
                                JSONArray()
                                    .put(
                                        JSONObject().put(
                                            "text",
                                            "Transcribe exactamente lo que se dice en español en este audio. Devuelve únicamente el texto transcrito, sin comillas ni explicaciones. Si no hay voz clara, responde vacío.",
                                        ),
                                    )
                                    .put(
                                        JSONObject().put(
                                            "inline_data",
                                            JSONObject()
                                                .put("mime_type", "audio/wav")
                                                .put("data", audioBase64),
                                        ),
                                    ),
                            ),
                        ),
                    )
                    put(
                        "generationConfig",
                        JSONObject()
                            .put("temperature", 0)
                            .put("maxOutputTokens", 256),
                    )
                }

                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                    writer.flush()
                }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.let {
                    BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
                }.orEmpty()

                if (code in 200..299) {
                    val text = runCatching {
                        JSONObject(body)
                            .optJSONArray("candidates")
                            ?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")
                            ?.optJSONObject(0)
                            ?.optString("text")
                    }.getOrNull().orEmpty().trim()
                    return text.trim('"', '“', '”', '\'', ' ')
                }

                val detail = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }?.take(100)
                lastError = when (code) {
                    401, 403 -> "Clave de Gemini inválida para reconocimiento de voz."
                    429 -> "Límite temporal alcanzado en voz de Gemini."
                    else -> detail ?: "Error al transcribir con Gemini (HTTP $code)."
                }
                if (code == 401 || code == 403) break
            } finally {
                conn.disconnect()
            }
        }

        throw IllegalStateException(lastError ?: "No se pudo transcribir el audio con Gemini.")
    }
}
