package com.example.core

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "SecondaryAiClient"
private const val PREFS_NAME = "jarvis_secondary_ai_prefs"
private const val KEY_PROVIDER = "provider"
private const val KEY_ENDPOINT = "endpoint"
private const val KEY_MODEL = "model"
private const val KEY_API_KEY = "api_key"
private const val KEY_API_KEY_GROQ = "api_key_groq"
private const val KEY_API_KEY_GEMINI = "api_key_gemini"
private const val KEY_AUTO_FALLBACK = "auto_fallback"
private const val KEY_PREFER_SECONDARY = "prefer_secondary"

enum class SecondaryProvider(
    val label: String,
    val shortLabel: String,
    val family: String,
    val keyHint: String,
    val keyLabel: String,
    val defaultEndpoint: String,
    val defaultModel: String,
    val consoleUrl: String,
    val hint: String,
) {
    GROQ_GPT_OSS_120B(
        label = "Groq Gratis (120B)",
        shortLabel = "Groq",
        family = "GROQ",
        keyHint = "Pega tu clave gratis (gsk_...)",
        keyLabel = "Clave API gratis de Groq (gsk_...)",
        defaultEndpoint = "https://api.groq.com/openai/v1/chat/completions",
        defaultModel = "openai/gpt-oss-120b",
        consoleUrl = "https://console.groq.com/keys",
        hint = "GRATIS sin tarjeta · 200.000 tokens/día · Alta calidad para manuales",
    ),
    GROQ_QWEN(
        label = "Groq Gratis (Qwen)",
        shortLabel = "Groq",
        family = "GROQ",
        keyHint = "Pega tu clave gratis (gsk_...)",
        keyLabel = "Clave API gratis de Groq (gsk_...)",
        defaultEndpoint = "https://api.groq.com/openai/v1/chat/completions",
        defaultModel = "qwen/qwen3.8-27b",
        consoleUrl = "https://console.groq.com/keys",
        hint = "GRATIS sin tarjeta · Otros 200.000 tokens/día · Muy rápido",
    ),
    GEMINI_FLASH(
        label = "Gemini 3.5 Lite",
        shortLabel = "Gemini",
        family = "GEMINI",
        keyHint = "Pega tu clave de Gemini (AIza...)",
        keyLabel = "Clave API de Gemini (AIza...)",
        defaultEndpoint = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
        defaultModel = "gemini-3.5-flash-lite",
        consoleUrl = "https://aistudio.google.com/apikey",
        hint = "Cuota gratis con tu cuenta Google · Ideal como respaldo rápido",
    ),
    GEMINI_PRO(
        label = "Gemini 4 Hydrogen",
        shortLabel = "Gemini",
        family = "GEMINI",
        keyHint = "Pega tu clave de Gemini (AIza...)",
        keyLabel = "Clave API de Gemini (AIza...)",
        defaultEndpoint = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
        defaultModel = "gemini-4-hydrogen",
        consoleUrl = "https://aistudio.google.com/apikey",
        hint = "Mayor profundidad editorial con tu propia cuenta Google",
    ),
}

data class SecondaryAiConfig(
    val provider: SecondaryProvider = SecondaryProvider.GROQ_GPT_OSS_120B,
    val endpoint: String = SecondaryProvider.GROQ_GPT_OSS_120B.defaultEndpoint,
    val model: String = SecondaryProvider.GROQ_GPT_OSS_120B.defaultModel,
    val apiKey: String = "",
    val autoFallback: Boolean = true,
    val preferSecondary: Boolean = false,
) {
    val isConfigured: Boolean
        get() = apiKey.isNotBlank() &&
            endpoint.trim().startsWith("https://", ignoreCase = true) &&
            model.isNotBlank()
}

class SecondaryAiStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun keyPrefName(family: String): String =
        if (family == "GEMINI") KEY_API_KEY_GEMINI else KEY_API_KEY_GROQ

    fun loadKeysByFamily(): Map<String, String> {
        val groqKey = prefs.getString(KEY_API_KEY_GROQ, "").orEmpty()
        val geminiKey = prefs.getString(KEY_API_KEY_GEMINI, "").orEmpty()
        return mapOf(
            "GROQ" to groqKey,
            "GEMINI" to geminiKey,
        )
    }

    fun load(): SecondaryAiConfig {
        val rawProvider = prefs.getString(KEY_PROVIDER, SecondaryProvider.GROQ_GPT_OSS_120B.name).orEmpty()
        val parsed = runCatching { SecondaryProvider.valueOf(rawProvider) }.getOrNull()
        val provider = parsed ?: SecondaryProvider.GROQ_GPT_OSS_120B
        val storedEndpoint = prefs.getString(KEY_ENDPOINT, provider.defaultEndpoint).orEmpty()
        val storedModel = prefs.getString(KEY_MODEL, provider.defaultModel).orEmpty()
        val isLegacyProvider = parsed == null
        val endpoint = if (isLegacyProvider || storedEndpoint.isBlank()) provider.defaultEndpoint else storedEndpoint
        val model = if (isLegacyProvider || storedModel.isBlank()) provider.defaultModel else storedModel
        val keys = loadKeysByFamily()
        val apiKey = if (isLegacyProvider) "" else keys[provider.family].orEmpty()
        val autoFallback = prefs.getBoolean(KEY_AUTO_FALLBACK, true)
        val preferSecondary = if (isLegacyProvider) false else prefs.getBoolean(KEY_PREFER_SECONDARY, false)
        return SecondaryAiConfig(
            provider = provider,
            endpoint = endpoint,
            model = model,
            apiKey = apiKey,
            autoFallback = autoFallback,
            preferSecondary = preferSecondary,
        )
    }

    fun save(config: SecondaryAiConfig) {
        val cleanKey = config.apiKey.trim()
        prefs.edit()
            .putString(KEY_PROVIDER, config.provider.name)
            .putString(KEY_ENDPOINT, config.endpoint.trim())
            .putString(KEY_MODEL, config.model.trim())
            .putString(keyPrefName(config.provider.family), cleanKey)
            .putString(KEY_API_KEY, cleanKey)
            .putBoolean(KEY_AUTO_FALLBACK, config.autoFallback)
            .putBoolean(KEY_PREFER_SECONDARY, config.preferSecondary)
            .apply()
    }

    fun clearKey(family: String) {
        prefs.edit()
            .remove(keyPrefName(family))
            .remove(KEY_API_KEY)
            .putBoolean(KEY_PREFER_SECONDARY, false)
            .apply()
    }
}

class SecondaryAiClient {
    private var backupKeyProvider: (() -> Map<String, String>)? = null

    fun attachKeyStore(store: SecondaryAiStore) {
        backupKeyProvider = { store.loadKeysByFamily() }
    }

