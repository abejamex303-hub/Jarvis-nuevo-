package com.example.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

const val MAX_SKILL_CHARS = 4_000
private const val SKILLS_PREFS = "jarvis_ai_skills_prefs"
private const val KEY_BUILTIN_ENABLED = "builtin_enabled_ids"
private const val KEY_CUSTOM_SKILLS = "custom_skills_json"

enum class SkillScope(val label: String) {
    CHAT_ONLY("Solo chat"),
    CHAT_AND_MANUALS("Chat y manuales"),
}

data class AiSkill(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val instructions: String,
    val scope: SkillScope = SkillScope.CHAT_AND_MANUALS,
    val isBuiltIn: Boolean = false,
    val enabled: Boolean = false,
)

object BuiltInSkills {
    val all: List<AiSkill> = listOf(
        AiSkill(
            id = "builtin_caveman",
            name = "Caveman",
            description = "Respuestas cortas y directas para gastar menos tokens. Solo afecta al chat.",
            instructions = "Respondé en estilo ultracorto: frases mínimas, sin saludos, sin relleno ni introducciones. " +
                "Andá directo al punto usando palabras clave y listas breves cuando ayude. Nunca sacrifiques precisión técnica.",
            scope = SkillScope.CHAT_ONLY,
            isBuiltIn = true,
            enabled = false,
        ),
        AiSkill(
            id = "builtin_explicar_facil",
            name = "Explicar fácil",
            description = "Palabras simples y ejemplos cotidianos en el chat y los manuales.",
            instructions = "Usá lenguaje sencillo y cercano, pensado para principiantes. " +
                "Evitá jerga innecesaria; si usás un término técnico, explicalo enseguida con un ejemplo cotidiano claro.",
            scope = SkillScope.CHAT_AND_MANUALS,
            isBuiltIn = true,
            enabled = false,
        ),
        AiSkill(
            id = "builtin_corrector_estilo",
            name = "Corrector de estilo",
            description = "Texto más claro, natural y sin repeticiones en el chat y los manuales.",
            instructions = "Cuidá la redacción para que sea clara, fluida y sin repeticiones de palabras ni ideas. " +
                "Preferí oraciones directas, voz activa y conectores naturales. Eliminá redundancias y frases vacías.",
            scope = SkillScope.CHAT_AND_MANUALS,
            isBuiltIn = true,
            enabled = false,
        ),
    )
}

class AiSkillsStore(context: Context) {
    private val prefs = context.getSharedPreferences(SKILLS_PREFS, Context.MODE_PRIVATE)

    fun load(): List<AiSkill> {
        val enabledBuiltIns = prefs.getStringSet(KEY_BUILTIN_ENABLED, emptySet()).orEmpty()
        val builtIns = BuiltInSkills.all.map { it.copy(enabled = it.id in enabledBuiltIns) }

        val customJson = prefs.getString(KEY_CUSTOM_SKILLS, "[]").orEmpty()
        val customs = runCatching {
            val arr = JSONArray(customJson)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = obj.optString("name").trim()
                val instructions = obj.optString("instructions").trim().take(MAX_SKILL_CHARS)
                if (name.isBlank() || instructions.isBlank()) return@mapNotNull null
                val scope = runCatching {
                    SkillScope.valueOf(obj.optString("scope", SkillScope.CHAT_AND_MANUALS.name))
                }.getOrDefault(SkillScope.CHAT_AND_MANUALS)
                AiSkill(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    name = name,
                    description = obj.optString("description").trim(),
                    instructions = instructions,
                    scope = scope,
                    isBuiltIn = false,
                    enabled = obj.optBoolean("enabled", true),
                )
            }
        }.getOrDefault(emptyList())

        return builtIns + customs
    }

    fun save(skills: List<AiSkill>) {
        val enabledBuiltIns = skills
            .filter { it.isBuiltIn && it.enabled }
            .map { it.id }
            .toSet()
        val customArr = JSONArray()
        skills.filterNot { it.isBuiltIn }.forEach { skill ->
            customArr.put(
                JSONObject()
                    .put("id", skill.id)
                    .put("name", skill.name.trim())
                    .put("description", skill.description.trim())
                    .put("instructions", skill.instructions.trim().take(MAX_SKILL_CHARS))
                    .put("scope", skill.scope.name)
                    .put("enabled", skill.enabled),
            )
        }
        prefs.edit()
            .putStringSet(KEY_BUILTIN_ENABLED, enabledBuiltIns)
            .putString(KEY_CUSTOM_SKILLS, customArr.toString())
            .apply()
    }
}

