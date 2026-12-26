package com.example.data.parser

import java.util.Locale
import java.util.UUID

enum class PropertyType(val label: String) {
    TEXT("Text"),
    LIST("List"),
    NUMBER("Number"),
    CHECKBOX("Checkbox"),
    DATE("Date")
}

data class NoteProperty(
    val id: String = UUID.randomUUID().toString(),
    val key: String,
    val type: PropertyType,
    val textValue: String = "",
    val listValue: List<String> = emptyList(),
    val numberValue: String = "",
    val boolValue: Boolean = false,
    val dateValue: String = ""
) {
    fun convertToType(newType: PropertyType): NoteProperty {
        if (type == newType) return this
        val asText = when (type) {
            PropertyType.TEXT -> textValue
            PropertyType.LIST -> listValue.joinToString(", ")
            PropertyType.NUMBER -> numberValue
            PropertyType.CHECKBOX -> boolValue.toString()
            PropertyType.DATE -> dateValue
        }
        return when (newType) {
            PropertyType.TEXT -> copy(
                type = PropertyType.TEXT,
                textValue = asText
            )
            PropertyType.LIST -> copy(
                type = PropertyType.LIST,
                listValue = asText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            )
            PropertyType.NUMBER -> copy(
                type = PropertyType.NUMBER,
                numberValue = asText.trim().takeIf { FrontmatterCodec.isNumericLiteral(it) }.orEmpty()
            )
            PropertyType.CHECKBOX -> copy(
                type = PropertyType.CHECKBOX,
                boolValue = asText.trim().lowercase(Locale.ROOT) in setOf("true", "yes", "1", "on")
            )
            PropertyType.DATE -> copy(
                type = PropertyType.DATE,
                dateValue = asText.trim().takeIf { FrontmatterCodec.isIsoDate(it) }.orEmpty()
            )
        }
    }
}

data class ParsedFrontmatterDocument(
    val properties: List<NoteProperty>,
    val rawExtras: List<String>,
    val body: String,
    val bodyStartOffset: Int
) {
    val hasFrontmatter: Boolean
        get() = properties.isNotEmpty() || rawExtras.isNotEmpty()
}

object FrontmatterCodec {

    private val FRONTMATTER_REGEX = Regex("""^---\r?\n([\s\S]*?)\r?\n---(?:\r?\n|$)""")
    private val EMPTY_FRONTMATTER_REGEX = Regex("""^---\r?\n---(?:\r?\n|$)""")
    private val KEY_LINE_REGEX = Regex("""^([A-Za-z0-9_.\-]+(?:\s+[A-Za-z0-9_.\-]+)*)\s*:\s*(.*)$""")
    private val ISO_DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val NUMBER_REGEX = Regex("""^-?\d+(?:\.\d+)?$""")

    val builtInSuggestedKeys: List<String> = listOf(
        "tags",
        "aliases",
        "status",
        "created",
        "updated",
        "due",
        "rating",
        "source",
        "done"
    )

    fun defaultTypeForKey(rawKey: String): PropertyType {
        return when (rawKey.trim().lowercase(Locale.ROOT)) {
            "tags", "tag", "aliases", "alias", "cssclasses", "cssclass" -> PropertyType.LIST
            "created", "updated", "due", "date", "deadline", "published_date" -> PropertyType.DATE
            "done", "completed", "archived", "published", "draft", "pinned" -> PropertyType.CHECKBOX
            "rating", "score", "priority", "order", "count", "pages" -> PropertyType.NUMBER
            else -> PropertyType.TEXT
        }
    }

    fun sanitizeKey(raw: String): String {
        return raw.trim()
            .replace(":", "")
            .replace(Regex("""\s+"""), "-")
            .replace(Regex("""[^A-Za-z0-9_.\-]"""), "")
    }

    fun isIsoDate(value: String): Boolean = ISO_DATE_REGEX.matches(value.trim())

    fun isNumericLiteral(value: String): Boolean = NUMBER_REGEX.matches(value.trim())