    suspend fun testConnection(config: SecondaryAiConfig): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val reply = executeCall(
                config = config,
                systemPrompt = "Responde únicamente con: CONEXION_OK",
                messages = listOf("user" to "Prueba de conexión."),
                maxTokens = 256,
                jsonMode = false,
                allowCrossProviderFailover = false,
            )
            check(reply.isNotBlank()) { "${config.provider.shortLabel} respondió vacío." }
            "Conectado con ${config.provider.label} (${config.model})."
        }
    }

    suspend fun complete(
        config: SecondaryAiConfig,
        systemPrompt: String?,
        messages: List<Pair<String, String>>,
        maxTokens: Int? = null,
        jsonMode: Boolean = false,
    ): String = executeCall(
        config = config,
        systemPrompt = systemPrompt,
        messages = messages,
        maxTokens = maxTokens,
        jsonMode = jsonMode,
        allowCrossProviderFailover = true,
    )

    private suspend fun executeCall(
        config: SecondaryAiConfig,
        systemPrompt: String?,
        messages: List<Pair<String, String>>,
        maxTokens: Int?,
        jsonMode: Boolean,
        allowCrossProviderFailover: Boolean,
    ): String = withContext(Dispatchers.IO) {
        val candidateConfigs = buildList {
            add(config)
            if (allowCrossProviderFailover) {
                val keys = backupKeyProvider?.invoke().orEmpty()
                val backupProvider = if (config.provider.family == "GROQ") {
                    SecondaryProvider.GEMINI_FLASH
                } else {
                    SecondaryProvider.GROQ_GPT_OSS_120B
                }
                val backupKey = keys[backupProvider.family].orEmpty().trim()
                if (backupKey.isNotBlank()) {
                    add(
                        SecondaryAiConfig(
                            provider = backupProvider,
                            endpoint = backupProvider.defaultEndpoint,
                            model = backupProvider.defaultModel,
                            apiKey = backupKey,
                        ),
                    )
                }
            }
        }

        var lastError: Exception? = null
        for ((cfgIdx, activeConfig) in candidateConfigs.withIndex()) {
            try {
                return@withContext callProviderWithRetries(
                    config = activeConfig,
                    systemPrompt = systemPrompt,
                    messages = messages,
                    maxTokens = maxTokens,
                    jsonMode = jsonMode,
                )
            } catch (e: IllegalStateException) {
                lastError = e
                val msg = e.message.orEmpty()
                val canFailover = msg.startsWith("Servidores de ") || msg.startsWith("Se alcanzó el límite")
                if (!canFailover || cfgIdx == candidateConfigs.lastIndex) {
                    throw e
                }
                Log.w(TAG, "${activeConfig.provider.shortLabel} no disponible; cambiando automáticamente a ${candidateConfigs[cfgIdx + 1].provider.shortLabel}.")
                delay(800L)
            }
        }

        throw lastError ?: IllegalStateException("Ningún motor de IA está disponible en este momento.")
    }

    private suspend fun callProviderWithRetries(
        config: SecondaryAiConfig,
        systemPrompt: String?,
        messages: List<Pair<String, String>>,
        maxTokens: Int?,
        jsonMode: Boolean,
    ): String {
        val providerName = config.provider.shortLabel
        val rawUrl = config.endpoint.trim().trimEnd('/')
        val cleanUrl = when {
            rawUrl.endsWith("/chat/completions", ignoreCase = true) -> rawUrl
            rawUrl.equals("https://api.groq.com", ignoreCase = true) ||
                rawUrl.equals("https://api.groq.com/openai", ignoreCase = true) ->
                "https://api.groq.com/openai/v1/chat/completions"
            rawUrl.equals("https://api.groq.com/openai/v1", ignoreCase = true) ||
                rawUrl.equals("https://generativelanguage.googleapis.com/v1beta/openai", ignoreCase = true) ->
                "$rawUrl/chat/completions"
            else -> rawUrl
        }
        val cleanKey = config.apiKey
            .trim()
            .removePrefix("Bearer ")
            .removePrefix("bearer ")
            .replace(Regex("\\s+"), "")

        require(cleanUrl.startsWith("https://", ignoreCase = true)) {
            "La URL de $providerName debe empezar con https://."
        }
        require(cleanKey.isNotBlank()) {
            "Falta ingresar tu clave API de $providerName."
        }
        require(config.model.isNotBlank()) {
            "Falta indicar el modelo de $providerName."
        }

        val jsonMessages = JSONArray()
        if (!systemPrompt.isNullOrBlank()) {
            jsonMessages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        messages.forEach { (role, text) ->
            jsonMessages.put(JSONObject().put("role", role).put("content", text))
        }

        val primaryModel = config.model.trim()
        val candidateModels = buildList {
            add(primaryModel)
            when (config.provider.family) {
                "GEMINI" -> if (!primaryModel.equals("gemini-3.5-flash-lite", ignoreCase = true)) {
                    add("gemini-3.5-flash-lite")
                }
                "GROQ" -> {
                    val alt = if (primaryModel.equals("openai/gpt-oss-120b", ignoreCase = true)) {
                        "qwen/qwen3.8-27b"
                    } else {
                        "openai/gpt-oss-120b"
                    }
                    add(alt)
                    if (!primaryModel.equals("openai/gpt-oss-20b", ignoreCase = true)) {
                        add("openai/gpt-oss-20b")
                    }
                }
            }
        }

        val backoffMs = longArrayOf(1_400L, 3_000L)
        var lastError: IllegalStateException? = null
        var sendJsonMode = jsonMode

        for ((modelIdx, activeModel) in candidateModels.withIndex()) {
            val attempts = if (modelIdx == 0) backoffMs.size + 1 else 2
            var attempt = 0
            while (attempt < attempts) {
                val payload = JSONObject()
                    .put("model", activeModel)
                    .put("messages", jsonMessages)
                    .put("temperature", if (jsonMode) 0.2 else 0.6)
                if (maxTokens != null) {
                    payload.put("max_tokens", maxTokens)
                }
                if (sendJsonMode) {
                    payload.put("response_format", JSONObject().put("type", "json_object"))
                }

                val connection = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 25_000
                    readTimeout = 120_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Authorization", "Bearer $cleanKey")
                }

                val (code, body) = try {
                    OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                        writer.write(payload.toString())
                        writer.flush()
                    }
                    val statusCode = connection.responseCode
                    val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
                    val responseBody = stream?.let {
                        BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader -> reader.readText() }
                    }.orEmpty()
                    statusCode to responseBody
                } finally {
                    connection.disconnect()
                }

                if (code in 200..299) {
                    val root = JSONObject(body)
                    val choices = root.optJSONArray("choices")
                        ?: error("Respuesta inesperada de $providerName.")
                    val message = choices.optJSONObject(0)?.optJSONObject("message")
                        ?: error("$providerName no devolvió contenido.")
                    val rawContent = message.optString("content")
                        .replace(Regex("(?s)<think>.*?</think>"), "")
                        .trim()
                    check(rawContent.isNotBlank()) { "$providerName devolvió un texto vacío." }
                    return rawContent
                }

                Log.e(TAG, "$providerName HTTP $code ($activeModel, intento ${attempt + 1}/$attempts): $body")
                val apiDetail = runCatching {
                    val errNode = JSONObject(body).opt("error")
                    when (errNode) {
                        is JSONObject -> errNode.optString("message").trim()
                        else -> JSONObject(body).optJSONArray("error")
                            ?.optJSONObject(0)?.optString("message")?.trim()
                    }
                }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?.replace(cleanKey, "[clave]")
                    ?.take(120)

                // Retry once without response_format if a reasoning model rejects strict JSON mode
                if (code == 400 && sendJsonMode) {
                    Log.w(TAG, "$providerName rechazó response_format en $activeModel; reintentando sin json_object.")
                    sendJsonMode = false
                    continue
                }

                val suffix = if (apiDetail != null) " ($apiDetail)" else ""
                val isTransient = code in setOf(500, 502, 503, 504)
                val isRateLimit = code == 429
                val errMsg = when (code) {
                    401, 403 -> "Clave API de $providerName inválida o sin permisos (HTTP $code)$suffix."
                    402 -> "Saldo insuficiente en tu cuenta de $providerName. Revisá tu balance."
                    404 -> "Modelo o URL no encontrada en $providerName (HTTP $code)$suffix."
                    429 -> "Se alcanzó el límite de cuota de $providerName. Esperá o cambiá de motor y retomá el manual."
                    502, 503, 504 -> "Servidores de $providerName temporalmente saturados (HTTP $code). Tu clave funciona; reintentá en unos segundos o cambiá al otro modelo/motor."
                    else -> "$providerName devolvió un error (HTTP $code)$suffix."
                }
                val ex = IllegalStateException(errMsg)

                if (!isTransient && !isRateLimit) throw ex
                lastError = ex

                if (isRateLimit) {
                    // On 429 jump straight to the next model in the same free pool (separate daily token quota on Groq)
                    if (modelIdx < candidateModels.lastIndex) {
                        Log.w(TAG, "$providerName 429 en $activeModel; probando otro modelo gratis ${candidateModels[modelIdx + 1]}.")
                        delay(700L)
                        break
                    } else {
                        throw ex
                    }
                }

                if (attempt < attempts - 1) {
                    delay(backoffMs.getOrElse(attempt) { 3_000L })
                } else if (modelIdx < candidateModels.lastIndex) {
                    Log.w(TAG, "$providerName HTTP $code persiste en $activeModel; probando respaldo ${candidateModels[modelIdx + 1]}.")
                    delay(900L)
                }
                attempt++
            }
        }

        throw lastError ?: IllegalStateException("$providerName no está disponible en este momento.")
    }
}
