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
private const val KEY_AUTO_FALLBACK = "auto_fallback"
private const val KEY_PREFER_SECONDARY = "prefer_secondary"

enum class SecondaryProvider(
    val label: String,
    val defaultEndpoint: String,
    val defaultModel: String,
    val hint: String,
) {
    DEEPSEEK(
        label = "DeepSeek",
        defaultEndpoint = "https://api.deepseek.com/chat/completions",
        defaultModel = "deepseek-flash",
        hint = "Claves en platform.deepseek.com",
    ),
    GROQ(
        label = "Groq",
        defaultEndpoint = "https://api.groq.com/openai/v1/chat/completions",
        defaultModel = "llama-3.3-70b-versatile",
        hint = "Muy rápido y con cuota gratuita en console.groq.com",
    ),
    OPENROUTER(
        label = "OpenRouter",
        defaultEndpoint = "https://openrouter.ai/api/v1/chat/completions",
        defaultModel = "meta-llama/llama-3.3-70b-instruct:free",
        hint = "Modelos gratuitos y de pago en openrouter.ai",
    ),
    MISTRAL(
        label = "Mistral",
        defaultEndpoint = "https://api.mistral.ai/v1/chat/completions",
        defaultModel = "mistral-small-latest",
        hint = "Claves en console.mistral.ai",
    ),
    CUSTOM(
        label = "Personalizado",
        defaultEndpoint = "",
        defaultModel = "",
        hint = "Cualquier API HTTPS compatible con OpenAI (DeepSeek, Together, etc.)",
    ),
}

data class SecondaryAiConfig(
    val provider: SecondaryProvider = SecondaryProvider.DEEPSEEK,
    val endpoint: String = SecondaryProvider.DEEPSEEK.defaultEndpoint,
    val model: String = SecondaryProvider.DEEPSEEK.defaultModel,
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

    fun load(): SecondaryAiConfig {
        val provider = runCatching {
            SecondaryProvider.valueOf(prefs.getString(KEY_PROVIDER, SecondaryProvider.DEEPSEEK.name).orEmpty())
        }.getOrDefault(SecondaryProvider.DEEPSEEK)
        val endpoint = prefs.getString(KEY_ENDPOINT, provider.defaultEndpoint).orEmpty()
        val model = prefs.getString(KEY_MODEL, provider.defaultModel).orEmpty()
        val apiKey = prefs.getString(KEY_API_KEY, "").orEmpty()
        val autoFallback = prefs.getBoolean(KEY_AUTO_FALLBACK, true)
        val preferSecondary = prefs.getBoolean(KEY_PREFER_SECONDARY, false)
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
        prefs.edit()
            .putString(KEY_PROVIDER, config.provider.name)
            .putString(KEY_ENDPOINT, config.endpoint.trim())
            .putString(KEY_MODEL, config.model.trim())
            .putString(KEY_API_KEY, config.apiKey.trim())
            .putBoolean(KEY_AUTO_FALLBACK, config.autoFallback)
            .putBoolean(KEY_PREFER_SECONDARY, config.preferSecondary)
            .apply()
    }

    fun clearKey() {
        prefs.edit()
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
                maxTokens = 32,
                jsonMode = false,
            )
            check(reply.isNotBlank()) { "El proveedor respondió vacío." }
            "Conectado con ${config.provider.label} (${config.model})."
        }
    }

    suspend fun complete(
        config: SecondaryAiConfig,
        systemPrompt: String?,
        messages: List<Pair<String, String>>,
        maxTokens: Int = 2048,
        jsonMode: Boolean = false,
    ): String = withContext(Dispatchers.IO) {
        val cleanUrl = config.endpoint.trim()
        require(cleanUrl.startsWith("https://", ignoreCase = true)) {
            "La URL del motor secundario debe empezar con https://."
        }
        require(config.apiKey.isNotBlank()) {
            "Falta ingresar la clave API del motor secundario."
        }
        require(config.model.isNotBlank()) {
            "Falta indicar el nombre del modelo."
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
            .put("max_tokens", maxTokens)
            .put("temperature", if (jsonMode) 0.2 else 0.6)
        // DeepSeek razona por defecto y eso consume max_tokens.
        if (config.provider == SecondaryProvider.DEEPSEEK) {
            payload.put("thinking", JSONObject().put("type", "disabled"))
        }
        if (jsonMode) {
            payload.put("response_format", JSONObject().put("type", "json_object"))
        }

        val connection = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Authorization", "Bearer ${config.apiKey.trim()}")
            if (config.provider == SecondaryProvider.OPENROUTER) {
                setRequestProperty("X-Title", "JARVIS 4.0")
            }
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
                Log.e(TAG, "Secondary AI HTTP $code from ${config.provider.label}: $body")
                val errMsg = when (code) {
                    401, 403 -> "Clave API inválida o sin permisos en ${config.provider.label}."
                    404 -> "Modelo o URL no encontrada en ${config.provider.label}."
                    429 -> "Se alcanzó el límite temporal de ${config.provider.label}. Probá otro modelo o esperá un momento."
                    else -> "El motor secundario (${config.provider.label}) devolvió un error (HTTP $code)."
                }
                error(errMsg)
            }

            val root = JSONObject(body)
            val choices = root.optJSONArray("choices")
                ?: error("Respuesta inesperada del motor secundario.")
            val message = choices.optJSONObject(0)?.optJSONObject("message")
                ?: error("El motor secundario no devolvió contenido.")
            val content = message.optString("content").trim()
            check(content.isNotBlank()) { "El motor secundario devolvió un texto vacío." }
            content
        } finally {
            connection.disconnect()
        }
    }
}
