package com.example.data.parser

import java.util.Locale

data class SmartPasteResult(
    val markdown: String,
    val wasConverted: Boolean
)

/**
 * Zero-dependency, offline-first converter that transforms HTML / rich-text clipboard payloads
 * and pasted formatted text into clean Obsidian-flavored Markdown.
 */
object HtmlToMarkdownConverter {

    private val COMMENT_REGEX = Regex("""<!--[\s\S]*?-->""")
    private val STRIP_BLOCK_REGEX = Regex(
        """<(script|style|noscript|head|svg|iframe|object|embed)\b[^>]*>[\s\S]*?</\1>""",
        RegexOption.IGNORE_CASE
    )
    private val TAG_OR_TEXT_REGEX = Regex("""<!--[\s\S]*?-->|</?[A-Za-z][A-Za-z0-9:-]*(?:\s+[^<>]*)?>|[^<]+|<""")
    private val ATTR_REGEX = Regex("""([A-Za-z_:][A-Za-z0-9_.:-]*)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>`]+))""")
    private val HTML_STRUCTURE_REGEX = Regex(
        """</?(h[1-6]|p|div|span|strong|b|em|i|del|s|strike|code|pre|blockquote|ul|ol|li|table|thead|tbody|tfoot|tr|th|td|a|img|br|hr)(?:\s*/?>|\s+[A-Za-z_:][A-Za-z0-9_.:-]*\s*=\s*(?:"[^"]*"|'[^']*'|[^\s"'=<>`]+)(?:\s+[^>]*)?>)""",
        RegexOption.IGNORE_CASE
    )
    private val UNICODE_BULLET_LINE_REGEX = Regex("""^(\s*)[•◦▪▫‣⁃●○]\s+""")
    private val MULTI_NEWLINE_REGEX = Regex("""\n{3,}""")
    private val HORIZONTAL_WS_REGEX = Regex("""[ \t\f\r]+""")
    private val NUMERIC_ENTITY_DEC = Regex("""&#(\d+);""")
    private val NUMERIC_ENTITY_HEX = Regex("""&#[xX]([0-9a-fA-F]+);""")
    private val LANG_CLASS_REGEX = Regex("""(?:language|lang)-([A-Za-z0-9_+#-]+)""", RegexOption.IGNORE_CASE)

    private val VOID_TAGS = setOf(
        "br", "hr", "img", "input", "meta", "link", "area", "base", "col", "param", "source", "track", "wbr"
    )

    private val BLOCK_TAGS = setOf(
        "html", "body", "article", "section", "main", "header", "footer", "nav", "aside",
        "div", "p", "h1", "h2", "h3", "h4", "h5", "h6",
        "blockquote", "pre", "ul", "ol", "li",
        "table", "thead", "tbody", "tfoot", "tr", "th", "td",
        "hr", "figure", "figcaption", "details", "summary", "dl", "dt", "dd"
    )

    private val NAMED_ENTITIES = mapOf(
        "amp" to "&",
        "lt" to "<",
        "gt" to ">",
        "quot" to "\"",
        "apos" to "'",
        "nbsp" to " ",
        "ensp" to " ",
        "emsp" to " ",
        "thinsp" to " ",
        "mdash" to "—",
        "ndash" to "–",
        "hellip" to "…",
        "lsquo" to "‘",
        "rsquo" to "’",
        "ldquo" to "“",
        "rdquo" to "”",
        "laquo" to "«",
        "raquo" to "»",
        "bull" to "•",
        "middot" to "·",
        "copy" to "©",
        "reg" to "®",
        "trade" to "™",
        "times" to "×",
        "divide" to "÷",
        "plusmn" to "±",
        "rarr" to "→",
        "larr" to "←",
        "uarr" to "↑",
        "darr" to "↓",
        "harr" to "↔"
    )

