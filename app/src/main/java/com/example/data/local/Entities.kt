package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "notes",
    indices = [
        Index(value = ["relativePath"], unique = true),
        Index(value = ["normalizedTitle"])
    ]
)
data class NoteEntity(
    @PrimaryKey val id: String,
    val relativePath: String,
    val title: String,
    val normalizedTitle: String,
    val folderPath: String,
    val excerpt: String,
    val wordCount: Int,
    val isPinned: Boolean = false,
    val modifiedAt: Long,
    val contentHash: String
)

@Entity(
    tableName = "note_links",
    indices = [
        Index(value = ["sourceNoteId"]),
        Index(value = ["targetNormalizedTitle"]),
        Index(value = ["targetNoteId"])
    ]
)
data class NoteLinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceNoteId: String,
    val targetRawTitle: String,
    val targetNormalizedTitle: String,
    val targetNoteId: String?,
    val displayAlias: String?,
    val contextSnippet: String
)

@Entity(
    tableName = "note_tags",
    primaryKeys = ["noteId", "tag"],
    indices = [Index(value = ["tag"])]
)
data class NoteTagEntity(
    val noteId: String,
    val tag: String
)

@Entity(tableName = "css_snippets")
data class CssSnippetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val fileName: String,
    val cssContent: String,
    val isEnabled: Boolean,
    val sortOrder: Int,
    val updatedAt: Long
)

data class TagCount(
    val tag: String,
    val count: Int
)

data class BacklinkRow(
    val sourceNoteId: String,
    val sourceTitle: String,
    val sourceRelativePath: String,
    val sourceFolderPath: String,
    val targetRawTitle: String,
    val contextSnippet: String
)
