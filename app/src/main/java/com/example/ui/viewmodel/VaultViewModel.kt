package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.copilot.CopilotApiClient
import com.example.data.copilot.CopilotApplyMode
import com.example.data.copilot.CopilotKeyStore
import com.example.data.copilot.CopilotNoteAction
import com.example.data.copilot.CopilotProvider
import com.example.data.copilot.CopilotSessionStorage
import com.example.data.local.BacklinkRow
import com.example.data.local.CssSnippetEntity
import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import com.example.data.local.VaultDatabase
import com.example.data.parser.MarkdownParser
import com.example.data.parser.ShareCaptureDestination
import com.example.data.parser.TemplateItem
import com.example.data.parser.TemplateResolver
import com.example.data.repository.SnippetRepository
import com.example.data.repository.VaultRepository
import com.example.data.storage.AppPreferences
import com.example.data.storage.AppThemeMode
import com.example.data.storage.EditorTextScale
import com.example.data.storage.HistoryManager
import com.example.data.storage.SafSyncManager
import com.example.data.storage.SnapshotEntry
import com.example.data.storage.SnapshotReason
import com.example.data.storage.SyncMode
import com.example.data.storage.SyncPreferences
import com.example.data.storage.TrashEntry
import com.example.data.storage.TrashManager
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
import kotlinx.coroutines.sync.Mutex
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class VaultViewModel(application: Application) : AndroidViewModel(application) {

    private val database = VaultDatabase.getInstance(application)
    private val dao = database.vaultDao()
    private val fileManager = VaultFileManager(application)
    private val trashManager = TrashManager(fileManager)
    private val historyManager = HistoryManager(fileManager)
    private val vaultRepo = VaultRepository(dao, fileManager)
    private val snippetRepo = SnippetRepository(dao, fileManager)
    private val syncPrefs = SyncPreferences(application)
    private val safSyncManager = SafSyncManager(application, fileManager)
    private val copilotKeyStore = CopilotKeyStore(application)
    private val copilotApiClient = CopilotApiClient()
    private val copilotSessionStorage = CopilotSessionStorage(fileManager)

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
    private var autoSyncJob: Job? = null
    private var healthJob: Job? = null
    private val syncMutex = Mutex()
    private var lastAutoSyncAttemptMs: Long = 0L

    private val copilotCoordinator = CopilotCoordinator(
        scope = viewModelScope,
        uiState = _uiState,
        keyStore = copilotKeyStore,
        apiClient = copilotApiClient,
        sessionStorage = copilotSessionStorage,
        vaultRepo = vaultRepo,
        historyManager = historyManager,
        flushPendingSaveNow = { flushPendingSaveNow() },
        onNoteContentApplied = { note, newContent ->
            persistNote(note, newContent)
            refreshFolders()
            refreshVaultHealth()
        },
        onOpenNote = { note, mode ->
            openNote(note, mode)
        },
        postMessage = { msg -> postMessage(msg) }
    )

    init {
        copilotCoordinator.start()
        viewModelScope.launch {
            vaultRepo.ensureStarterVaultIfEmpty()
            snippetRepo.ensureStarterSnippetsIfEmpty()
            syncPrefs.markSeeded()
            trashManager.purgeExpired()
            refreshFolders()
            refreshTrash()
            refreshTemplates()
            refreshVaultHealth()
            _uiState.update { it.copy(isInitialized = true) }

            // Observe notes, tags, and user/sync preferences continuously
            launch {
                var lastNotePaths: Set<String> = emptySet()
                combine(
                    vaultRepo.allNotes,
                    vaultRepo.tagCounts,
                    vaultRepo.allNoteTags,
                    syncPrefs.settingsFlow,
                    syncPrefs.appPreferencesFlow
                ) { notes, tags, noteTags, syncSettings, appPrefs ->
                    val tagMap = noteTags.groupBy({ it.noteId }, { it.tag })
                        .mapValues { it.value.toSet() }
                    VaultDataBundle(notes, tags, tagMap, syncSettings, appPrefs)
                }.collect { bundle ->
                    val notePaths = bundle.notes.map { it.relativePath }.toSet()
                    _uiState.update { current ->
                        val refreshedActive = current.activeNote?.let { act ->
                            bundle.notes.firstOrNull { it.id == act.id }
                        }
                        current.copy(
                            notes = bundle.notes,
                            tags = bundle.tags,
                            noteTagsMap = bundle.tagMap,
                            syncSettings = bundle.syncSettings,
                            appPreferences = bundle.appPrefs,
                            activeNote = refreshedActive ?: current.activeNote
                        )
                    }
                    if (notePaths != lastNotePaths) {
                        lastNotePaths = notePaths
                        refreshFolders()
                        refreshTemplates()
                    }
                    refreshVaultHealth()
                }
            }
        }
    }

    private suspend fun refreshFolders() {
        val folders = vaultRepo.getAllFolders()
        _uiState.update { it.copy(folders = folders) }
    }

    private suspend fun refreshTemplates() {
        val loaded = vaultRepo.loadTemplates()
        _uiState.update { it.copy(templates = loaded) }
    }

    private suspend fun refreshTrash() {
        val items = trashManager.listTrash()
        _uiState.update { it.copy(trashItems = items) }
    }

    fun refreshVaultHealth() {
        healthJob?.cancel()
        healthJob = viewModelScope.launch {
            val report = vaultRepo.analyzeVaultHealth()
            _uiState.update { it.copy(healthReport = report) }
        }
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

    fun preferredOpenEditorMode(): EditorMode {
        return if (_uiState.value.appPreferences.defaultEditorMode == "WRITE") {
            EditorMode.WRITE
        } else {
            EditorMode.PREVIEW
        }
    }

    fun openNote(note: NoteEntity, startMode: EditorMode? = null) {
        val resolvedMode = startMode ?: preferredOpenEditorMode()
        viewModelScope.launch {
            flushPendingSaveNow()
            val content = vaultRepo.readNoteContent(note.relativePath)
            val snapshots = historyManager.listSnapshots(note.id)
            if (_uiState.value.activeNote?.id != note.id) {
                copilotCoordinator.resetSheetForNoteChange()
            }
            _uiState.update { current ->
                current.copy(
                    previousDestination = if (current.destination != WorkspaceDestination.EDITOR) current.destination else current.previousDestination,
                    destination = WorkspaceDestination.EDITOR,
                    activeNote = note,
                    activeNoteContent = content,
                    activeNoteSnapshots = snapshots,
                    editorMode = resolvedMode,
                    lastSavedTime = note.modifiedAt
                )
            }
            loadUnlinkedMentions(note)
        }
    }

    fun openNoteById(noteId: String, startMode: EditorMode? = null) {
        val note = _uiState.value.notes.firstOrNull { it.id == noteId } ?: return
        openNote(note, startMode)
    }

    fun setRightSidebarOpen(open: Boolean) {
        if (open) {
            loadUnlinkedMentions(_uiState.value.activeNote)
        }
        _uiState.update { it.copy(isRightSidebarOpen = open) }
    }

    fun toggleRightSidebar() {
        setRightSidebarOpen(!_uiState.value.isRightSidebarOpen)
    }

    fun jumpToNoteHeading(charOffset: Int) {
        _uiState.update { current ->
            val nextMode = if (current.editorMode == EditorMode.PREVIEW) EditorMode.WRITE else current.editorMode
            current.copy(
                editorMode = nextMode,
                pendingEditorJumpOffset = charOffset.coerceAtLeast(0)
            )
        }
    }

    fun consumeEditorJumpOffset() {
        _uiState.update { it.copy(pendingEditorJumpOffset = null) }
    }

    fun setDefaultEditorMode(mode: EditorMode) {
        val name = if (mode == EditorMode.WRITE) "WRITE" else "PREVIEW"
        viewModelScope.launch {
            syncPrefs.setDefaultEditorMode(name)
            postMessage("Notes open in ${if (name == "WRITE") "Write" else "Preview"} mode")
        }
    }

    fun setEditorTextScale(scale: EditorTextScale) {
        viewModelScope.launch {
            syncPrefs.setEditorTextScale(scale)
        }
    }

    fun setCompactNoteRows(compact: Boolean) {
        viewModelScope.launch {
            syncPrefs.setCompactNoteRows(compact)
        }
    }

    fun setSmartListContinuation(enabled: Boolean) {
        viewModelScope.launch {
            syncPrefs.setSmartListContinuation(enabled)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            syncPrefs.setThemeMode(mode)
        }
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

    fun createNote(
        title: String,
        folderPath: String = "",
        initialContent: String? = null,
        template: TemplateItem? = null
    ) {
        viewModelScope.launch {
            val resolvedBody = when {
                initialContent != null -> initialContent
                template != null -> TemplateResolver.expandTemplate(
                    templateContent = template.content,
                    title = MarkdownParser.sanitizeFileName(title)
                )
                else -> null
            }
            val note = vaultRepo.createNote(title, folderPath, resolvedBody)
            historyManager.recordSnapshot(note.id, vaultRepo.readNoteContent(note.relativePath), SnapshotReason.AUTO, force = true)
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

    fun moveNoteToFolder(note: NoteEntity, targetFolderPath: String) {
        viewModelScope.launch {
            if (_uiState.value.activeNote?.id == note.id) {
                flushPendingSaveNow()
            }
            val currentNote = if (_uiState.value.activeNote?.id == note.id) {
                _uiState.value.activeNote ?: note
            } else note
            val cleanTarget = targetFolderPath.replace('\\', '/')
                .split('/')
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != "." && it != ".." }
                .joinToString("/")
            if (cleanTarget == currentNote.folderPath) return@launch

            val updated = vaultRepo.moveNoteToFolder(currentNote, cleanTarget)
            if (updated.relativePath == currentNote.relativePath) {
                postMessage("Could not move \"${currentNote.title}\"")
                return@launch
            }
            _uiState.update { current ->
                current.copy(
                    activeNote = if (current.activeNote?.id == updated.id) updated else current.activeNote
                )
            }
            refreshFolders()
            refreshVaultHealth()
            scheduleAutoSyncAfterEdit()
            val destinationLabel = if (cleanTarget.isEmpty()) "root" else cleanTarget.substringAfterLast('/')
            postMessage("Moved \"${updated.title}\" to $destinationLabel")
        }
    }

    fun renameFolder(oldFolderPath: String, newRawName: String) {
        viewModelScope.launch {
            val active = _uiState.value.activeNote
            if (active != null && (active.folderPath == oldFolderPath || active.folderPath.startsWith("$oldFolderPath/"))) {
                flushPendingSaveNow()
            }
            val result = vaultRepo.renameFolder(oldFolderPath, newRawName)
            if (result == null) {
                postMessage("Folder name invalid or already exists")
                return@launch
            }
            if (result.oldFolderPath == result.newFolderPath) return@launch

            val updatedById = result.updatedNotes.associateBy { it.id }
            _uiState.update { current ->
                val updatedActive = current.activeNote?.let { updatedById[it.id] ?: it }
                val updatedFilter = current.activeFolderFilter?.let { filter ->
                    when {
                        filter == result.oldFolderPath -> result.newFolderPath
                        filter.startsWith("${result.oldFolderPath}/") ->
                            result.newFolderPath + filter.removePrefix(result.oldFolderPath)
                        else -> filter
                    }
                }
                current.copy(
                    activeNote = updatedActive,
                    activeFolderFilter = updatedFilter
                )
            }
            refreshFolders()
            refreshVaultHealth()
            scheduleAutoSyncAfterEdit()
            postMessage("Renamed folder to \"${result.newFolderPath.substringAfterLast('/')}\"")
        }
    }

    fun deleteFolder(folderPath: String, moveNotesToTrash: Boolean) {
        viewModelScope.launch {
            val active = _uiState.value.activeNote
            if (active != null && (active.folderPath == folderPath || active.folderPath.startsWith("$folderPath/"))) {
                if (moveNotesToTrash) {
                    saveJob?.cancel()
                } else {
                    flushPendingSaveNow()
                }
            }
            val result = vaultRepo.deleteFolder(
                folderPath = folderPath,
                moveNotesToTrash = moveNotesToTrash,
                trashManager = trashManager
            )
            val keptById = result.keptInRoot.associateBy { it.id }
            _uiState.update { current ->
                val currentActive = current.activeNote
                val activeWasDeleted = currentActive != null &&
                    moveNotesToTrash &&
                    result.affectedNoteIds.contains(currentActive.id)
                val updatedActive = when {
                    activeWasDeleted -> null
                    currentActive != null && keptById.containsKey(currentActive.id) -> keptById[currentActive.id]
                    else -> currentActive
                }
                val updatedFilter = current.activeFolderFilter?.let { filter ->
                    if (filter == result.deletedFolderPath || filter.startsWith("${result.deletedFolderPath}/")) {
                        null
                    } else filter
                }
                current.copy(
                    activeNote = updatedActive,
                    activeNoteContent = if (activeWasDeleted) "" else current.activeNoteContent,
                    destination = if (activeWasDeleted) WorkspaceDestination.NOTES else current.destination,
                    activeFolderFilter = updatedFilter
                )
            }
            refreshFolders()
            refreshTrash()
            refreshVaultHealth()
            scheduleAutoSyncAfterEdit()

            val displayName = result.deletedFolderPath.substringAfterLast('/')
            val message = when {
                moveNotesToTrash && result.movedToTrash.isNotEmpty() -> {
                    val count = result.movedToTrash.size
                    "Deleted \"$displayName\" · $count note${if (count == 1) "" else "s"} moved to Trash"
                }
                !moveNotesToTrash && result.keptInRoot.isNotEmpty() -> {
                    val count = result.keptInRoot.size
                    "Deleted \"$displayName\" · $count note${if (count == 1) "" else "s"} kept in root"
                }
                else -> "Deleted folder \"$displayName\""
            }
            postMessage(message)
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
        historyManager.recordSnapshot(saved.id, content, SnapshotReason.AUTO)
        val snapshots = if (_uiState.value.activeNote?.id == saved.id) {
            historyManager.listSnapshots(saved.id)
        } else {
            _uiState.value.activeNoteSnapshots
        }
        _uiState.update { current ->
            current.copy(
                activeNote = if (current.activeNote?.id == saved.id) saved else current.activeNote,
                activeNoteSnapshots = snapshots,
                isSaving = false,
                lastSavedTime = saved.modifiedAt
            )
        }
        scheduleAutoSyncAfterEdit()
    }

    fun saveManualSnapshot() {
        val active = _uiState.value.activeNote ?: return
        val content = _uiState.value.activeNoteContent
        viewModelScope.launch {
            flushPendingSaveNow()
            val entry = historyManager.recordSnapshot(active.id, content, SnapshotReason.MANUAL, force = true)
            val snapshots = historyManager.listSnapshots(active.id)
            _uiState.update { it.copy(activeNoteSnapshots = snapshots) }
            postMessage(
                if (entry != null) "Saved snapshot of \"${active.title}\""
                else "No new changes since last snapshot"
            )
        }
    }

    suspend fun readSnapshotContent(noteId: String, entry: SnapshotEntry): String? {
        return historyManager.readSnapshotContent(noteId, entry)
    }

    fun restoreSnapshot(entry: SnapshotEntry) {
        val active = _uiState.value.activeNote ?: return
        if (active.id != entry.noteId) return
        viewModelScope.launch {
            flushPendingSaveNow()
            val currentContent = _uiState.value.activeNoteContent
            val snapshotContent = historyManager.readSnapshotContent(active.id, entry)
            if (snapshotContent == null) {
                postMessage("Snapshot file unavailable")
                return@launch
            }
            historyManager.recordSnapshot(
                noteId = active.id,
                content = currentContent,
                reason = SnapshotReason.PRE_ROLLBACK,
                force = true
            )
            val saved = vaultRepo.saveNoteContent(active, snapshotContent)
            val snapshots = historyManager.listSnapshots(saved.id)
            _uiState.update { current ->
                current.copy(
                    activeNote = saved,
                    activeNoteContent = snapshotContent,
                    activeNoteSnapshots = snapshots,
                    isSaving = false,
                    lastSavedTime = saved.modifiedAt
                )
            }
            refreshVaultHealth()
            scheduleAutoSyncAfterEdit()
            postMessage("Restored snapshot from ${entry.reason.label}")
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
            val trashed = vaultRepo.moveNoteToTrash(note, trashManager)
            refreshTrash()
            refreshVaultHealth()
            _uiState.update { current ->
                if (current.activeNote?.id == note.id) {
                    current.copy(
                        activeNote = null,
                        activeNoteContent = "",
                        destination = WorkspaceDestination.NOTES,
                        snackbarMessage = "Moved \"${note.title}\" to Trash",
                        snackbarUndoTrashEntry = trashed
                    )
                } else {
                    current.copy(
                        snackbarMessage = "Moved \"${note.title}\" to Trash",
                        snackbarUndoTrashEntry = trashed
                    )
                }
            }
        }
    }

    fun cleanDuplicateGroup(keepId: String, groupNotes: List<NoteEntity>) {
        val extras = groupNotes.filter { it.id != keepId }
        if (extras.isEmpty()) return
        viewModelScope.launch {
            vaultRepo.moveNotesToTrash(extras, trashManager)
            refreshTrash()
            refreshVaultHealth()
            postMessage("Moved ${extras.size} duplicate(s) to Trash")
        }
    }

    fun cleanAllDuplicates() {
        val extras = _uiState.value.healthReport.duplicateGroups.flatMap { group ->
            group.notes.filter { it.id != group.recommendedKeepId }
        }
        if (extras.isEmpty()) return
        viewModelScope.launch {
            vaultRepo.moveNotesToTrash(extras, trashManager)
            refreshTrash()
            refreshVaultHealth()
            postMessage("Moved ${extras.size} duplicate(s) to Trash")
        }
    }

    fun cleanAllConflictCopies() {
        val conflicts = _uiState.value.healthReport.conflictCopies
        if (conflicts.isEmpty()) return
        viewModelScope.launch {
            vaultRepo.moveNotesToTrash(conflicts, trashManager)
            refreshTrash()
            refreshVaultHealth()
            postMessage("Moved ${conflicts.size} conflict cop${if (conflicts.size == 1) "y" else "ies"} to Trash")
        }
    }

    fun cleanAllEmptyStubs() {
        val stubs = _uiState.value.healthReport.emptyStubs
        if (stubs.isEmpty()) return
        viewModelScope.launch {
            vaultRepo.moveNotesToTrash(stubs, trashManager)
            refreshTrash()
            refreshVaultHealth()
            postMessage("Moved ${stubs.size} empty note(s) to Trash")
        }
    }

    fun restoreTrashEntry(entry: TrashEntry) {
        viewModelScope.launch {
            val restored = vaultRepo.restoreFromTrash(entry, trashManager)
            refreshTrash()
            refreshFolders()
            refreshVaultHealth()
            if (restored != null) {
                postMessage("Restored \"${restored.title}\"")
            } else {
                postMessage("Could not restore \"${entry.originalTitle}\"")
            }
        }
    }

    fun deleteTrashForever(entry: TrashEntry) {
        viewModelScope.launch {
            trashManager.deleteForever(entry)
            refreshTrash()
            postMessage("Permanently deleted \"${entry.originalTitle}\"")
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val removed = trashManager.emptyTrash()
            refreshTrash()
            postMessage(if (removed > 0) "Emptied Trash ($removed removed)" else "Trash is already empty")
        }
    }

    fun createNoteFromBrokenLink(rawTitle: String) {
        createNote(title = rawTitle.trim(), folderPath = "")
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

    // SAF Single-Vault Sync Lock, Auto-Sync & Import/Export
    fun onSyncFolderPicked(uri: Uri) {
        viewModelScope.launch {
            val current = _uiState.value.syncSettings
            if (current.isVaultLocked) {
                postMessage("Unlink \"${current.folderName ?: "current vault"}\" first to connect another folder")
                return@launch
            }
            val displayName = safSyncManager.persistTreePermission(uri)
            val markerId = safSyncManager.readOrWriteVaultMarker(uri, UUID.randomUUID().toString())
            syncPrefs.bindVaultFolder(uri.toString(), displayName, markerId)
            postMessage("Locked sync to \"$displayName\"")
            requestAutoSync(reason = "bind", force = true)
        }
    }

    fun unlinkVault(clearLocalNotes: Boolean) {
        autoSyncJob?.cancel()
        viewModelScope.launch {
            val previousUri = _uiState.value.syncSettings.folderUri
            safSyncManager.releaseTreePermission(previousUri)
            if (clearLocalNotes) {
                flushPendingSaveNow()
                val all = _uiState.value.notes
                if (all.isNotEmpty()) {
                    vaultRepo.moveNotesToTrash(all, trashManager)
                    refreshTrash()
                }
                _uiState.update {
                    it.copy(
                        activeNote = null,
                        activeNoteContent = "",
                        destination = if (it.destination == WorkspaceDestination.EDITOR) WorkspaceDestination.SYNC else it.destination
                    )
                }
            }
            syncPrefs.unlinkVaultFolder()
            refreshFolders()
            refreshVaultHealth()
            postMessage(
                if (clearLocalNotes) "Vault unlinked and local notes moved to Trash"
                else "Vault unlinked — local notes kept"
            )
        }
    }

    fun setSyncMode(mode: SyncMode) {
        viewModelScope.launch {
            syncPrefs.setSyncMode(mode)
        }
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            syncPrefs.setAutoSyncEnabled(enabled)
            postMessage(if (enabled) "Auto-sync enabled" else "Auto-sync paused")
        }
    }

    fun requestAutoSyncOnResume() {
        requestAutoSync(reason = "resume", force = false)
    }

    private fun scheduleAutoSyncAfterEdit() {
        val settings = _uiState.value.syncSettings
        if (!settings.isVaultLocked || !settings.autoSyncEnabled) return
        autoSyncJob?.cancel()
        autoSyncJob = viewModelScope.launch {
            delay(AUTO_SYNC_DEBOUNCE_MS)
            requestAutoSync(reason = "edit", force = true)
        }
    }

    private fun requestAutoSync(reason: String, force: Boolean) {
        val current = _uiState.value
        val settings = current.syncSettings
        if (!current.isInitialized || !settings.isVaultLocked || !settings.autoSyncEnabled) return
        val now = System.currentTimeMillis()
        if (!force && (now - lastAutoSyncAttemptMs) < AUTO_SYNC_COOLDOWN_MS) return
        if (!force && settings.lastSyncTime > 0L && (now - settings.lastSyncTime) < AUTO_SYNC_COOLDOWN_MS) return
        lastAutoSyncAttemptMs = now
        executeSync(showCompletionToast = false)
    }

    fun runFolderSync() {
        val settings = _uiState.value.syncSettings
        if (settings.folderUri == null) {
            postMessage("Connect a vault folder first")
            return
        }
        autoSyncJob?.cancel()
        executeSync(showCompletionToast = true)
    }

    private fun executeSync(showCompletionToast: Boolean) {
        viewModelScope.launch {
            if (!syncMutex.tryLock()) return@launch
            try {
                val settings = _uiState.value.syncSettings
                val uriString = settings.folderUri ?: return@launch
                flushPendingSaveNow()
                _uiState.update { it.copy(isSyncing = true) }
                val report = safSyncManager.syncWithFolder(
                    treeUriString = uriString,
                    mode = settings.syncMode,
                    lastSyncTime = settings.lastSyncTime,
                    onBeforeOverwriteLocal = { relPath, existingContent ->
                        val localNote = vaultRepo.findNoteByRelativePath(relPath)
                        if (localNote != null) {
                            historyManager.recordSnapshot(
                                noteId = localNote.id,
                                content = existingContent,
                                reason = SnapshotReason.PRE_SYNC,
                                force = true
                            )
                        }
                    }
                )
                vaultRepo.rebuildFullIndex()
                refreshFolders()
                refreshTemplates()
                refreshVaultHealth()
                // Reload active note if it changed during sync
                _uiState.value.activeNote?.let { act ->
                    val fresh = vaultRepo.readNoteContent(act.relativePath)
                    val freshSnaps = historyManager.listSnapshots(act.id)
                    _uiState.update { it.copy(activeNoteContent = fresh, activeNoteSnapshots = freshSnaps) }
                }
                val syncTimestamp = if (report.errors == 0) System.currentTimeMillis() else settings.lastSyncTime
                syncPrefs.recordSyncResult(syncTimestamp, report.summaryLine())
                _uiState.update { it.copy(isSyncing = false, lastSyncReport = report) }
                if (showCompletionToast || report.conflicts > 0 || report.errors > 0) {
                    postMessage("Sync: ${report.summaryLine()}")
                }
            } finally {
                syncMutex.unlock()
            }
        }
    }

    // Android Share Sheet Quick Capture
    fun onShareIntentReceived(subject: String?, text: String?) {
        val payload = TemplateResolver.parseShareIntent(subject, text) ?: return
        viewModelScope.launch {
            flushPendingSaveNow()
            refreshTemplates()
            _uiState.update { it.copy(pendingSharePayload = payload) }
        }
    }

    fun dismissShareCapture() {
        _uiState.update { it.copy(pendingSharePayload = null) }
    }

    fun saveShareCapture(
        title: String,
        bodyText: String,
        destination: ShareCaptureDestination,
        template: TemplateItem?,
        tags: List<String>,
        openAfterSave: Boolean
    ) {
        val payload = _uiState.value.pendingSharePayload ?: return
        viewModelScope.launch {
            val cleanTitle = MarkdownParser.sanitizeFileName(title.ifBlank { payload.suggestedTitle })
            val savedNote: NoteEntity = when (destination) {
                ShareCaptureDestination.DAILY_NOTE -> {
                    val daily = vaultRepo.openOrCreateDailyNote()
                    val existing = vaultRepo.readNoteContent(daily.relativePath)
                    historyManager.recordSnapshot(daily.id, existing, SnapshotReason.AUTO, force = true)
                    val updated = TemplateResolver.appendClipToDailyContent(
                        existingDailyContent = existing,
                        title = cleanTitle,
                        rawText = bodyText,
                        extractedUrl = payload.extractedUrl,
                        tags = tags
                    )
                    vaultRepo.saveNoteContent(daily, updated)
                }
                ShareCaptureDestination.TEMPLATE_NOTE -> {
                    val chosen = template ?: _uiState.value.templates.first()
                    val content = TemplateResolver.expandTemplate(
                        templateContent = chosen.content,
                        title = cleanTitle,
                        sharedText = bodyText,
                        sharedUrl = payload.extractedUrl,
                        extraTags = tags
                    )
                    val created = vaultRepo.createNote(cleanTitle, folderPath = "Inbox", initialContent = content)
                    historyManager.recordSnapshot(created.id, content, SnapshotReason.AUTO, force = true)
                    created
                }
                ShareCaptureDestination.NEW_INBOX -> {
                    val content = TemplateResolver.formatInboxClip(
                        title = cleanTitle,
                        rawText = bodyText,
                        extractedUrl = payload.extractedUrl,
                        tags = tags
                    )
                    val created = vaultRepo.createNote(cleanTitle, folderPath = "Inbox", initialContent = content)
                    historyManager.recordSnapshot(created.id, content, SnapshotReason.AUTO, force = true)
                    created
                }
            }

            refreshFolders()
            refreshVaultHealth()
            _uiState.update { it.copy(pendingSharePayload = null) }

            if (openAfterSave) {
                openNote(savedNote, startMode = EditorMode.PREVIEW)
            } else if (_uiState.value.activeNote?.id == savedNote.id) {
                val fresh = vaultRepo.readNoteContent(savedNote.relativePath)
                _uiState.update { it.copy(activeNoteContent = fresh) }
            }
            scheduleAutoSyncAfterEdit()
            postMessage(
                if (destination == ShareCaptureDestination.DAILY_NOTE) "Captured to Today's Daily Note"
                else "Captured \"${savedNote.title}\" to Inbox"
            )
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

    fun openEditorCopilotSheet() = copilotCoordinator.openEditorSheet()

    fun dismissEditorCopilotSheet() = copilotCoordinator.dismissEditorSheet()

    fun toggleCopilotSheetIncludeActiveNote(include: Boolean) =
        copilotCoordinator.toggleSheetIncludeActiveNote(include)

    fun toggleCopilotSheetAttachedNote(noteId: String) =
        copilotCoordinator.toggleSheetAttachedNote(noteId)

    fun clearCopilotSheetConversation() = copilotCoordinator.clearSheetConversation()

    fun toggleCopilotHubAttachedNote(noteId: String) =
        copilotCoordinator.toggleHubAttachedNote(noteId)

    fun setCopilotHubAttachedNotes(noteIds: List<String>) =
        copilotCoordinator.setHubAttachedNotes(noteIds)

    fun startNewCopilotSession() = copilotCoordinator.startNewSession()

    fun selectCopilotSession(sessionId: String) = copilotCoordinator.selectSession(sessionId)

    fun deleteCopilotSession(sessionId: String) = copilotCoordinator.deleteSession(sessionId)

    fun saveCopilotConfiguration(
        provider: CopilotProvider,
        modelName: String,
        apiKeyInput: String?
    ) = copilotCoordinator.saveConfiguration(provider, modelName, apiKeyInput)

    fun clearCopilotApiKey() = copilotCoordinator.clearApiKey()

    fun verifyAndLoadAssistantModels(
        provider: CopilotProvider,
        pendingKeyInput: String?,
        preferredModelName: String?
    ) = copilotCoordinator.verifyKeyAndLoadModels(provider, pendingKeyInput, preferredModelName)

    fun sendCopilotChatPrompt(prompt: String, fromEditorSheet: Boolean) =
        copilotCoordinator.sendChatPrompt(prompt, fromEditorSheet)

    fun runCopilotNoteAction(action: CopilotNoteAction) = copilotCoordinator.runNoteAction(action)

    fun requestCopilotLinkAndTagSuggestions() = copilotCoordinator.requestLinkAndTagSuggestions()

    fun applyCopilotDraftAction(mode: CopilotApplyMode) = copilotCoordinator.applyDraftAction(mode)

    fun applyCopilotSuggestions(
        selectedLinks: List<String>,
        selectedTags: List<String>,
        createMissingLinkedNotes: Boolean = false
    ) = copilotCoordinator.applySuggestedLinksAndTags(selectedLinks, selectedTags, createMissingLinkedNotes)

    fun saveCopilotReplyAsNote(markdown: String, suggestedTitle: String? = null) =
        copilotCoordinator.saveReplyAsNote(markdown, suggestedTitle)

    fun stopCopilotGeneration() = copilotCoordinator.stopGeneration()

    fun dismissCopilotDraftAction() = copilotCoordinator.dismissDraftAction()

    fun dismissCopilotSuggestions() = copilotCoordinator.dismissLinkTagSuggestions()

    fun clearCopilotError() = copilotCoordinator.clearError()

    fun postMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg, snackbarUndoTrashEntry = null) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null, snackbarUndoTrashEntry = null) }
    }

    companion object {
        private const val AUTO_SYNC_COOLDOWN_MS = 60_000L
        private const val AUTO_SYNC_DEBOUNCE_MS = 15_000L
    }
}

private data class VaultDataBundle(
    val notes: List<NoteEntity>,
    val tags: List<com.example.data.local.TagCount>,
    val tagMap: Map<String, Set<String>>,
    val syncSettings: com.example.data.storage.SyncSettings,
    val appPrefs: AppPreferences
)
