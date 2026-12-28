package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.VaultDatabase
import com.example.data.repository.VaultRepository
import com.example.data.storage.SafSyncManager
import com.example.data.storage.SyncReport
import com.example.data.storage.TrashManager
import com.example.data.storage.VaultFileManager
import kotlinx.coroutines.flow.first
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
class FolderOperationsTest {

    private lateinit var context: Context
    private lateinit var database: VaultDatabase
    private lateinit var fileManager: VaultFileManager
    private lateinit var trashManager: TrashManager
    private lateinit var vaultRepository: VaultRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        clearDirs()
        database = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fileManager = VaultFileManager(context)
        trashManager = TrashManager(fileManager)
        vaultRepository = VaultRepository(database.vaultDao(), fileManager)
    }

    @After
    fun tearDown() {
        database.close()
        clearDirs()
    }

    private fun clearDirs() {
        File(context.filesDir, "vault").deleteRecursively()
        File(context.filesDir, "trash").deleteRecursively()
    }

    @Test
    fun `moveNoteToFolder preserves id and pin state and deduplicates colliding titles`() = runBlocking {
        vaultRepository.createFolder("Projects")
        val existing = vaultRepository.createNote("Idea", folderPath = "Projects", initialContent = "# Idea\n\nExisting.")
        val source = vaultRepository.createNote("Idea", folderPath = "", initialContent = "# Idea\n\nMoved.")
        vaultRepository.togglePin(source.id, true)
        val pinnedSource = database.vaultDao().getNoteById(source.id)!!

        val moved = vaultRepository.moveNoteToFolder(pinnedSource, "Projects")

        assertEquals(pinnedSource.id, moved.id)
        assertTrue(moved.isPinned)
        assertEquals("Projects", moved.folderPath)
        assertEquals("Idea 2", moved.title)
        assertEquals("Projects/Idea 2.md", moved.relativePath)
        assertFalse(fileManager.exists("Idea.md"))
        assertTrue(fileManager.exists("Projects/Idea 2.md"))
        assertTrue(fileManager.exists(existing.relativePath))
    }

    @Test
    fun `renameFolder updates direct and nested notes and rejects collisions`() = runBlocking {
        vaultRepository.createFolder("Existing")
        val direct = vaultRepository.createNote("Plan", folderPath = "Work", initialContent = "# Plan\n\nDirect.")
        val nested = vaultRepository.createNote("Spec", folderPath = "Work/Q1", initialContent = "# Spec\n\nNested.")

        val collision = vaultRepository.renameFolder("Work", "Existing")
        assertNull(collision)

        val renamed = vaultRepository.renameFolder("Work", "Archive")
        assertNotNull(renamed)
        assertEquals("Archive", renamed!!.newFolderPath)
        assertEquals(2, renamed.updatedNotes.size)

        val directAfter = database.vaultDao().getNoteById(direct.id)!!
        val nestedAfter = database.vaultDao().getNoteById(nested.id)!!
        assertEquals("Archive", directAfter.folderPath)
        assertEquals("Archive/Plan.md", directAfter.relativePath)
        assertEquals("Archive/Q1", nestedAfter.folderPath)
        assertEquals("Archive/Q1/Spec.md", nestedAfter.relativePath)
        assertFalse(fileManager.exists("Work"))
        assertTrue(fileManager.exists("Archive/Plan.md"))
        assertTrue(fileManager.exists("Archive/Q1/Spec.md"))
    }

    @Test
    fun `deleteFolder keeping notes in root moves files out and removes folder`() = runBlocking {
        val rootCollision = vaultRepository.createNote("Notes", folderPath = "", initialContent = "# Notes\n\nRoot.")
        val child = vaultRepository.createNote("Notes", folderPath = "Scratch", initialContent = "# Notes\n\nScratch.")
        val nested = vaultRepository.createNote("Draft", folderPath = "Scratch/Old", initialContent = "# Draft\n\nOld.")

        val result = vaultRepository.deleteFolder(
            folderPath = "Scratch",
            moveNotesToTrash = false,
            trashManager = trashManager
        )

        assertTrue(result.movedToTrash.isEmpty())
        assertEquals(2, result.keptInRoot.size)
        assertFalse(fileManager.exists("Scratch"))

        val childAfter = database.vaultDao().getNoteById(child.id)!!
        val nestedAfter = database.vaultDao().getNoteById(nested.id)!!
        assertEquals("", childAfter.folderPath)
        assertEquals("Notes 2", childAfter.title)
        assertEquals("", nestedAfter.folderPath)
        assertEquals("Draft", nestedAfter.title)
        assertTrue(fileManager.exists(rootCollision.relativePath))
        assertTrue(fileManager.exists("Notes 2.md"))
        assertTrue(fileManager.exists("Draft.md"))
    }

    @Test
    fun `deleteFolder moving notes to trash archives nested notes and removes folder`() = runBlocking {
        vaultRepository.createNote("One", folderPath = "Temp", initialContent = "# One\n\nFirst.")
        vaultRepository.createNote("Two", folderPath = "Temp/Sub", initialContent = "# Two\n\nSecond.")

        val result = vaultRepository.deleteFolder(
            folderPath = "Temp",
            moveNotesToTrash = true,
            trashManager = trashManager
        )

        assertEquals(2, result.movedToTrash.size)
        assertTrue(result.keptInRoot.isEmpty())
        assertFalse(fileManager.exists("Temp"))
        assertTrue(vaultRepository.allNotes.first().isEmpty())
        assertEquals(2, trashManager.listTrash().size)
    }

    @Test
    fun `saf pending remote deletes persist, clear per path, and reset on unlink`() {
        val syncManager = SafSyncManager(context, fileManager)
        syncManager.clearAllRemoteDeletes()

        syncManager.queueRemoteDeletes(listOf("Projects/Old Note.md", "./Drafts/Temp.md"))
        assertEquals(
            setOf("Projects/Old Note.md", "Drafts/Temp.md"),
            syncManager.readPendingRemoteDeletes()
        )

        syncManager.clearRemoteDeletes(listOf("Drafts/Temp.md"))
        assertEquals(
            setOf("Projects/Old Note.md"),
            syncManager.readPendingRemoteDeletes()
        )

        syncManager.clearAllRemoteDeletes()
        assertTrue(syncManager.readPendingRemoteDeletes().isEmpty())
        assertEquals("1 pushed · 2 deleted", SyncReport(pushed = 1, deletedRemote = 2).summaryLine())
    }

    @Test
    fun `renameNote returns unchanged note without creating empty target if source missing`() = runBlocking {
        val note = vaultRepository.createNote("Original", folderPath = "", initialContent = "# Original\n\nBody.")
        // Simulate external removal of the underlying markdown file before rename.
        fileManager.deleteNote(note.relativePath)

        val result = vaultRepository.renameNote(note, "Renamed")

        assertEquals(note, result.note)
        assertEquals(0, result.updatedLinksCount)
        assertFalse(fileManager.exists("Renamed.md"))
        val persisted = database.vaultDao().getNoteById(note.id)!!
        assertEquals("Original", persisted.title)
        assertEquals("Original.md", persisted.relativePath)
    }
}
