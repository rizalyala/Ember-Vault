package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BacklinkRow
import com.example.data.local.CssSnippetEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import com.example.data.local.VaultDatabase
import com.example.data.parser.MarkdownParser
import com.example.data.repository.SnippetRepository
import com.example.data.repository.VaultRepository
import com.example.data.storage.SafSyncManager
import com.example.data.storage.SyncMode
import com.example.data.storage.SyncPreferences
import com.example.data.storage.VaultFileManager
import com.example.ui.state.EditorMode
import com.example.ui.state.GraphFilterState
import com.example.ui.state.VaultUiState
import com.example.ui.state.WorkspaceDestination
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class VaultViewModel(application: Application) : AndroidViewModel(application) {

    private val database = VaultDatabase.getInstance(application)
    private val dao = database.vaultDao()
    private val fileManager = VaultFileManager(application)
    private val vaultRepo = VaultRepository(dao, fileManager)
    private val snippetRepo = SnippetRepository(dao, fileManager)
    private val syncPrefs = SyncPreferences(application)
    private val safSyncManager = SafSyncManager(application, fileManager)

    private val _uiState = MutableStateFlow(
        VaultUiState(vaultPathDisplay = vaultRepo.getVaultPathDisplay())
    )
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    val allLinks: StateFlow<List<NoteLinkEntity>> = vaultRepo.allLinks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSnippets: StateFlow<List<CssSnippetEntity>> = snippetRepo.allSnippets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val enabledSnippets: StateFlow<List<CssSnippetEntity>> = snippetRepo.enabledSnippets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val activeNoteIdFlow = _uiState.map { it.activeNote?.id to it.activeNote?.normalizedTitle }

    val activeOutgoingLinks: StateFlow<List<NoteLinkEntity>> = activeNoteIdFlow
        .flatMapLatest { (id, _) ->
            if (id == null) flowOf(emptyList()) else vaultRepo.observeOutgoingLinks(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeBacklinks: StateFlow<List<BacklinkRow>> = activeNoteIdFlow
        .flatMapLatest { (id, norm) ->
            if (id == null || norm == null) flowOf(emptyList())
            else vaultRepo.observeBacklinks(id, norm)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var saveJob: Job? = null
    private var unlinkedJob: Job? = null
    private var quickSearchJob: Job? = null

    init {
        viewModelScope.launch {
            vaultRepo.ensureStarterVaultIfEmpty()
            snippetRepo.ensureStarterSnippetsIfEmpty()
            syncPrefs.markSeeded()
            refreshFolders()
            _uiState.update { it.copy(isInitialized = true) }

            // Observe notes, tags, and sync preferences continuously
            launch {
                var lastNotePaths: Set<String> = emptySet()
                combine(
                    vaultRepo.allNotes,
                    vaultRepo.tagCounts,
                    vaultRepo.allNoteTags,
                    syncPrefs.settingsFlow
                ) { notes, tags, noteTags, syncSettings ->
                    val tagMap = noteTags.groupBy({ it.noteId }, { it.tag })
                        .mapValues { it.value.toSet() }
                    Quad(notes, tags, tagMap, syncSettings)
                }.collect { (notes, tags, tagMap, syncSettings) ->
                    val notePaths = notes.map { it.relativePath }.toSet()
                    _uiState.update { current ->
                        val refreshedActive = current.activeNote?.let { act ->
                            notes.firstOrNull { it.id == act.id }
                        }
                        current.copy(
                            notes = notes,
                            tags = tags,
                            noteTagsMap = tagMap,
                            syncSettings = syncSettings,
                            activeNote = refreshedActive ?: current.activeNote
                        )
                    }
                    if (notePaths != lastNotePaths) {
                        lastNotePaths = notePaths
                        refreshFolders()
                    }
                }
            }
        }
    }

    private suspend fun refreshFolders() {
        val folders = vaultRepo.getAllFolders()
        _uiState.update { it.copy(folders = folders) }
    }

    fun navigateTo(destination: WorkspaceDestination) {
        if (destination != WorkspaceDestination.EDITOR) {
            flushPendingSave()
        }
        _uiState.update { current ->
            current.copy(
                previousDestination = if (current.destination != destination) current.destination else current.previousDestination,
                destination = destination
            )
        }
    }

    fun navigateBack() {
        val current = _uiState.value.destination
        when (current) {
            WorkspaceDestination.EDITOR -> {
                flushPendingSave()
                _uiState.update {
                    it.copy(
                        destination = if (it.previousDestination == WorkspaceDestination.EDITOR) {
                            WorkspaceDestination.NOTES
                        } else {
                            it.previousDestination
                        }
                    )
                }
            }
            WorkspaceDestination.NOTES -> Unit
            else -> navigateTo(WorkspaceDestination.NOTES)
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setTagFilter(tag: String?, navigateToNotes: Boolean = false) {
        _uiState.update {
            it.copy(
                activeTagFilter = tag,
                destination = if (navigateToNotes) WorkspaceDestination.NOTES else it.destination
            )
        }
    }

    fun setFolderFilter(folder: String?, navigateToNotes: Boolean = false) {
        _uiState.update {
            it.copy(
                activeFolderFilter = folder,
                destination = if (navigateToNotes) WorkspaceDestination.NOTES else it.destination
            )
        }
    }

    fun openNote(note: NoteEntity, startMode: EditorMode = EditorMode.PREVIEW) {
        viewModelScope.launch {
            flushPendingSaveNow()
            val content = vaultRepo.readNoteContent(note.relativePath)
            _uiState.update { current ->
                current.copy(
                    previousDestination = if (current.destination != WorkspaceDestination.EDITOR) current.destination else current.previousDestination,
                    destination = WorkspaceDestination.EDITOR,
                    activeNote = note,
                    activeNoteContent = content,
                    editorMode = startMode,
                    lastSavedTime = note.modifiedAt
                )
            }
            loadUnlinkedMentions(note)
        }
    }

    fun openNoteById(noteId: String, startMode: EditorMode = EditorMode.PREVIEW) {
        val note = _uiState.value.notes.firstOrNull { it.id == noteId } ?: return
        openNote(note, startMode)
    }

    fun openOrPromptWikiLink(rawTitle: String) {
        viewModelScope.launch {
            val existing = vaultRepo.findNoteByTitle(rawTitle)
            if (existing != null) {
                openNote(existing, EditorMode.PREVIEW)
            } else {
                _uiState.update { it.copy(pendingUnresolvedTitle = rawTitle.trim()) }
            }
        }
    }

    fun dismissUnresolvedPrompt() {
        _uiState.update { it.copy(pendingUnresolvedTitle = null) }
    }

    fun createNote(title: String, folderPath: String = "", initialContent: String? = null) {
        viewModelScope.launch {
            val note = vaultRepo.createNote(title, folderPath, initialContent)
            refreshFolders()
            openNote(note, startMode = EditorMode.WRITE)
            postMessage("Created \"${note.title}\"")
        }
    }

    fun openDailyNote() {
        viewModelScope.launch {
            val note = vaultRepo.openOrCreateDailyNote()
            refreshFolders()
            openNote(note, startMode = EditorMode.WRITE)
        }
    }

    fun createFolder(folderPath: String) {
        viewModelScope.launch {
            val ok = vaultRepo.createFolder(folderPath)
            if (ok) {
                refreshFolders()
                postMessage("Created folder \"$folderPath\"")
            }
        }
    }

    fun setEditorMode(mode: EditorMode) {
        if (mode == EditorMode.PREVIEW) {
            flushPendingSave()
        }
        _uiState.update { it.copy(editorMode = mode) }
    }

    fun onEditorContentChanged(newContent: String) {
        val note = _uiState.value.activeNote ?: return
        _uiState.update { it.copy(activeNoteContent = newContent, isSaving = true) }
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(380L)
            persistNote(note, newContent)
        }
    }

    fun toggleTaskCheckbox(taskIndex: Int) {
        val current = _uiState.value
        val note = current.activeNote ?: return
        val updated = MarkdownParser.toggleTaskCheckbox(current.activeNoteContent, taskIndex)
        if (updated != current.activeNoteContent) {
            _uiState.update { it.copy(activeNoteContent = updated, isSaving = true) }
            viewModelScope.launch {
                persistNote(note, updated)
            }
        }
    }

    private fun flushPendingSave() {
        val active = _uiState.value.activeNote ?: return
        val pendingContent = _uiState.value.activeNoteContent
        if (saveJob?.isActive == true) {
            saveJob?.cancel()
            saveJob = null
            viewModelScope.launch { persistNote(active, pendingContent) }
        }
    }

    private suspend fun flushPendingSaveNow() {
        val active = _uiState.value.activeNote ?: return
        val pendingContent = _uiState.value.activeNoteContent
        val job = saveJob
        if (job?.isActive == true) {
            job.cancel()
            saveJob = null
            persistNote(active, pendingContent)
        }
    }

    private suspend fun persistNote(note: NoteEntity, content: String) {
        val saved = vaultRepo.saveNoteContent(note, content)
        _uiState.update { current ->
            current.copy(
                activeNote = if (current.activeNote?.id == saved.id) saved else current.activeNote,
                isSaving = false,
                lastSavedTime = saved.modifiedAt
            )
        }
    }

    fun togglePinActiveNote() {
        val note = _uiState.value.activeNote ?: return
        togglePinNote(note)
    }

    fun togglePinNote(note: NoteEntity) {
        viewModelScope.launch {
            vaultRepo.togglePin(note.id, !note.isPinned)
            postMessage(if (!note.isPinned) "Pinned \"${note.title}\"" else "Unpinned \"${note.title}\"")
        }
    }

    fun renameActiveNote(newTitle: String) {
        val note = _uiState.value.activeNote ?: return
        viewModelScope.launch {
            flushPendingSaveNow()
            val result = vaultRepo.renameNote(note, newTitle)
            _uiState.update { it.copy(activeNote = result.note) }
            loadUnlinkedMentions(result.note)
            val msg = if (result.updatedLinksCount > 0) {
                "Renamed & updated links in ${result.updatedLinksCount} note(s)"
            } else {
                "Renamed to \"${result.note.title}\""
            }
            postMessage(msg)
        }
    }

    fun deleteActiveNote() {
        val note = _uiState.value.activeNote ?: return
        deleteNote(note)
    }

    fun deleteNote(note: NoteEntity) {
        saveJob?.cancel()
        viewModelScope.launch {
            vaultRepo.deleteNote(note)
            _uiState.update { current ->
                if (current.activeNote?.id == note.id) {
                    current.copy(
                        activeNote = null,
                        activeNoteContent = "",
                        destination = WorkspaceDestination.NOTES
                    )
                } else current
            }
            postMessage("Deleted \"${note.title}\"")
        }
    }

    fun loadUnlinkedMentions(note: NoteEntity? = _uiState.value.activeNote) {
        if (note == null) return
        unlinkedJob?.cancel()
        unlinkedJob = viewModelScope.launch {
            val mentions = vaultRepo.findUnlinkedMentions(note)
            _uiState.update { current ->
                if (current.activeNote?.id == note.id) {
                    current.copy(unlinkedMentions = mentions)
                } else current
            }
        }
    }

    fun convertUnlinkedMention(sourceNoteId: String) {
        val target = _uiState.value.activeNote ?: return
        viewModelScope.launch {
            val ok = vaultRepo.convertUnlinkedMention(sourceNoteId, target.title)
            if (ok) {
                loadUnlinkedMentions(target)
                postMessage("Linked mention to [[${target.title}]]")
            }
        }
    }

    // Graph Filters
    fun updateGraphFilter(transform: (GraphFilterState) -> GraphFilterState) {
        _uiState.update { it.copy(graphFilter = transform(it.graphFilter)) }
    }

    // CSS Snippets
    fun toggleSnippet(snippet: CssSnippetEntity, enabled: Boolean) {
        viewModelScope.launch {
            snippetRepo.toggleSnippet(snippet.id, enabled)
        }
    }

    fun createSnippet(name: String, description: String, cssContent: String) {
        viewModelScope.launch {
            snippetRepo.createSnippet(name, description, cssContent)
            postMessage("Saved snippet \"$name\"")
        }
    }

    fun saveSnippet(snippet: CssSnippetEntity) {
        viewModelScope.launch {
            snippetRepo.saveSnippet(snippet)
            postMessage("Updated \"${snippet.name}\"")
        }
    }

    fun duplicateSnippet(snippet: CssSnippetEntity) {
        viewModelScope.launch {
            snippetRepo.duplicateSnippet(snippet)
            postMessage("Duplicated \"${snippet.name}\"")
        }
    }

    fun deleteSnippet(snippet: CssSnippetEntity) {
        viewModelScope.launch {
            snippetRepo.deleteSnippet(snippet)
            postMessage("Deleted \"${snippet.name}\"")
        }
    }

    fun moveSnippet(snippet: CssSnippetEntity, moveUp: Boolean) {
        viewModelScope.launch {
            snippetRepo.moveSnippet(snippet, moveUp)
        }
    }

    // SAF Folder Sync & Import/Export
    fun onSyncFolderPicked(uri: Uri) {
        viewModelScope.launch {
            val displayName = safSyncManager.persistTreePermission(uri)
            syncPrefs.setSyncFolder(uri.toString(), displayName)
            postMessage("Connected sync folder \"$displayName\"")
        }
    }

    fun disconnectSyncFolder() {
        viewModelScope.launch {
            syncPrefs.setSyncFolder(null, null)
            postMessage("Disconnected sync folder")
        }
    }

    fun setSyncMode(mode: SyncMode) {
        viewModelScope.launch {
            syncPrefs.setSyncMode(mode)
        }
    }

    fun runFolderSync() {
        val settings = _uiState.value.syncSettings
        val uriString = settings.folderUri
        if (uriString == null) {
            postMessage("Pick a sync folder first")
            return
        }
        viewModelScope.launch {
            flushPendingSaveNow()
            _uiState.update { it.copy(isSyncing = true) }
            val report = safSyncManager.syncWithFolder(
                treeUriString = uriString,
                mode = settings.syncMode,
                lastSyncTime = settings.lastSyncTime
            )
            vaultRepo.rebuildFullIndex()
            refreshFolders()
            // Reload active note if it changed during sync
            _uiState.value.activeNote?.let { act ->
                val fresh = vaultRepo.readNoteContent(act.relativePath)
                _uiState.update { it.copy(activeNoteContent = fresh) }
            }
            val syncTimestamp = if (report.errors == 0) System.currentTimeMillis() else settings.lastSyncTime
            syncPrefs.recordSyncResult(syncTimestamp, report.summaryLine())
            _uiState.update { it.copy(isSyncing = false, lastSyncReport = report) }
            postMessage("Sync complete: ${report.summaryLine()}")
        }
    }

    // Quick Switcher & Full-Text Search
    fun openQuickSwitcher() {
        _uiState.update {
            it.copy(
                isQuickSwitcherOpen = true,
                quickSwitcherQuery = "",
                quickSwitcherResults = emptyList()
            )
        }
    }

    fun closeQuickSwitcher() {
        quickSearchJob?.cancel()
        _uiState.update {
            it.copy(
                isQuickSwitcherOpen = false,
                quickSwitcherQuery = "",
                quickSwitcherResults = emptyList()
            )
        }
    }

    fun onQuickSwitcherQueryChange(query: String) {
        _uiState.update { it.copy(quickSwitcherQuery = query) }
        quickSearchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(quickSwitcherResults = emptyList()) }
            return
        }
        quickSearchJob = viewModelScope.launch {
            delay(110L)
            val results = vaultRepo.searchFullText(query)
            _uiState.update { current ->
                if (current.quickSwitcherQuery == query) {
                    current.copy(quickSwitcherResults = results)
                } else current
            }
        }
    }

    fun importMarkdownUri(uri: Uri) {
        viewModelScope.launch {
            val imported = safSyncManager.importSingleMarkdown(uri)
            if (imported != null) {
                val (title, content) = imported
                val note = vaultRepo.createNote(title, initialContent = content)
                refreshFolders()
                openNote(note, EditorMode.PREVIEW)
                postMessage("Imported \"${note.title}.md\"")
            } else {
                postMessage("Could not read selected file")
            }
        }
    }

    fun exportActiveNoteToUri(uri: Uri) {
        val content = _uiState.value.activeNoteContent
        val title = _uiState.value.activeNote?.title ?: "note"
        viewModelScope.launch {
            val ok = safSyncManager.exportSingleMarkdown(uri, content)
            postMessage(if (ok) "Exported \"$title.md\"" else "Export failed")
        }
    }

    fun rebuildVaultIndex() {
        viewModelScope.launch {
            vaultRepo.rebuildFullIndex()
            refreshFolders()
            postMessage("Re-indexed vault links & tags")
        }
    }

    fun postMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
