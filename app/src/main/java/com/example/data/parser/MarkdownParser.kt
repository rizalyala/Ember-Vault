package com.example.data.parser

import java.security.MessageDigest
import java.util.Locale

data class ParsedLink(
    val rawTitle: String,
    val normalizedTitle: String,
    val displayAlias: String?,
    val contextSnippet: String
)

data class ParsedMarkdown(
    val links: List<ParsedLink>,
    val tags: List<String>,
    val wordCount: Int,
    val excerpt: String
)

object MarkdownParser {

    // Matches [[Target]] or [[Target|Alias]] or [[Target#Heading|Alias]], ignoring escaped or code blocks
    private val WIKI_LINK_REGEX = Regex("""\[\[([^\]|#]+)(?:#[^\]|]*)?(?:\|([^\]]+))?\]\]""")
    // Matches #tag or #nested/tag not preceded by alphanumeric or & (avoids hex colors in CSS/text)
    private val TAG_REGEX = Regex("""(?:^|[\s,;(])#([A-Za-z][A-Za-z0-9_/-]*)""")
    private val FRONTMATTER_REGEX = Regex("""^---\r?\n([\s\S]*?)\r?\n---(?:\r?\n|$)""")
    private val CODE_FENCE_REGEX = Regex("""```[\s\S]*?```""")
    private val INLINE_CODE_REGEX = Regex("""`[^`\n]+`""")

    fun normalizeTitle(raw: String): String {
        return raw.trim()
            .removeSuffix(".md")
            .lowercase(Locale.ROOT)
            .replace(Regex("""\s+"""), " ")
    }

    fun sanitizeFileName(rawTitle: String): String {
        val cleaned = rawTitle.trim()
            .removeSuffix(".md")
            .replace(Regex("""[\\/:*?"<>|]"""), "-")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.')
        return if (cleaned.isBlank()) "Untitled Note" else cleaned.take(80)
    }

