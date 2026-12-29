package com.example.data.parser

import java.util.Locale
import java.util.UUID

enum class PropertyType(val label: String) {
    TEXT("Text"),
    LIST("List"),
    NUMBER("Number"),
    CHECKBOX("Checkbox"),
    DATE("Date"),
    DATETIME("Date & time")
}

data class NoteProperty(
    val id: String = UUID.randomUUID().toString(),
    val key: String,
    val type: PropertyType,
    val textValue: String = "",
    val listValue: List<String> = emptyList(),
    val numberValue: String = "",
    val boolValue: Boolean = false,
    val dateValue: String = "",
    val dateTimeValue: String = ""
) {
    fun convertToType(newType: PropertyType): NoteProperty {
        if (type == newType) return this
        val asText = when (type) {
            PropertyType.TEXT -> textValue
            PropertyType.LIST -> listValue.joinToString(", ")
            PropertyType.NUMBER -> numberValue
            PropertyType.CHECKBOX -> boolValue.toString()
            PropertyType.DATE -> dateValue
            PropertyType.DATETIME -> dateTimeValue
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
            PropertyType.DATE -> {
                val datePart = asText.trim().substringBefore('T').substringBefore(' ').trim()
                copy(
                    type = PropertyType.DATE,
                    dateValue = datePart.takeIf { FrontmatterCodec.isIsoDate(it) }.orEmpty()
                )
            }
            PropertyType.DATETIME -> {
                val trimmed = asText.trim()
                val resolved = when {
                    FrontmatterCodec.isIsoDateTime(trimmed) -> FrontmatterCodec.normalizeIsoDateTime(trimmed)
                    FrontmatterCodec.isIsoDate(trimmed) -> "${trimmed}T09:00"
                    else -> ""
                }
                copy(
                    type = PropertyType.DATETIME,
                    dateTimeValue = resolved
                )
            }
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

data class YamlParseResult(
    val properties: List<NoteProperty>,
    val rawExtras: List<String>,
    val errorMessage: String? = null
)

data class VaultPropertyCatalog(
    val allKeys: List<String> = FrontmatterCodec.builtInSuggestedKeys,
    val valuesByKey: Map<String, List<String>> = emptyMap(),
    val keyFrequencies: Map<String, Int> = emptyMap()
) {
    fun suggestValues(
        key: String,
        query: String = "",
        exclude: Set<String> = emptySet(),
        limit: Int = 6
    ): List<String> {
        val candidates = valuesByKey[key.trim().lowercase(Locale.ROOT)].orEmpty()
        if (candidates.isEmpty()) return emptyList()
        val q = query.trim().lowercase(Locale.ROOT)
        val excludeLower = exclude.map { it.trim().lowercase(Locale.ROOT) }.toSet()
        return candidates
            .asSequence()
            .filter { candidate ->
                val lower = candidate.lowercase(Locale.ROOT)
                lower !in excludeLower && (q.isEmpty() || lower.contains(q))
            }
            .take(limit)
            .toList()
    }
}

object FrontmatterCodec {

    private val FRONTMATTER_REGEX = Regex("""^---\r?\n([\s\S]*?)\r?\n---(?:\r?\n|$)""")
    private val EMPTY_FRONTMATTER_REGEX = Regex("""^---\r?\n---(?:\r?\n|$)""")
    private val KEY_LINE_REGEX = Regex("""^([A-Za-z0-9_.\-]+(?:\s+[A-Za-z0-9_.\-]+)*)\s*:\s*(.*)$""")
    private val ISO_DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val ISO_DATETIME_REGEX = Regex("""^\d{4}-\d{2}-\d{2}[T ]\d{2}:\d{2}(?::\d{2})?$""")
    private val NUMBER_REGEX = Regex("""^-?\d+(?:\.\d+)?$""")

    val builtInSuggestedKeys: List<String> = listOf(
        "tags",
        "aliases",
        "status",
        "created",
        "updated",
        "due",
        "reminder",
        "rating",
        "source",
        "done"
    )

    fun defaultTypeForKey(rawKey: String): PropertyType {
        return when (rawKey.trim().lowercase(Locale.ROOT)) {
            "tags", "tag", "aliases", "alias", "cssclasses", "cssclass" -> PropertyType.LIST
            "created", "updated", "due", "date", "deadline", "published_date" -> PropertyType.DATE
            "reminder", "scheduled", "starts", "ends", "created_at", "updated_at", "timestamp", "datetime" ->
                PropertyType.DATETIME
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

    fun isIsoDateTime(value: String): Boolean = ISO_DATETIME_REGEX.matches(value.trim())

    fun normalizeIsoDateTime(value: String): String {
        val trimmed = value.trim()
        val match = Regex("""^(\d{4}-\d{2}-\d{2})[T ](\d{2}:\d{2})(?::(\d{2}))?$""").find(trimmed)
            ?: return trimmed
        val datePart = match.groupValues[1]
        val timePart = match.groupValues[2]
        val secPart = match.groupValues[3]
        return if (secPart.isNotEmpty() && secPart != "00") {
            "${datePart}T${timePart}:$secPart"
        } else {
            "${datePart}T${timePart}"
        }
    }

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
        val parsed = parseYamlLines(fmText.lines(), strictValidation = false)

        return ParsedFrontmatterDocument(
            properties = parsed.properties,
            rawExtras = parsed.rawExtras,
            body = body,
            bodyStartOffset = bodyStart
        )
    }

    /**
     * Parses raw YAML frontmatter lines (with or without outer `---` fences) and validates syntax
     * for the interactive Raw YAML editor.
     */
    fun parseFrontmatterBlock(rawBlock: String): YamlParseResult {
        val normalized = stripOptionalFrontmatterFences(rawBlock)
        if (normalized.isBlank()) {
            return YamlParseResult(properties = emptyList(), rawExtras = emptyList(), errorMessage = null)
        }
        return parseYamlLines(normalized.lines(), strictValidation = true)
    }

    /**
     * Serializes properties + preserved raw extras into the inner YAML block (without `---` fences)
     * for the interactive Raw YAML editor.
     */
    fun serializeFrontmatterBlock(
        properties: List<NoteProperty>,
        rawExtras: List<String>
    ): String {
        if (properties.isEmpty() && rawExtras.isEmpty()) return ""
        val sb = StringBuilder()
        appendYamlBody(sb, properties, rawExtras)
        return sb.toString().trimEnd('\n')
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
        appendYamlBody(sb, properties, rawExtras)
        sb.append("---")
        if (body.isNotEmpty()) {
            sb.append('\n').append(body)
        }
        return sb.toString()
    }

    /**
     * Extracts existing property keys across a single markdown document.
     */
    fun extractKeysOnly(markdown: String): List<String> {
        val fmMatch = FRONTMATTER_REGEX.find(markdown) ?: return emptyList()
        return fmMatch.groupValues[1].lines().mapNotNull { line ->
            if (line.trim().startsWith("#")) return@mapNotNull null
            KEY_LINE_REGEX.find(line)?.groupValues?.get(1)?.trim()
        }
    }

    /**
     * Scans markdown documents across a vault to build key suggestions and per-key value autocomplete.
     */
    fun buildPropertyCatalog(markdownDocuments: Iterable<String>): VaultPropertyCatalog {
        val keyDisplayByLower = linkedMapOf<String, String>()
        val keyCounts = mutableMapOf<String, Int>()
        val valueCountsByKey = mutableMapOf<String, MutableMap<String, Int>>()
        val valueDisplayByLower = mutableMapOf<String, MutableMap<String, String>>()

        for (doc in markdownDocuments) {
            if (!doc.startsWith("---")) continue
            val parsed = parseDocument(doc)
            if (!parsed.hasFrontmatter) continue

            for (prop in parsed.properties) {
                val cleanKey = prop.key.trim()
                if (cleanKey.isEmpty()) continue
                val lowerKey = cleanKey.lowercase(Locale.ROOT)
                keyDisplayByLower.putIfAbsent(lowerKey, cleanKey)
                keyCounts[lowerKey] = (keyCounts[lowerKey] ?: 0) + 1

                val valueFreqs = valueCountsByKey.getOrPut(lowerKey) { linkedMapOf() }
                val valueDisplay = valueDisplayByLower.getOrPut(lowerKey) { linkedMapOf() }

                fun recordValue(raw: String) {
                    val trimmed = raw.trim()
                    if (trimmed.isEmpty()) return
                    val vLower = trimmed.lowercase(Locale.ROOT)
                    valueDisplay.putIfAbsent(vLower, trimmed)
                    valueFreqs[vLower] = (valueFreqs[vLower] ?: 0) + 1
                }

                when (prop.type) {
                    PropertyType.TEXT -> recordValue(prop.textValue)
                    PropertyType.LIST -> prop.listValue.forEach { recordValue(it) }
                    PropertyType.NUMBER -> recordValue(prop.numberValue)
                    PropertyType.DATE -> recordValue(prop.dateValue)
                    PropertyType.DATETIME -> recordValue(prop.dateTimeValue)
                    PropertyType.CHECKBOX -> Unit
                }
            }
        }

        val orderedVaultKeys = keyCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .mapNotNull { keyDisplayByLower[it.key] }

        val seenKeysLower = orderedVaultKeys.map { it.lowercase(Locale.ROOT) }.toMutableSet()
        val combinedKeys = orderedVaultKeys.toMutableList()
        builtInSuggestedKeys.forEach { builtIn ->
            if (seenKeysLower.add(builtIn.lowercase(Locale.ROOT))) {
                combinedKeys.add(builtIn)
            }
        }

        val valuesByKey = valueCountsByKey.mapValues { (lowerKey, freqMap) ->
            val displayMap = valueDisplayByLower[lowerKey].orEmpty()
            freqMap.entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .mapNotNull { displayMap[it.key] }
        }

        return VaultPropertyCatalog(
            allKeys = combinedKeys,
            valuesByKey = valuesByKey,
            keyFrequencies = keyCounts
        )
    }

    private fun stripOptionalFrontmatterFences(rawBlock: String): String {
        val lines = rawBlock.lines()
        val start = if (lines.firstOrNull()?.trim() == "---") 1 else 0
        val end = if (lines.size > start && lines.lastOrNull()?.trim() == "---") lines.lastIndex else lines.size
        return lines.subList(start, end).joinToString("\n")
    }

    private fun parseYamlLines(
        lines: List<String>,
        strictValidation: Boolean
    ): YamlParseResult {
        val properties = mutableListOf<NoteProperty>()
        val rawExtras = mutableListOf<String>()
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
            if (strictValidation && (line.startsWith(" ") || line.startsWith("\t"))) {
                return YamlParseResult(
                    properties = emptyList(),
                    rawExtras = emptyList(),
                    errorMessage = "Line ${idx + 1}: unexpected indentation without a parent key"
                )
            }

            val keyMatch = KEY_LINE_REGEX.find(line)
            if (keyMatch == null) {
                if (strictValidation) {
                    return YamlParseResult(
                        properties = emptyList(),
                        rawExtras = emptyList(),
                        errorMessage = "Line ${idx + 1}: expected \"key: value\" syntax"
                    )
                }
                rawExtras.add(line)
                idx++
                continue
            }

            val key = keyMatch.groupValues[1].trim()
            val rawValue = keyMatch.groupValues[2].trim()
            val lowerKey = key.lowercase(Locale.ROOT)
            val forceList = lowerKey == "tags" || lowerKey == "aliases" || lowerKey == "cssclasses"

            if (rawValue.isEmpty()) {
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
                        if (strictValidation && hasUnclosedQuote(stripped)) {
                            return YamlParseResult(
                                properties = emptyList(),
                                rawExtras = emptyList(),
                                errorMessage = "Unclosed quote in \"$key\" list item"
                            )
                        }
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
            if (rawValue.startsWith("[")) {
                if (!rawValue.endsWith("]")) {
                    if (strictValidation) {
                        return YamlParseResult(
                            properties = emptyList(),
                            rawExtras = emptyList(),
                            errorMessage = "Line ${idx + 1}: missing closing \"]\" for \"$key\""
                        )
                    }
                } else {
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
            }

            if (strictValidation && hasUnclosedQuote(rawValue)) {
                return YamlParseResult(
                    properties = emptyList(),
                    rawExtras = emptyList(),
                    errorMessage = "Line ${idx + 1}: unclosed quote in value for \"$key\""
                )
            }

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
                !isQuoted && isIsoDateTime(unquoted) -> NoteProperty(
                    key = key,
                    type = PropertyType.DATETIME,
                    dateTimeValue = normalizeIsoDateTime(unquoted)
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

        return YamlParseResult(
            properties = properties,
            rawExtras = rawExtras,
            errorMessage = null
        )
    }

    private fun appendYamlBody(
        sb: StringBuilder,
        properties: List<NoteProperty>,
        rawExtras: List<String>
    ) {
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
                PropertyType.DATETIME -> {
                    val trimmed = prop.dateTimeValue.trim()
                    if (trimmed.isEmpty()) {
                        sb.append("$cleanKey:\n")
                    } else {
                        sb.append("$cleanKey: ${normalizeIsoDateTime(trimmed)}\n")
                    }
                }
            }
        }
        rawExtras.forEach { line ->
            sb.append(line).append('\n')
        }
    }

    private fun hasUnclosedQuote(raw: String): Boolean {
        if (raw.startsWith("\"") && (!raw.endsWith("\"") || raw.length < 2)) return true
        if (raw.startsWith("'") && (!raw.endsWith("'") || raw.length < 2)) return true
        return false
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
            isIsoDate(value) ||
            isIsoDateTime(value)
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
