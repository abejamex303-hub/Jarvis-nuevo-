package com.example.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Reads manuals/books picked with Android's Storage Access Framework and stores extracted text. */
class LibraryManager(private val context: Context) {
    private val folder = File(context.filesDir, "library").apply { mkdirs() }

    fun books(): List<File> =
        folder.listFiles { file -> file.extension == "txt" }?.sortedBy { it.name }.orEmpty()

    fun bookInfos(): List<LibraryBookInfo> = books().map { file ->
        val content = runCatching { file.readText() }.getOrDefault("")
        LibraryBookInfo(
            id = file.name,
            title = file.nameWithoutExtension.replace('_', ' '),
            wordCount = BookText.countWords(content),
            chunkCount = Retrieval.chunks(content).size,
        )
    }

    fun removeById(id: String) {
        val target = File(folder, id)
        if (target.parentFile == folder && target.exists()) {
            target.delete()
        }
    }

    /** Imports a document URI and returns its clean display title. */
    fun add(uri: Uri): String {
        val name = displayName(uri)
        val text = read(uri, name).trim()
        check(text.length > 80) {
            "No se encontró texto legible. Si es un PDF escaneado como imagen, necesita OCR previo."
        }
        check(text.length <= MAX_CHARS) {
            "El archivo supera el límite de tamaño (4 millones de caracteres)."
        }
        val title = BookText.safeName(name.substringBeforeLast('.'))
        File(folder, "$title.txt").writeText(text)
        return title.replace('_', ' ')
    }

    fun passages(): List<Retrieval.Passage> = books().flatMap { book ->
        val title = book.nameWithoutExtension.replace('_', ' ')
        val content = runCatching { book.readText() }.getOrDefault("")
        Retrieval.chunks(content).map { Retrieval.Passage(title, it) }
    }

    private fun displayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) return it.getString(0) ?: "manual"
        }
        return "manual"
    }

    private fun read(uri: Uri, name: String): String {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri).orEmpty()
        if (mime.startsWith("application/vnd.google-apps")) {
            val offered = resolver.getStreamTypes(uri, "*/*")?.toList().orEmpty()
            val type = listOf("text/plain", "application/pdf").firstOrNull { it in offered }
                ?: error("Drive no permite exportar este documento.")
            val descriptor = resolver.openTypedAssetFileDescriptor(uri, type, null)
                ?: error("No se pudo abrir el documento de Drive.")
            return descriptor.use {
                it.createInputStream().use { s ->
                    if (type == "text/plain") plain(s) else pdf(s)
                }
            }
        }
        val input = resolver.openInputStream(uri)
            ?: error("No se pudo abrir el archivo seleccionado.")
        return input.use { stream ->
            when (name.substringAfterLast('.', "").lowercase()) {
                "pdf" -> pdf(stream)
                "epub" -> zip(stream) { it.endsWith(".xhtml") || it.endsWith(".html") || it.endsWith(".htm") }
                "docx" -> zip(stream) { it == "word/document.xml" }
                "odt" -> zip(stream) { it == "content.xml" }
                "html", "htm" -> stripTags(plain(stream))
                "txt", "md", "csv" -> plain(stream)
                else -> when {
                    mime == "application/pdf" -> pdf(stream)
                    mime.startsWith("text/") -> plain(stream)
                    else -> error("Formato no compatible. Usá PDF, EPUB, Word (.docx), ODT, HTML o TXT.")
                }
            }
        }
    }

    private fun plain(stream: InputStream): String = stream.readBytes().toString(Charsets.UTF_8)

    private fun pdf(stream: InputStream): String {
        PDFBoxResourceLoader.init(context.applicationContext)
        return PDDocument.load(stream).use { PDFTextStripper().getText(it) }
    }

    private fun zip(stream: InputStream, wanted: (String) -> Boolean): String {
        val result = StringBuilder()
        ZipInputStream(stream).use { archive ->
            while (true) {
                val entry = archive.nextEntry ?: break
                if (wanted(entry.name.lowercase())) {
                    result.append(stripTags(archive.readBytes().toString(Charsets.UTF_8))).append('\n')
                    check(result.length <= MAX_CHARS) { "El archivo es demasiado grande." }
                }
            }
        }
        return result.toString()
    }

    private fun stripTags(markup: String): String = markup
        .replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
        .replace(Regex("(?i)</(w:p|text:p|p|div|h[1-6]|li)>|<br\\s*/?>"), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")

    private companion object {
        const val MAX_CHARS = 4_000_000
    }
}
