package com.example.data.storage

import com.example.data.local.NoteEntity
import java.util.Locale

sealed class FileTreeRow(val key: String) {
    data class FolderRow(
        val path: String,
        val name: String,
        val depth: Int,
        val isExpanded: Boolean,
        val recursiveNoteCount: Int,
        val hasChildren: Boolean,
        val descendantNoteIds: Set<String>
    ) : FileTreeRow(key = "folder_$path")

    data class NoteRow(
        val note: NoteEntity,
        val depth: Int
    ) : FileTreeRow(key = "note_${note.id}")

    data class EmptyFolderHintRow(
        val folderPath: String,
        val depth: Int
    ) : FileTreeRow(key = "empty_$folderPath")
}

data class FolderPickerEntry(
    val path: String,
    val name: String,
    val depth: Int,
    val isBlocked: Boolean,
    val isCurrent: Boolean
)

object FolderTreeEngine {

    fun normalizePath(rawPath: String): String {
        return rawPath.replace('\\', '/')
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." && it != ".." }
            .joinToString("/")
    }

    fun sanitizeFolderSegment(rawName: String): String {
        return rawName
            .trim()
            .replace(Regex("""[\\/:*?"<>|]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('.')
    }

    fun parentPath(folderPath: String): String {
        val clean = normalizePath(folderPath)
        return clean.substringBeforeLast('/', "")
    }

    fun leafName(folderPath: String): String {
        val clean = normalizePath(folderPath)
        return clean.substringAfterLast('/')
    }

    fun ancestorPaths(folderPath: String): List<String> {
        val clean = normalizePath(folderPath)
        if (clean.isEmpty()) return emptyList()
        val parts = clean.split('/')
        if (parts.size <= 1) return emptyList()
        return buildList {
            for (i in 1 until parts.size) {
                add(parts.subList(0, i).joinToString("/"))
            }
        }
    }

    fun isSameOrDescendant(candidatePath: String, ancestorPath: String): Boolean {
        val cleanCandidate = normalizePath(candidatePath)
        val cleanAncestor = normalizePath(ancestorPath)
        if (cleanAncestor.isEmpty()) return true
        return cleanCandidate == cleanAncestor || cleanCandidate.startsWith("$cleanAncestor/")
    }

    fun canMoveFolder(sourceFolderPath: String, targetParentFolderPath: String): Boolean {
        val cleanSource = normalizePath(sourceFolderPath)
        val cleanTarget = normalizePath(targetParentFolderPath)
        if (cleanSource.isEmpty()) return false
        if (parentPath(cleanSource) == cleanTarget) return false
        if (cleanTarget.isNotEmpty() && isSameOrDescendant(cleanTarget, cleanSource)) return false
        return true
    }

    fun targetFolderPathAfterMove(sourceFolderPath: String, targetParentFolderPath: String): String {
        val cleanSource = normalizePath(sourceFolderPath)
        val cleanTarget = normalizePath(targetParentFolderPath)
        val leaf = leafName(cleanSource)
        if (leaf.isEmpty()) return ""
        return if (cleanTarget.isEmpty()) leaf else "$cleanTarget/$leaf"
    }

    fun rewritePathForFolderMove(path: String, oldFolderPath: String, newFolderPath: String): String {
        val cleanOld = normalizePath(oldFolderPath)
        val cleanNew = normalizePath(newFolderPath)
        if (cleanOld.isEmpty()) return path
        return when {
            path == cleanOld -> cleanNew
            path.startsWith("$cleanOld/") -> cleanNew + path.removePrefix(cleanOld)
            else -> path
        }
    }

    fun allExpandableFolderPaths(notes: List<NoteEntity>, folders: List<String>): List<String> {
        val set = linkedSetOf<String>()
        folders.forEach { raw ->
            val clean = normalizePath(raw)
            if (clean.isNotEmpty()) {
                set.addAll(ancestorPaths(clean))
                set.add(clean)
            }
        }
        notes.forEach { note ->
            val clean = normalizePath(note.folderPath)
            if (clean.isNotEmpty()) {
                set.addAll(ancestorPaths(clean))
                set.add(clean)
            }
        }
        return set.sortedBy { it.lowercase(Locale.ROOT) }
    }

    /**
     * Computes a flattened list of visible tree rows in strict folders-first A-Z order
     * at every nesting level (including root).
     *
     * Collapsing a parent folder hides all of its nested subfolders and notes.
     * When [searchQuery] is non-blank, only branches containing matching notes appear
     * and they automatically expand so matches are never hidden.
     */
    fun buildVisibleRows(
        notes: List<NoteEntity>,
        folders: List<String>,
        expandedMap: Map<String, Boolean>,
        searchQuery: String = ""
    ): List<FileTreeRow> {
        val isSearching = searchQuery.isNotBlank()
        val allFolderSet = linkedSetOf<String>()

        if (!isSearching) {
            folders.forEach { raw ->
                val clean = normalizePath(raw)
                if (clean.isNotEmpty()) {
                    allFolderSet.addAll(ancestorPaths(clean))
                    allFolderSet.add(clean)
                }
            }
        }
        notes.forEach { note ->
            val clean = normalizePath(note.folderPath)
            if (clean.isNotEmpty()) {
                allFolderSet.addAll(ancestorPaths(clean))
                allFolderSet.add(clean)
            }
        }

        val childFoldersByParent = mutableMapOf<String, MutableList<String>>()
        allFolderSet.forEach { folder ->
            val parent = parentPath(folder)
            childFoldersByParent.getOrPut(parent) { mutableListOf() }.add(folder)
        }
        childFoldersByParent.values.forEach { list ->
            list.sortBy { leafName(it).lowercase(Locale.ROOT) }
        }

        val directNotesByFolder = mutableMapOf<String, MutableList<NoteEntity>>()
        notes.forEach { note ->
            val clean = normalizePath(note.folderPath)
            directNotesByFolder.getOrPut(clean) { mutableListOf() }.add(note)
        }
        directNotesByFolder.values.forEach { list ->
            list.sortBy { it.title.lowercase(Locale.ROOT) }
        }

        // Precompute recursive note IDs per folder via post-order walk
        val descendantIdsCache = mutableMapOf<String, Set<String>>()
        fun collectDescendantIds(folder: String): Set<String> {
            descendantIdsCache[folder]?.let { return it }
            val ids = linkedSetOf<String>()
            directNotesByFolder[folder].orEmpty().forEach { ids.add(it.id) }
            childFoldersByParent[folder].orEmpty().forEach { child ->
                ids.addAll(collectDescendantIds(child))
            }
            descendantIdsCache[folder] = ids
            return ids
        }
        allFolderSet.forEach { collectDescendantIds(it) }

        val rows = mutableListOf<FileTreeRow>()
        fun appendChildren(parent: String, depth: Int) {
            val childFolders = childFoldersByParent[parent].orEmpty()
            val directNotes = directNotesByFolder[parent].orEmpty()

            for (folder in childFolders) {
                val subFolders = childFoldersByParent[folder].orEmpty()
                val folderNotes = directNotesByFolder[folder].orEmpty()
                val hasChildren = subFolders.isNotEmpty() || folderNotes.isNotEmpty()
                val isExpanded = if (isSearching) true else (expandedMap[folder] ?: true)
                val descendantIds = descendantIdsCache[folder].orEmpty()

                rows.add(
                    FileTreeRow.FolderRow(
                        path = folder,
                        name = leafName(folder),
                        depth = depth,
                        isExpanded = isExpanded,
                        recursiveNoteCount = descendantIds.size,
                        hasChildren = hasChildren,
                        descendantNoteIds = descendantIds
                    )
                )

                if (isExpanded) {
                    appendChildren(parent = folder, depth = depth + 1)
                    if (!hasChildren && !isSearching) {
                        rows.add(
                            FileTreeRow.EmptyFolderHintRow(
                                folderPath = folder,
                                depth = depth + 1
                            )
                        )
                    }
                }
            }

            for (note in directNotes) {
                rows.add(FileTreeRow.NoteRow(note = note, depth = depth))
            }
        }

        appendChildren(parent = "", depth = 0)
        return rows
    }

    /**
     * Builds a hierarchical, folders-first A-Z destination list for Move pickers.
     * When [blockedSubtreePath] is provided (moving a folder), that folder and all
     * of its descendants are marked blocked so circular moves cannot be picked.
     */
    fun buildFolderPickerEntries(
        folders: List<String>,
        currentFolderPath: String,
        blockedSubtreePath: String? = null
    ): List<FolderPickerEntry> {
        val cleanCurrent = normalizePath(currentFolderPath)
        val cleanBlocked = blockedSubtreePath?.let { normalizePath(it) }?.takeIf { it.isNotEmpty() }

        val allFolderSet = linkedSetOf<String>()
        folders.forEach { raw ->
            val clean = normalizePath(raw)
            if (clean.isNotEmpty()) {
                allFolderSet.addAll(ancestorPaths(clean))
                allFolderSet.add(clean)
            }
        }

        val childrenByParent = mutableMapOf<String, MutableList<String>>()
        allFolderSet.forEach { folder ->
            val parent = parentPath(folder)
            childrenByParent.getOrPut(parent) { mutableListOf() }.add(folder)
        }
        childrenByParent.values.forEach { list ->
            list.sortBy { leafName(it).lowercase(Locale.ROOT) }
        }

        val result = mutableListOf<FolderPickerEntry>()
        result.add(
            FolderPickerEntry(
                path = "",
                name = "Root (no folder)",
                depth = 0,
                isBlocked = false,
                isCurrent = cleanCurrent.isEmpty()
            )
        )

        fun append(parent: String, depth: Int) {
            for (folder in childrenByParent[parent].orEmpty()) {
                val blocked = cleanBlocked != null && isSameOrDescendant(folder, cleanBlocked)
                result.add(
                    FolderPickerEntry(
                        path = folder,
                        name = leafName(folder),
                        depth = depth,
                        isBlocked = blocked,
                        isCurrent = folder == cleanCurrent
                    )
                )
                append(folder, depth + 1)
            }
        }

        append(parent = "", depth = 0)
        return result
    }

    /**
     * Generates a unique sibling copy title: "<Title> copy", "<Title> copy 2", etc.
     */
    fun nextDuplicateTitle(originalTitle: String, existingTitlesLower: Set<String>): String {
        val base = originalTitle.trim().ifBlank { "Untitled" }
        val firstCandidate = "$base copy"
        if (!existingTitlesLower.contains(firstCandidate.lowercase(Locale.ROOT))) {
            return firstCandidate
        }
        var counter = 2
        while (true) {
            val candidate = "$base copy $counter"
            if (!existingTitlesLower.contains(candidate.lowercase(Locale.ROOT))) {
                return candidate
            }
            counter++
        }
    }
}