    /**
     * Converts clipboard content, preferring rich HTML when present and structurally meaningful,
     * falling back to plain-text HTML scanning or gentle Unicode bullet/whitespace normalization.
     */
    fun convertClipboard(htmlText: String?, plainText: String?): SmartPasteResult {
        val rawHtml = htmlText?.trim().orEmpty()
        if (rawHtml.isNotEmpty() && looksLikeHtml(rawHtml)) {
            val md = convertHtml(rawHtml)
            if (md.isNotBlank()) {
                val plainNorm = plainText?.let { normalizeLineEndings(it).trim() }.orEmpty()
                val changed = plainNorm.isEmpty() || md != plainNorm
                return SmartPasteResult(markdown = md, wasConverted = changed)
            }
        }
        val rawPlain = plainText.orEmpty()
        if (rawPlain.isEmpty()) {
            return SmartPasteResult(markdown = "", wasConverted = false)
        }
        return convertIfFormattedText(rawPlain)
    }

    /**
     * Scans a pasted plain-text chunk. If it contains HTML markup or messy bullet glyphs,
     * converts it to clean Markdown; otherwise returns the original text unchanged.
     */
    fun convertIfFormattedText(pastedChunk: String): SmartPasteResult {
        if (pastedChunk.isEmpty()) return SmartPasteResult("", false)

        if (looksLikeHtml(pastedChunk)) {
            val converted = convertHtml(pastedChunk)
            if (converted.isNotBlank()) {
                val originalTrimmed = normalizeLineEndings(pastedChunk).trim()
                return SmartPasteResult(
                    markdown = converted,
                    wasConverted = converted != originalTrimmed
                )
            }
        }

        val normalized = normalizePlainText(pastedChunk)
        return SmartPasteResult(
            markdown = normalized,
            wasConverted = normalized != pastedChunk && hasUnicodeBulletOrNbsp(pastedChunk)
        )
    }

    /**
     * Returns true when [text] contains genuine HTML markup tags rather than plain comparisons like `a < b`.
     */
    fun looksLikeHtml(text: String): Boolean {
        if (!text.contains('<') || !text.contains('>')) return false
        return HTML_STRUCTURE_REGEX.containsMatchIn(text)
    }

    /**
     * Converts an HTML string or fragment into clean Obsidian-flavored Markdown.
     */
    fun convertHtml(html: String): String {
        if (html.isBlank()) return ""
        val sanitized = STRIP_BLOCK_REGEX.replace(COMMENT_REGEX.replace(html, ""), "")
        val root = parseDom(sanitized)
        val rawOutput = renderBlocks(root.children, listDepth = 0, quoteDepth = 0)
        return cleanMarkdownOutput(rawOutput)
    }

    private fun normalizePlainText(input: String): String {
        val unified = normalizeLineEndings(input).replace('\u00A0', ' ')
        val lines = unified.split('\n').map { line ->
            UNICODE_BULLET_LINE_REGEX.replace(line) { match ->
                "${match.groupValues[1]}- "
            }
        }
        return MULTI_NEWLINE_REGEX.replace(lines.joinToString("\n"), "\n\n")
    }

    private fun hasUnicodeBulletOrNbsp(input: String): Boolean {
        if (input.contains('\u00A0')) return true
        return normalizeLineEndings(input).split('\n').any { UNICODE_BULLET_LINE_REGEX.containsMatchIn(it) }
    }

    private fun normalizeLineEndings(input: String): String =
        input.replace("\r\n", "\n").replace('\r', '\n')

    private fun cleanMarkdownOutput(raw: String): String {
        val lines = normalizeLineEndings(raw)
            .split('\n')
            .map { line ->
                // Preserve intentional leading indentation for nested lists while trimming trailing spaces
                line.trimEnd()
            }
        return MULTI_NEWLINE_REGEX.replace(lines.joinToString("\n"), "\n\n").trim()
    }

    // ─────────────────────────────────────────────────────────────────────
    // Minimal tolerant DOM parser
    // ─────────────────────────────────────────────────────────────────────

    private sealed class DomNode {
        data class Text(val value: String) : DomNode()
        data class Element(
            val tag: String,
            val attrs: Map<String, String>,
            val children: MutableList<DomNode> = mutableListOf()
        ) : DomNode()
    }

