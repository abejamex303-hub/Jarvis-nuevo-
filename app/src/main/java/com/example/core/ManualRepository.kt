package com.example.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Persistent local repository for multiple manuals, chat history, and user preferences. */
class ManualRepository(context: Context) {
    private val manualsDir = File(context.filesDir, "manuals").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("jarvis_studio_prefs", Context.MODE_PRIVATE)

    fun isUseLibraryEnabled(): Boolean = prefs.getBoolean(KEY_USE_LIBRARY, true)

    fun setUseLibraryEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USE_LIBRARY, enabled).apply()
    }

    fun isTtsEnabled(): Boolean = prefs.getBoolean(KEY_TTS_ENABLED, true)

    fun setTtsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TTS_ENABLED, enabled).apply()
    }

    fun loadManuals(): List<ManualProject> =
        manualsDir.listFiles { f -> f.extension == "json" }
            ?.mapNotNull { file -> runCatching { decodeManual(JSONObject(file.readText())) }.getOrNull() }
            ?.sortedByDescending { it.lastUpdatedAt }
            .orEmpty()

    fun saveManual(manual: ManualProject) {
        val updated = manual.copy(lastUpdatedAt = System.currentTimeMillis())
        val file = File(manualsDir, "${BookText.safeName(updated.id)}.json")
        file.writeText(encodeManual(updated).toString())
    }

    fun deleteManual(manualId: String) {
        val file = File(manualsDir, "${BookText.safeName(manualId)}.json")
        if (file.exists()) {
            runCatching {
                val decoded = decodeManual(JSONObject(file.readText()))
                decoded.chapters.forEach { ch ->
                    ch.imagePath?.let { path ->
                        val imgFile = File(path)
                        if (imgFile.exists()) imgFile.delete()
                    }
                }
            }
            file.delete()
        }
    }

    fun duplicateManual(manual: ManualProject): ManualProject {
        val copy = manual.copy(
            id = UUID.randomUUID().toString(),
            title = "${manual.displayTitle} (Copia)",
            approvedAt = null,
            lastUpdatedAt = System.currentTimeMillis(),
            chapters = manual.chapters.map {
                val newId = UUID.randomUUID().toString()
                val copiedImage = it.imagePath?.let { srcPath ->
                    runCatching {
                        val src = File(srcPath)
                        if (src.exists()) {
                            val dst = File(src.parentFile, "${BookText.safeName(newId)}.jpg")
                            src.copyTo(dst, overwrite = true)
                            dst.absolutePath
                        } else null
                    }.getOrNull()
                }
                it.copy(
                    id = newId,
                    imagePath = copiedImage,
                    status = if (it.body.isNotBlank()) ChapterStatus.DRAFTED else ChapterStatus.EMPTY,
                )
            },
        )
        saveManual(copy)
        return copy
    }

    fun loadChatHistory(): List<ChatMessage> {
        val raw = prefs.getString(KEY_CHAT_HISTORY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                val booksArray = obj.optJSONArray("books") ?: JSONArray()
                ChatMessage(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    isJarvis = obj.optBoolean("isJarvis", false),
                    text = obj.optString("text", ""),
                    consultedBooks = (0 until booksArray.length()).map { booksArray.getString(it) },
                    sentToEditorLabel = obj.optString("sentToEditor", "").takeIf { it.isNotBlank() },
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveChatHistory(messages: List<ChatMessage>) {
        val trimmed = messages.takeLast(60)
        val array = JSONArray()
        trimmed.forEach { msg ->
            array.put(
                JSONObject()
                    .put("id", msg.id)
                    .put("isJarvis", msg.isJarvis)
                    .put("text", msg.text)
                    .put("timestamp", msg.timestamp)
                    .put("sentToEditor", msg.sentToEditorLabel.orEmpty())
                    .put("books", JSONArray(msg.consultedBooks)),
            )
        }
        prefs.edit().putString(KEY_CHAT_HISTORY, array.toString()).apply()
    }

    private fun encodeManual(m: ManualProject): JSONObject {
        val chaptersArr = JSONArray()
        m.chapters.forEach { ch ->
            chaptersArr.put(
                JSONObject()
                    .put("id", ch.id)
                    .put("title", ch.title)
                    .put("objective", ch.objective)
                    .put("body", ch.body)
                    .put("previousBody", ch.previousBody ?: JSONObject.NULL)
                    .put("status", ch.status.name)
                    .put("imagePath", ch.imagePath ?: JSONObject.NULL),
            )
        }
        val sourcesArr = JSONArray()
        m.sources.forEach { src ->
            sourcesArr.put(
                JSONObject()
                    .put("id", src.id)
                    .put("title", src.title)
                    .put("url", src.url)
                    .put("consulted", src.consulted),
            )
        }
        val layoutObj = JSONObject()
            .put("preset", m.layout.preset.name)
            .put("pageSize", m.layout.pageSize.name)
            .put("includeCover", m.layout.includeCover)
            .put("includeToc", m.layout.includeToc)
            .put("includeCallouts", m.layout.includeCallouts)
            .put("includeSources", m.layout.includeSources)
            .put("includeEditorialSummary", m.layout.includeEditorialSummary)
            .put("includeChapterImages", m.layout.includeChapterImages)

        return JSONObject()
            .put("id", m.id)
            .put("idea", m.idea)
            .put("title", m.title)
            .put("subtitle", m.subtitle)
            .put("author", m.author)
            .put("audience", m.audience)
            .put("language", m.language)
            .put("tone", m.tone.name)
            .put("targetPages", m.targetPages)
            .put("useLibrary", m.useLibrary)
            .put("researchSummary", m.researchSummary)
            .put("chapters", chaptersArr)
            .put("sources", sourcesArr)
            .put("layout", layoutObj)
            .put("approvedAt", m.approvedAt ?: JSONObject.NULL)
            .put("lastUpdatedAt", m.lastUpdatedAt)
    }

    private fun decodeManual(obj: JSONObject): ManualProject {
        val chArr = obj.optJSONArray("chapters") ?: JSONArray()
        val chapters = (0 until chArr.length()).map { i ->
            val c = chArr.getJSONObject(i)
            val prevRaw = if (c.isNull("previousBody")) null else c.optString("previousBody", null)
            val imgRaw = if (c.isNull("imagePath")) null else c.optString("imagePath", null)
                ?.takeIf { it.isNotBlank() && File(it).exists() }
            ManualChapter(
                id = c.optString("id", UUID.randomUUID().toString()),
                title = c.optString("title"),
                objective = c.optString("objective"),
                body = c.optString("body"),
                previousBody = prevRaw,
                status = runCatching { ChapterStatus.valueOf(c.optString("status")) }
                    .getOrDefault(ChapterStatus.EMPTY),
                imagePath = imgRaw,
            )
        }
        val srcArr = obj.optJSONArray("sources") ?: JSONArray()
        val sources = (0 until srcArr.length()).map { i ->
            val s = srcArr.getJSONObject(i)
            ManualSource(
                id = s.optString("id", UUID.randomUUID().toString()),
                title = s.optString("title"),
                url = s.optString("url"),
                consulted = s.optBoolean("consulted", false),
            )
        }
        val lo = obj.optJSONObject("layout") ?: JSONObject()
        val layout = LayoutOptions(
            preset = runCatching { LayoutPreset.valueOf(lo.optString("preset")) }
                .getOrDefault(LayoutPreset.TECNICO),
            pageSize = runCatching { PageSizeOption.valueOf(lo.optString("pageSize")) }
                .getOrDefault(PageSizeOption.LETTER),
            includeCover = lo.optBoolean("includeCover", true),
            includeToc = lo.optBoolean("includeToc", true),
            includeCallouts = lo.optBoolean("includeCallouts", true),
            includeSources = lo.optBoolean("includeSources", true),
            includeEditorialSummary = lo.optBoolean("includeEditorialSummary", true),
            includeChapterImages = lo.optBoolean("includeChapterImages", true),
        )
        return ManualProject(
            id = obj.optString("id", UUID.randomUUID().toString()),
            idea = obj.optString("idea"),
            title = obj.optString("title"),
            subtitle = obj.optString("subtitle"),
            author = obj.optString("author"),
            audience = obj.optString("audience", "Principiantes y público general"),
            language = obj.optString("language", "Español de México"),
            tone = runCatching { ManualTone.valueOf(obj.optString("tone")) }
                .getOrDefault(ManualTone.DIDACTICO),
            targetPages = obj.optInt("targetPages", 20).coerceAtLeast(0),
            useLibrary = obj.optBoolean("useLibrary", true),
            researchSummary = obj.optString("researchSummary"),
            chapters = chapters,
            sources = sources,
            layout = layout,
            approvedAt = if (obj.isNull("approvedAt")) null else obj.optLong("approvedAt"),
            lastUpdatedAt = obj.optLong("lastUpdatedAt", System.currentTimeMillis()),
        )
    }

    private companion object {
        const val KEY_USE_LIBRARY = "use_library"
        const val KEY_TTS_ENABLED = "tts_enabled"
        const val KEY_CHAT_HISTORY = "chat_history_json"
    }
}
