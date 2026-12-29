package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NoteEntity
import com.example.data.local.VaultDatabase
import com.example.data.parser.MarkdownParser
import com.example.data.repository.VaultRepository
import com.example.data.storage.FileTreeRow
import com.example.data.storage.FolderTreeEngine
import com.example.data.storage.VaultFileManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FileManagementTest {

    private lateinit var context: Context
    private lateinit var database: VaultDatabase
    private lateinit var fileManager: VaultFileManager
    private lateinit var vaultRepository: VaultRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        clearDirs()
        database = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fileManager = VaultFileManager(context)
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

    private fun fakeNote(id: String, title: String, folderPath: String): NoteEntity {
        val relPath = if (folderPath.isEmpty()) "$title.md" else "$folderPath/$title.md"
        return NoteEntity(
            id = id,
            relativePath = relPath,
            title = title,
            normalizedTitle = MarkdownParser.normalizeTitle(title),
            folderPath = folderPath,
            excerpt = "",
            wordCount = 1,
            isPinned = false,
            modifiedAt = 1_000L,
            contentHash = "hash_$id"
        )
    }

    @Test
    fun `buildVisibleRows orders folders first A-Z and synthesizes missing ancestors`() {
        val notes = listOf(
            fakeNote("1", "Alpha Root", ""),
            fakeNote("2", "Zebra Root", ""),
            fakeNote("3", "Beta Note", "Zeta"),
            fakeNote("4", "Alpha Note", "Zeta"),
            fakeNote("5", "Deep Note", "Alpha/Sub/Leaf")
        )
        val rows = FolderTreeEngine.buildVisibleRows(
            notes = notes,
            folders = listOf("Zeta", "Alpha/Sub/Leaf"),
            expandedMap = emptyMap()
        )

        val labels = rows.map { row ->
            when (row) {
                is FileTreeRow.FolderRow -> "F:${row.depth}:${row.path}:${row.recursiveNoteCount}"
                is FileTreeRow.NoteRow -> "N:${row.depth}:${row.note.title}"
                is FileTreeRow.EmptyFolderHintRow -> "E:${row.depth}:${row.folderPath}"
            }
        }

        assertEquals(
            listOf(
                "F:0:Alpha:1",
                "F:1:Alpha/Sub:1",
                "F:2:Alpha/Sub/Leaf:1",
                "N:3:Deep Note",
                "F:0:Zeta:2",
                "N:1:Alpha Note",
                "N:1:Beta Note",
                "N:0:Alpha Root",
                "N:0:Zebra Root"
            ),
            labels
        )
    }

    @Test
    fun `collapsing parent hides descendants while keeping recursive count and search auto-expands`() {
        val notes = listOf(
            fakeNote("1", "Direct", "Work"),
            fakeNote("2", "Nested", "Work/Q1"),
            fakeNote("3", "Deeper", "Work/Q1/Specs")
        )

        val collapsedRows = FolderTreeEngine.buildVisibleRows(
            notes = notes,
            folders = listOf("Work", "Work/Q1", "Work/Q1/Specs"),
            expandedMap = mapOf("Work" to false, "Work/Q1" to true)
        )
        assertEquals(1, collapsedRows.size)
        val workRow = collapsedRows.single() as FileTreeRow.FolderRow
        assertEquals("Work", workRow.path)
        assertFalse(workRow.isExpanded)
        assertEquals(3, workRow.recursiveNoteCount)
        assertEquals(setOf("1", "2", "3"), workRow.descendantNoteIds)

        val searchRows = FolderTreeEngine.buildVisibleRows(
            notes = listOf(notes[2]),
            folders = listOf("Work", "Work/Q1", "Work/Q1/Specs", "Empty"),
            expandedMap = mapOf("Work" to false, "Work/Q1" to false, "Work/Q1/Specs" to false),
            searchQuery = "Deeper"
        )
        assertEquals(4, searchRows.size)
        assertTrue(searchRows.filterIsInstance<FileTreeRow.FolderRow>().all { it.isExpanded })
        assertTrue(searchRows.none { it is FileTreeRow.FolderRow && it.path == "Empty" })
    }

    @Test
    fun `cycle checks, picker blocking, path rewriting, and copy naming work accurately`() {
        assertTrue(FolderTreeEngine.isSameOrDescendant("Projects", "Projects"))
        assertTrue(FolderTreeEngine.isSameOrDescendant("Projects/2026/Q1", "Projects"))
        assertFalse(FolderTreeEngine.isSameOrDescendant("Projects2", "Projects"))
        assertFalse(FolderTreeEngine.canMoveFolder("Projects", "Projects"))
        assertFalse(FolderTreeEngine.canMoveFolder("Projects", "Projects/2026"))
        assertFalse(FolderTreeEngine.canMoveFolder("Work/Q1", "Work")) // already parent
        assertTrue(FolderTreeEngine.canMoveFolder("Work/Q1", ""))
        assertTrue(FolderTreeEngine.canMoveFolder("Work/Q1", "Archive"))

        assertEquals(
            "Archive/Q1/Specs",
            FolderTreeEngine.rewritePathForFolderMove("Work/Q1/Specs", "Work/Q1", "Archive/Q1")
        )
        assertEquals(
            "Personal",
            FolderTreeEngine.rewritePathForFolderMove("Personal", "Work/Q1", "Archive/Q1")
        )

        val picker = FolderTreeEngine.buildFolderPickerEntries(
            folders = listOf("Projects", "Projects/2026", "Archive"),
            currentFolderPath = "",
            blockedSubtreePath = "Projects"
        )
        assertFalse(picker.first { it.path == "" }.isBlocked)
        assertFalse(picker.first { it.path == "Archive" }.isBlocked)
        assertTrue(picker.first { it.path == "Projects" }.isBlocked)
        assertTrue(picker.first { it.path == "Projects/2026" }.isBlocked)

        assertEquals(
            "Spec copy",
            FolderTreeEngine.nextDuplicateTitle("Spec", setOf("spec"))
        )
        assertEquals(
            "Spec copy 2",
            FolderTreeEngine.nextDuplicateTitle("Spec", setOf("spec", "spec copy"))
        )
        assertEquals(
            "Spec copy 3",
            FolderTreeEngine.nextDuplicateTitle("Spec", setOf("spec", "spec copy", "spec copy 2"))
        )
    }

    @Test
    fun `moveFolder moves nested subtree, blocks cycles, and blocks name collisions`() = runBlocking {
        vaultRepository.createFolder("Archive")
        vaultRepository.createFolder("Archive/Q1")
        val direct = vaultRepository.createNote("Overview", folderPath = "Work/Q1", initialContent = "# Overview\n\nBody.")
        val deep = vaultRepository.createNote("Spec", folderPath = "Work/Q1/Specs", initialContent = "# Spec\n\nDetails.")
        vaultRepository.togglePin(direct.id, true)

        // Cycle blocked
        val cycleSelf = vaultRepository.moveFolder("Work/Q1", "Work/Q1")
        assertTrue(cycleSelf is VaultRepository.FolderMoveResult.CycleBlocked)
        val cycleDesc = vaultRepository.moveFolder("Work/Q1", "Work/Q1/Specs")
        assertTrue(cycleDesc is VaultRepository.FolderMoveResult.CycleBlocked)

        // Collision blocked (case-insensitive check)
        val collision = vaultRepository.moveFolder("Work/Q1", "Archive")
        assertTrue(collision is VaultRepository.FolderMoveResult.NameCollision)
        assertTrue(fileManager.exists("Work/Q1/Overview.md"))

        // Move to root succeeds
        val moveRoot = vaultRepository.moveFolder("Work/Q1", "")
        assertTrue(moveRoot is VaultRepository.FolderMoveResult.Success)
        val success = moveRoot as VaultRepository.FolderMoveResult.Success
        assertEquals("Q1", success.newFolderPath)
        assertEquals(2, success.updatedNotes.size)

        val directAfter = database.vaultDao().getNoteById(direct.id)!!
        val deepAfter = database.vaultDao().getNoteById(deep.id)!!
        assertEquals("Q1", directAfter.folderPath)
        assertEquals("Q1/Overview.md", directAfter.relativePath)
        assertTrue(directAfter.isPinned)
        assertEquals("Q1/Specs", deepAfter.folderPath)
        assertEquals("Q1/Specs/Spec.md", deepAfter.relativePath)
        assertFalse(fileManager.exists("Work/Q1"))
        assertTrue(fileManager.exists("Q1/Overview.md"))
        assertTrue(fileManager.exists("Q1/Specs/Spec.md"))
    }

    @Test
    fun `duplicateNote and batch moveNotesToFolder preserve content and deduplicate titles`() = runBlocking {
        vaultRepository.createFolder("Notes")
        val original = vaultRepository.createNote("Design", folderPath = "Notes", initialContent = "# Design\n\nExact body.")
        vaultRepository.togglePin(original.id, true)
        val pinned = database.vaultDao().getNoteById(original.id)!!

        val copy1 = vaultRepository.duplicateNote(pinned)
        val copy2 = vaultRepository.duplicateNote(pinned)
        assertNotNull(copy1)
        assertNotNull(copy2)
        assertNotEquals(original.id, copy1!!.id)
        assertEquals("Design copy", copy1.title)
        assertEquals("Design copy 2", copy2!!.title)
        assertEquals("Notes", copy1.folderPath)
        assertFalse(copy1.isPinned)
        assertEquals("# Design\n\nExact body.", fileManager.readNote(copy1.relativePath))

        vaultRepository.createFolder("Dest")
        val moved = vaultRepository.moveNotesToFolder(listOf(copy1, copy2), "Dest")
        assertEquals(2, moved.size)
        assertTrue(fileManager.exists("Dest/Design copy.md"))
        assertTrue(fileManager.exists("Dest/Design copy 2.md"))
        assertFalse(fileManager.exists(copy1.relativePath))
        assertTrue(fileManager.exists(original.relativePath))
    }
}