    private fun parseDom(html: String): DomNode.Element {
        val root = DomNode.Element(tag = "root", attrs = emptyMap())
        val stack = ArrayDeque<DomNode.Element>()
        stack.addLast(root)

        TAG_OR_TEXT_REGEX.findAll(html).forEach { match ->
            val token = match.value
            when {
                token.startsWith("<!--") -> Unit
                token.startsWith("</") -> {
                    val closingTag = token.removePrefix("</").removeSuffix(">").trim()
                        .takeWhile { !it.isWhitespace() && it != '/' }
                        .lowercase(Locale.ROOT)
                    if (closingTag.isNotEmpty()) {
                        // Pop up to matching tag (tolerant of unclosed tags like <p> or <li>)
                        val matchIdx = stack.indexOfLast { it.tag == closingTag }
                        if (matchIdx > 0) {
                            while (stack.size > matchIdx) {
                                stack.removeLast()
                            }
                        }
                    }
                }
                token.startsWith("<") && token.endsWith(">") && token.length > 2 && token[1].isLetter() -> {
                    val inner = token.removePrefix("<").removeSuffix(">").trim()
                    val selfClosing = inner.endsWith("/")
                    val cleanInner = if (selfClosing) inner.dropLast(1).trim() else inner
                    val tagName = cleanInner.takeWhile { !it.isWhitespace() && it != '/' }.lowercase(Locale.ROOT)
                    val attrPart = cleanInner.drop(tagName.length)
                    val attrs = parseAttributes(attrPart)

                    // Implicitly close sibling <li>, <dt>, <dd>, <p> when another opens directly
                    val currentTag = stack.last().tag
                    if (tagName == "li" && currentTag == "li") stack.removeLast()
                    if (tagName == "tr" && currentTag == "tr") stack.removeLast()
                    if ((tagName == "td" || tagName == "th") && (currentTag == "td" || currentTag == "th")) stack.removeLast()
                    if (tagName == "p" && currentTag == "p") stack.removeLast()

                    val element = DomNode.Element(tag = tagName, attrs = attrs)
                    stack.last().children.add(element)
                    if (!selfClosing && tagName !in VOID_TAGS) {
                        stack.addLast(element)
                    }
                }
                else -> {
                    val decoded = decodeEntities(token)
                    if (decoded.isNotEmpty()) {
                        stack.last().children.add(DomNode.Text(decoded))
                    }
                }
            }
        }
        return root
    }

    private fun parseAttributes(attrText: String): Map<String, String> {
        if (attrText.isBlank()) return emptyMap()
        val result = linkedMapOf<String, String>()
        ATTR_REGEX.findAll(attrText).forEach { m ->
            val key = m.groupValues[1].lowercase(Locale.ROOT)
            val value = m.groupValues[2].ifEmpty { m.groupValues[3] }.ifEmpty { m.groupValues[4] }
            result[key] = decodeEntities(value)
        }
        // Handle boolean checked attribute on <input type="checkbox" checked>
        if (Regex("""\bchecked\b""", RegexOption.IGNORE_CASE).containsMatchIn(attrText) && "checked" !in result) {
            result["checked"] = "true"
        }
        return result
    }

    // ─────────────────────────────────────────────────────────────────────
    // Block & inline Markdown rendering
    // ─────────────────────────────────────────────────────────────────────

    private fun renderBlocks(nodes: List<DomNode>, listDepth: Int, quoteDepth: Int): String {
        val blocks = mutableListOf<String>()
        val inlineBuffer = mutableListOf<DomNode>()

        fun flushInline() {
            if (inlineBuffer.isEmpty()) return
            val rendered = renderInlineNodes(inlineBuffer, inCode = false).trim()
            inlineBuffer.clear()
            if (rendered.isNotEmpty()) {
                blocks.add(rendered)
            }
        }

        for (node in nodes) {
            when {
                node is DomNode.Element && node.tag in BLOCK_TAGS -> {
                    flushInline()
                    val block = renderBlockElement(node, listDepth, quoteDepth)
                    if (block.isNotBlank()) {
                        blocks.add(block)
                    }
                }
                else -> inlineBuffer.add(node)
            }
        }
        flushInline()
        return blocks.joinToString("\n\n")
    }

