package com.example.core

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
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
private const val KEY_API_KEY_DEEPSEEK = "api_key_deepseek"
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
    val hint: String,
) {
    DEEPSEEK_FLASH(
        label = "DeepSeek Flash",
        shortLabel = "DeepSeek",
        family = "DEEPSEEK",
        keyHint = "Pega tu clave de DeepSeek",
        keyLabel = "Clave API de DeepSeek (sk-...)",
        defaultEndpoint = "https://api.deepseek.com/chat/completions",
        defaultModel = "deepseek-flash",
        hint = "Rápido y económico · Obtené tu clave en platform.deepseek.com",
    ),
    DEEPSEEK_PRO(
        label = "DeepSeek V4 Pro",
        shortLabel = "DeepSeek",
        family = "DEEPSEEK",
        keyHint = "Pega tu clave de DeepSeek",
        keyLabel = "Clave API de DeepSeek (sk-...)",
        defaultEndpoint = "https://api.deepseek.com/chat/completions",
        defaultModel = "deepseek-v4-pro",
        hint = "Mayor profundidad editorial · Obtené tu clave en platform.deepseek.com",
    ),
    GEMINI_FLASH(
        label = "Gemini 3.5 Lite",
        shortLabel = "Gemini",
        family = "GEMINI",
        keyHint = "Pega tu nueva clave de Gemini",
        keyLabel = "Clave API de Gemini (AIza...)",
        defaultEndpoint = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
        defaultModel = "gemini-3.5-flash-lite",
        hint = "Rápido y con cuota propia · Creá una clave nueva en aistudio.google.com/apikey",
    ),
    GEMINI_PRO(
        label = "Gemini 4 Hydrogen",
        shortLabel = "Gemini",
        family = "GEMINI",
        keyHint = "Pega tu nueva clave de Gemini",
        keyLabel = "Clave API de Gemini (AIza...)",
        defaultEndpoint = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
        defaultModel = "gemini-4-hydrogen",
        hint = "Alta calidad editorial con cuota propia · Creá una clave nueva en aistudio.google.com/apikey",
    ),
}

data class SecondaryAiConfig(
    val provider: SecondaryProvider = SecondaryProvider.DEEPSEEK_FLASH,
    val endpoint: String = SecondaryProvider.DEEPSEEK_FLASH.defaultEndpoint,
    val model: String = SecondaryProvider.DEEPSEEK_FLASH.defaultModel,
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
        if (family == "GEMINI") KEY_API_KEY_GEMINI else KEY_API_KEY_DEEPSEEK

    fun loadKeysByFamily(): Map<String, String> {
        val legacyKey = prefs.getString(KEY_API_KEY, "").orEmpty()
        val deepSeekKey = prefs.getString(KEY_API_KEY_DEEPSEEK, null) ?: legacyKey
        val geminiKey = prefs.getString(KEY_API_KEY_GEMINI, "").orEmpty()
        return mapOf(
            "DEEPSEEK" to deepSeekKey,
            "GEMINI" to geminiKey,
        )
    }

    fun load(): SecondaryAiConfig {
        val rawProvider = prefs.getString(KEY_PROVIDER, SecondaryProvider.DEEPSEEK_FLASH.name).orEmpty()
        val parsed = runCatching { SecondaryProvider.valueOf(rawProvider) }.getOrNull()
        val provider = parsed ?: SecondaryProvider.DEEPSEEK_FLASH
        val storedEndpoint = prefs.getString(KEY_ENDPOINT, provider.defaultEndpoint).orEmpty()
        val storedModel = prefs.getString(KEY_MODEL, provider.defaultModel).orEmpty()
        val isLegacyProvider = parsed == null
        val endpoint = if (isLegacyProvider || storedEndpoint.isBlank()) provider.defaultEndpoint else storedEndpoint
        val model = if (isLegacyProvider || storedModel.isBlank() || storedModel == "deepseek-chat") {
            provider.defaultModel
        } else {
            storedModel
        }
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

    suspend fun testConnection(config: SecondaryAiConfig): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val reply = complete(
                config = config,
                systemPrompt = "Responde únicamente con: CONEXION_OK",
                messages = listOf("user" to "Prueba de conexión."),
                maxTokens = 256,
                jsonMode = false,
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
    ): String = withContext(Dispatchers.IO) {
        val providerName = config.provider.shortLabel
        val rawUrl = config.endpoint.trim().trimEnd('/')
        val cleanUrl = when {
            rawUrl.endsWith("/chat/completions", ignoreCase = true) -> rawUrl
            rawUrl.equals("https://api.deepseek.com", ignoreCase = true) ||
                rawUrl.equals("https://api.deepseek.com/v1", ignoreCase = true) ||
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

        val payload = JSONObject()
            .put("model", config.model.trim())
            .put("messages", jsonMessages)
            .put("temperature", if (jsonMode) 0.2 else 0.6)
        if (maxTokens != null) {
            payload.put("max_tokens", maxTokens)
        }
        if (jsonMode) {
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

        try {
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader -> reader.readText() }
            }.orEmpty()

            if (code !in 200..299) {
                Log.e(TAG, "$providerName HTTP $code (${config.model}): $body")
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
                val suffix = if (apiDetail != null) " ($apiDetail)" else ""
                val errMsg = when (code) {
                    401, 403 -> "Clave API de $providerName inválida o sin permisos (HTTP $code)$suffix."
                    402 -> "Saldo insuficiente en tu cuenta de $providerName. Revisá tu balance."
                    404 -> "Modelo o URL no encontrada en $providerName (HTTP $code)$suffix."
                    429 -> "Se alcanzó el límite de cuota de $providerName. Esperá o cambiá de motor y retomá el manual."
                    else -> "$providerName devolvió un error (HTTP $code)$suffix."
                }
                error(errMsg)
            }

            val root = JSONObject(body)
            val choices = root.optJSONArray("choices")
                ?: error("Respuesta inesperada de $providerName.")
            val message = choices.optJSONObject(0)?.optJSONObject("message")
                ?: error("$providerName no devolvió contenido.")
            val content = message.optString("content").trim()
            check(content.isNotBlank()) { "$providerName devolvió un texto vacío." }
            content
        } finally {
            connection.disconnect()
        }
    }
}
