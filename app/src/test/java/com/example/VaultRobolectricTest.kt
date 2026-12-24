package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CssSnippetEntity
import com.example.data.local.VaultDatabase
import com.example.data.parser.CssStyleParser
import com.example.data.repository.SnippetRepository
import com.example.data.repository.VaultRepository
import com.example.data.storage.VaultFileManager
import com.example.ui.theme.DmSansFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VaultRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: VaultDatabase
    private lateinit var fileManager: VaultFileManager
    private lateinit var vaultRepository: VaultRepository
    private lateinit var snippetRepository: SnippetRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        clearVaultDirs()
        database = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fileManager = VaultFileManager(context)
        vaultRepository = VaultRepository(database.vaultDao(), fileManager)
        snippetRepository = SnippetRepository(database.vaultDao(), fileManager)
    }

    @After
    fun tearDown() {
        database.close()
        clearVaultDirs()
    }

    private fun clearVaultDirs() {
        File(context.filesDir, "vault").deleteRecursively()
        File(context.filesDir, "snippets").deleteRecursively()
    }

    @Test
    fun `ensureStarterVaultIfEmpty keeps fresh vault empty`() = runBlocking {
        val seeded = vaultRepository.ensureStarterVaultIfEmpty()
        assertFalse(seeded)
        assertEquals(0, database.vaultDao().countNotes())
        assertTrue(fileManager.listAllMarkdownFiles().isEmpty())
    }

    @Test
    fun `ensureStarterVaultIfEmpty indexes pre-existing markdown files on disk`() = runBlocking {
        fileManager.writeNote("Existing Note.md", "# Existing Note\n\nAlready saved on disk.")
        vaultRepository.ensureStarterVaultIfEmpty()
        val notes = vaultRepository.allNotes.first()
        assertEquals(1, notes.size)
        assertEquals("Existing Note", notes.first().title)
    }

    @Test
    fun `createNote indexes wikilinks and resolves backlinks`() = runBlocking {
        val noteB = vaultRepository.createNote("Note B", initialContent = "# Note B\n\nTarget note.")
        val noteA = vaultRepository.createNote(
            "Note A",
            initialContent = "# Note A\n\nSee [[Note B|B]] for details."
        )

        val backlinks = vaultRepository.observeBacklinks(noteB.id, noteB.normalizedTitle).first()
        assertEquals(1, backlinks.size)
        assertEquals(noteA.id, backlinks.first().sourceNoteId)
        assertEquals("Note A", backlinks.first().sourceTitle)
    }

    @Test
    fun `renameNote updates inbound wikilinks across vault files`() = runBlocking {
        val target = vaultRepository.createNote("Alpha", initialContent = "# Alpha\n\nOriginal.")
        val referrer = vaultRepository.createNote(
            "Index",
            initialContent = "# Index\n\nRead [[Alpha]] and [[Alpha|Overview]]."
        )

        val result = vaultRepository.renameNote(target, "Alpha Renamed")
        assertEquals("Alpha Renamed", result.note.title)
        assertEquals(1, result.updatedLinksCount)

        val updatedReferrerText = fileManager.readNote(referrer.relativePath)
        assertTrue(updatedReferrerText.contains("[[Alpha Renamed]]"))
        assertTrue(updatedReferrerText.contains("[[Alpha Renamed|Overview]]"))

        val updatedBacklinks = vaultRepository
            .observeBacklinks(result.note.id, result.note.normalizedTitle)
            .first()
        assertEquals(2, updatedBacklinks.size)
        assertTrue(updatedBacklinks.all { it.sourceNoteId == referrer.id })
        assertTrue(updatedBacklinks.all { it.targetRawTitle == "Alpha Renamed" })
    }

    @Test
    fun `searchFullText matches titles and body lines with line numbers`() = runBlocking {
        vaultRepository.createNote(
            "Coffee Log",
            initialContent = "# Coffee Log\n\nDialed in espresso grind\nTasting notes: caramel"
        )
        vaultRepository.createNote(
            "Travel Plan",
            initialContent = "# Travel Plan\n\nVisit a local coffee roaster."
        )

        val titleResults = vaultRepository.searchFullText("Coffee Log")
        assertEquals(1, titleResults.size)
        assertTrue(titleResults.first().isTitleMatch)

        val bodyResults = vaultRepository.searchFullText("caramel")
        assertEquals(1, bodyResults.size)
        assertFalse(bodyResults.first().isTitleMatch)
        assertEquals(4, bodyResults.first().matchLineNumber)
        assertTrue(bodyResults.first().matchSnippet.contains("caramel"))
    }

    @Test
    fun `starter snippets default to disabled on fresh install`() = runBlocking {
        snippetRepository.ensureStarterSnippetsIfEmpty()
        val snippets = snippetRepository.allSnippets.first()
        assertTrue(snippets.isNotEmpty())
        assertTrue(snippets.none { it.isEnabled })
    }

    @Test
    fun `createSnippet and duplicateSnippet avoid overwriting files`() = runBlocking {
        val first = snippetRepository.createSnippet("My Style", "desc", "h1 { color: #8C3B13; }")
        val second = snippetRepository.createSnippet("My Style", "desc", "h1 { color: #A84A1A; }")
        val copy = snippetRepository.duplicateSnippet(first)

        assertNotEquals(first.fileName, second.fileName)
        assertNotEquals(first.fileName, copy.fileName)
        assertTrue(File(fileManager.snippetsRoot, first.fileName).exists())
        assertTrue(File(fileManager.snippetsRoot, second.fileName).exists())
        assertTrue(File(fileManager.snippetsRoot, copy.fileName).exists())
        assertEquals(
            "h1 { color: #8C3B13; }",
            File(fileManager.snippetsRoot, first.fileName).readText()
        )
        assertEquals(
            "h1 { color: #A84A1A; }",
            File(fileManager.snippetsRoot, second.fileName).readText()
        )
    }

    @Test
    fun `CssStyleParser applies parchment defaults and parses custom rules`() {
        val defaults = CssStyleParser.resolve(emptyList())
        assertEquals(Color(0xFFFBF8F3), defaults.bgPrimary)
        assertEquals(Color(0xFF211B16), defaults.textPrimary)
        assertEquals(Color(0xFFA84A1A), defaults.accentAmber)
        assertEquals(DmSansFontFamily, defaults.baseFontFamily)

        val snippet = CssSnippetEntity(
            id = "s1",
            name = "Test",
            description = "Test CSS",
            fileName = "test.css",
            cssContent = """
                :root {
                    --accent-amber: #8C3B13;
                    --table-tint: #F4E3D4;
                }
                h1 {
                    color: var(--accent-amber);
                    font-weight: 700;
                }
                table th {
                    background-color: var(--table-tint);
                }
                pre code {
                    font-family: "JetBrains Mono", monospace;
                    font-size: 13px;
                }
                .tag-pill {
                    color: #3F6A4A;
                    border-radius: 12px;
                }
                a.wikilink {
                    color: #A84A1A;
                }
            """.trimIndent(),
            isEnabled = true,
            sortOrder = 0,
            updatedAt = 0L
        )

        val resolved = CssStyleParser.resolve(listOf(snippet))
        assertEquals(Color(0xFF8C3B13), resolved.accentAmber)
        assertEquals(Color(0xFF8C3B13), resolved.forTag("h1").color)
        assertEquals(FontWeight.Bold, resolved.forTag("h1").fontWeight)
        assertEquals(Color(0xFFF4E3D4), resolved.forTag("table th").backgroundColor)
        assertEquals(JetBrainsMonoFontFamily, resolved.forTag("pre-code").fontFamily)
        assertEquals(13f, resolved.forTag("pre-code").fontSizeSp)
        assertEquals(Color(0xFF3F6A4A), resolved.forTag(".tag-pill").color)
        assertEquals(12f, resolved.forTag(".tag-pill").borderRadiusDp)
        assertEquals(Color(0xFFA84A1A), resolved.forTag(".wikilink").color)
    }
}
