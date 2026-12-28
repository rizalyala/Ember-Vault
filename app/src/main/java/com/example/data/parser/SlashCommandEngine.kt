package com.example.data.parser

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SlashTrigger(
    val startIndex: Int,
    val query: String
)

enum class SlashCommandCategory(val label: String) {
    STRUCTURE("Structure"),
    INSERT("Insert"),
    DATE_TEMPLATE("Date & Templates")
}

sealed interface SlashCommandAction {
    data class InsertText(
        val text: String,
        val cursorOffset: Int = text.length
    ) : SlashCommandAction

    data object OpenTableBuilder : SlashCommandAction
    data object PickImage : SlashCommandAction
    data object InsertWikilink : SlashCommandAction
    data class InsertTemplate(val template: TemplateItem) : SlashCommandAction
}

data class SlashCommandItem(
    val id: String,
    val trigger: String,
    val title: String,
    val subtitle: String,
    val category: SlashCommandCategory,
    val action: SlashCommandAction
)

/**
 * Pure Kotlin helper for detecting `/command` triggers inside the Markdown editor,
 * filtering available blocks, and cleanly replacing the trigger token.
 */
object SlashCommandEngine {

    private val QUERY_CHAR_REGEX = Regex("""^[A-Za-z0-9_-]*$""")

    /**
     * Detects a `/` command trigger at line start or immediately after whitespace.
     * Returns null inside fenced code blocks or mid-word/URL paths (e.g. `https://a.com/b`).
     */
    fun extractSlashTrigger(text: String, cursor: Int): SlashTrigger? {
        if (text.isEmpty()) return null
        val safeCursor = cursor.coerceIn(0, text.length)
        if (safeCursor == 0) return null
        if (isInsideFencedCodeBlock(text, safeCursor)) return null

        val prefix = text.substring(0, safeCursor)
        val slashIndex = prefix.lastIndexOf('/')
        if (slashIndex < 0) return null

        // Only trigger at start of note, start of line, or immediately after whitespace
        if (slashIndex > 0) {
            val before = prefix[slashIndex - 1]
            if (before != '\n' && before != ' ' && before != '\t') return null
        }

        val query = prefix.substring(slashIndex + 1)
        if (query.length > 24 || !QUERY_CHAR_REGEX.matches(query)) return null
        return SlashTrigger(startIndex = slashIndex, query = query)
    }

    fun isInsideFencedCodeBlock(text: String, cursor: Int): Boolean {
        val prefix = text.substring(0, cursor.coerceIn(0, text.length))
        var activeFence: String? = null
        prefix.lineSequence().forEach { line ->
            val trimmed = line.trimStart()
            val fence = when {
                trimmed.startsWith("```") -> "```"
                trimmed.startsWith("~~~") -> "~~~"
                else -> null
            }
            if (fence != null) {
                activeFence = if (activeFence == fence) null else if (activeFence == null) fence else activeFence
            }
        }
        return activeFence != null
    }

