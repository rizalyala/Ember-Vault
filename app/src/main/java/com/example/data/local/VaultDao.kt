package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, modifiedAt DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY isPinned DESC, modifiedAt DESC")
    suspend fun getAllNotes(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: String): NoteEntity?

    @Query("SELECT * FROM notes WHERE normalizedTitle = :normalizedTitle LIMIT 1")
    suspend fun getNoteByNormalizedTitle(normalizedTitle: String): NoteEntity?

    @Query("SELECT * FROM notes WHERE relativePath = :relativePath LIMIT 1")
    suspend fun getNoteByRelativePath(relativePath: String): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotes(notes: List<NoteEntity>)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNoteById(id: String)

    @Query("UPDATE notes SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    // Links
    @Query("SELECT * FROM note_links")
    fun observeAllLinks(): Flow<List<NoteLinkEntity>>

    @Query("SELECT * FROM note_links")
    suspend fun getAllLinks(): List<NoteLinkEntity>

    @Query("SELECT * FROM note_links WHERE sourceNoteId = :sourceNoteId")
    fun observeOutgoingLinks(sourceNoteId: String): Flow<List<NoteLinkEntity>>

    @Query(
        """
        SELECT l.sourceNoteId, n.title AS sourceTitle, n.relativePath AS sourceRelativePath,
               n.folderPath AS sourceFolderPath, l.targetRawTitle, l.contextSnippet
        FROM note_links l
        INNER JOIN notes n ON l.sourceNoteId = n.id
        WHERE l.targetNoteId = :noteId OR l.targetNormalizedTitle = :normalizedTitle
        ORDER BY n.modifiedAt DESC
        """
    )
    fun observeBacklinks(noteId: String, normalizedTitle: String): Flow<List<BacklinkRow>>

    @Query("SELECT DISTINCT sourceNoteId FROM note_links WHERE targetNoteId = :noteId OR targetNormalizedTitle = :normalizedTitle")
    suspend fun getSourceNoteIdsLinkingTo(noteId: String, normalizedTitle: String): List<String>

    @Query("DELETE FROM note_links WHERE sourceNoteId = :sourceNoteId")
    suspend fun deleteLinksForSource(sourceNoteId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinks(links: List<NoteLinkEntity>)

    @Query("UPDATE note_links SET targetNoteId = :targetNoteId WHERE targetNormalizedTitle = :normalizedTitle")
    suspend fun resolveLinksForTitle(normalizedTitle: String, targetNoteId: String?)

    // Tags
    @Query("SELECT * FROM note_tags")
    fun observeAllNoteTags(): Flow<List<NoteTagEntity>>

    @Query("SELECT tag, COUNT(noteId) AS count FROM note_tags GROUP BY tag ORDER BY count DESC, tag ASC")
    fun observeTagCounts(): Flow<List<TagCount>>

    @Query("DELETE FROM note_tags WHERE noteId = :noteId")
    suspend fun deleteTagsForNote(noteId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTags(tags: List<NoteTagEntity>)

    @Transaction
    suspend fun replaceNoteMetadata(
        note: NoteEntity,
        links: List<NoteLinkEntity>,
        tags: List<NoteTagEntity>
    ) {
        upsertNote(note)
        deleteLinksForSource(note.id)
        if (links.isNotEmpty()) insertLinks(links)
        deleteTagsForNote(note.id)
        if (tags.isNotEmpty()) insertTags(tags)
    }

    @Transaction
    suspend fun deleteNoteCompletely(noteId: String, normalizedTitle: String) {
        deleteLinksForSource(noteId)
        deleteTagsForNote(noteId)
        deleteNoteById(noteId)
        resolveLinksForTitle(normalizedTitle, null)
    }

    // CSS Snippets
    @Query("SELECT * FROM css_snippets ORDER BY sortOrder ASC, name ASC")
    fun observeAllSnippets(): Flow<List<CssSnippetEntity>>

    @Query("SELECT * FROM css_snippets ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllSnippets(): List<CssSnippetEntity>

    @Query("SELECT * FROM css_snippets WHERE isEnabled = 1 ORDER BY sortOrder ASC, name ASC")
    fun observeEnabledSnippets(): Flow<List<CssSnippetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSnippet(snippet: CssSnippetEntity)

    @Update
    suspend fun updateSnippet(snippet: CssSnippetEntity)

    @Query("DELETE FROM css_snippets WHERE id = :id")
    suspend fun deleteSnippetById(id: String)

    @Query("UPDATE css_snippets SET isEnabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setSnippetEnabled(id: String, enabled: Boolean, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM notes")
    suspend fun countNotes(): Int

    @Query("SELECT COUNT(*) FROM css_snippets")
    suspend fun countSnippets(): Int

    @Query("DELETE FROM note_links")
    suspend fun clearAllLinks()

    @Query("DELETE FROM note_tags")
    suspend fun clearAllTags()

    @Query("DELETE FROM notes")
    suspend fun clearAllNotes()

    @Query("DELETE FROM css_snippets")
    suspend fun clearAllSnippets()

    @Transaction
    suspend fun clearIndexTables() {
        clearAllLinks()
        clearAllTags()
        clearAllNotes()
        clearAllSnippets()
    }
}