    fun parseDocument(markdown: String): ParsedFrontmatterDocument {
        val emptyMatch = EMPTY_FRONTMATTER_REGEX.find(markdown)
        if (emptyMatch != null) {
            val offset = emptyMatch.range.last + 1
            return ParsedFrontmatterDocument(
                properties = emptyList(),
                rawExtras = emptyList(),
                body = markdown.substring(offset),
                bodyStartOffset = offset
            )
        }

        val fmMatch = FRONTMATTER_REGEX.find(markdown)
            ?: return ParsedFrontmatterDocument(
                properties = emptyList(),
                rawExtras = emptyList(),
                body = markdown,
                bodyStartOffset = 0
            )

        val fmText = fmMatch.groupValues[1]
        val bodyStart = fmMatch.range.last + 1
        val body = markdown.substring(bodyStart)

        val properties = mutableListOf<NoteProperty>()
        val rawExtras = mutableListOf<String>()
        val lines = fmText.lines()
        var idx = 0

        while (idx < lines.size) {
            val line = lines[idx]
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                idx++
                continue
            }
            if (trimmed.startsWith("#")) {
                rawExtras.add(line)
                idx++
                continue
            }

            val keyMatch = KEY_LINE_REGEX.find(line)
            if (keyMatch == null) {
                rawExtras.add(line)
                idx++
                continue
            }

            val key = keyMatch.groupValues[1].trim()
            val rawValue = keyMatch.groupValues[2].trim()
            val lowerKey = key.lowercase(Locale.ROOT)
            val forceList = lowerKey == "tags" || lowerKey == "aliases" || lowerKey == "cssclasses"

            if (rawValue.isEmpty()) {
                // Inspect following indented lines to distinguish YAML list vs nested object vs blank value
                val blockLines = mutableListOf<String>()
                var lookAhead = idx + 1
                while (lookAhead < lines.size) {
                    val nextLine = lines[lookAhead]
                    val nextTrimmed = nextLine.trim()
                    if (nextTrimmed.isEmpty()) {
                        lookAhead++
                        continue
                    }
                    val isIndented = nextLine.startsWith(" ") || nextLine.startsWith("\t")
                    val isUnindentedListItem = nextTrimmed.startsWith("- ") || nextTrimmed == "-"
                    if (isIndented || isUnindentedListItem) {
                        blockLines.add(nextLine)
                        lookAhead++
                    } else {
                        break
                    }
                }

                if (blockLines.isNotEmpty() && blockLines.all {
                        val t = it.trim()
                        t.startsWith("- ") || t == "-"
                    }
                ) {
                    val items = blockLines.mapNotNull { itemLine ->
                        val stripped = itemLine.trim().removePrefix("-").trim()
                        unquoteYamlScalar(stripped).takeIf { it.isNotEmpty() }
                    }
                    properties.add(
                        NoteProperty(
                            key = key,
                            type = PropertyType.LIST,
                            listValue = items
                        )
                    )
                    idx = lookAhead
                    continue
                } else if (blockLines.isNotEmpty()) {
                    // Unsupported nested YAML mapping — preserve verbatim
                    rawExtras.add(line)
                    rawExtras.addAll(blockLines)
                    idx = lookAhead
                    continue
                } else {
                    val fallbackType = defaultTypeForKey(key)
                    properties.add(
                        NoteProperty(
                            key = key,
                            type = if (forceList) PropertyType.LIST else fallbackType
                        )
                    )
                    idx++
                    continue
                }
            }

            // Inline list syntax: [a, b, c]
            if (rawValue.startsWith("[") && rawValue.endsWith("]")) {
                val inner = rawValue.removePrefix("[").removeSuffix("]").trim()
                val items = if (inner.isEmpty()) emptyList() else {
                    splitYamlInlineList(inner).mapNotNull { token ->
                        unquoteYamlScalar(token.trim()).takeIf { it.isNotEmpty() }
                    }
                }
                properties.add(
                    NoteProperty(
                        key = key,
                        type = PropertyType.LIST,
                        listValue = items
                    )
                )
                idx++
                continue
            }

            // Quoted scalar preserves TEXT even if contents look numeric/boolean/date
            val isQuoted = (rawValue.startsWith("\"") && rawValue.endsWith("\"") && rawValue.length >= 2) ||
                (rawValue.startsWith("'") && rawValue.endsWith("'") && rawValue.length >= 2)
            val unquoted = unquoteYamlScalar(rawValue)

            val property = when {
                forceList -> NoteProperty(
                    key = key,
                    type = PropertyType.LIST,
                    listValue = unquoted.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                )
                !isQuoted && (unquoted.equals("true", true) || unquoted.equals("false", true)) -> NoteProperty(
                    key = key,
                    type = PropertyType.CHECKBOX,
                    boolValue = unquoted.equals("true", true)
                )
                !isQuoted && isIsoDate(unquoted) -> NoteProperty(
                    key = key,
                    type = PropertyType.DATE,
                    dateValue = unquoted
                )
                !isQuoted && isNumericLiteral(unquoted) -> NoteProperty(
                    key = key,
                    type = PropertyType.NUMBER,
                    numberValue = unquoted
                )
                else -> NoteProperty(
                    key = key,
                    type = PropertyType.TEXT,
                    textValue = unquoted
                )
            }
            properties.add(property)
            idx++
        }

