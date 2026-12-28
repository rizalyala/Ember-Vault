package com.example

import com.example.data.parser.MarkdownTableBuilder
import com.example.data.parser.SlashCommandAction
import com.example.data.parser.SlashCommandEngine
import com.example.data.parser.TableAlignment
import com.example.data.parser.TemplateItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorPowerToolsTest {

    @Test
    fun slashTrigger_detectsLineStartAndAfterWhitespace() {
        val t1 = SlashCommandEngine.extractSlashTrigger("/", 1)
        assertNotNull(t1)
        assertEquals(0, t1?.startIndex)
        assertEquals("", t1?.query)

        val t2 = SlashCommandEngine.extractSlashTrigger("Hello /tab", 10)
        assertNotNull(t2)
        assertEquals(6, t2?.startIndex)
        assertEquals("tab", t2?.query)

        val t3 = SlashCommandEngine.extractSlashTrigger("Line 1\n/h2", 10)
        assertNotNull(t3)
        assertEquals(7, t3?.startIndex)
        assertEquals("h2", t3?.query)
    }

    @Test
    fun slashTrigger_rejectsUrlsMidWordPathsAndCodeFences() {
        assertNull(SlashCommandEngine.extractSlashTrigger("https://example.com/path", 24))
        assertNull(SlashCommandEngine.extractSlashTrigger("and/or", 6))
        assertNull(SlashCommandEngine.extractSlashTrigger("/table done", 11))
        assertNull(SlashCommandEngine.extractSlashTrigger("```kotlin\nval x = /a", 20))
        assertNotNull(SlashCommandEngine.extractSlashTrigger("```kotlin\nval x = 1\n```\n/h1", 27))
    }

    @Test
    fun slashCommands_filtersRanksAndReplacesCleanly() {
        val template = TemplateItem(
            id = "custom_standup",
            title = "Daily Standup",
            relativePath = "Templates/Daily Standup.md",
            content = "---\ntags: [standup]\n---\n## Yesterday\n- {{date}}\n",
            isBuiltIn = false
        )
        val commands = SlashCommandEngine.buildCommands(listOf(template), nowMillis = 1_700_000_000_000L)

        val tableMatches = SlashCommandEngine.filterCommands(commands, "tab")
        assertTrue(tableMatches.first().action is SlashCommandAction.OpenTableBuilder)

        val tplMatches = SlashCommandEngine.filterCommands(commands, "standup")
        assertEquals(1, tplMatches.size)
        val expanded = SlashCommandEngine.expandTemplateSnippet(template, "Notes", nowMillis = 1_700_000_000_000L)
        assertFalse(expanded.contains("tags: [standup]"))
        assertTrue(expanded.contains("## Yesterday"))

        val (replaced, cursor) = SlashCommandEngine.replaceTriggerRange(
            text = "Intro /link",
            triggerStart = 6,
            cursor = 11,
            insertion = "[[]]",
            cursorOffsetWithinInsertion = 2
        )
        assertEquals("Intro [[]]", replaced)
        assertEquals(8, cursor)
    }

    @Test
    fun tableBuilder_resizesPreservesDataAlignsAndSanitizes() {
        var draft = MarkdownTableBuilder.createDraft(columns = 2, bodyRows = 2)
        draft = MarkdownTableBuilder.updateHeader(draft, 0, "Item")
        draft = MarkdownTableBuilder.updateHeader(draft, 1, "Value")
        draft = MarkdownTableBuilder.updateCell(draft, 0, 0, "A | B")
        draft = MarkdownTableBuilder.updateCell(draft, 0, 1, "line1\nline2")
        draft = MarkdownTableBuilder.cycleAlignment(draft, 1) // CENTER
        draft = MarkdownTableBuilder.cycleAlignment(draft, 1) // RIGHT

        assertEquals(TableAlignment.RIGHT, draft.alignments[1])

        // Growing preserves existing headers, rows, and alignments
        val grown = MarkdownTableBuilder.resize(draft, columns = 3, bodyRows = 3)
        assertEquals(3, grown.columnCount)
        assertEquals(3, grown.bodyRowCount)
        assertEquals("Item", grown.headers[0])
        assertEquals("A | B", grown.rows[0][0])
        assertEquals(TableAlignment.RIGHT, grown.alignments[1])

        val md = MarkdownTableBuilder.toMarkdown(grown)
        assertTrue(md.contains("| Item | Value | Column 3 |"))
        assertTrue(md.contains("| :--- | ---: | :--- |"))
        assertTrue(md.contains("| A \\| B | line1 line2 |  |"))
    }
}
