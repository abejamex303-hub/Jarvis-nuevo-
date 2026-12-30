package com.example.core

/** Text rules for the manual studio, pure Kotlin for easy testing. */
object BookText {
    private val verifyRegex = Regex("\\[VERIFICAR[^\\]]*\\]", RegexOption.IGNORE_CASE)

    fun countWords(text: String): Int =
        text.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    fun countVerifyFlags(text: String): Int =
        verifyRegex.findAll(text).count()

    fun estimatePages(totalWords: Int, wordsPerPage: Int = 270): Int =
        if (totalWords <= 0) 0 else ((totalWords + wordsPerPage - 1) / wordsPerPage).coerceAtLeast(1)

    fun safeName(value: String): String =
        value.trim()
            .replace(Regex("[^\\p{L}\\p{N}_-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(50)
            .ifBlank { "manual" }

    /** Splits a paragraph into lines no wider than maxWidth, also breaking long words or URLs. */
    fun wrap(text: String, maxWidth: Float, measure: (String) -> Float): List<String> {
        val lines = mutableListOf<String>()
        var line = ""
        for (word in text.split(Regex("\\s+")).filter { it.isNotEmpty() }) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (measure(candidate) <= maxWidth) {
                line = candidate
                continue
            }
            if (line.isNotEmpty()) lines.add(line)
            var rest = word
            while (rest.length > 1 && measure(rest) > maxWidth) {
                var end = rest.length - 1
                while (end > 1 && measure(rest.substring(0, end)) > maxWidth) end--
                lines.add(rest.substring(0, end))
                rest = rest.substring(end)
            }
            line = rest
        }
        if (line.isNotEmpty()) lines.add(line)
        return lines
    }
}