        return ParsedFrontmatterDocument(
            properties = properties,
            rawExtras = rawExtras,
            body = body,
            bodyStartOffset = bodyStart
        )
    }

    fun serializeDocument(
        properties: List<NoteProperty>,
        rawExtras: List<String>,
        body: String
    ): String {
        if (properties.isEmpty() && rawExtras.isEmpty()) {
            return body
        }

        val sb = StringBuilder()
        sb.append("---\n")
        properties.forEach { prop ->
            val cleanKey = prop.key.trim()
            if (cleanKey.isEmpty()) return@forEach
            when (prop.type) {
                PropertyType.TEXT -> {
                    if (prop.textValue.isEmpty()) {
                        sb.append("$cleanKey:\n")
                    } else {
                        sb.append("$cleanKey: ${formatTextScalar(prop.textValue)}\n")
                    }
                }
                PropertyType.LIST -> {
                    val items = prop.listValue.map { it.trim() }.filter { it.isNotEmpty() }
                    if (items.isEmpty()) {
                        sb.append("$cleanKey: []\n")
                    } else if (items.size <= 4 && items.all { !it.contains(",") && !it.contains("\"") && it.length <= 32 }) {
                        val rendered = items.joinToString(", ") { formatListItemScalar(it) }
                        sb.append("$cleanKey: [$rendered]\n")
                    } else {
                        sb.append("$cleanKey:\n")
                        items.forEach { item ->
                            sb.append("  - ${formatListItemScalar(item)}\n")
                        }
                    }
                }
                PropertyType.NUMBER -> {
                    val trimmed = prop.numberValue.trim()
                    if (trimmed.isEmpty()) {
                        sb.append("$cleanKey:\n")
                    } else if (isNumericLiteral(trimmed)) {
                        sb.append("$cleanKey: $trimmed\n")
                    } else {
                        sb.append("$cleanKey: ${formatTextScalar(trimmed)}\n")
                    }
                }
                PropertyType.CHECKBOX -> {
                    sb.append("$cleanKey: ${if (prop.boolValue) "true" else "false"}\n")
                }
                PropertyType.DATE -> {
                    val trimmed = prop.dateValue.trim()
                    if (trimmed.isEmpty()) {
                        sb.append("$cleanKey:\n")
                    } else {
                        sb.append("$cleanKey: $trimmed\n")
                    }
                }
            }
        }
        rawExtras.forEach { line ->
            sb.append(line).append('\n')
        }
        sb.append("---")
        if (body.isNotEmpty()) {
            sb.append('\n').append(body)
        }
        return sb.toString()
    }

    /**
     * Extracts existing property keys across multiple note excerpts/raw contents for autocomplete.
     */
    fun extractKeysOnly(markdown: String): List<String> {
        val fmMatch = FRONTMATTER_REGEX.find(markdown) ?: return emptyList()
        return fmMatch.groupValues[1].lines().mapNotNull { line ->
            if (line.trim().startsWith("#")) return@mapNotNull null
            KEY_LINE_REGEX.find(line)?.groupValues?.get(1)?.trim()
        }
    }

    private fun formatTextScalar(value: String): String {
        val needsQuote = value.startsWith(" ") ||
            value.endsWith(" ") ||
            value.contains(": ") ||
            value.contains("#") ||
            value.contains("\n") ||
            value.contains("[") ||
            value.contains("]") ||
            value.contains("{") ||
            value.contains("}") ||
            value.contains("\"") ||
            value.startsWith("'") ||
            value.startsWith("-") ||
            value.startsWith("*") ||
            value.startsWith("&") ||
            value.startsWith("!") ||
            value.startsWith("|") ||
            value.startsWith(">") ||
            value.startsWith("%") ||
            value.startsWith("@") ||
            value.startsWith("`") ||
            value.equals("true", ignoreCase = true) ||
            value.equals("false", ignoreCase = true) ||
            value.equals("null", ignoreCase = true) ||
            isNumericLiteral(value) ||
            isIsoDate(value)
        return if (needsQuote) {
            val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")
            "\"$escaped\""
        } else {
            value
        }
    }

    private fun formatListItemScalar(item: String): String {
        val needsQuote = item.contains(",") ||
            item.contains(": ") ||
            item.contains("[") ||
            item.contains("]") ||
            item.contains("\"") ||
            item.startsWith("#") ||
            item.startsWith(" ") ||
            item.endsWith(" ")
        return if (needsQuote) {
            val escaped = item.replace("\\", "\\\\").replace("\"", "\\\"")
            "\"$escaped\""
        } else {
            item
        }
    }

    private fun unquoteYamlScalar(raw: String): String {
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length >= 2 -> {
                trimmed.substring(1, trimmed.length - 1)
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")
            }
            trimmed.startsWith("'") && trimmed.endsWith("'") && trimmed.length >= 2 -> {
                trimmed.substring(1, trimmed.length - 1)
                    .replace("''", "'")
            }
            else -> trimmed
        }
    }

    private fun splitYamlInlineList(inner: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inDouble = false
        var inSingle = false
        var escaped = false
        for (ch in inner) {
            when {
                escaped -> {
                    current.append(ch)
                    escaped = false
                }
                ch == '\\' && inDouble -> {
                    current.append(ch)
                    escaped = true
                }
                ch == '"' && !inSingle -> {
                    inDouble = !inDouble
                    current.append(ch)
                }
                ch == '\'' && !inDouble -> {
                    inSingle = !inSingle
                    current.append(ch)
                }
                ch == ',' && !inDouble && !inSingle -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }
}