    fun sha256(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(content.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun parse(content: String): ParsedMarkdown {
        val strippedForTokens = stripCodeBlocksAndFrontmatter(content)
        val links = extractLinks(content)
        val tags = extractTags(content, strippedForTokens)
        val wordCount = countWords(strippedForTokens)
        val excerpt = buildExcerpt(content)
        return ParsedMarkdown(
            links = links,
            tags = tags,
            wordCount = wordCount,
            excerpt = excerpt
        )
    }

    private fun stripCodeBlocksAndFrontmatter(content: String): String {
        var cleaned = FRONTMATTER_REGEX.replaceFirst(content, "")
        cleaned = CODE_FENCE_REGEX.replace(cleaned, " ")
        cleaned = INLINE_CODE_REGEX.replace(cleaned, " ")
        return cleaned
    }

    private fun extractLinks(content: String): List<ParsedLink> {
        val lines = content.lines()
        val result = mutableListOf<ParsedLink>()
        var inCodeFence = false
        var inFrontmatter = false

        lines.forEachIndexed { index, rawLine ->
            val trimmed = rawLine.trim()
            if (index == 0 && trimmed == "---") {
                inFrontmatter = true
                return@forEachIndexed
            }
            if (inFrontmatter) {
                if (trimmed == "---") inFrontmatter = false
                return@forEachIndexed
            }
            if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
                inCodeFence = !inCodeFence
                return@forEachIndexed
            }
            if (inCodeFence) return@forEachIndexed

            // Remove inline code segments before matching wikilinks on the line
            val searchable = INLINE_CODE_REGEX.replace(rawLine) { " ".repeat(it.value.length) }
            WIKI_LINK_REGEX.findAll(searchable).forEach { match ->
                val targetRaw = match.groupValues[1].trim()
                if (targetRaw.isNotEmpty()) {
                    val alias = match.groupValues.getOrNull(2)?.trim()?.takeIf { it.isNotEmpty() }
                    val snippet = rawLine.trim()
                        .replace(Regex("""^>\s*(\[![A-Za-z]+\])?\s*"""), "")
                        .replace(Regex("""^#+\s*"""), "")
                        .take(140)
                    result.add(
                        ParsedLink(
                            rawTitle = targetRaw,
                            normalizedTitle = normalizeTitle(targetRaw),
                            displayAlias = alias,
                            contextSnippet = snippet
                        )
                    )
                }
            }
        }
        return result
    }

    private fun extractTags(fullContent: String, strippedBody: String): List<String> {
        val tags = linkedSetOf<String>()

        // Frontmatter tags: either inline [a, b] or YAML list
        val fmMatch = FRONTMATTER_REGEX.find(fullContent)
        if (fmMatch != null) {
            val fm = fmMatch.groupValues[1]
            val inlineTags = Regex("""^tags:\s*\[([^\]]*)\]""", RegexOption.MULTILINE).find(fm)
            inlineTags?.groupValues?.get(1)?.split(",")?.forEach { raw ->
                val clean = raw.trim().removeSurrounding("\"").removeSurrounding("'").removePrefix("#")
                if (clean.matches(Regex("""[A-Za-z][A-Za-z0-9_/-]*"""))) {
                    tags.add(clean.lowercase(Locale.ROOT))
                }
            }
            val listBlock = Regex("""^tags:\s*\r?\n((?:\s*-\s*.+\r?\n?)+)""", RegexOption.MULTILINE).find(fm)
            listBlock?.groupValues?.get(1)?.lines()?.forEach { line ->
                val clean = line.trim().removePrefix("-").trim()
                    .removeSurrounding("\"").removeSurrounding("'").removePrefix("#")
                if (clean.matches(Regex("""[A-Za-z][A-Za-z0-9_/-]*"""))) {
                    tags.add(clean.lowercase(Locale.ROOT))
                }
            }
        }

        // Body tags (skip markdown heading lines like '# Title')
        strippedBody.lines().forEach { line ->
            val withoutHeadingPrefix = line.replace(Regex("""^\s*#{1,6}\s+"""), "")
            val withoutUrls = withoutHeadingPrefix.replace(Regex("""https?://\S+"""), " ")
            TAG_REGEX.findAll(withoutUrls).forEach { match ->
                val tag = match.groupValues[1].trim().lowercase(Locale.ROOT).trimEnd('/')
                if (tag.isNotEmpty() && !tag.matches(Regex("""[0-9a-fA-F]{3,6}"""))) {
                    tags.add(tag)
                }
            }
        }
        return tags.toList()
    }

    private fun countWords(text: String): Int {
        return text
            .replace(Regex("""[#*_>`~\[\]|()-]+"""), " ")
            .trim()
            .split(Regex("""\s+"""))
            .count { it.isNotBlank() }
    }

    private fun buildExcerpt(content: String): String {
        val body = FRONTMATTER_REGEX.replaceFirst(content, "")
            .replace(CODE_FENCE_REGEX, " ")
        val lines = body.lines()
            .map { it.trim() }
            .filter {
                it.isNotEmpty() &&
                    !it.startsWith("#") &&
                    !it.startsWith("---") &&
                    !it.startsWith("![")
            }
        val joined = lines.take(4).joinToString(" ")
            .replace(Regex("""\[\[([^\]|]+)\|([^\]]+)\]\]"""), "$2")
            .replace(Regex("""\[\[([^\]]+)\]\]"""), "$1")
            .replace(Regex("""^>\s*(\[![A-Za-z]+\])?\s*"""), "")
            .replace(Regex("""\*\*|__|\*|~~|`"""), "")
            .replace(Regex("""-\s*\[[ xX]\]\s*"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return if (joined.length > 120) joined.take(117) + "…" else joined
    }

    /**
     * Rewrites [[Old Title]] / [[Old Title|Alias]] / [[Old Title#Section]] to New Title.
     */
    fun rewriteWikiLinks(content: String, oldTitle: String, newTitle: String): String {
        val oldNorm = normalizeTitle(oldTitle)
        if (oldNorm.isEmpty() || oldNorm == normalizeTitle(newTitle)) return content
        return WIKI_LINK_REGEX.replace(content) { match ->
            val rawInner = match.value.removePrefix("[[").removeSuffix("]]")
            val pipeIdx = rawInner.indexOf('|')
            val targetAndAnchor = if (pipeIdx >= 0) rawInner.substring(0, pipeIdx) else rawInner
            val aliasPart = if (pipeIdx >= 0) rawInner.substring(pipeIdx) else ""
            val hashIdx = targetAndAnchor.indexOf('#')
            val targetPart = if (hashIdx >= 0) targetAndAnchor.substring(0, hashIdx) else targetAndAnchor
            val anchorPart = if (hashIdx >= 0) targetAndAnchor.substring(hashIdx) else ""
            if (normalizeTitle(targetPart) == oldNorm) {
                "[[$newTitle$anchorPart$aliasPart]]"
            } else {
                match.value
            }
        }
    }

    /**
     * Finds lines in [content] where [targetTitle] appears as plain text outside [[wikilinks]].
     */
    fun findUnlinkedMentionSnippet(content: String, targetTitle: String): String? {
        if (targetTitle.length < 3) return null
        val escaped = Regex.escape(targetTitle.trim())
        val wordRegex = Regex("""(?i)\b$escaped\b""")
        var inCodeFence = false
        var inFrontmatter = false
        content.lines().forEachIndexed { idx, line ->
            val trimmed = line.trim()
            if (idx == 0 && trimmed == "---") {
                inFrontmatter = true
                return@forEachIndexed
            }
            if (inFrontmatter) {
                if (trimmed == "---") inFrontmatter = false
                return@forEachIndexed
            }
            if (trimmed.startsWith("```")) {
                inCodeFence = !inCodeFence
                return@forEachIndexed
            }
            if (inCodeFence || trimmed.startsWith("#")) return@forEachIndexed
            // Strip already-linked occurrences
            val withoutLinks = WIKI_LINK_REGEX.replace(line, " ")
            if (wordRegex.containsMatchIn(withoutLinks)) {
                return trimmed.take(130)
            }
        }
        return null
    }

    /**
     * Wraps the first unlinked occurrence of [targetTitle] in [[targetTitle]].
     */
    fun linkFirstUnlinkedOccurrence(content: String, targetTitle: String): String {
        if (targetTitle.length < 2) return content
        val escaped = Regex.escape(targetTitle.trim())
        val targetRegex = Regex("""(?i)\b($escaped)\b""")
        val lines = content.lines().toMutableList()
        var inCodeFence = false
        var inFrontmatter = false
        var replaced = false

        for (i in lines.indices) {
            val line = lines[i]
            val trimmed = line.trim()
            if (i == 0 && trimmed == "---") {
                inFrontmatter = true
                continue
            }
            if (inFrontmatter) {
                if (trimmed == "---") inFrontmatter = false
                continue
            }
            if (trimmed.startsWith("```")) {
                inCodeFence = !inCodeFence
                continue
            }
            if (inCodeFence || trimmed.startsWith("#")) continue

            // Find match not inside [[...]]
            val linkRanges = WIKI_LINK_REGEX.findAll(line).map { it.range }.toList()
            val match = targetRegex.findAll(line).firstOrNull { m ->
                linkRanges.none { range -> m.range.first >= range.first && m.range.last <= range.last }
            }
            if (match != null) {
                val matchedText = match.value
                val replacement = if (matchedText.equals(targetTitle, ignoreCase = false)) {
                    "[[$targetTitle]]"
                } else {
                    "[[$targetTitle|$matchedText]]"
                }
                lines[i] = line.replaceRange(match.range, replacement)
                replaced = true
                break
            }
        }
        return if (replaced) lines.joinToString("\n") else content
    }

    /**
     * Toggles the Nth (0-based) Markdown task checkbox `- [ ]` / `- [x]` in [content].
     */
    fun toggleTaskCheckbox(content: String, taskIndex: Int): String {
        val taskRegex = Regex("""^(\s*[-*+]\s+\[)([ xX])(\])""")
        val lines = content.lines().toMutableList()
        var currentIndex = 0
        var inCodeFence = false
        for (i in lines.indices) {
            val trimmed = lines[i].trim()
            if (trimmed.startsWith("```")) {
                inCodeFence = !inCodeFence
                continue
            }
            if (inCodeFence) continue
            val match = taskRegex.find(lines[i])
            if (match != null) {
                if (currentIndex == taskIndex) {
                    val isChecked = match.groupValues[2].equals("x", ignoreCase = true)
                    val newMark = if (isChecked) " " else "x"
                    lines[i] = lines[i].replaceRange(
                        match.range,
                        "${match.groupValues[1]}$newMark${match.groupValues[3]}"
                    )
                    break
                }
                currentIndex++
            }
        }
        return lines.joinToString("\n")
    }
}
