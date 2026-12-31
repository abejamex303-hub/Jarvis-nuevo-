package com.example.core

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "CustomVoiceClient"
private const val PREFS_NAME = "jarvis_custom_voice_prefs"
private const val KEY_ENABLED = "enabled"
private const val KEY_PROVIDER = "provider"
private const val KEY_ENDPOINT = "endpoint"
private const val KEY_API_KEY = "api_key"
private const val KEY_VOICE_ID = "voice_id"
private const val KEY_MODEL = "model"
private const val KEY_SPEED = "speed"

enum class CustomVoiceProvider(
    val label: String,
    val shortLabel: String,
    val defaultEndpoint: String,
    val defaultModel: String,
    val endpointHint: String,
    val keyRequired: Boolean,
    val description: String,
) {
    GEA_STUDIO(
        label = "GEA Voice Studio",
        shortLabel = "GEA",
        defaultEndpoint = "",
        defaultModel = "",
        endpointHint = "https://tu-servidor/v1/tts",
        keyRequired = false,
        description = "Envía POST JSON {text, voice_id, language, speed} a tu servidor HTTPS de gea-voice-studio y reproduce el audio MP3 o WAV devuelto.",
    ),
    OPENAI_COMPATIBLE(
        label = "OpenAI / Compatible",
        shortLabel = "OpenAI TTS",
        defaultEndpoint = "https://api.openai.com/v1/audio/speech",
        defaultModel = "tts-1",
        endpointHint = "https://api.openai.com/v1/audio/speech",
        keyRequired = true,
        description = "Compatible con OpenAI y servidores locales que expongan /v1/audio/speech (devuelve MP3).",
    ),
    ELEVENLABS(
        label = "ElevenLabs",
        shortLabel = "ElevenLabs",
        defaultEndpoint = "https://api.elevenlabs.io/v1/text-to-speech",
        defaultModel = "eleven_multilingual_v2",
        endpointHint = "https://api.elevenlabs.io/v1/text-to-speech",
        keyRequired = true,
        description = "Ideal para voces clonadas en español. Ingresa tu clave API y el ID de voz.",
    ),
}

data class CustomVoiceConfig(
    val enabled: Boolean = false,
    val provider: CustomVoiceProvider = CustomVoiceProvider.GEA_STUDIO,
    val endpoint: String = "",
    val apiKey: String = "",
    val voiceId: String = "",
    val model: String = "",
    val speed: Float = 1.0f,
) {
    val cleanEndpoint: String
        get() = endpoint.trim()

    val cleanApiKey: String
        get() = apiKey.trim()
            .removePrefix("Bearer ")
            .removePrefix("bearer ")
            .replace(Regex("\\s+"), "")

    val hasValidHttpsUrl: Boolean
        get() = cleanEndpoint.startsWith("https://", ignoreCase = true) && cleanEndpoint.length > 10

    val isConfigured: Boolean
        get() {
            if (!hasValidHttpsUrl) return false
            return when (provider) {
                CustomVoiceProvider.GEA_STUDIO -> true
                CustomVoiceProvider.OPENAI_COMPATIBLE -> cleanApiKey.isNotBlank()
                CustomVoiceProvider.ELEVENLABS -> cleanApiKey.isNotBlank() && (
                    voiceId.isNotBlank() ||
                        cleanEndpoint.substringAfter("/text-to-speech/", "").isNotBlank()
                    )
            }
        }
}

class CustomVoiceStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): CustomVoiceConfig {
        val rawProvider = prefs.getString(KEY_PROVIDER, CustomVoiceProvider.GEA_STUDIO.name).orEmpty()
        val provider = runCatching { CustomVoiceProvider.valueOf(rawProvider) }
            .getOrDefault(CustomVoiceProvider.GEA_STUDIO)
        return CustomVoiceConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            provider = provider,
            endpoint = prefs.getString(KEY_ENDPOINT, provider.defaultEndpoint).orEmpty(),
            apiKey = prefs.getString(KEY_API_KEY, "").orEmpty(),
            voiceId = prefs.getString(KEY_VOICE_ID, "").orEmpty(),
            model = prefs.getString(KEY_MODEL, provider.defaultModel).orEmpty(),
            speed = prefs.getFloat(KEY_SPEED, 1.0f).coerceIn(0.7f, 1.4f),
        )
    }

    fun save(config: CustomVoiceConfig) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putString(KEY_PROVIDER, config.provider.name)
            .putString(KEY_ENDPOINT, config.cleanEndpoint)
            .putString(KEY_API_KEY, config.cleanApiKey)
            .putString(KEY_VOICE_ID, config.voiceId.trim())
            .putString(KEY_MODEL, config.model.trim())
            .putFloat(KEY_SPEED, config.speed.coerceIn(0.7f, 1.4f))
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}

/**
 * Downloads synthesized speech (MP3/WAV/OGG) from a custom HTTPS TTS endpoint
 * such as a deployed GEA Voice Studio backend, OpenAI-compatible server, or ElevenLabs.
 */