    private fun renderBlockElement(el: DomNode.Element, listDepth: Int, quoteDepth: Int): String {
        return when (el.tag) {
            "h1", "h2", "h3", "h4", "h5", "h6" -> {
                val level = el.tag.removePrefix("h").toIntOrNull()?.coerceIn(1, 6) ?: 1
                val text = renderInlineNodes(el.children, inCode = false)
                    .replace('\n', ' ')
                    .trim()
                if (text.isEmpty()) "" else "${"#".repeat(level)} $text"
            }

            "p", "figcaption", "summary" -> {
                renderInlineNodes(el.children, inCode = false).trim()
            }

            "hr" -> "---"

            "pre" -> {
                val codeEl = el.children.filterIsInstance<DomNode.Element>().firstOrNull { it.tag == "code" }
                val lang = extractCodeLanguage(el, codeEl)
                val rawCode = extractRawText(codeEl?.children ?: el.children)
                    .let(::normalizeLineEndings)
                    .trimEnd('\n')
                val fence = if (rawCode.contains("```")) "````" else "```"
                "$fence$lang\n$rawCode\n$fence"
            }

            "blockquote" -> {
                val inner = renderBlocks(el.children, listDepth = 0, quoteDepth = quoteDepth + 1).trim()
                if (inner.isEmpty()) ""
                else inner.split('\n').joinToString("\n") { line ->
                    if (line.isBlank()) ">" else "> $line"
                }
            }

            "ul" -> renderList(el, ordered = false, depth = listDepth)
            "ol" -> renderList(el, ordered = true, depth = listDepth)
            "li" -> renderListItem(el, marker = "-", depth = listDepth)

            "table" -> renderTable(el)

            "dt" -> {
                val text = renderInlineNodes(el.children, inCode = false).trim()
                if (text.isEmpty()) "" else "**$text**"
            }

            "dd" -> renderBlocks(el.children, listDepth, quoteDepth).trim()

            else -> {
                // Generic structural container (html, body, div, section, article, etc.)
                renderBlocks(el.children, listDepth, quoteDepth)
            }
        }
    }

    private fun renderList(listEl: DomNode.Element, ordered: Boolean, depth: Int): String {
        val items = mutableListOf<String>()
        var index = listEl.attrs["start"]?.toIntOrNull() ?: 1
        for (child in listEl.children) {
            if (child is DomNode.Element && child.tag == "li") {
                val marker = if (ordered) "$index." else "-"
                val rendered = renderListItem(child, marker = marker, depth = depth)
                if (rendered.isNotBlank()) {
                    items.add(rendered)
                    if (ordered) index++
                }
            } else if (child is DomNode.Element && (child.tag == "ul" || child.tag == "ol")) {
                val nested = renderList(child, ordered = child.tag == "ol", depth = depth + 1)
                if (nested.isNotBlank()) items.add(nested)
            }
        }
        return items.joinToString("\n")
    }

