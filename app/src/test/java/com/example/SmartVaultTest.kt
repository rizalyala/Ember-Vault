package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import com.example.data.local.VaultDatabase
import com.example.data.parser.MarkdownParser
import com.example.data.parser.VaultHealthAnalyzer
import com.example.data.repository.VaultRepository
import com.example.data.storage.EditorTextScale
import com.example.data.storage.SyncPreferences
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
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartVaultTest {

    private lateinit var context: Context
    private lateinit var database: VaultDatabase
    private lateinit var fileManager: VaultFileManager
    private lateinit var trashManager: TrashManager
    private lateinit var vaultRepo: VaultRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        clearVaultDirs()
        database = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fileManager = VaultFileManager(context)
        trashManager = TrashManager(fileManager)
        vaultRepo = VaultRepository(database.vaultDao(), fileManager)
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
    fun `health analyzer detects duplicates conflicts stubs orphans and broken links`() {
        val now = 1_000_000_000L
        val old = now - TimeUnit.MINUTES.toMillis(30)
        val fresh = now - TimeUnit.MINUTES.toMillis(1)

        val notes = listOf(
            sampleNote("1", "Idea.md", "Idea", old),
            sampleNote("2", "Archive/Idea Copy.md", "Idea Copy", old + 5000L),
            sampleNote("3", "Idea (conflict 2026-12-23 120000).md", "Idea (conflict 2026-12-23 120000)", old + 9000L),
            sampleNote("4", "Old Stub.md", "Old Stub", old),
            sampleNote("5", "Fresh Draft.md", "Fresh Draft", fresh),
            sampleNote("6", "Hub.md", "Hub", old)
        )
        val contents = mapOf(
            "1" to "---\nupdated: 2026-12-01\n---\nShared body text here.   \n",
            "2" to "---\nupdated: 2026-12-02\n---\nShared body text here.\n",
            "3" to "Conflict note text",
            "4" to "# Old Stub\n\n   ",
            "5" to "# Fresh Draft\n",
            "6" to "# Hub\n\nLinks to [[Missing Target]]."
        )
        val links = listOf(
            NoteLinkEntity(
                sourceNoteId = "6",
                targetRawTitle = "Missing Target",
                targetNormalizedTitle = "missing target",
                targetNoteId = null,
                displayAlias = null,
                contextSnippet = "Links to [[Missing Target]]."
            )
        )

        val report = VaultHealthAnalyzer.analyze(notes, links, contents, nowMillis = now)
        assertEquals(1, report.duplicateGroups.size)
        assertEquals("2", report.duplicateGroups.first().recommendedKeepId)
        assertEquals(1, report.extraDuplicateCount)

        assertEquals(1, report.conflictCopies.size)
        assertEquals("3", report.conflictCopies.first().id)

        // Old stub is flagged; fresh draft within grace period is ignored
        assertEquals(1, report.emptyStubs.size)
        assertEquals("4", report.emptyStubs.first().id)

        // Hub has an outgoing link; notes 1..5 have zero links
        assertTrue(report.orphanNotes.none { it.id == "6" })
        assertEquals(5, report.orphanNotes.size)

        assertEquals(1, report.brokenLinks.size)
        assertEquals("Missing Target", report.brokenLinks.first().displayTitle)
        assertEquals(listOf("Hub"), report.brokenLinks.first().referringNoteTitles)
    }

    @Test
    fun `trash hides deleted files from vault scan and restores with deduplication`() = runBlocking {
        val original = vaultRepo.createNote(
            "Meeting Notes",
            folderPath = "Work",
            initialContent = "# Meeting Notes\n\nAction items inside."
        )
        val entry = vaultRepo.moveNoteToTrash(original, trashManager)

        // Hidden from live vault scan & Room DB
        assertEquals(0, database.vaultDao().countNotes())
        assertTrue(fileManager.listAllMarkdownFiles().isEmpty())
        assertTrue(fileManager.listFolders().none { it.contains(".trash") })
        assertEquals(1, trashManager.listTrash().size)

        // Occupy original path with a newer note before restoring
        vaultRepo.createNote(
            "Meeting Notes",
            folderPath = "Work",
            initialContent = "# Meeting Notes\n\nNewer replacement."
        )

        val restored = vaultRepo.restoreFromTrash(entry, trashManager)
        assertNotNull(restored)
        assertEquals("Meeting Notes 2", restored?.title)
        assertEquals("Work", restored?.folderPath)
        assertTrue(fileManager.readNote(restored!!.relativePath).contains("Action items inside."))
        assertTrue(trashManager.listTrash().isEmpty())
    }

    @Test
    fun `trash auto purge removes expired notes only`() = runBlocking {
        val now = System.currentTimeMillis()
        val expiredTime = now - TimeUnit.DAYS.toMillis(31)
        val recentTime = now - TimeUnit.DAYS.toMillis(5)

        val oldNote = vaultRepo.createNote("Old Note", initialContent = "# Old\n\nExpired.")
        val recentNote = vaultRepo.createNote("Recent Note", initialContent = "# Recent\n\nKeep me.")

        trashManager.moveToTrash(oldNote, "# Old\n\nExpired.", deletedAt = expiredTime)
        trashManager.moveToTrash(recentNote, "# Recent\n\nKeep me.", deletedAt = recentTime)

        val purged = trashManager.purgeExpired(nowMillis = now)
        assertEquals(1, purged)

        val remaining = trashManager.listTrash()
        assertEquals(1, remaining.size)
        assertEquals("Recent Note", remaining.first().originalTitle)
        assertTrue(remaining.first().daysRemaining(now) in 24..26)
    }

    @Test
    fun `trash deleteForever and emptyTrash clear files cleanly`() = runBlocking {
        val n1 = vaultRepo.createNote("One", initialContent = "One")
        val n2 = vaultRepo.createNote("Two", initialContent = "Two")
        val e1 = vaultRepo.moveNoteToTrash(n1, trashManager)
        vaultRepo.moveNoteToTrash(n2, trashManager)

        assertTrue(trashManager.deleteForever(e1))
        assertEquals(1, trashManager.listTrash().size)

        assertEquals(1, trashManager.emptyTrash())
        assertTrue(trashManager.listTrash().isEmpty())
    }

    @Test
    fun `sync preferences lock single vault toggle auto sync and unlink cleanly`() = runBlocking {
        val prefs = SyncPreferences(context)
        assertFalse(prefs.settingsFlow.first().isVaultLocked)
        assertTrue(prefs.settingsFlow.first().autoSyncEnabled)

        prefs.bindVaultFolder("content://tree/primary%3ANotes", "Notes", "vault-uuid-123")
        val bound = prefs.settingsFlow.first()
        assertTrue(bound.isVaultLocked)
        assertEquals("Notes", bound.folderName)
        assertEquals("vault-uuid-123", bound.lockedVaultId)

        prefs.setAutoSyncEnabled(false)
        assertFalse(prefs.settingsFlow.first().autoSyncEnabled)

        prefs.unlinkVaultFolder()
        val unlinked = prefs.settingsFlow.first()
        assertFalse(unlinked.isVaultLocked)
        assertNull(unlinked.folderUri)
        assertNull(unlinked.lockedVaultId)
    }

    @Test
    fun `app preferences persist editor defaults and layout density`() = runBlocking {
        val prefs = SyncPreferences(context)
        val initial = prefs.appPreferencesFlow.first()
        assertEquals("PREVIEW", initial.defaultEditorMode)
        assertEquals(EditorTextScale.COMFORTABLE, initial.editorTextScale)
        assertFalse(initial.compactNoteRows)
        assertTrue(initial.smartListContinuation)

        prefs.setDefaultEditorMode("WRITE")
        prefs.setEditorTextScale(EditorTextScale.LARGE)
        prefs.setCompactNoteRows(true)
        prefs.setSmartListContinuation(false)

        val updated = prefs.appPreferencesFlow.first()
        assertEquals("WRITE", updated.defaultEditorMode)
        assertEquals(EditorTextScale.LARGE, updated.editorTextScale)
        assertTrue(updated.compactNoteRows)
        assertFalse(updated.smartListContinuation)
    }

    private fun sampleNote(id: String, relPath: String, title: String, modifiedAt: Long): NoteEntity {
        return NoteEntity(
            id = id,
            relativePath = relPath,
            title = title,
            normalizedTitle = MarkdownParser.normalizeTitle(title),
            folderPath = relPath.substringBeforeLast('/', ""),
            excerpt = "",
            wordCount = 3,
            isPinned = false,
            modifiedAt = modifiedAt,
            contentHash = MarkdownParser.sha256(id)
        )
    }
}
