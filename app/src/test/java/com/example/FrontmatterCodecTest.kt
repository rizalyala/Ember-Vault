package com.example

import com.example.data.parser.FrontmatterCodec
import com.example.data.parser.MarkdownParser
import com.example.data.parser.NoteProperty
import com.example.data.parser.PropertyType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrontmatterCodecTest {

    @Test
    fun parseDocument_noFrontmatter_returnsCleanBody() {
        val raw = "# Heading\n\nBody text with #tag."
        val parsed = FrontmatterCodec.parseDocument(raw)

        assertFalse(parsed.hasFrontmatter)
        assertTrue(parsed.properties.isEmpty())
        assertTrue(parsed.rawExtras.isEmpty())
        assertEquals(raw, parsed.body)
        assertEquals(0, parsed.bodyStartOffset)
    }

    @Test
    fun parseDocument_emptyFrontmatter_stripsDelimiters() {
        val raw = "---\n---\nHello world"
        val parsed = FrontmatterCodec.parseDocument(raw)

        assertFalse(parsed.hasFrontmatter)
        assertEquals("Hello world", parsed.body)
        assertEquals(8, parsed.bodyStartOffset)
    }

    @Test
    fun parseDocument_allFiveTypesAndFormats() {
        val raw = """
            ---
            title: Draft Plan
            tags: [planning, android]
            aliases:
              - Plan Doc
              - Roadmap
            rating: 4.5
            priority: -2
            done: true
            archived: false
            due: 2026-12-31
            ---
            # Draft Plan
            Content here.
        """.trimIndent()

        val parsed = FrontmatterCodec.parseDocument(raw)
        assertEquals(8, parsed.properties.size)
        assertEquals("# Draft Plan\nContent here.", parsed.body)
        assertEquals(raw.indexOf("# Draft Plan"), parsed.bodyStartOffset)

        val byKey = parsed.properties.associateBy { it.key }
        assertEquals(PropertyType.TEXT, byKey["title"]?.type)
        assertEquals("Draft Plan", byKey["title"]?.textValue)

        assertEquals(PropertyType.LIST, byKey["tags"]?.type)
        assertEquals(listOf("planning", "android"), byKey["tags"]?.listValue)

        assertEquals(PropertyType.LIST, byKey["aliases"]?.type)
        assertEquals(listOf("Plan Doc", "Roadmap"), byKey["aliases"]?.listValue)

        assertEquals(PropertyType.NUMBER, byKey["rating"]?.type)
        assertEquals("4.5", byKey["rating"]?.numberValue)

        assertEquals(PropertyType.NUMBER, byKey["priority"]?.type)
        assertEquals("-2", byKey["priority"]?.numberValue)

        assertEquals(PropertyType.CHECKBOX, byKey["done"]?.type)
        assertEquals(true, byKey["done"]?.boolValue)

        assertEquals(PropertyType.CHECKBOX, byKey["archived"]?.type)
        assertEquals(false, byKey["archived"]?.boolValue)

        assertEquals(PropertyType.DATE, byKey["due"]?.type)
        assertEquals("2026-12-31", byKey["due"]?.dateValue)
    }

    @Test
    fun parseDocument_quotedScalarsStayText() {
        val raw = """
            ---
            code: "12345"
            flag: "true"
            label: '2026-12-31'
            ---
            Body
        """.trimIndent()

        val parsed = FrontmatterCodec.parseDocument(raw)
        val byKey = parsed.properties.associateBy { it.key }

        assertEquals(PropertyType.TEXT, byKey["code"]?.type)
        assertEquals("12345", byKey["code"]?.textValue)
        assertEquals(PropertyType.TEXT, byKey["flag"]?.type)
        assertEquals("true", byKey["flag"]?.textValue)
        assertEquals(PropertyType.TEXT, byKey["label"]?.type)
        assertEquals("2026-12-31", byKey["label"]?.textValue)

        val roundTripped = FrontmatterCodec.serializeDocument(parsed.properties, parsed.rawExtras, parsed.body)
        val reparsed = FrontmatterCodec.parseDocument(roundTripped)
        val reByKey = reparsed.properties.associateBy { it.key }
        assertEquals(PropertyType.TEXT, reByKey["code"]?.type)
        assertEquals(PropertyType.TEXT, reByKey["flag"]?.type)
        assertEquals(PropertyType.TEXT, reByKey["label"]?.type)
    }

    @Test
    fun parseDocument_forcedListForTagsIncludingEmpty() {
        val raw = """
            ---
            tags: []
            cssclasses: wide
            ---
            Text
        """.trimIndent()

        val parsed = FrontmatterCodec.parseDocument(raw)
        val byKey = parsed.properties.associateBy { it.key }
        assertEquals(PropertyType.LIST, byKey["tags"]?.type)
        assertTrue(byKey["tags"]!!.listValue.isEmpty())
        assertEquals(PropertyType.LIST, byKey["cssclasses"]?.type)
        assertEquals(listOf("wide"), byKey["cssclasses"]?.listValue)
    }

    @Test
    fun parseDocument_preservesCommentsAndNestedMappingsVerbatim() {
        val raw = """
            ---
            # Keep this comment
            status: active
            meta:
              author: Ada
              revision: 3
            ---
            Body line
        """.trimIndent()

        val parsed = FrontmatterCodec.parseDocument(raw)
        assertEquals(1, parsed.properties.size)
        assertEquals("status", parsed.properties.first().key)
        assertTrue(parsed.rawExtras.any { it.contains("# Keep this comment") })
        assertTrue(parsed.rawExtras.any { it.trim() == "author: Ada" })

        val serialized = FrontmatterCodec.serializeDocument(parsed.properties, parsed.rawExtras, parsed.body)
        assertTrue(serialized.contains("# Keep this comment"))
        assertTrue(serialized.contains("meta:\n  author: Ada\n  revision: 3"))
        assertTrue(serialized.endsWith("Body line"))
    }

    @Test
    fun serializeDocument_removingLastPropertyRemovesFrontmatterBlock() {
        val result = FrontmatterCodec.serializeDocument(
            properties = emptyList(),
            rawExtras = emptyList(),
            body = "# Clean Note\nNo metadata left."
        )
        assertEquals("# Clean Note\nNo metadata left.", result)
        assertFalse(result.startsWith("---"))
    }

    @Test
    fun serializeDocument_specialCharactersRoundTripAndIndexTags() {
        val props = listOf(
            NoteProperty(key = "note", type = PropertyType.TEXT, textValue = "Alpha: Beta #1 \"quoted\""),
            NoteProperty(key = "tags", type = PropertyType.LIST, listValue = listOf("kotlin", "compose", "notes")),
            NoteProperty(key = "many", type = PropertyType.LIST, listValue = listOf("a", "b", "c", "d", "e")),
            NoteProperty(key = "score", type = PropertyType.NUMBER, numberValue = "9.5"),
            NoteProperty(key = "done", type = PropertyType.CHECKBOX, boolValue = true),
            NoteProperty(key = "due", type = PropertyType.DATE, dateValue = "2026-05-01")
        )
        val body = "# Sprint Notes\nCheck #release"
        val serialized = FrontmatterCodec.serializeDocument(props, emptyList(), body)

        // Verify YAML list uses dashed block when > 4 items
        assertTrue(serialized.contains("many:\n  - a\n  - b\n  - c\n  - d\n  - e"))
        // Verify inline list for short <= 4 tags
        assertTrue(serialized.contains("tags: [kotlin, compose, notes]"))

        // Round-trip back via FrontmatterCodec
        val reparsed = FrontmatterCodec.parseDocument(serialized)
        val byKey = reparsed.properties.associateBy { it.key }
        assertEquals("Alpha: Beta #1 \"quoted\"", byKey["note"]?.textValue)
        assertEquals(listOf("kotlin", "compose", "notes"), byKey["tags"]?.listValue)
        assertEquals(listOf("a", "b", "c", "d", "e"), byKey["many"]?.listValue)
        assertEquals("9.5", byKey["score"]?.numberValue)
        assertEquals(true, byKey["done"]?.boolValue)
        assertEquals("2026-05-01", byKey["due"]?.dateValue)
        assertEquals(body, reparsed.body)

        // Verify MarkdownParser still extracts frontmatter + body tags
        val mdParsed = MarkdownParser.parse(serialized)
        assertTrue(mdParsed.tags.containsAll(listOf("kotlin", "compose", "notes", "release")))
    }

    @Test
    fun convertToType_convertsGracefullyAcrossTypes() {
        val text = NoteProperty(key = "x", type = PropertyType.TEXT, textValue = "one, two")
        val asList = text.convertToType(PropertyType.LIST)
        assertEquals(listOf("one", "two"), asList.listValue)

        val numText = NoteProperty(key = "n", type = PropertyType.TEXT, textValue = "42")
        assertEquals("42", numText.convertToType(PropertyType.NUMBER).numberValue)

        val boolText = NoteProperty(key = "b", type = PropertyType.TEXT, textValue = "yes")
        assertEquals(true, boolText.convertToType(PropertyType.CHECKBOX).boolValue)

        val dateText = NoteProperty(key = "d", type = PropertyType.TEXT, textValue = "2026-01-15")
        assertEquals("2026-01-15", dateText.convertToType(PropertyType.DATE).dateValue)

        val invalidNum = NoteProperty(key = "n", type = PropertyType.TEXT, textValue = "abc")
        assertEquals("", invalidNum.convertToType(PropertyType.NUMBER).numberValue)
    }

    @Test
    fun sanitizeKey_andDefaultTypes() {
        assertEquals("reading-status", FrontmatterCodec.sanitizeKey(" reading : status! "))
        assertEquals(PropertyType.LIST, FrontmatterCodec.defaultTypeForKey("tags"))
        assertEquals(PropertyType.DATE, FrontmatterCodec.defaultTypeForKey("due"))
        assertEquals(PropertyType.CHECKBOX, FrontmatterCodec.defaultTypeForKey("done"))
        assertEquals(PropertyType.NUMBER, FrontmatterCodec.defaultTypeForKey("rating"))
        assertEquals(PropertyType.TEXT, FrontmatterCodec.defaultTypeForKey("author"))
    }
}
