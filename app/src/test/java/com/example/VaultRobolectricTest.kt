package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.VaultDatabase
import com.example.data.repository.VaultRepository
import com.example.data.storage.VaultFileManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        clearVaultDirs()
        database = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fileManager = VaultFileManager(context)
        vaultRepository = VaultRepository(database.vaultDao(), fileManager)
    }

    @After
    fun tearDown() {
        database.close()
        clearVaultDirs()
    }

    private fun clearVaultDirs() {
        File(context.filesDir, "vault").deleteRecursively()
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
}

