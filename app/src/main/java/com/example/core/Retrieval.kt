package com.example.core

import java.text.Normalizer
import kotlin.math.ln

/** Weighted keyword retrieval for passages in the user's local reference library. */
object Retrieval {
    data class Passage(val book: String, val text: String, val score: Double = 0.0)

    private val ignored = setOf(
        "que", "como", "cual", "cuales", "quien", "donde", "cuando", "porque", "para", "por",
        "con", "sin", "los", "las", "del", "una", "uno", "unos", "unas", "sobre", "dice",
        "libro", "libros", "manual", "manuales", "este", "esta", "estos", "estas", "ese", "esa",
        "the", "and", "what", "about", "hola", "estas", "bien", "gracias", "fue", "son", "era",
        "hay", "ser", "puedes", "podes", "quiero", "hacer", "tiene", "dime", "decime", "hoy",
        "mas", "pero", "muy", "entre", "todo", "toda", "todos", "todas", "tambien", "puede",
    )

    fun words(text: String): List<String> =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length > 2 && it !in ignored }

    /** Cuts a document into chunks around `size` characters without splitting words. */
    fun chunks(text: String, size: Int = 650): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        for (word in text.split(Regex("\\s+"))) {
            if (word.isEmpty()) continue
            if (current.isNotEmpty() && current.length + word.length + 1 > size) {
                result.add(current.toString())
                current.setLength(0)
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(word.take(size))
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }

    /** Rare matching words receive higher IDF-like weight than frequent ones. */
    fun search(question: String, passages: List<Passage>, limit: Int = 4): List<Passage> {
        val terms = words(question).toSet()
        if (terms.isEmpty() || passages.isEmpty()) return emptyList()
        val indexed = passages.map { it to words(it.text).toSet() }
        val weight = terms.associateWith { term ->
            ln(1.0 + passages.size.toDouble() / (1 + indexed.count { term in it.second }))
        }
        val needed = if (terms.size == 1 && terms.first().length >= 5) 1 else 2
        return indexed
            .mapNotNull { (passage, found) ->
                val shared = terms.filter { it in found }
                if (shared.size < needed) {
                    null
                } else {
                    val total = shared.sumOf { weight.getValue(it) }
                    passage.copy(score = total)
                }
            }
            .sortedByDescending { it.score }
            .take(limit)
    }
}
