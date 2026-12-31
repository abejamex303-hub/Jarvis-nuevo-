package com.example.core

/** Exports a [ManualProject] into clean, portable Markdown ready for Notion, Obsidian, or Word. */
object ManualExporter {
    fun toMarkdown(manual: ManualProject): String = buildString {
        appendLine("# ${manual.displayTitle}")
        if (manual.subtitle.isNotBlank()) {
            appendLine()
            appendLine("*${manual.subtitle.trim()}*")
        }
        appendLine()
        val meta = buildList {
            if (manual.author.isNotBlank()) add("**Autor:** ${manual.author.trim()}")
            if (manual.audience.isNotBlank()) add("**Público:** ${manual.audience.trim()}")
            add("**Idioma:** ${manual.language.trim()}")
            add("**Tono:** ${manual.tone.label}")
            add("**Extensión:** ${manual.totalWords} palabras (~${manual.estimatedPages} págs.)")
        }
        meta.forEach { appendLine("- $it") }

        val nonEmpty = manual.chapters.filter { it.title.isNotBlank() || it.body.isNotBlank() }
        if (nonEmpty.isNotEmpty() && manual.layout.includeToc) {
            appendLine()
            appendLine("---")
            appendLine()
            appendLine("## Índice")
            appendLine()
            nonEmpty.forEachIndexed { i, ch ->
                val badge = if (ch.status == ChapterStatus.APPROVED) " ✓" else ""
                appendLine("${i + 1}. ${ch.title.ifBlank { "Capítulo ${i + 1}" }}$badge")
            }
        }

        nonEmpty.forEachIndexed { i, ch ->
            appendLine()
            appendLine("---")
            appendLine()
            appendLine("## Capítulo ${i + 1}: ${ch.title.ifBlank { "Sin título" }}")
            if (ch.objective.isNotBlank()) {
                appendLine()
                appendLine("> **Objetivo:** ${ch.objective.trim()}")
            }
            if (ch.body.isNotBlank()) {
                appendLine()
                appendLine(ch.body.trim())
            }
        }

        if (manual.sources.isNotEmpty() && manual.layout.includeSources) {
            appendLine()
            appendLine("---")
            appendLine()
            appendLine("## Fuentes y referencias")
            appendLine()
            manual.sources.forEachIndexed { i, src ->
                val title = src.title.ifBlank { src.url }
                if (src.url.isNotBlank()) {
                    appendLine("${i + 1}. [$title](${src.url})")
                } else {
                    appendLine("${i + 1}. $title")
                }
            }
        }
    }
}