class CustomVoiceClient {
    suspend fun synthesizeToFile(
        config: CustomVoiceConfig,
        text: String,
        cacheDir: File,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanText = text.trim().take(1800)
            require(cleanText.isNotEmpty()) { "No hay texto para sintetizar." }
            require(config.hasValidHttpsUrl) {
                "La URL del servidor de voz debe empezar con https://."
            }
            if (config.provider.keyRequired) {
                require(config.cleanApiKey.isNotBlank()) {
                    "Falta la clave API de ${config.provider.shortLabel}."
                }
            }

            val targetUrl = resolveEndpointUrl(config)
            val payload = buildPayload(config, cleanText)
            val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 45_000
                doOutput = true
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "audio/mpeg, audio/wav, audio/ogg, audio/*, application/octet-stream")
                if (config.provider == CustomVoiceProvider.ELEVENLABS) {
                    setRequestProperty("xi-api-key", config.cleanApiKey)
                } else if (config.cleanApiKey.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${config.cleanApiKey}")
                }
            }

            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                    writer.flush()
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val errBody = conn.errorStream?.let {
                        BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
                    }.orEmpty()
                    Log.w(TAG, "${config.provider.shortLabel} TTS HTTP $code: ${errBody.take(240)}")
                    val detail = runCatching {
                        val obj = JSONObject(errBody)
                        obj.optJSONObject("error")?.optString("message")
                            ?: obj.optString("detail").takeIf { it.isNotBlank() }
                            ?: obj.optString("message").takeIf { it.isNotBlank() }
                    }.getOrNull()?.take(110)
                    val suffix = if (!detail.isNullOrBlank()) " ($detail)" else ""
                    throw IllegalStateException(
                        when (code) {
                            401, 403 -> "Clave API inválida o sin permisos en ${config.provider.shortLabel} (HTTP $code)$suffix."
                            404 -> "Endpoint de voz no encontrado (HTTP 404)$suffix. Revisa la URL."
                            429 -> "Se alcanzó el límite de cuota en ${config.provider.shortLabel} (HTTP 429)."
                            500, 502, 503, 504 -> "Servidor de voz temporalmente no disponible (HTTP $code)."
                            else -> "Error en servidor de voz (HTTP $code)$suffix."
                        },
                    )
                }

                val contentType = conn.contentType.orEmpty().lowercase()
                if (contentType.contains("application/json") || contentType.contains("text/html")) {
                    val snippet = conn.inputStream?.let {
                        BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
                    }.orEmpty().take(120)
                    throw IllegalStateException("El servidor no devolvió audio ($contentType): $snippet")
                }

                val bytes = conn.inputStream.use { it.readBytes() }
                check(bytes.size >= 128) { "El servidor devolvió un audio vacío o muy corto." }

                val ext = detectExtension(contentType, bytes)
                if (!cacheDir.exists()) cacheDir.mkdirs()
                val outFile = File(cacheDir, "jarvis_tts_${System.currentTimeMillis()}.$ext")
                FileOutputStream(outFile).use { fos ->
                    fos.write(bytes)
                    fos.flush()
                }
                outFile
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun resolveEndpointUrl(config: CustomVoiceConfig): String {
        val base = config.cleanEndpoint.trimEnd('/')
        return when (config.provider) {
            CustomVoiceProvider.ELEVENLABS -> {
                val id = config.voiceId.trim()
                if (id.isNotBlank() && !base.endsWith("/$id") && base.endsWith("/text-to-speech")) {
                    "$base/$id"
                } else {
                    base
                }
            }
            CustomVoiceProvider.GEA_STUDIO,
            CustomVoiceProvider.OPENAI_COMPATIBLE,
            -> base
        }
    }

    private fun buildPayload(config: CustomVoiceConfig, text: String): JSONObject {
        val speed = config.speed.coerceIn(0.7f, 1.4f).toDouble()
        return when (config.provider) {
            CustomVoiceProvider.GEA_STUDIO -> JSONObject().apply {
                put("text", text)
                put("language", "es")
                put("speed", speed)
                if (config.voiceId.isNotBlank()) put("voice_id", config.voiceId.trim())
                if (config.model.isNotBlank()) put("model", config.model.trim())
            }
            CustomVoiceProvider.OPENAI_COMPATIBLE -> JSONObject().apply {
                put("model", config.model.trim().ifBlank { "tts-1" })
                put("input", text)
                put("voice", config.voiceId.trim().ifBlank { "alloy" })
                put("response_format", "mp3")
                put("speed", speed)
            }
            CustomVoiceProvider.ELEVENLABS -> JSONObject().apply {
                put("text", text)
                put("model_id", config.model.trim().ifBlank { "eleven_multilingual_v2" })
            }
        }
    }

    private fun detectExtension(contentType: String, bytes: ByteArray): String {
        if (bytes.size >= 4 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
        ) {
            return "wav"
        }
        if (bytes.size >= 4 &&
            bytes[0] == 'O'.code.toByte() &&
            bytes[1] == 'g'.code.toByte() &&
            bytes[2] == 'g'.code.toByte() &&
            bytes[3] == 'S'.code.toByte()
        ) {
            return "ogg"
        }
        return when {
            contentType.contains("wav") -> "wav"
            contentType.contains("ogg") -> "ogg"
            else -> "mp3"
        }
    }
}