    private fun renderListItem(li: DomNode.Element, marker: String, depth: Int): String {
        val indent = "  ".repeat(depth)
        var isTask = false
        var isChecked = false

        val contentNodes = mutableListOf<DomNode>()
        val nestedLists = mutableListOf<DomNode.Element>()

        for (child in li.children) {
            when {
                child is DomNode.Element && child.tag == "input" &&
                    child.attrs["type"].equals("checkbox", ignoreCase = true) -> {
                    isTask = true
                    isChecked = child.attrs.containsKey("checked")
                }
                child is DomNode.Element && (child.tag == "ul" || child.tag == "ol") -> {
                    nestedLists.add(child)
                }
                else -> contentNodes.add(child)
            }
        }

        // Check for task checkbox nested inside a <p> or <label>
        if (!isTask && contentNodes.firstOrNull() is DomNode.Element) {
            val firstEl = contentNodes.first() as DomNode.Element
            val nestedCheckbox = firstEl.children.firstOrNull {
                it is DomNode.Element && it.tag == "input" && it.attrs["type"].equals("checkbox", ignoreCase = true)
            } as? DomNode.Element
            if (nestedCheckbox != null) {
                isTask = true
                isChecked = nestedCheckbox.attrs.containsKey("checked")
            }
        }

        val itemBody = renderBlocks(contentNodes, listDepth = depth + 1, quoteDepth = 0)
            .replace(Regex("""\n{2,}"""), "\n")
            .trim()

        val prefix = if (isTask) {
            "$indent- [${if (isChecked) "x" else " "}] "
        } else {
            "$indent$marker "
        }

        val bodyLines = if (itemBody.isEmpty()) "" else {
            itemBody.split('\n').mapIndexed { idx, line ->
                if (idx == 0) line else "$indent  $line"
            }.joinToString("\n")
        }

        val head = if (bodyLines.isEmpty() && nestedLists.isEmpty()) "" else "$prefix$bodyLines"
        val nestedRendered = nestedLists.mapNotNull { nested ->
            renderList(nested, ordered = nested.tag == "ol", depth = depth + 1).takeIf { it.isNotBlank() }
        }

        return (listOfNotNull(head.takeIf { it.isNotBlank() }) + nestedRendered).joinToString("\n")
    }

    private fun renderTable(tableEl: DomNode.Element): String {
        val rows = mutableListOf<List<String>>()
        fun collectRows(node: DomNode.Element) {
            for (child in node.children) {
                if (child !is DomNode.Element) continue
                when (child.tag) {
                    "tr" -> {
                        val cells = child.children
                            .filterIsInstance<DomNode.Element>()
                            .filter { it.tag == "th" || it.tag == "td" }
                            .map { cell ->
                                renderInlineNodes(cell.children, inCode = false)
                                    .replace('\n', ' ')
                                    .replace("|", "\\|")
                                    .trim()
                            }
                        if (cells.isNotEmpty()) rows.add(cells)
                    }
                    "thead", "tbody", "tfoot" -> collectRows(child)
                }
            }
        }
        collectRows(tableEl)
        if (rows.isEmpty()) return ""

        val colCount = rows.maxOf { it.size }.coerceAtLeast(1)
        fun formatRow(cells: List<String>): String {
            val padded = (0 until colCount).map { idx -> cells.getOrElse(idx) { "" } }
            return "| ${padded.joinToString(" | ")} |"
        }

        val header = formatRow(rows.first())
        val separator = "| ${(0 until colCount).joinToString(" | ") { "---" }} |"
        val body = rows.drop(1).map(::formatRow)
        return (listOf(header, separator) + body).joinToString("\n")
    }

    private fun renderInlineNodes(nodes: List<DomNode>, inCode: Boolean): String {
        val sb = StringBuilder()
        for (node in nodes) {
            when (node) {
                is DomNode.Text -> {
                    if (inCode) {
                        sb.append(node.value)
                    } else {
                        sb.append(HORIZONTAL_WS_REGEX.replace(node.value.replace('\n', ' '), " "))
                    }
                }
                is DomNode.Element -> {
                    sb.append(renderInlineElement(node, inCode))
                }
            }
        }
        return sb.toString()
    }