    fun buildCommands(
        templates: List<TemplateItem>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SlashCommandItem> {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        val timeNow = SimpleDateFormat("HH:mm", Locale.US).format(Date(nowMillis))

        val core = listOf(
            SlashCommandItem(
                id = "h1",
                trigger = "h1",
                title = "Heading 1",
                subtitle = "Large section title",
                category = SlashCommandCategory.STRUCTURE,
                action = SlashCommandAction.InsertText("# ")
            ),
            SlashCommandItem(
                id = "h2",
                trigger = "h2",
                title = "Heading 2",
                subtitle = "Medium heading",
                category = SlashCommandCategory.STRUCTURE,
                action = SlashCommandAction.InsertText("## ")
            ),
            SlashCommandItem(
                id = "h3",
                trigger = "h3",
                title = "Heading 3",
                subtitle = "Small subheading",
                category = SlashCommandCategory.STRUCTURE,
                action = SlashCommandAction.InsertText("### ")
            ),
            SlashCommandItem(
                id = "bullet",
                trigger = "bullet",
                title = "Bullet list",
                subtitle = "Unordered list item",
                category = SlashCommandCategory.STRUCTURE,
                action = SlashCommandAction.InsertText("- ")
            ),
            SlashCommandItem(
                id = "numbered",
                trigger = "numbered",
                title = "Numbered list",
                subtitle = "Ordered list item",
                category = SlashCommandCategory.STRUCTURE,
                action = SlashCommandAction.InsertText("1. ")
            ),
            SlashCommandItem(
                id = "task",
                trigger = "task",
                title = "Task checkbox",
                subtitle = "Interactive to-do item",
                category = SlashCommandCategory.STRUCTURE,
                action = SlashCommandAction.InsertText("- [ ] ")
            ),
            SlashCommandItem(
                id = "divider",
                trigger = "divider",
                title = "Divider",
                subtitle = "Horizontal rule",
                category = SlashCommandCategory.STRUCTURE,
                action = SlashCommandAction.InsertText("\n---\n")
            ),
            SlashCommandItem(
                id = "table",
                trigger = "table",
                title = "Table",
                subtitle = "Open visual table builder",
                category = SlashCommandCategory.INSERT,
                action = SlashCommandAction.OpenTableBuilder
            ),
            SlashCommandItem(
                id = "image",
                trigger = "image",
                title = "Image",
                subtitle = "Pick a photo from device",
                category = SlashCommandCategory.INSERT,
                action = SlashCommandAction.PickImage
            ),
            SlashCommandItem(
                id = "link",
                trigger = "link",
                title = "Wikilink",
                subtitle = "Link to another note",
                category = SlashCommandCategory.INSERT,
                action = SlashCommandAction.InsertWikilink
            ),
            SlashCommandItem(
                id = "date",
                trigger = "date",
                title = "Today's date",
                subtitle = today,
                category = SlashCommandCategory.DATE_TEMPLATE,
                action = SlashCommandAction.InsertText(today)
            ),
            SlashCommandItem(
                id = "time",
                trigger = "time",
                title = "Current time",
                subtitle = timeNow,
                category = SlashCommandCategory.DATE_TEMPLATE,
                action = SlashCommandAction.InsertText(timeNow)
            )
        )

        val templateItems = templates.map { template ->
            val slug = template.title
                .lowercase(Locale.ROOT)
                .replace(Regex("""[^a-z0-9]+"""), "_")
                .trim('_')
                .ifBlank { "template" }
            SlashCommandItem(
                id = "tpl_${template.id}",
                trigger = slug,
                title = template.title,
                subtitle = if (template.isBuiltIn) "Built-in template snippet" else "Vault template snippet",
                category = SlashCommandCategory.DATE_TEMPLATE,
                action = SlashCommandAction.InsertTemplate(template)
            )
        }

        return core + templateItems
    }

    fun filterCommands(
        commands: List<SlashCommandItem>,
        query: String
    ): List<SlashCommandItem> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return commands

        val prefixMatches = mutableListOf<SlashCommandItem>()
        val substringMatches = mutableListOf<SlashCommandItem>()
        commands.forEach { cmd ->
            val trig = cmd.trigger.lowercase(Locale.ROOT)
            val title = cmd.title.lowercase(Locale.ROOT)
            val sub = cmd.subtitle.lowercase(Locale.ROOT)
            when {
                trig.startsWith(q) || title.startsWith(q) -> prefixMatches.add(cmd)
                trig.contains(q) || title.contains(q) || sub.contains(q) -> substringMatches.add(cmd)
            }
        }
        return prefixMatches + substringMatches
    }

    /**
     * Expands a template for mid-note insertion by stripping any leading YAML frontmatter block
     * so we don't drop raw frontmatter delimiters into the middle of an existing note body.
     */
    fun expandTemplateSnippet(
        template: TemplateItem,
        noteTitle: String,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val expanded = TemplateResolver.expandTemplate(
            templateContent = template.content,
            title = noteTitle,
            nowMillis = nowMillis
        )
        return FrontmatterCodec.parseDocument(expanded).body.trim() + "\n"
    }

    fun replaceTriggerRange(
        text: String,
        triggerStart: Int,
        cursor: Int,
        insertion: String,
        cursorOffsetWithinInsertion: Int = insertion.length
    ): Pair<String, Int> {
        val start = triggerStart.coerceIn(0, text.length)
        val end = cursor.coerceIn(start, text.length)
        val updated = text.replaceRange(start, end, insertion)
        val nextCursor = (start + cursorOffsetWithinInsertion.coerceIn(0, insertion.length))
            .coerceIn(0, updated.length)
        return updated to nextCursor
    }
}
