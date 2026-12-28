package com.example

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.data.parser.MarkdownParser
import com.example.ui.components.extractMarkdownOutline
import com.example.ui.screens.applySmartListEnter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownAndCssUnitTest {

    @Test
    fun `normalizeTitle trims lowercases removes md suffix and collapses spaces`() {
        assertEquals("daily notes", MarkdownParser.normalizeTitle("  Daily   Notes.md  "))
        assertEquals("project plan", MarkdownParser.normalizeTitle("PROJECT PLAN"))
    }

    @Test
    fun `sanitizeFileName strips invalid chars and handles blank input`() {
        assertEquals("A-B-C-D", MarkdownParser.sanitizeFileName("A/B:C*D.md"))
        assertEquals("Untitled Note", MarkdownParser.sanitizeFileName("   ...  "))
        assertEquals(80, MarkdownParser.sanitizeFileName("x".repeat(120)).length)
    }

    @Test
    fun `sha256 is deterministic and sensitive to edits`() {
        val h1 = MarkdownParser.sha256("Hello EmberVault")
        val h2 = MarkdownParser.sha256("Hello EmberVault")
        val h3 = MarkdownParser.sha256("Hello EmberVault!")
        assertEquals(64, h1.length)
        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
    }

    @Test
    fun `parse extracts wikilinks and ignores code fences inline code and frontmatter`() {
        val md = """
            ---
            title: [[IgnoredFrontmatter]]
            tags: [Journal, "reading/2026"]
            ---
            # Main Heading #not-from-hash-prefix

            Link to [[Architecture]], [[Design Notes|Design]], and [[Roadmap#Q2|Q2 Plan]].
            Inline code `[[InlineIgnored]]` and color #FBF8F3 should be ignored.
            ```kotlin
            // [[FenceIgnored]] #FenceTag
            ```
            Real tag #kotlin and nested #dev/android plus https://example.com/#frag.
        """.trimIndent()

        val parsed = MarkdownParser.parse(md)
        val linkTargets = parsed.links.map { it.normalizedTitle }
        assertEquals(listOf("architecture", "design notes", "roadmap"), linkTargets)
        assertEquals("Design", parsed.links[1].displayAlias)
        assertEquals("Q2 Plan", parsed.links[2].displayAlias)

        assertTrue(parsed.tags.contains("journal"))
        assertTrue(parsed.tags.contains("reading/2026"))
        assertTrue(parsed.tags.contains("kotlin"))
        assertTrue(parsed.tags.contains("dev/android"))
        assertTrue(parsed.tags.none { it.equals("fbf8f3", ignoreCase = true) })
        assertTrue(parsed.tags.none { it == "fencetag" })
        assertTrue(parsed.tags.none { it == "frag" })
        assertTrue(parsed.wordCount > 10)
        assertTrue(parsed.excerpt.isNotBlank())
    }

    @Test
    fun `parse extracts yaml list tags in frontmatter`() {
        val md = """
            ---
            tags:
              - Alpha
              - '#beta/sub'
            ---
            Body text here.
        """.trimIndent()

        val parsed = MarkdownParser.parse(md)
        assertEquals(listOf("alpha", "beta/sub"), parsed.tags)
    }

    @Test
    fun `rewriteWikiLinks preserves aliases and anchors and matches case insensitively`() {
        val content = "See [[old note]], [[OLD NOTE|Alias]], [[Old Note#Section|Ref]], and [[Other Note]]."
        val updated = MarkdownParser.rewriteWikiLinks(content, "Old Note", "New Title")
        assertEquals(
            "See [[New Title]], [[New Title|Alias]], [[New Title#Section|Ref]], and [[Other Note]].",
            updated
        )

        // Same normalized title is a no-op
        assertEquals(content, MarkdownParser.rewriteWikiLinks(content, "old note", "Old Note"))
    }

    @Test
    fun `findUnlinkedMentionSnippet skips links headings and code fences`() {
        val content = """
            ---
            summary: Architecture
            ---
            # Architecture
            Already linked [[Architecture]].
            ```
            Architecture inside code
            ```
            Discussing architecture trade-offs in plain prose.
        """.trimIndent()

        val snippet = MarkdownParser.findUnlinkedMentionSnippet(content, "Architecture")
        assertNotNull(snippet)
        assertEquals("Discussing architecture trade-offs in plain prose.", snippet)

        val linked = MarkdownParser.linkFirstUnlinkedOccurrence(content, "Architecture")
        assertTrue(linked.contains("Discussing [[Architecture|architecture]] trade-offs in plain prose."))
        assertTrue(linked.contains("# Architecture"))
    }

    @Test
    fun `findUnlinkedMentionSnippet returns null when only linked`() {
        val content = "Only [[Knowledge Graph]] is mentioned here."
        assertNull(MarkdownParser.findUnlinkedMentionSnippet(content, "Knowledge Graph"))
    }

    @Test
    fun `toggleTaskCheckbox toggles requested task and skips fenced code`() {
        val md = """
            - [ ] First task
            ```md
            - [ ] Inside code fence
            ```
            - [x] Second task
        """.trimIndent()

        val afterFirst = MarkdownParser.toggleTaskCheckbox(md, 0)
        assertTrue(afterFirst.contains("- [x] First task"))
        assertTrue(afterFirst.contains("- [ ] Inside code fence"))
        assertTrue(afterFirst.contains("- [x] Second task"))

        val afterSecond = MarkdownParser.toggleTaskCheckbox(afterFirst, 1)
        assertTrue(afterSecond.contains("- [ ] Second task"))
    }

    @Test
    fun `extractMarkdownOutline extracts headings with offsets and ignores fenced comments`() {
        val md = "# Title\nIntro\n```\n# Not a heading\n```\n## Section\n### Sub"
        val outline = extractMarkdownOutline(md)
        assertEquals(3, outline.size)
        assertEquals(1, outline[0].level)
        assertEquals("Title", outline[0].text)
        assertEquals(0, outline[0].charOffset)
        assertEquals(2, outline[1].level)
        assertEquals("Section", outline[1].text)
        assertEquals(md.indexOf("## Section"), outline[1].charOffset)
        assertEquals(3, outline[2].level)
        assertEquals("Sub", outline[2].text)
        assertEquals(md.indexOf("### Sub"), outline[2].charOffset)
    }

    @Test
    fun `applySmartListEnter continues and clears task bullet ordered and quote lines`() {
        // Task continuation
        val prevTask = TextFieldValue("- [ ] Write tests", TextRange(17))
        val enterTask = TextFieldValue("- [ ] Write tests\n", TextRange(18))
        val resTask = applySmartListEnter(prevTask, enterTask)
        assertEquals("- [ ] Write tests\n- [ ] ", resTask.text)

        // Empty task exit
        val prevEmptyTask = TextFieldValue("- [ ] ", TextRange(6))
        val enterEmptyTask = TextFieldValue("- [ ] \n", TextRange(7))
        assertEquals("\n", applySmartListEnter(prevEmptyTask, enterEmptyTask).text)

        // Bullet continuation
        val resBullet = applySmartListEnter(
            TextFieldValue("- Item one", TextRange(10)),
            TextFieldValue("- Item one\n", TextRange(11))
        )
        assertEquals("- Item one\n- ", resBullet.text)

        // Ordered list increment
        val resOrdered = applySmartListEnter(
            TextFieldValue("1. Step one", TextRange(11)),
            TextFieldValue("1. Step one\n", TextRange(12))
        )
        assertEquals("1. Step one\n2. ", resOrdered.text)

        // Empty ordered list exit
        assertEquals(
            "\n",
            applySmartListEnter(
                TextFieldValue("2. ", TextRange(3)),
                TextFieldValue("2. \n", TextRange(4))
            ).text
        )

        // Blockquote continuation vs callout ignored
        val resQuote = applySmartListEnter(
            TextFieldValue("> Thought", TextRange(9)),
            TextFieldValue("> Thought\n", TextRange(10))
        )
        assertEquals("> Thought\n> ", resQuote.text)

        val calloutInput = TextFieldValue("> [!NOTE] Info\n", TextRange(15))
        assertEquals(
            calloutInput.text,
            applySmartListEnter(TextFieldValue("> [!NOTE] Info", TextRange(14)), calloutInput).text
        )
    }

    @Test
    fun `applySmartListEnter returns safely on empty updated text`() {
        val prev = TextFieldValue("a", TextRange(1))
        val empty = TextFieldValue("", TextRange(0))
        val result = applySmartListEnter(prev, empty)
        assertEquals("", result.text)
        assertEquals(TextRange(0), result.selection)
    }
}
