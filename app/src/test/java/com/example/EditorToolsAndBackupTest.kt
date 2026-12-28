package com.example

import com.example.data.export.NotePdfExporter
import com.example.data.parser.FindReplaceEngine
import com.example.data.storage.VaultBackupExporter
import com.example.data.storage.VaultFileManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipInputStream

class EditorToolsAndBackupTest {

    @Test
    fun findReplace_caseInsensitiveAndSensitiveMatches() {
        val text = "Uteku notes stay private. uteku keeps UTEKU offline."

        val insensitive = FindReplaceEngine.findMatches(text, "uteku", caseSensitive = false)
        assertEquals(3, insensitive.size)
        assertEquals(0..4, insensitive[0])

        val sensitive = FindReplaceEngine.findMatches(text, "uteku", caseSensitive = true)
        assertEquals(1, sensitive.size)
        assertEquals("uteku", text.substring(sensitive[0]))

        val empty = FindReplaceEngine.findMatches(text, "", caseSensitive = false)
        assertTrue(empty.isEmpty())
    }

    @Test
    fun findReplace_replaceOneAndReplaceAll() {
        val text = "alpha beta alpha ALPHA"

        val first = FindReplaceEngine.findMatches(text, "alpha", caseSensitive = false).first()
        val (afterOne, cursor) = FindReplaceEngine.replaceOne(text, first, "omega")
        assertEquals("omega beta alpha ALPHA", afterOne)
        assertEquals(5, cursor)

        val (afterAll, count) = FindReplaceEngine.replaceAll(text, "alpha", "gamma", caseSensitive = false)
        assertEquals(3, count)
        assertEquals("gamma beta gamma gamma", afterAll)

        val (unchanged, zero) = FindReplaceEngine.replaceAll(text, "missing", "x")
        assertEquals(0, zero)
        assertEquals(text, unchanged)
    }

    @Test
    fun vaultBackupExporter_includesNotesAttachmentsAndSnippets_excludesHiddenTrashAndHistory() {
        val tempDir = Files.createTempDirectory("uteku_backup_test").toFile()
        try {
            val vaultRoot = File(tempDir, "vault").apply { mkdirs() }
            val snippetsRoot = File(vaultRoot, VaultFileManager.SNIPPETS_DIR_NAME).apply { mkdirs() }

            File(vaultRoot, "Welcome.md").writeText("# Welcome")
            File(vaultRoot, "Projects/Plan.md").apply {
                parentFile?.mkdirs()
                writeText("Plan body")
            }
            File(vaultRoot, "attachments/photo.jpg").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3, 4))
            }
            File(snippetsRoot, "serif.css").writeText("p { font-size: 16px; }")
            File(snippetsRoot, "manifest.json").writeText("[]")

            // Should be excluded from archive
            File(vaultRoot, ".trash/deleted.md").apply {
                parentFile?.mkdirs()
                writeText("trash")
            }
            File(vaultRoot, ".history/note/snap.md").apply {
                parentFile?.mkdirs()
                writeText("history")
            }
            File(vaultRoot, ".ember_pending_deletes.json").writeText("[]")

            val out = ByteArrayOutputStream()
            val result = VaultBackupExporter.exportVaultToZip(vaultRoot, snippetsRoot, out)

            assertEquals(2, result.noteCount)
            assertEquals(1, result.attachmentCount)
            assertEquals(1, result.snippetCount)
            assertEquals(5, result.totalFiles)

            val entries = mutableSetOf<String>()
            ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries.add(entry.name)
                    zip.closeEntry()
                }
            }

            assertTrue(entries.contains("Welcome.md"))
            assertTrue(entries.contains("Projects/Plan.md"))
            assertTrue(entries.contains("attachments/photo.jpg"))
            assertTrue(entries.contains(".obsidian_snippets/serif.css"))
            assertTrue(entries.contains(".obsidian_snippets/manifest.json"))
            assertFalse(entries.any { it.startsWith(".trash/") })
            assertFalse(entries.any { it.startsWith(".history/") })
            assertFalse(entries.any { it.contains("ember_pending_deletes") })
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun notePdfExporter_buildsSafeHtmlWithTablesCalloutsAndImages() {
        val tempFile = Files.createTempFile("uteku_pdf_img", ".png").toFile()
        try {
            val md = """
                ---
                author: Uteku
                ---
                ## Summary
                > [!TIP] Key idea
                > Stay **offline** and <safe>

                | Col A | Col B |
                | --- | --- |
                | 1 | 2 |

                ![[attachments/found.png]]
                ![Missing shot](attachments/missing.png)
            """.trimIndent()

            val html = NotePdfExporter.buildPrintableHtml(
                title = "Notes <Draft> & Plan",
                markdown = md,
                resolveAttachmentFile = { ref ->
                    if (ref.endsWith("found.png")) tempFile else null
                }
            )

            assertTrue(html.contains("Notes &lt;Draft&gt; &amp; Plan"))
            assertTrue(html.contains("<div class=\"meta\">"))
            assertTrue(html.contains("class=\"callout\""))
            assertTrue(html.contains("&lt;safe&gt;"))
            assertTrue(html.contains("<table><thead><tr><th>Col A</th><th>Col B</th></tr></thead>"))
            assertTrue(html.contains("<img src=\"${tempFile.toURI()}\""))
            assertTrue(html.contains("[Image: Missing shot]"))
        } finally {
            tempFile.delete()
        }
    }
}
