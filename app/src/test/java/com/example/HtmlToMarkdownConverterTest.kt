package com.example

import com.example.data.parser.HtmlToMarkdownConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlToMarkdownConverterTest {

    @Test
    fun convertsHeadingsParagraphsAndInlineFormatting() {
        val html = """
            <h1>Welcome</h1>
            <p>This is <strong>bold</strong>, <em>italic</em>, <del>gone</del>, and <code>inline()</code>.</p>
            <h3>Next Section</h3>
            <p>Visit <a href="https://obsidian.md">Obsidian</a> today.</p>
        """.trimIndent()

        val md = HtmlToMarkdownConverter.convertHtml(html)
        val expected = """
            # Welcome

            This is **bold**, *italic*, ~~gone~~, and `inline()`.

            ### Next Section

            Visit [Obsidian](https://obsidian.md) today.
        """.trimIndent()

        assertEquals(expected, md)
    }

    @Test
    fun convertsUnorderedOrderedNestedAndTaskLists() {
        val html = """
            <ul>
              <li>Parent
                <ul>
                  <li>Child</li>
                </ul>
              </li>
            </ul>
            <ol>
              <li>First</li>
              <li>Second</li>
            </ol>
            <ul>
              <li><input type="checkbox" checked>Done task</li>
              <li><input type="checkbox">Open task</li>
            </ul>
        """.trimIndent()

        val md = HtmlToMarkdownConverter.convertHtml(html)
        assertTrue(md.contains("- Parent\n  - Child"))
        assertTrue(md.contains("1. First\n2. Second"))
        assertTrue(md.contains("- [x] Done task"))
        assertTrue(md.contains("- [ ] Open task"))
    }

    @Test
    fun convertsTableAndEscapesPipeCharacters() {
        val html = """
            <table>
              <thead>
                <tr><th>Key</th><th>Value</th></tr>
              </thead>
              <tbody>
                <tr><td>Name</td><td>Ember | Vault</td></tr>
                <tr><td>Mode</td><td>Offline</td></tr>
              </tbody>
            </table>
        """.trimIndent()

        val md = HtmlToMarkdownConverter.convertHtml(html)
        val expected = """
            | Key | Value |
            | --- | --- |
            | Name | Ember \| Vault |
            | Mode | Offline |
        """.trimIndent()

        assertEquals(expected, md)
    }

    @Test
    fun convertsFencedCodeBlockWithLanguageAndBlockquote() {
        val html = """
            <blockquote>
              <p>Keep notes simple.</p>
            </blockquote>
            <pre><code class="language-kotlin">fun greet() = &quot;hi&quot;</code></pre>
        """.trimIndent()

        val md = HtmlToMarkdownConverter.convertHtml(html)
        val expected = """
            > Keep notes simple.

            ```kotlin
            fun greet() = "hi"
            ```
        """.trimIndent()

        assertEquals(expected, md)
    }

    @Test
    fun stripsScriptsStylesAndDecodesEntities() {
        val html = """
            <style>body { color: red; }</style>
            <script>alert('x')</script>
            <!-- hidden -->
            <p>Tom &amp; Jerry &mdash; 1 &lt; 2 &nbsp; &#x2713;</p>
        """.trimIndent()

        val md = HtmlToMarkdownConverter.convertHtml(html)
        assertFalse(md.contains("alert"))
        assertFalse(md.contains("color: red"))
        assertEquals("Tom & Jerry — 1 < 2 ✓", md)
    }

    @Test
    fun doesNotMistakeMathForHtmlAndNormalizesUnicodeBullets() {
        assertFalse(HtmlToMarkdownConverter.looksLikeHtml("if a < b and c > d"))

        val plainWithBullets = "• First item\n◦ Second item\n\n\n\nTail"
        val res = HtmlToMarkdownConverter.convertIfFormattedText(plainWithBullets)
        assertTrue(res.wasConverted)
        assertEquals("- First item\n- Second item\n\nTail", res.markdown)

        val plain = "Just a normal note line"
        val untouched = HtmlToMarkdownConverter.convertIfFormattedText(plain)
        assertFalse(untouched.wasConverted)
        assertEquals(plain, untouched.markdown)
    }

    @Test
    fun clipboardPrefersHtmlAndReportsConversion() {
        val result = HtmlToMarkdownConverter.convertClipboard(
            htmlText = "<h2>Title</h2><p>Check <a href=\"https://example.com\">this link</a></p>",
            plainText = "Title\nCheck this link"
        )
        assertTrue(result.wasConverted)
        assertEquals("## Title\n\nCheck [this link](https://example.com)", result.markdown)
    }

    @Test
    fun handlesGoogleDocsInlineStyleSpans() {
        val html = """<p><span style="font-weight:700;">Bold</span> and <span style="font-style:italic;">Italic</span></p>"""
        assertEquals("**Bold** and *Italic*", HtmlToMarkdownConverter.convertHtml(html))
    }
}