    private fun renderInlineElement(el: DomNode.Element, inCode: Boolean): String {
        return when (el.tag) {
            "br" -> "\n"
            "input" -> {
                if (el.attrs["type"].equals("checkbox", ignoreCase = true)) "" else ""
            }
            "strong", "b" -> wrapInline(renderInlineNodes(el.children, inCode), "**")
            "em", "i" -> wrapInline(renderInlineNodes(el.children, inCode), "*")
            "del", "s", "strike" -> wrapInline(renderInlineNodes(el.children, inCode), "~~")
            "code", "kbd", "samp" -> {
                val raw = extractRawText(el.children).replace('\n', ' ').trim()
                if (raw.isEmpty()) ""
                else if (raw.contains('`')) "`` $raw ``"
                else "`$raw`"
            }
            "a" -> {
                val label = renderInlineNodes(el.children, inCode).replace('\n', ' ').trim()
                val href = el.attrs["href"]?.trim().orEmpty()
                val isSafeHref = href.isNotEmpty() &&
                    !href.startsWith("javascript:", ignoreCase = true) &&
                    !href.startsWith("vbscript:", ignoreCase = true)
                when {
                    !isSafeHref -> label
                    label.isEmpty() -> href
                    label == href -> "<$href>"
                    else -> "[$label]($href)"
                }
            }
            "img" -> {
                val src = el.attrs["src"]?.trim().orEmpty()
                val alt = el.attrs["alt"]?.trim().orEmpty()
                if (src.isNotEmpty() && !src.startsWith("data:", ignoreCase = true) && !src.startsWith("javascript:", ignoreCase = true)) {
                    "![$alt]($src)"
                } else {
                    alt
                }
            }
            else -> {
                // Support inline style hints common in Google Docs / Word pastes (font-weight: 700, font-style: italic)
                val style = el.attrs["style"]?.lowercase(Locale.ROOT).orEmpty()
                val inner = renderInlineNodes(el.children, inCode)
                if (style.isEmpty() || inner.isBlank()) return inner

                var out = inner
                if (style.contains("line-through")) out = wrapInline(out, "~~")
                if (Regex("""font-style\s*:\s*italic""").containsMatchIn(style)) out = wrapInline(out, "*")
                if (Regex("""font-weight\s*:\s*(bold|[6-9]00)""").containsMatchIn(style)) out = wrapInline(out, "**")
                out
            }
        }
    }

    private fun wrapInline(content: String, marker: String): String {
        if (content.isBlank()) return content
        val leadingSpace = content.takeWhile { it.isWhitespace() }
        val trailingSpace = content.takeLastWhile { it.isWhitespace() }
        val core = content.trim()
        if (core.isEmpty()) return content
        return "$leadingSpace$marker$core$marker$trailingSpace"
    }

    private fun extractRawText(nodes: List<DomNode>): String {
        val sb = StringBuilder()
        for (node in nodes) {
            when (node) {
                is DomNode.Text -> sb.append(node.value)
                is DomNode.Element -> {
                    if (node.tag == "br") sb.append('\n')
                    else sb.append(extractRawText(node.children))
                }
            }
        }
        return sb.toString()
    }

    private fun extractCodeLanguage(preEl: DomNode.Element, codeEl: DomNode.Element?): String {
        val combinedClass = listOfNotNull(
            codeEl?.attrs?.get("class"),
            preEl.attrs["class"],
            codeEl?.attrs?.get("data-lang"),
            preEl.attrs["data-lang"]
        ).joinToString(" ")
        return LANG_CLASS_REGEX.find(combinedClass)?.groupValues?.get(1)
            ?.lowercase(Locale.ROOT)
            .orEmpty()
    }

    private fun decodeEntities(input: String): String {
        if (!input.contains('&')) return input
        var out = input
        NAMED_ENTITIES.forEach { (name, value) ->
            if (out.contains("&$name;", ignoreCase = true)) {
                out = out.replace("&$name;", value, ignoreCase = true)
            }
        }
        out = NUMERIC_ENTITY_HEX.replace(out) { m ->
            val cp = m.groupValues[1].toIntOrNull(16)
            if (cp != null && cp in 1..0x10FFFF) String(Character.toChars(cp)) else m.value
        }
        out = NUMERIC_ENTITY_DEC.replace(out) { m ->
            val cp = m.groupValues[1].toIntOrNull()
            if (cp != null && cp in 1..0x10FFFF) String(Character.toChars(cp)) else m.value
        }
        return out
    }
}
