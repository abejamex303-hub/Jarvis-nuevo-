package com.example.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

private const val ASSISTANT_PREFS = "jarvis_assistant_prefs"
private const val KEY_LAST_CITY = "last_weather_city"

data class InternetLookupResult(
    val title: String,
    val summary: String,
    val sourceUrl: String? = null,
    val sourceName: String = "",
)

/**
 * Zero-key live internet research & weather client for JARVIS Alexa Mode and Chat.
 * Uses Open-Meteo (geocoding + live weather forecast), Wikipedia ES REST API,
 * and DuckDuckGo Instant Answer API over HTTPS.
 */
class InternetResearchClient(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(ASSISTANT_PREFS, Context.MODE_PRIVATE)

    fun getSavedCity(): String = prefs.getString(KEY_LAST_CITY, "").orEmpty()

    fun saveCity(city: String) {
        val clean = city.trim()
        if (clean.isNotBlank()) {
            prefs.edit().putString(KEY_LAST_CITY, clean).apply()
        }
    }

    suspend fun fetchWeather(cityQuery: String?, tomorrow: Boolean = false): Result<InternetLookupResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val city = cityQuery?.trim()?.takeIf { it.isNotBlank() } ?: getSavedCity()
                if (city.isBlank()) {
                    throw IllegalArgumentException("Dime la ciudad para revisar el clima, por ejemplo: clima en Ciudad de México.")
                }

                val geoEncoded = URLEncoder.encode(city, "UTF-8")
                val geoJson = httpGetJson(
                    "https://geocoding-api.open-meteo.com/v1/search?name=$geoEncoded&count=1&language=es&format=json",
                )
                val loc = geoJson.optJSONArray("results")?.optJSONObject(0)
                    ?: throw IllegalStateException("No encontré la ciudad \"$city\" en el mapa meteorológico.")

                val resolvedName = loc.optString("name").ifBlank { city }
                val country = loc.optString("country").orEmpty()
                val admin = loc.optString("admin1").orEmpty()
                val lat = loc.getDouble("latitude")
                val lon = loc.getDouble("longitude")
                saveCity(resolvedName)

                val forecastJson = httpGetJson(
                    "https://api.open-meteo.com/v1/forecast" +
                        "?latitude=$lat&longitude=$lon" +
                        "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m" +
                        "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                        "&timezone=auto&forecast_days=2",
                )

                val current = forecastJson.getJSONObject("current")
                val daily = forecastJson.getJSONObject("daily")
                val placeLabel = listOf(resolvedName, admin.takeIf { it.isNotBlank() && it != resolvedName }, country.takeIf { it.isNotBlank() })
                    .filterNotNull()
                    .joinToString(", ")

                val summary = if (tomorrow) {
                    val code = daily.getJSONArray("weather_code").optInt(1, 0)
                    val maxT = daily.getJSONArray("temperature_2m_max").optDouble(1, 0.0).roundToInt()
                    val minT = daily.getJSONArray("temperature_2m_min").optDouble(1, 0.0).roundToInt()
                    val rainPct = daily.getJSONArray("precipitation_probability_max").optInt(1, 0)
                    "Mañana en $resolvedName se espera ${wmoToSpanish(code)}, con máxima de $maxT°C y mínima de $minT°C. Probabilidad de lluvia: $rainPct%."
                } else {
                    val temp = current.optDouble("temperature_2m", 0.0).roundToInt()
                    val feels = current.optDouble("apparent_temperature", 0.0).roundToInt()
                    val hum = current.optInt("relative_humidity_2m", 0)
                    val wind = current.optDouble("wind_speed_10m", 0.0).roundToInt()
                    val code = current.optInt("weather_code", 0)
                    val maxT = daily.getJSONArray("temperature_2m_max").optDouble(0, 0.0).roundToInt()
                    val minT = daily.getJSONArray("temperature_2m_min").optDouble(0, 0.0).roundToInt()
                    val rainPct = daily.getJSONArray("precipitation_probability_max").optInt(0, 0)
                    "En $resolvedName ahora hay $temp°C con ${wmoToSpanish(code)} (sensación de $feels°C). " +
                        "Hoy: máxima $maxT°C, mínima $minT°C, humedad $hum%, viento $wind km/h y $rainPct% de probabilidad de lluvia."
                }

                InternetLookupResult(
                    title = "Clima · $placeLabel",
                    summary = summary,
                    sourceUrl = "https://open-meteo.com/",
                    sourceName = "Open-Meteo",
                )
            }
        }

    suspend fun researchTopic(query: String): Result<InternetLookupResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = query.trim()
                if (clean.isBlank()) {
                    throw IllegalArgumentException("Dime qué tema quieres investigar en internet.")
                }

                // 1. Try Wikipedia ES search + summary first (richest Spanish answers)
                fetchWikipediaSummary(clean)?.let { return@runCatching it }

                // 2. Fallback to DuckDuckGo Instant Answer API
                fetchDuckDuckGoAnswer(clean)?.let { return@runCatching it }

                throw IllegalStateException("No encontré un resumen directo para \"$clean\". Puedo abrir Google para ver todos los resultados.")
            }
        }

    private fun fetchWikipediaSummary(query: String): InternetLookupResult? {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val searchJson = runCatching {
            httpGetJson(
                "https://es.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&format=json&srlimit=1&utf8=1",
            )
        }.getOrNull() ?: return null

        val hit = searchJson
            .optJSONObject("query")
            ?.optJSONArray("search")
            ?.optJSONObject(0)
            ?: return null
        val pageTitle = hit.optString("title").takeIf { it.isNotBlank() } ?: return null
        val titleEncoded = URLEncoder.encode(pageTitle.replace(" ", "_"), "UTF-8")

        val summaryJson = runCatching {
            httpGetJson("https://es.wikipedia.org/api/rest_v1/page/summary/$titleEncoded")
        }.getOrNull() ?: return null

        val extract = summaryJson.optString("extract").trim()
        if (extract.isBlank()) return null

        val url = summaryJson
            .optJSONObject("content_urls")
            ?.optJSONObject("mobile")
            ?.optString("page")
            ?.takeIf { it.isNotBlank() }

        val concise = extract
            .split(Regex("(?<=[.!?])\\s+"))
            .take(3)
            .joinToString(" ")
            .take(420)

        return InternetLookupResult(
            title = pageTitle,
            summary = concise,
            sourceUrl = url,
            sourceName = "Wikipedia",
        )
    }

    private fun fetchDuckDuckGoAnswer(query: String): InternetLookupResult? {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val json = runCatching {
            httpGetJson("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1&kl=es-es")
        }.getOrNull() ?: return null

        val abstract = json.optString("AbstractText").trim()
            .ifBlank { json.optString("Answer").trim() }
            .ifBlank {
                json.optJSONArray("RelatedTopics")
                    ?.optJSONObject(0)
                    ?.optString("Text")
                    ?.trim()
                    .orEmpty()
            }
        if (abstract.isBlank()) return null

        return InternetLookupResult(
            title = json.optString("Heading").ifBlank { query },
            summary = abstract.take(420),
            sourceUrl = json.optString("AbstractURL").takeIf { it.isNotBlank() },
            sourceName = json.optString("AbstractSource").ifBlank { "DuckDuckGo" },
        )
    }

    private fun httpGetJson(url: String): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            useCaches = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "JARVIS-Assistant-Android/4.0")
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() }
            }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Error de red al consultar internet (HTTP $code).")
            }
            JSONObject(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun wmoToSpanish(code: Int): String = when (code) {
        0 -> "cielo despejado"
        1 -> "mayormente despejado"
        2 -> "parcialmente nublado"
        3 -> "nublado"
        45, 48 -> "niebla"
        51, 53, 55 -> "llovizna"
        56, 57 -> "llovizna helada"
        61 -> "lluvia ligera"
        63 -> "lluvia moderada"
        65 -> "lluvia fuerte"
        66, 67 -> "lluvia helada"
        71, 73, 75, 77 -> "nieve"
        80, 81 -> "chubascos"
        82 -> "chubascos fuertes"
        85, 86 -> "nevadas"
        95 -> "tormenta eléctrica"
        96, 99 -> "tormenta con granizo"
        else -> "condiciones variables"
    }
}
