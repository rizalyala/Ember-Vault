package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.parser.DiffLineType
import com.example.data.parser.LineDiffEngine
import com.example.data.parser.TemplateResolver
import com.example.data.storage.HistoryManager
import com.example.data.storage.SnapshotReason
import com.example.data.storage.VaultFileManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HistoryAndCaptureTest {

    private lateinit var context: Context
    private lateinit var fileManager: VaultFileManager
    private lateinit var historyManager: HistoryManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "vault").deleteRecursively()
        fileManager = VaultFileManager(context)
        historyManager = HistoryManager(fileManager)
    }

    @After
    fun tearDown() {
        File(context.filesDir, "vault").deleteRecursively()
    }

    @Test
    fun `LineDiffEngine computes added removed and unchanged lines accurately`() {
        val oldText = "Line 1\nOld line\nLine 3"
        val newText = "Line 1\nNew line\nExtra line\nLine 3"

        val diff = LineDiffEngine.diff(oldText, newText)
        assertTrue(diff.hasChanges)
        assertEquals(2, diff.addedCount)
        assertEquals(1, diff.removedCount)
        assertEquals(DiffLineType.UNCHANGED, diff.lines.first().type)
        assertEquals("Line 1", diff.lines.first().text)
        assertTrue(diff.lines.any { it.type == DiffLineType.REMOVED && it.text == "Old line" })
        assertTrue(diff.lines.any { it.type == DiffLineType.ADDED && it.text == "New line" })
        assertTrue(diff.lines.any { it.type == DiffLineType.ADDED && it.text == "Extra line" })

        val identical = LineDiffEngine.diff(newText, newText)
        assertFalse(identical.hasChanges)
        assertEquals(0, identical.addedCount)
        assertEquals(0, identical.removedCount)
    }

    @Test
    fun `HistoryManager deduplicates identical hashes enforces 25 cap and reads snapshot`() = runBlocking {
        val noteId = "note-history-test"
        val first = historyManager.recordSnapshot(noteId, "Version 1", SnapshotReason.MANUAL, nowMillis = 1000L, force = true)
        assertNotNull(first)

        // Identical hash skipped even when forced
        val duplicate = historyManager.recordSnapshot(noteId, "Version 1", SnapshotReason.MANUAL, nowMillis = 2000L, force = true)
        assertNull(duplicate)

        // AUTO throttled for tiny change within cooldown window
        val tinyEdit = historyManager.recordSnapshot(noteId, "Version 1!", SnapshotReason.AUTO, nowMillis = 3000L, force = false)
        assertNull(tinyEdit)

        // Record 26 forced snapshots to verify rolling 25-item cap
        for (i in 2..27) {
            historyManager.recordSnapshot(noteId, "Version $i body", SnapshotReason.MANUAL, nowMillis = 10_000L + i * 100L, force = true)
        }

        val list = historyManager.listSnapshots(noteId)
        assertEquals(HistoryManager.MAX_SNAPSHOTS_PER_NOTE, list.size)
        assertEquals("Version 27 body", historyManager.readSnapshotContent(noteId, list.first()))

        // .history directory remains excluded from vault note scans
        assertTrue(fileManager.listAllMarkdownFiles().isEmpty())
    }

    @Test
    fun `TemplateResolver parses share intent URLs expands templates and appends to daily note`() {
        val urlPayload = TemplateResolver.parseShareIntent(
            subject = "Interesting Article",
            text = "Check out this writeup https://example.com/posts/offline-first?ref=share"
        )
        assertNotNull(urlPayload)
        assertEquals("Interesting Article", urlPayload!!.suggestedTitle)
        assertEquals("https://example.com/posts/offline-first?ref=share", urlPayload.extractedUrl)

        val inboxMd = TemplateResolver.formatInboxClip(
            title = urlPayload.suggestedTitle,
            rawText = urlPayload.rawText,
            extractedUrl = urlPayload.extractedUrl,
            tags = listOf("reading", "architecture"),
            nowMillis = 1_700_000_000_000L
        )
        assertTrue(inboxMd.contains("# Interesting Article"))
        assertTrue(inboxMd.contains("tags: [inbox, reading, architecture]"))
        assertTrue(inboxMd.contains("https://example.com/posts/offline-first?ref=share"))

        val dailyInitial = """
            # 2026-12-23

            ## Focus
            - [ ] Ship update

            ## Notes

            ## Linked Ideas
        """.trimIndent()
        val dailyAppended = TemplateResolver.appendClipToDailyContent(
            existingDailyContent = dailyInitial,
            title = "Quick Quote",
            rawText = "Plain text outlives apps.",
            extractedUrl = null,
            tags = listOf("quote")
        )
        assertTrue(dailyAppended.contains("## Notes\n- **"))
        assertTrue(dailyAppended.contains("Quick Quote** #quote"))
        assertTrue(dailyAppended.contains("Plain text outlives apps."))
        assertTrue(dailyAppended.contains("## Linked Ideas"))
    }

    @Test
    fun `TemplateResolver loads custom templates from Templates folder`() {
        fileManager.writeNote("Templates/Book Review.md", "# {{title}}\nAuthor: \nCaptured: {{date}}")
        val templates = TemplateResolver.loadTemplates(fileManager)
        assertTrue(templates.any { !it.isBuiltIn && it.title == "Book Review" })

        val custom = templates.first { it.title == "Book Review" }
        val expanded = TemplateResolver.expandTemplate(
            templateContent = custom.content,
            title = "Thinking in Systems",
            extraTags = listOf("books")
        )
        assertTrue(expanded.contains("# Thinking in Systems"))
        assertTrue(expanded.contains("#books"))
    }
}
