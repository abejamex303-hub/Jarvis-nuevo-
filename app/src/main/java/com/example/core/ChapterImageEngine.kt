package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.random.Random

private const val IMG_TAG = "ChapterImageEngine"

enum class ChapterImageStyle(
    val label: String,
    val promptSuffix: String,
) {
    EDITORIAL(
        label = "Editorial",
        promptSuffix = "clean modern editorial magazine illustration, crisp vector-inspired composition, high contrast, balanced colors, no text, no labels, no watermark",
    ),
    DIAGRAMA(
        label = "Técnico",
        promptSuffix = "clean technical blueprint schematic illustration, precise isometric educational diagram style, crisp lines on clean bright background, no text, no words, no numbers, no watermark",
    ),
    ILUSTRACION_3D(
        label = "3D Limpio",
        promptSuffix = "polished minimalist 3D studio render illustration, soft cinematic lighting, educational visual concept, smooth materials, no text, no watermark",
    ),
    DIDACTICO(
        label = "Didáctico",
        promptSuffix = "warm educational handbook illustration, friendly approachable flat-shaded artwork, clear visual storytelling, soft natural lighting, no text, no words, no watermark",
    ),
    FOTOREALISTA(
        label = "Realista",
        promptSuffix = "high quality realistic editorial photograph, crisp natural lighting, shallow depth of field, clean uncluttered composition, no text, no watermark",
    ),
}

/**
 * Generates chapter illustrations using Pollinations.ai free endpoint (no API key or Firebase required).
 * Optionally asks the configured text AI to craft a crisp visual English prompt first.
 */
class ChapterImageEngine(
    private val context: Context,
    private val aiClient: SecondaryAiClient,
) {
    private val imagesDir: File
        get() = File(context.filesDir, "chapter_images").apply { mkdirs() }

    /**
     * Generates and saves a 16:9 JPEG illustration for the given chapter.
     * Returns the absolute file path on disk.
     */
    suspend fun generateChapterImage(
        manual: ManualProject,
        chapter: ManualChapter,
        style: ChapterImageStyle,
        aiConfig: SecondaryAiConfig?,
    ): String = withContext(Dispatchers.IO) {
        val visualPrompt = buildVisualPrompt(manual, chapter, style, aiConfig)
        val encoded = URLEncoder.encode(visualPrompt, "UTF-8").replace("+", "%20")
        val seed = Random.nextInt(10_000, 999_999)

        val candidateUrls = listOf(
            "https://image.pollinations.ai/prompt/$encoded?width=1024&height=576&nologo=true&seed=$seed&model=flux",
            "https://image.pollinations.ai/prompt/$encoded?width=1024&height=576&nologo=true&seed=${seed + 1}&model=turbo",
            "https://image.pollinations.ai/prompt/$encoded?width=896&height=504&nologo=true&seed=${seed + 2}",
        )

        var lastError: Exception? = null
        for ((idx, rawUrl) in candidateUrls.withIndex()) {
            try {
                val bytes = downloadImageBytes(rawUrl)
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: error("La respuesta no contenía una imagen válida.")
                if (bitmap.width < 200 || bitmap.height < 120) {
                    bitmap.recycle()
                    error("La imagen recibida es demasiado pequeña.")
                }

                // Store compact, crisp 16:9 JPEG on device
                val outFile = File(imagesDir, "${BookText.safeName(chapter.id)}.jpg")
                val tmpFile = File(imagesDir, "${BookText.safeName(chapter.id)}.tmp")
                FileOutputStream(tmpFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 86, fos)
                }
                bitmap.recycle()
                if (outFile.exists()) outFile.delete()
                if (!tmpFile.renameTo(outFile)) {
                    tmpFile.copyTo(outFile, overwrite = true)
                    tmpFile.delete()
                }
                return@withContext outFile.absolutePath
            } catch (e: Exception) {
                lastError = e
                Log.w(IMG_TAG, "Intento ${idx + 1} falló generando imagen para '${chapter.title}': ${e.message}")
                if (idx < candidateUrls.lastIndex) {
                    delay(1_200L)
                }
            }
        }

        throw IllegalStateException(
            "No se pudo generar la imagen en este momento (${lastError?.message ?: "sin conexión"}). Revisá tu internet e intentá de nuevo.",
        )
    }

    fun deleteImage(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }

    fun copyImageForChapter(sourcePath: String?, newChapterId: String): String? {
        if (sourcePath.isNullOrBlank()) return null
        return runCatching {
            val src = File(sourcePath)
            if (!src.exists()) return null
            val dst = File(imagesDir, "${BookText.safeName(newChapterId)}.jpg")
            src.copyTo(dst, overwrite = true)
            dst.absolutePath
        }.getOrNull()
    }

    private suspend fun buildVisualPrompt(
        manual: ManualProject,
        chapter: ManualChapter,
        style: ChapterImageStyle,
        aiConfig: SecondaryAiConfig?,
    ): String {
        // Optional quick prompt refinement in English using the user's configured text AI
        if (aiConfig != null && aiConfig.isConfigured) {
            val aiPrompt = runCatching {
                aiClient.complete(
                    config = aiConfig,
                    systemPrompt = "You are an editorial art director. Write ONE concise English visual description (max 28 words) for an illustration representing this manual chapter. Describe concrete visual objects, setting, and mood only. Do NOT mention text, words, letters, titles, or labels. Output ONLY the prompt string.",
                    messages = listOf(
                        "user" to buildString {
                            append("Manual topic: ${manual.displayTitle}. ")
                            append("Chapter title: ${chapter.title}. ")
                            if (chapter.objective.isNotBlank()) {
                                append("Objective: ${chapter.objective}. ")
                            }
                            if (chapter.body.isNotBlank()) {
                                append("Excerpt: ${chapter.body.take(300)}")
                            }
                        },
                    ),
                    maxTokens = 120,
                    jsonMode = false,
                )
            }.getOrNull()
                ?.replace("\"", "")
                ?.replace("\n", " ")
                ?.trim()
                ?.takeIf { it.length in 15..260 }

            if (aiPrompt != null) {
                return "$aiPrompt, ${style.promptSuffix}"
            }
        }

        // Instant zero-token local fallback prompt
        val subject = buildString {
            append("Educational editorial illustration representing ")
            append(chapter.title.ifBlank { manual.displayTitle })
            if (chapter.objective.isNotBlank()) {
                append(", focused on ")
                append(chapter.objective.take(120))
            }
            append(", context: ")
            append(manual.displayTitle.take(80))
        }
        return "$subject, ${style.promptSuffix}"
    }

    private fun downloadImageBytes(urlStr: String): ByteArray {
        val connection = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "JARVIS-Android/4.0")
            setRequestProperty("Accept", "image/jpeg,image/png,image/*")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                error("HTTP $code")
            }
            val contentType = connection.contentType.orEmpty().lowercase()
            if (contentType.isNotBlank() && !contentType.startsWith("image/")) {
                error("Formato inesperado: $contentType")
            }
            connection.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > 8 * 1024 * 1024) error("Imagen demasiado grande")
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }
}