fun buildSkillsInstruction(skills: List<AiSkill>, forManuals: Boolean): String {
    val active = skills.filter { skill ->
        skill.enabled &&
            skill.instructions.isNotBlank() &&
            (!forManuals || skill.scope == SkillScope.CHAT_AND_MANUALS)
    }
    if (active.isEmpty()) return ""
    return buildString {
        append("\n\nHabilidades activas del usuario (aplicá estas instrucciones de texto):\n")
        active.forEach { skill ->
            append("- [${skill.name}]: ")
            append(skill.instructions.trim().take(MAX_SKILL_CHARS))
            append('\n')
        }
    }.trimEnd()
}

/**
 * Parses a Markdown (.md / SKILL.md) file into an [AiSkill].
 * Supports optional YAML frontmatter (`name`, `description`, `scope`),
 * falls back to the first `# Heading`, and finally to [fallbackFileName].
 */
fun parseMarkdownSkill(rawMarkdown: String, fallbackFileName: String = ""): AiSkill? {
    val normalized = rawMarkdown
        .removePrefix("\uFEFF")
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .trim()
    if (normalized.isBlank()) return null

    var yamlName = ""
    var yamlDescription = ""
    var yamlScope: SkillScope? = null
    var body = normalized

    val frontmatterMatch = Regex("^---\\s*\\n([\\s\\S]*?)\\n---\\s*(?:\\n|$)").find(normalized)
    if (frontmatterMatch != null) {
        val header = frontmatterMatch.groupValues[1]
        body = normalized.substring(frontmatterMatch.range.last + 1).trim()
        val lines = header.lines()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val kv = Regex("^([a-zA-Z0-9_-]+)\\s*:\\s*(.*)$").matchEntire(line.trim())
            if (kv != null) {
                val key = kv.groupValues[1].lowercase()
                var value = kv.groupValues[2].trim()
                if (value == ">" || value == "|-" || value == "|" || value == ">-") {
                    val blockLines = mutableListOf<String>()
                    i++
                    while (i < lines.size && (lines[i].startsWith(" ") || lines[i].startsWith("\t") || lines[i].isBlank())) {
                        val trimmed = lines[i].trim()
                        if (trimmed.isNotEmpty()) blockLines.add(trimmed)
                        i++
                    }
                    value = blockLines.joinToString(" ")
                    i-- // compensated by loop increment
                } else {
                    value = value.removeSurrounding("\"").removeSurrounding("'").trim()
                }
                when (key) {
                    "name", "nombre", "title", "titulo" -> if (value.isNotBlank()) yamlName = value
                    "description", "descripcion", "summary", "resumen" -> if (value.isNotBlank()) yamlDescription = value
                    "scope", "alcance" -> {
                        val low = value.lowercase()
                        yamlScope = if (low.contains("solo chat") || low == "chat" || low == "chat_only") {
                            SkillScope.CHAT_ONLY
                        } else {
                            SkillScope.CHAT_AND_MANUALS
                        }
                    }
                }
            }
            i++
        }
    }

    // If the Markdown body is empty, abort rather than creating a blank skill
    val cleanInstructions = body.ifBlank { return null }.take(MAX_SKILL_CHARS)

    // Determine skill name: YAML > first H1 heading > cleaned file name
    val headingName = Regex("^#\\s+(.+)$", RegexOption.MULTILINE)
        .find(body)
        ?.groupValues?.get(1)
        ?.trim()
        .orEmpty()
    val fileDerivedName = fallbackFileName
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .replace(Regex("\\.(md|markdown|txt)$", RegexOption.IGNORE_CASE), "")
        .replace(Regex("[-_]+"), " ")
        .trim()
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }

    val finalName = yamlName
        .ifBlank { headingName }
        .ifBlank { fileDerivedName }
        .ifBlank { "Habilidad Markdown" }
        .take(80)

    val scope = yamlScope ?: SkillScope.CHAT_AND_MANUALS
    val finalDesc = yamlDescription
        .ifBlank {
            body.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("---") }
                ?.replace(Regex("[*_`\\[\\]]+"), "")
                ?.take(140)
                .orEmpty()
        }
        .ifBlank { if (scope == SkillScope.CHAT_ONLY) "Solo chat (.md)" else "Chat y manuales (.md)" }
        .take(200)

    return AiSkill(
        name = finalName,
        description = finalDesc,
        instructions = cleanInstructions,
        scope = scope,
        isBuiltIn = false,
        enabled = true,
    )
}
