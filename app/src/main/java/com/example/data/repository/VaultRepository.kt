package com.example.data.repository

import com.example.data.local.BacklinkRow
import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import com.example.data.local.NoteTagEntity
import com.example.data.local.TagCount
import com.example.data.local.VaultDao
import com.example.data.parser.FrontmatterCodec
import com.example.data.parser.MarkdownParser
import com.example.data.parser.TemplateItem
import com.example.data.parser.TemplateResolver
import com.example.data.parser.VaultHealthAnalyzer
import com.example.data.parser.VaultHealthReport
import com.example.data.parser.VaultPropertyCatalog
import com.example.data.storage.FolderTreeEngine
import com.example.data.storage.TrashEntry
import com.example.data.storage.TrashManager
import com.example.data.storage.VaultFileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class UnlinkedMention(
    val noteId: String,
    val noteTitle: String,
    val relativePath: String,
    val snippet: String
)

data class RenameResult(
    val note: NoteEntity,
    val updatedLinksCount: Int
)

data class SearchResultItem(
    val note: NoteEntity,
    val matchLineNumber: Int?,
    val matchSnippet: String,
    val isTitleMatch: Boolean
)

class VaultRepository(
    private val dao: VaultDao,
    private val fileManager: VaultFileManager
) {
    val allNotes: Flow<List<NoteEntity>> = dao.observeAllNotes()
    val allLinks: Flow<List<NoteLinkEntity>> = dao.observeAllLinks()
    val allNoteTags: Flow<List<NoteTagEntity>> = dao.observeAllNoteTags()
    val tagCounts: Flow<List<TagCount>> = dao.observeTagCounts()

    fun observeOutgoingLinks(noteId: String): Flow<List<NoteLinkEntity>> =
        dao.observeOutgoingLinks(noteId)

    fun observeBacklinks(noteId: String, normalizedTitle: String): Flow<List<BacklinkRow>> =
        dao.observeBacklinks(noteId, normalizedTitle)

    suspend fun ensureStarterVaultIfEmpty(): Boolean = withContext(Dispatchers.IO) {
        val diskFiles = fileManager.listAllMarkdownFiles()
        if (diskFiles.isNotEmpty() && dao.countNotes() == 0) {
            rebuildFullIndex()
        }
        false
    }

    suspend fun rebuildFullIndex() = withContext(Dispatchers.IO) {
        val diskFiles = fileManager.listAllMarkdownFiles()
        val existingByPath = dao.getAllNotes().associateBy { it.relativePath }
        val activePaths = diskFiles.map { it.relativePath }.toSet()

        // Remove deleted files from index
        existingByPath.keys.filterNot { activePaths.contains(it) }.forEach { stalePath ->
            existingByPath[stalePath]?.let {
                dao.deleteNoteCompletely(it.id, it.normalizedTitle)
            }
        }

        // First pass: upsert all NoteEntity rows so IDs exist for wikilink resolution
        val notesToSave = diskFiles.map { disk ->
            val existing = existingByPath[disk.relativePath]
            val parsed = MarkdownParser.parse(disk.content)
            NoteEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                relativePath = disk.relativePath,
                title = disk.title,
                normalizedTitle = MarkdownParser.normalizeTitle(disk.title),
                folderPath = disk.folderPath,
                excerpt = parsed.excerpt,
                wordCount = parsed.wordCount,
                isPinned = existing?.isPinned ?: false,
                modifiedAt = disk.lastModified,
                contentHash = MarkdownParser.sha256(disk.content)
            )
        }
        if (notesToSave.isNotEmpty()) {
            dao.upsertNotes(notesToSave)
        }

        val titleToId = notesToSave.associate { it.normalizedTitle to it.id }

        // Second pass: rebuild links & tags
        notesToSave.forEachIndexed { idx, note ->
            val parsed = MarkdownParser.parse(diskFiles[idx].content)
            val links = parsed.links.map { link ->
                NoteLinkEntity(
                    sourceNoteId = note.id,
                    targetRawTitle = link.rawTitle,
                    targetNormalizedTitle = link.normalizedTitle,
                    targetNoteId = titleToId[link.normalizedTitle],
                    displayAlias = link.displayAlias,
                    contextSnippet = link.contextSnippet
                )
            }
            val tags = parsed.tags.map { tag -> NoteTagEntity(noteId = note.id, tag = tag) }
            dao.replaceNoteMetadata(note, links, tags)
        }
    }

    suspend fun readNoteContent(relativePath: String): String = withContext(Dispatchers.IO) {
        fileManager.readNote(relativePath)
    }

    suspend fun getAllFolders(): List<String> = withContext(Dispatchers.IO) {
        val diskFolders = fileManager.listFolders()
        val noteFolders = dao.getAllNotes().map { it.folderPath }.filter { it.isNotEmpty() }
        (diskFolders + noteFolders).distinct().sortedBy { it.lowercase() }
    }

    suspend fun createFolder(folderPath: String): Boolean = withContext(Dispatchers.IO) {
        fileManager.ensureFolder(folderPath)
    }

    suspend fun moveNoteToFolder(note: NoteEntity, targetFolderPath: String): NoteEntity =
        withContext(Dispatchers.IO) {
            val cleanTarget = fileManager.normalizeRelativePath(targetFolderPath)
            if (cleanTarget == note.folderPath) return@withContext note

            if (cleanTarget.isNotEmpty()) {
                fileManager.ensureFolder(cleanTarget)
            }

            var uniqueTitle = note.title
            var counter = 2
            while (fileManager.exists(buildRelativePath(cleanTarget, uniqueTitle))) {
                uniqueTitle = "${note.title} $counter"
                counter++
            }

            val newRelPath = buildRelativePath(cleanTarget, uniqueTitle)
            val moved = fileManager.renameNote(note.relativePath, newRelPath)
            if (!moved) return@withContext note

            val content = fileManager.readNote(newRelPath)
            val updated = indexSingleNote(
                id = note.id,
                relativePath = newRelPath,
                title = uniqueTitle,
                folderPath = cleanTarget,
                content = content,
                modifiedAt = note.modifiedAt,
                isPinned = note.isPinned
            )
            if (updated.normalizedTitle != note.normalizedTitle) {
                dao.resolveLinksForTitle(note.normalizedTitle, null)
                dao.resolveLinksForTitle(updated.normalizedTitle, updated.id)
            }
            updated
        }

    suspend fun moveNotesToFolder(
        notes: List<NoteEntity>,
        targetFolderPath: String
    ): List<Pair<NoteEntity, NoteEntity>> = withContext(Dispatchers.IO) {
        val moved = mutableListOf<Pair<NoteEntity, NoteEntity>>()
        for (note in notes) {
            val updated = moveNoteToFolder(note, targetFolderPath)
            if (updated.relativePath != note.relativePath) {
                moved.add(note to updated)
            }
        }
        moved
    }

    suspend fun duplicateNote(note: NoteEntity): NoteEntity? = withContext(Dispatchers.IO) {
        if (!fileManager.exists(note.relativePath)) return@withContext null
        val content = fileManager.readNote(note.relativePath)
        val cleanFolder = fileManager.normalizeRelativePath(note.folderPath)
        val existingSiblingTitlesLower = dao.getAllNotes()
            .filter { fileManager.normalizeRelativePath(it.folderPath) == cleanFolder }
            .map { it.title.lowercase(Locale.ROOT) }
            .toMutableSet()

        var copyTitle = MarkdownParser.sanitizeFileName(
            FolderTreeEngine.nextDuplicateTitle(note.title, existingSiblingTitlesLower)
        )
        while (fileManager.exists(buildRelativePath(cleanFolder, copyTitle))) {
            existingSiblingTitlesLower.add(copyTitle.lowercase(Locale.ROOT))
            copyTitle = MarkdownParser.sanitizeFileName(
                FolderTreeEngine.nextDuplicateTitle(note.title, existingSiblingTitlesLower)
            )
        }

        val relPath = buildRelativePath(cleanFolder, copyTitle)
        val file = fileManager.writeNote(relPath, content)
        indexSingleNote(
            id = UUID.randomUUID().toString(),
            relativePath = relPath,
            title = copyTitle,
            folderPath = cleanFolder,
            content = content,
            modifiedAt = file.lastModified(),
            isPinned = false
        )
    }

    sealed class FolderMoveResult {
        data class Success(
            val oldFolderPath: String,
            val newFolderPath: String,
            val updatedNotes: List<NoteEntity>
        ) : FolderMoveResult()
        data object NoOp : FolderMoveResult()
        data object InvalidPath : FolderMoveResult()
        data object CycleBlocked : FolderMoveResult()
        data class NameCollision(val targetPath: String, val folderName: String) : FolderMoveResult()
        data object Failed : FolderMoveResult()
    }

    suspend fun moveFolder(
        sourceFolderPath: String,
        targetParentFolderPath: String
    ): FolderMoveResult = withContext(Dispatchers.IO) {
        val cleanOld = fileManager.normalizeRelativePath(sourceFolderPath)
        val cleanTargetParent = fileManager.normalizeRelativePath(targetParentFolderPath)
        if (cleanOld.isEmpty()) return@withContext FolderMoveResult.InvalidPath

        if (cleanTargetParent.isNotEmpty() &&
            FolderTreeEngine.isSameOrDescendant(cleanTargetParent, cleanOld)
        ) {
            return@withContext FolderMoveResult.CycleBlocked
        }

        val cleanNew = FolderTreeEngine.targetFolderPathAfterMove(cleanOld, cleanTargetParent)
        if (cleanNew.isEmpty()) return@withContext FolderMoveResult.InvalidPath
        if (cleanNew == cleanOld) return@withContext FolderMoveResult.NoOp

        val allNotes = dao.getAllNotes()
        val allFolders = getAllFolders()
        val targetAlreadyExists = fileManager.exists(cleanNew) ||
            allFolders.any { it.equals(cleanNew, ignoreCase = true) } ||
            allNotes.any {
                it.folderPath.equals(cleanNew, ignoreCase = true) ||
                    it.folderPath.lowercase(Locale.ROOT).startsWith("${cleanNew.lowercase(Locale.ROOT)}/")
            }
        if (targetAlreadyExists) {
            return@withContext FolderMoveResult.NameCollision(
                targetPath = cleanNew,
                folderName = FolderTreeEngine.leafName(cleanNew)
            )
        }

        val affectedNotes = allNotes.filter {
            it.folderPath == cleanOld || it.folderPath.startsWith("$cleanOld/")
        }

        val dirMoved = fileManager.renameFolder(cleanOld, cleanNew)
        if (!dirMoved && affectedNotes.isEmpty()) {
            return@withContext FolderMoveResult.Failed
        }

        val updatedNotes = mutableListOf<NoteEntity>()
        for (note in affectedNotes) {
            val newFolder = FolderTreeEngine.rewritePathForFolderMove(note.folderPath, cleanOld, cleanNew)
            val newRelPath = buildRelativePath(newFolder, note.title)
            if (!dirMoved) {
                fileManager.ensureFolder(newFolder)
                val noteMoved = fileManager.renameNote(note.relativePath, newRelPath)
                if (!noteMoved) continue
            }
            val content = fileManager.readNote(newRelPath)
            val updated = indexSingleNote(
                id = note.id,
                relativePath = newRelPath,
                title = note.title,
                folderPath = newFolder,
                content = content,
                modifiedAt = note.modifiedAt,
                isPinned = note.isPinned
            )
            updatedNotes.add(updated)
        }

        if (!dirMoved) {
            fileManager.deleteFolder(cleanOld)
        }

        FolderMoveResult.Success(
            oldFolderPath = cleanOld,
            newFolderPath = cleanNew,
            updatedNotes = updatedNotes
        )
    }

    data class FolderRenameResult(
        val oldFolderPath: String,
        val newFolderPath: String,
        val updatedNotes: List<NoteEntity>
    )

    suspend fun renameFolder(oldFolderPath: String, newRawName: String): FolderRenameResult? =
        withContext(Dispatchers.IO) {
            val cleanOld = fileManager.normalizeRelativePath(oldFolderPath)
            if (cleanOld.isEmpty()) return@withContext null

            val sanitizedLeaf = newRawName
                .trim()
                .replace(Regex("""[\\/:*?"<>|]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
                .trim('.')
            if (sanitizedLeaf.isEmpty()) return@withContext null

            val parent = cleanOld.substringBeforeLast('/', "")
            val cleanNew = if (parent.isEmpty()) sanitizedLeaf else "$parent/$sanitizedLeaf"
            if (cleanNew == cleanOld) return@withContext FolderRenameResult(cleanOld, cleanNew, emptyList())

            val allNotes = dao.getAllNotes()
            val affectedNotes = allNotes.filter {
                it.folderPath == cleanOld || it.folderPath.startsWith("$cleanOld/")
            }
            val targetHasNotes = allNotes.any {
                it.folderPath == cleanNew || it.folderPath.startsWith("$cleanNew/")
            }
            if (fileManager.exists(cleanNew) || targetHasNotes) {
                return@withContext null
            }

            val dirRenamed = fileManager.renameFolder(cleanOld, cleanNew)
            val updatedNotes = mutableListOf<NoteEntity>()

            for (note in affectedNotes) {
                val suffix = note.folderPath.removePrefix(cleanOld)
                val newFolder = cleanNew + suffix
                val newRelPath = buildRelativePath(newFolder, note.title)
                if (!dirRenamed) {
                    fileManager.ensureFolder(newFolder)
                    fileManager.renameNote(note.relativePath, newRelPath)
                }
                val content = fileManager.readNote(newRelPath)
                val updated = indexSingleNote(
                    id = note.id,
                    relativePath = newRelPath,
                    title = note.title,
                    folderPath = newFolder,
                    content = content,
                    modifiedAt = note.modifiedAt,
                    isPinned = note.isPinned
                )
                updatedNotes.add(updated)
            }

            if (!dirRenamed) {
                fileManager.deleteFolder(cleanOld)
            }

            FolderRenameResult(cleanOld, cleanNew, updatedNotes)
        }

    data class FolderDeleteResult(
        val deletedFolderPath: String,
        val affectedNoteIds: Set<String>,
        val movedToTrash: List<TrashEntry>,
        val keptInRoot: List<NoteEntity>
    )

    suspend fun deleteFolder(
        folderPath: String,
        moveNotesToTrash: Boolean,
        trashManager: TrashManager
    ): FolderDeleteResult = withContext(Dispatchers.IO) {
        val clean = fileManager.normalizeRelativePath(folderPath)
        if (clean.isEmpty()) {
            return@withContext FolderDeleteResult(clean, emptySet(), emptyList(), emptyList())
        }
        val affected = dao.getAllNotes().filter {
            it.folderPath == clean || it.folderPath.startsWith("$clean/")
        }
        val affectedIds = affected.map { it.id }.toSet()

        val trashed: List<TrashEntry>
        val kept: List<NoteEntity>
        if (moveNotesToTrash) {
            trashed = moveNotesToTrash(affected, trashManager)
            kept = emptyList()
        } else {
            trashed = emptyList()
            kept = affected.map { note -> moveNoteToFolder(note, "") }
        }

        fileManager.deleteFolder(clean)
        FolderDeleteResult(
            deletedFolderPath = clean,
            affectedNoteIds = affectedIds,
            movedToTrash = trashed,
            keptInRoot = kept
        )
    }

    suspend fun createNote(
        rawTitle: String,
        folderPath: String = "",
        initialContent: String? = null
    ): NoteEntity = withContext(Dispatchers.IO) {
        val cleanTitle = MarkdownParser.sanitizeFileName(rawTitle)
        val cleanFolder = fileManager.normalizeRelativePath(folderPath)
        var finalTitle = cleanTitle
        var counter = 2
        while (fileManager.exists(buildRelativePath(cleanFolder, finalTitle))) {
            finalTitle = "$cleanTitle $counter"
            counter++
        }
        val relPath = buildRelativePath(cleanFolder, finalTitle)
        val body = initialContent ?: "# $finalTitle\n\n"
        val file = fileManager.writeNote(relPath, body)
        indexSingleNote(
            id = UUID.randomUUID().toString(),
            relativePath = relPath,
            title = finalTitle,
            folderPath = cleanFolder,
            content = body,
            modifiedAt = file.lastModified(),
            isPinned = false
        )
    }

    suspend fun openOrCreateDailyNote(): NoteEntity = withContext(Dispatchers.IO) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val existing = dao.getNoteByNormalizedTitle(MarkdownParser.normalizeTitle(today))
        if (existing != null) return@withContext existing

        val prettyDate = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.US).format(Date())
        val template = """
            ---
            date: $today
            tags: [daily]
            ---
            # $today

            *$prettyDate*

            ## Focus
            - [ ] 

            ## Notes
            

            ## Linked Ideas
            
        """.trimIndent()
        createNote(today, folderPath = "Daily", initialContent = template)
    }

    suspend fun saveNoteContent(note: NoteEntity, content: String): NoteEntity = withContext(Dispatchers.IO) {
        val file = fileManager.writeNote(note.relativePath, content)
        indexSingleNote(
            id = note.id,
            relativePath = note.relativePath,
            title = note.title,
            folderPath = note.folderPath,
            content = content,
            modifiedAt = file.lastModified(),
            isPinned = note.isPinned
        )
    }

    suspend fun togglePin(noteId: String, pinned: Boolean) = withContext(Dispatchers.IO) {
        dao.setPinned(noteId, pinned)
    }

    suspend fun deleteNote(note: NoteEntity) = withContext(Dispatchers.IO) {
        fileManager.deleteNote(note.relativePath)
        dao.deleteNoteCompletely(note.id, note.normalizedTitle)
    }

    suspend fun moveNoteToTrash(note: NoteEntity, trashManager: TrashManager): TrashEntry =
        withContext(Dispatchers.IO) {
            val content = fileManager.readNote(note.relativePath)
            val entry = trashManager.moveToTrash(note, content)
            dao.deleteNoteCompletely(note.id, note.normalizedTitle)
            entry
        }

    suspend fun moveNotesToTrash(notes: List<NoteEntity>, trashManager: TrashManager): List<TrashEntry> =
        withContext(Dispatchers.IO) {
            notes.map { note ->
                val content = fileManager.readNote(note.relativePath)
                val entry = trashManager.moveToTrash(note, content)
                dao.deleteNoteCompletely(note.id, note.normalizedTitle)
                entry
            }
        }

    suspend fun restoreFromTrash(entry: TrashEntry, trashManager: TrashManager): NoteEntity? =
        withContext(Dispatchers.IO) {
            val restored = trashManager.restore(entry) ?: return@withContext null
            val (relPath, content) = restored
            val title = relPath.substringAfterLast('/').removeSuffix(".md")
            val folder = relPath.substringBeforeLast('/', "")
            indexSingleNote(
                id = UUID.randomUUID().toString(),
                relativePath = relPath,
                title = title,
                folderPath = folder,
                content = content,
                modifiedAt = System.currentTimeMillis(),
                isPinned = false
            )
        }

    suspend fun analyzeVaultHealth(): VaultHealthReport = withContext(Dispatchers.IO) {
        val notes = dao.getAllNotes()
        val links = dao.getAllLinks()
        val contents = notes.associate { it.id to fileManager.readNote(it.relativePath) }
        VaultHealthAnalyzer.analyze(notes = notes, links = links, contentsByNoteId = contents)
    }

    suspend fun buildPropertyCatalog(): VaultPropertyCatalog = withContext(Dispatchers.IO) {
        val notes = dao.getAllNotes()
        val docs = notes.map { fileManager.readNote(it.relativePath) }
        FrontmatterCodec.buildPropertyCatalog(docs)
    }

    suspend fun renameNote(note: NoteEntity, newRawTitle: String): RenameResult = withContext(Dispatchers.IO) {
        val newTitle = MarkdownParser.sanitizeFileName(newRawTitle)
        if (newTitle == note.title) return@withContext RenameResult(note, 0)

        var uniqueTitle = newTitle
        var counter = 2
        while (
            fileManager.exists(buildRelativePath(note.folderPath, uniqueTitle)) &&
            !uniqueTitle.equals(note.title, ignoreCase = true)
        ) {
            uniqueTitle = "$newTitle $counter"
            counter++
        }

        val newRelPath = buildRelativePath(note.folderPath, uniqueTitle)
        val oldNorm = note.normalizedTitle
        val oldTitle = note.title

        val renamed = fileManager.renameNote(note.relativePath, newRelPath)
        if (!renamed) return@withContext RenameResult(note, 0)
        val currentContent = fileManager.readNote(newRelPath)

        // Update matching H1 if first heading equals old title
        val updatedSelfContent = currentContent.replaceFirst(
            Regex("""^(#\s+)${Regex.escape(oldTitle)}(\s*)$""", RegexOption.MULTILINE),
            "$1$uniqueTitle$2"
        )
        val file = fileManager.writeNote(newRelPath, updatedSelfContent)

        val updatedNote = indexSingleNote(
            id = note.id,
            relativePath = newRelPath,
            title = uniqueTitle,
            folderPath = note.folderPath,
            content = updatedSelfContent,
            modifiedAt = file.lastModified(),
            isPinned = note.isPinned
        )

        // Refactor inbound [[Old Title]] wikilinks across vault
        val inboundSourceIds = dao.getSourceNoteIdsLinkingTo(note.id, oldNorm)
        var rewrittenCount = 0
        inboundSourceIds.filter { it != note.id }.forEach { sourceId ->
            val src = dao.getNoteById(sourceId) ?: return@forEach
            val srcText = fileManager.readNote(src.relativePath)
            val rewritten = MarkdownParser.rewriteWikiLinks(srcText, oldTitle, uniqueTitle)
            if (rewritten != srcText) {
                saveNoteContent(src, rewritten)
                rewrittenCount++
            }
        }

        // Re-resolve any previously unresolved links targeting the new title
        dao.resolveLinksForTitle(oldNorm, null)
        dao.resolveLinksForTitle(updatedNote.normalizedTitle, updatedNote.id)

        RenameResult(updatedNote, rewrittenCount)
    }

    suspend fun findNoteByTitle(rawTitle: String): NoteEntity? = withContext(Dispatchers.IO) {
        dao.getNoteByNormalizedTitle(MarkdownParser.normalizeTitle(rawTitle))
    }

    suspend fun findNoteByRelativePath(relativePath: String): NoteEntity? = withContext(Dispatchers.IO) {
        dao.getNoteByRelativePath(relativePath)
    }

    suspend fun loadTemplates(): List<TemplateItem> = withContext(Dispatchers.IO) {
        TemplateResolver.loadTemplates(fileManager)
    }

    suspend fun findUnlinkedMentions(targetNote: NoteEntity): List<UnlinkedMention> = withContext(Dispatchers.IO) {
        val all = dao.getAllNotes()
        val mentions = mutableListOf<UnlinkedMention>()
        for (other in all) {
            if (other.id == targetNote.id) continue
            val content = fileManager.readNote(other.relativePath)
            val snippet = MarkdownParser.findUnlinkedMentionSnippet(content, targetNote.title)
            if (snippet != null) {
                mentions.add(
                    UnlinkedMention(
                        noteId = other.id,
                        noteTitle = other.title,
                        relativePath = other.relativePath,
                        snippet = snippet
                    )
                )
            }
        }
        mentions
    }

    suspend fun convertUnlinkedMention(sourceNoteId: String, targetTitle: String): Boolean = withContext(Dispatchers.IO) {
        val src = dao.getNoteById(sourceNoteId) ?: return@withContext false
        val original = fileManager.readNote(src.relativePath)
        val updated = MarkdownParser.linkFirstUnlinkedOccurrence(original, targetTitle)
        if (updated != original) {
            saveNoteContent(src, updated)
            true
        } else {
            false
        }
    }

    suspend fun searchFullText(rawQuery: String): List<SearchResultItem> = withContext(Dispatchers.IO) {
        val q = rawQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return@withContext emptyList()
        val cleanTagQuery = q.removePrefix("#")
        val notes = dao.getAllNotes()
        val results = mutableListOf<Pair<Int, SearchResultItem>>()

        for (note in notes) {
            val titleLower = note.title.lowercase(Locale.ROOT)
            val pathLower = note.relativePath.lowercase(Locale.ROOT)
            val content = fileManager.readNote(note.relativePath)

            var score = 0
            var isTitleMatch = false
            var bestLineNumber: Int? = null
            var bestSnippet = ""

            when {
                titleLower == q -> {
                    score += 100
                    isTitleMatch = true
                }
                titleLower.startsWith(q) -> {
                    score += 75
                    isTitleMatch = true
                }
                titleLower.contains(q) -> {
                    score += 55
                    isTitleMatch = true
                }
            }

            if (pathLower.contains(q) && !isTitleMatch) {
                score += 20
            }

            // Search body lines for full-text match & snippet
            val lines = content.lines()
            var hits = 0
            for (i in lines.indices) {
                val line = lines[i]
                val lineLower = line.lowercase(Locale.ROOT)
                if (lineLower.contains(q) || (q.startsWith("#") && lineLower.contains("#$cleanTagQuery"))) {
                    hits++
                    if (bestSnippet.isEmpty()) {
                        bestLineNumber = i + 1
                        bestSnippet = line.trim()
                            .replace(Regex("""^#+\s*"""), "")
                            .replace(Regex("""^>\s*(\[![A-Za-z]+\])?\s*"""), "")
                            .take(120)
                    }
                }
            }

            if (hits > 0) {
                score += 25 + hits.coerceAtMost(10) * 3
            }

            if (score > 0) {
                results.add(
                    score to SearchResultItem(
                        note = note,
                        matchLineNumber = bestLineNumber,
                        matchSnippet = bestSnippet.ifBlank { note.excerpt },
                        isTitleMatch = isTitleMatch
                    )
                )
            }
        }

        results.sortedByDescending { it.first }
            .map { it.second }
            .take(20)
    }

    fun getVaultPathDisplay(): String = fileManager.vaultRoot.absolutePath

    private suspend fun indexSingleNote(
        id: String,
        relativePath: String,
        title: String,
        folderPath: String,
        content: String,
        modifiedAt: Long,
        isPinned: Boolean
    ): NoteEntity {
        val parsed = MarkdownParser.parse(content)
        val allNotes = dao.getAllNotes()
        val titleToId = allNotes.associate { it.normalizedTitle to it.id }.toMutableMap()
        val normTitle = MarkdownParser.normalizeTitle(title)
        titleToId[normTitle] = id

        val entity = NoteEntity(
            id = id,
            relativePath = relativePath,
            title = title,
            normalizedTitle = normTitle,
            folderPath = folderPath,
            excerpt = parsed.excerpt,
            wordCount = parsed.wordCount,
            isPinned = isPinned,
            modifiedAt = modifiedAt,
            contentHash = MarkdownParser.sha256(content)
        )
        val links = parsed.links.map { link ->
            NoteLinkEntity(
                sourceNoteId = id,
                targetRawTitle = link.rawTitle,
                targetNormalizedTitle = link.normalizedTitle,
                targetNoteId = titleToId[link.normalizedTitle],
                displayAlias = link.displayAlias,
                contextSnippet = link.contextSnippet
            )
        }
        val tags = parsed.tags.map { tag -> NoteTagEntity(noteId = id, tag = tag) }

        dao.replaceNoteMetadata(entity, links, tags)
        // Resolve any previously dangling links across other notes that pointed to this title
        dao.resolveLinksForTitle(normTitle, id)
        return entity
    }

    private fun buildRelativePath(folderPath: String, title: String): String {
        val cleanFolder = fileManager.normalizeRelativePath(folderPath)
        return if (cleanFolder.isEmpty()) "$title.md" else "$cleanFolder/$title.md"
    }
}
