package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BacklinkRow
import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import com.example.data.local.VaultDatabase
import com.example.data.parser.MarkdownParser
import com.example.data.parser.ShareCaptureDestination
import com.example.data.parser.TemplateItem
import com.example.data.parser.TemplateResolver
import com.example.data.repository.VaultRepository
import com.example.data.storage.AppPreferences
import com.example.data.storage.AppThemeMode
import com.example.data.storage.EditorTextScale
import com.example.data.storage.FolderTreeEngine
import com.example.data.storage.HistoryManager
import com.example.data.storage.McpPreferences
import com.example.data.storage.NoteSortOrder
import com.example.data.storage.NoteViewMode
import com.example.mcp.McpForegroundService
import com.example.mcp.McpServerStateHolder
import com.example.data.storage.SafSyncManager
import com.example.data.storage.SnapshotEntry
import com.example.data.storage.SnapshotReason
import com.example.data.storage.StarterContent
import com.example.data.storage.SyncMode
import com.example.data.storage.SyncPreferences
import com.example.data.storage.SyncSettings
import com.example.data.storage.TrashEntry
import com.example.data.storage.TrashManager
import com.example.data.storage.VaultBackupExporter
import com.example.data.storage.VaultFileManager
import com.example.data.storage.VaultImportState
import com.example.data.storage.VaultProfile
import com.example.data.storage.VaultRegistryStore
import com.example.data.storage.VaultStorageMode
import com.example.ui.state.EditorMode
import com.example.ui.state.GraphColorGroup
import com.example.ui.state.GraphFilterState
import com.example.ui.state.VaultUiState
import com.example.ui.state.WorkspaceDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class VaultViewModel(application: Application) : AndroidViewModel(application) {

    private val database = VaultDatabase.getInstance(application)
    private val dao = database.vaultDao()
    private val fileManager = VaultFileManager(application)
    private val trashManager = TrashManager(fileManager)
    private val historyManager = HistoryManager(fileManager)
    private val vaultRepo = VaultRepository(dao, fileManager)
    private val syncPrefs = SyncPreferences(application)
    private val vaultRegistry = VaultRegistryStore(application)
    private val safSyncManager = SafSyncManager(application, fileManager)

    private val _uiState = MutableStateFlow(
        VaultUiState(vaultPathDisplay = vaultRepo.getVaultPathDisplay())
    )
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    val allLinks: StateFlow<List<NoteLinkEntity>> = vaultRepo.allLinks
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
    private var catalogJob: Job? = null
    private val syncMutex = Mutex()
    private var lastAutoSyncAttemptMs: Long = 0L

    init {
        viewModelScope.launch {
            val legacySettings = syncPrefs.settingsFlow.first()
            val initialAppPrefs = syncPrefs.appPreferencesFlow.first()
            val initialNotes = dao.countNotes()
            val savedGraphJson = syncPrefs.graphSettingsJsonFlow.first()
            val restoredGraphSettings = decodeGraphSettings(savedGraphJson)
            val activeProfile = vaultRegistry.loadOrMigrate(
                legacySyncSettings = legacySettings,
                initialNoteCount = initialNotes
            )
            fileManager.switchToVault(activeProfile)

            vaultRepo.ensureStarterVaultIfEmpty()
            syncPrefs.markSeeded()
            trashManager.purgeExpired()
            refreshFolders()
            refreshTrash()
            refreshTemplates()
            refreshVaultHealth()
            refreshPropertyCatalog()
            _uiState.update {
                it.copy(
                    isInitialized = true,
                    vaults = vaultRegistry.profilesFlow.value,
                    activeVault = activeProfile,
                    syncSettings = activeProfile.toSyncSettings(),
                    appPreferences = initialAppPrefs,
                    vaultPathDisplay = vaultRepo.getVaultPathDisplay(),
                    graphFilter = restoredGraphSettings
                )
            }

            // Observe vault registry updates continuously
            launch {
                combine(
                    vaultRegistry.profilesFlow,
                    vaultRegistry.activeVaultIdFlow
                ) { profiles, activeId ->
                    profiles to (profiles.firstOrNull { it.id == activeId } ?: profiles.firstOrNull())
                }.collect { (profiles, active) ->
                    _uiState.update { current ->
                        current.copy(
                            vaults = profiles,
                            activeVault = active,
                            syncSettings = active?.toSyncSettings() ?: SyncSettings(),
                            vaultPathDisplay = vaultRepo.getVaultPathDisplay()
                        )
                    }
                    McpServerStateHolder.updateActiveVaultName(active?.name)
                }
            }

            // Observe MCP preferences & live foreground server status
            launch {
                val ensuredToken = syncPrefs.ensureMcpToken()
                _uiState.update { current ->
                    current.copy(mcpPreferences = current.mcpPreferences.copy(apiToken = ensuredToken))
                }
                combine(
                    syncPrefs.mcpPreferencesFlow,
                    McpServerStateHolder.state
                ) { mcpPrefs, runtime -> mcpPrefs to runtime }
                    .collect { (mcpPrefs, runtime) ->
                        _uiState.update { current ->
                            current.copy(
                                mcpPreferences = mcpPrefs,
                                mcpRuntimeState = runtime
                            )
                        }
                    }
            }

            // Observe notes, tags, and app preferences continuously
            launch {
                var lastNotePaths: Set<String> = emptySet()
                combine(
                    vaultRepo.allNotes,
                    vaultRepo.tagCounts,
                    vaultRepo.allNoteTags,
                    syncPrefs.appPreferencesFlow
                ) { notes, tags, noteTags, appPrefs ->
                    val tagMap = noteTags.groupBy({ it.noteId }, { it.tag })
                        .mapValues { it.value.toSet() }
                    VaultDataBundle(notes, tags, tagMap, appPrefs)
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
                            appPreferences = bundle.appPrefs,
                            activeNote = refreshedActive ?: current.activeNote
                        )
                    }
                    vaultRegistry.currentActiveVault?.let { av ->
                        if (av.noteCount != bundle.notes.size) {
                            vaultRegistry.updateProfile(av.id) {
                                it.copy(noteCount = bundle.notes.size)
                            }
                        }
                    }
                    if (notePaths != lastNotePaths) {
                        lastNotePaths = notePaths
                        refreshFolders()
                        refreshTemplates()
                    }
                    refreshVaultHealth()
                    refreshPropertyCatalog()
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

    fun refreshPropertyCatalog() {
        catalogJob?.cancel()
        catalogJob = viewModelScope.launch {
            val catalog = vaultRepo.buildPropertyCatalog()
            _uiState.update { it.copy(propertyCatalog = catalog) }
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
            WorkspaceDestination.VAULTS -> {
                _uiState.update {
                    val target = when (it.previousDestination) {
                        WorkspaceDestination.EDITOR, WorkspaceDestination.VAULTS -> WorkspaceDestination.NOTES
                        else -> it.previousDestination
                    }
                    it.copy(destination = target)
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

    fun setNoteSortOrder(order: NoteSortOrder) {
        viewModelScope.launch {
            syncPrefs.setNoteSortOrder(order)
        }
    }

    fun setNoteViewMode(mode: NoteViewMode) {
        viewModelScope.launch {
            syncPrefs.setNoteViewMode(mode)
        }
    }

    fun setOnboardingCompleted(completed: Boolean) {
        viewModelScope.launch {
            syncPrefs.setOnboardingCompleted(completed)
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
            safSyncManager.clearRemoteDeletes(listOf(note.relativePath))
            historyManager.recordSnapshot(note.id, vaultRepo.readNoteContent(note.relativePath), SnapshotReason.AUTO, force = true)
            refreshFolders()
            openNote(note, startMode = EditorMode.WRITE)
            scheduleAutoSyncAfterEdit()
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
        val cleanPath = FolderTreeEngine.normalizePath(folderPath)
        if (cleanPath.isEmpty()) return
        viewModelScope.launch {
            val ok = vaultRepo.createFolder(cleanPath)
            if (ok) {
                refreshFolders()
                postMessage("Created folder \"${FolderTreeEngine.leafName(cleanPath)}\"")
            } else {
                postMessage("Could not create folder")
            }
        }
    }

    fun createSubfolder(parentFolderPath: String, rawChildName: String) {
        val cleanParent = FolderTreeEngine.normalizePath(parentFolderPath)
        val segments = rawChildName.replace('\\', '/')
            .split('/')
            .map { FolderTreeEngine.sanitizeFolderSegment(it) }
            .filter { it.isNotEmpty() }
        if (segments.isEmpty()) {
            postMessage("Folder name is invalid")
            return
        }
        val fullPath = if (cleanParent.isEmpty()) {
            segments.joinToString("/")
        } else {
            "$cleanParent/${segments.joinToString("/")}"
        }
        viewModelScope.launch {
            val ok = vaultRepo.createFolder(fullPath)
            if (ok) {
                refreshFolders()
                postMessage("Created subfolder \"${FolderTreeEngine.leafName(fullPath)}\"")
            } else {
                postMessage("Could not create subfolder")
            }
        }
    }

    fun moveFolder(sourceFolderPath: String, targetParentFolderPath: String) {
        viewModelScope.launch {
            val cleanSource = FolderTreeEngine.normalizePath(sourceFolderPath)
            if (cleanSource.isEmpty()) return@launch
            val active = _uiState.value.activeNote
            if (active != null && FolderTreeEngine.isSameOrDescendant(active.folderPath, cleanSource)) {
                flushPendingSaveNow()
            }
            val oldPaths = _uiState.value.notes
                .filter { FolderTreeEngine.isSameOrDescendant(it.folderPath, cleanSource) }
                .map { it.relativePath }

            when (val result = vaultRepo.moveFolder(cleanSource, targetParentFolderPath)) {
                is VaultRepository.FolderMoveResult.NoOp -> return@launch
                is VaultRepository.FolderMoveResult.CycleBlocked -> {
                    postMessage("Can't move a folder into itself or a subfolder")
                    return@launch
                }
                is VaultRepository.FolderMoveResult.NameCollision -> {
                    postMessage("A folder named \"${result.folderName}\" already exists there")
                    return@launch
                }
                is VaultRepository.FolderMoveResult.InvalidPath,
                is VaultRepository.FolderMoveResult.Failed -> {
                    postMessage("Could not move folder")
                    return@launch
                }
                is VaultRepository.FolderMoveResult.Success -> {
                    if (_uiState.value.syncSettings.isVaultLocked && oldPaths.isNotEmpty()) {
                        safSyncManager.clearRemoteDeletes(result.updatedNotes.map { it.relativePath })
                        safSyncManager.queueRemoteDeletes(oldPaths)
                    }
                    val updatedById = result.updatedNotes.associateBy { it.id }
                    _uiState.update { current ->
                        val updatedActive = current.activeNote?.let { updatedById[it.id] ?: it }
                        val updatedFilter = current.activeFolderFilter?.let { filter ->
                            FolderTreeEngine.rewritePathForFolderMove(
                                path = filter,
                                oldFolderPath = result.oldFolderPath,
                                newFolderPath = result.newFolderPath
                            )
                        }
                        current.copy(
                            activeNote = updatedActive,
                            activeFolderFilter = updatedFilter
                        )
                    }
                    refreshFolders()
                    refreshVaultHealth()
                    scheduleAutoSyncAfterEdit()
                    val destParent = FolderTreeEngine.parentPath(result.newFolderPath)
                    val destLabel = if (destParent.isEmpty()) "root" else FolderTreeEngine.leafName(destParent)
                    postMessage("Moved \"${FolderTreeEngine.leafName(result.newFolderPath)}\" to $destLabel")
                }
            }
        }
    }

    fun duplicateNote(note: NoteEntity) {
        viewModelScope.launch {
            if (_uiState.value.activeNote?.id == note.id) {
                flushPendingSaveNow()
            }
            val currentNote = if (_uiState.value.activeNote?.id == note.id) {
                _uiState.value.activeNote ?: note
            } else note
            val copy = vaultRepo.duplicateNote(currentNote)
            if (copy == null) {
                postMessage("Could not duplicate \"${currentNote.title}\"")
                return@launch
            }
            if (_uiState.value.syncSettings.isVaultLocked) {
                safSyncManager.clearRemoteDeletes(listOf(copy.relativePath))
            }
            refreshFolders()
            refreshVaultHealth()
            scheduleAutoSyncAfterEdit()
            postMessage("Duplicated as \"${copy.title}\"")
        }
    }

    fun batchMoveNotes(noteIds: Set<String>, targetFolderPath: String) {
        if (noteIds.isEmpty()) return
        viewModelScope.launch {
            val cleanTarget = FolderTreeEngine.normalizePath(targetFolderPath)
            val activeId = _uiState.value.activeNote?.id
            if (activeId != null && noteIds.contains(activeId)) {
                flushPendingSaveNow()
            }
            val targets = _uiState.value.notes.filter {
                noteIds.contains(it.id) && it.folderPath != cleanTarget
            }
            if (targets.isEmpty()) {
                postMessage("Selected notes are already there")
                return@launch
            }
            val movedPairs = vaultRepo.moveNotesToFolder(targets, cleanTarget)
            if (movedPairs.isEmpty()) {
                postMessage("Could not move selected notes")
                return@launch
            }
            if (_uiState.value.syncSettings.isVaultLocked) {
                safSyncManager.clearRemoteDeletes(movedPairs.map { it.second.relativePath })
                safSyncManager.queueRemoteDeletes(movedPairs.map { it.first.relativePath })
            }
            val updatedById = movedPairs.associate { it.second.id to it.second }
            _uiState.update { current ->
                current.copy(
                    activeNote = current.activeNote?.let { updatedById[it.id] ?: it }
                )
            }
            refreshFolders()
            refreshVaultHealth()
            scheduleAutoSyncAfterEdit()
            val destLabel = if (cleanTarget.isEmpty()) "root" else FolderTreeEngine.leafName(cleanTarget)
            val count = movedPairs.size
            postMessage("Moved $count note${if (count == 1) "" else "s"} to $destLabel")
        }
    }

    fun batchDeleteNotes(noteIds: Set<String>) {
        if (noteIds.isEmpty()) return
        val active = _uiState.value.activeNote
        if (active != null && noteIds.contains(active.id)) {
            saveJob?.cancel()
            saveJob = null
        }
        viewModelScope.launch {
            val targets = _uiState.value.notes.filter { noteIds.contains(it.id) }
            if (targets.isEmpty()) return@launch
            val trashed = vaultRepo.moveNotesToTrash(targets, trashManager)
            if (_uiState.value.syncSettings.isVaultLocked) {
                safSyncManager.queueRemoteDeletes(targets.map { it.relativePath })
            }
            refreshTrash()
            refreshFolders()
            refreshVaultHealth()
            scheduleAutoSyncAfterEdit()
            val activeDeleted = active != null && noteIds.contains(active.id)
            val count = trashed.size
            val msg = "Moved $count note${if (count == 1) "" else "s"} to Trash"
            _uiState.update { current ->
                current.copy(
                    activeNote = if (activeDeleted) null else current.activeNote,
                    activeNoteContent = if (activeDeleted) "" else current.activeNoteContent,
                    destination = if (activeDeleted) WorkspaceDestination.NOTES else current.destination,
                    snackbarMessage = msg,
                    snackbarUndoTrashEntry = trashed.singleOrNull()
                )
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
            val cleanTarget = FolderTreeEngine.normalizePath(targetFolderPath)
            if (cleanTarget == currentNote.folderPath) return@launch

            val updated = vaultRepo.moveNoteToFolder(currentNote, cleanTarget)
            if (updated.relativePath == currentNote.relativePath) {
                postMessage("Could not move \"${currentNote.title}\"")
                return@launch
            }
            if (_uiState.value.syncSettings.isVaultLocked) {
                safSyncManager.clearRemoteDeletes(listOf(updated.relativePath))
                safSyncManager.queueRemoteDeletes(listOf(currentNote.relativePath))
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
            val oldPaths = _uiState.value.notes
                .filter { it.folderPath == oldFolderPath || it.folderPath.startsWith("$oldFolderPath/") }
                .map { it.relativePath }
            val result = vaultRepo.renameFolder(oldFolderPath, newRawName)
            if (result == null) {
                postMessage("Folder name invalid or already exists")
                return@launch
            }
            if (result.oldFolderPath == result.newFolderPath) return@launch

            if (_uiState.value.syncSettings.isVaultLocked && oldPaths.isNotEmpty()) {
                safSyncManager.clearRemoteDeletes(result.updatedNotes.map { it.relativePath })
                safSyncManager.queueRemoteDeletes(oldPaths)
            }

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
            val oldPaths = _uiState.value.notes
                .filter { it.folderPath == folderPath || it.folderPath.startsWith("$folderPath/") }
                .map { it.relativePath }
            val result = vaultRepo.deleteFolder(
                folderPath = folderPath,
                moveNotesToTrash = moveNotesToTrash,
                trashManager = trashManager
            )
            if (_uiState.value.syncSettings.isVaultLocked && oldPaths.isNotEmpty()) {
                if (result.keptInRoot.isNotEmpty()) {
                    safSyncManager.clearRemoteDeletes(result.keptInRoot.map { it.relativePath })
                }
                safSyncManager.queueRemoteDeletes(oldPaths)
            }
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
            saveJob?.cancel()
            saveJob = null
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
            if (_uiState.value.syncSettings.isVaultLocked && result.note.relativePath != note.relativePath) {
                safSyncManager.clearRemoteDeletes(listOf(result.note.relativePath))
                safSyncManager.queueRemoteDeletes(listOf(note.relativePath))
            }
            _uiState.update { it.copy(activeNote = result.note) }
            loadUnlinkedMentions(result.note)
            scheduleAutoSyncAfterEdit()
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
        if (_uiState.value.activeNote?.id == note.id) {
            saveJob?.cancel()
            saveJob = null
        }
        viewModelScope.launch {
            val trashed = vaultRepo.moveNoteToTrash(note, trashManager)
            if (_uiState.value.syncSettings.isVaultLocked) {
                safSyncManager.queueRemoteDeletes(listOf(note.relativePath))
            }
            refreshTrash()
            refreshVaultHealth()
            scheduleAutoSyncAfterEdit()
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
            if (_uiState.value.syncSettings.isVaultLocked) {
                safSyncManager.queueRemoteDeletes(extras.map { it.relativePath })
            }
            refreshTrash()
            refreshVaultHealth()
            scheduleAutoSyncAfterEdit()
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
            if (_uiState.value.syncSettings.isVaultLocked) {
                safSyncManager.queueRemoteDeletes(extras.map { it.relativePath })
            }
            refreshTrash()
            refreshVaultHealth()
            scheduleAutoSyncAfterEdit()
            postMessage("Moved ${extras.size} duplicate(s) to Trash")
        }
    }

    fun cleanAllConflictCopies() {
        val conflicts = _uiState.value.healthReport.conflictCopies
        if (conflicts.isEmpty()) return
        viewModelScope.launch {
            vaultRepo.moveNotesToTrash(conflicts, trashManager)
            if (_uiState.value.syncSettings.isVaultLocked) {
                safSyncManager.queueRemoteDeletes(conflicts.map { it.relativePath })
            }
            refreshTrash()
            refreshVaultHealth()
            scheduleAutoSyncAfterEdit()
            postMessage("Moved ${conflicts.size} conflict cop${if (conflicts.size == 1) "y" else "ies"} to Trash")
        }
    }

    fun cleanAllEmptyStubs() {
        val stubs = _uiState.value.healthReport.emptyStubs
        if (stubs.isEmpty()) return
        viewModelScope.launch {
            vaultRepo.moveNotesToTrash(stubs, trashManager)
            if (_uiState.value.syncSettings.isVaultLocked) {
                safSyncManager.queueRemoteDeletes(stubs.map { it.relativePath })
            }
            refreshTrash()
            refreshVaultHealth()
            scheduleAutoSyncAfterEdit()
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
                safSyncManager.clearRemoteDeletes(listOf(restored.relativePath))
                scheduleAutoSyncAfterEdit()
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

    // Graph Filters & Persisted Display/Force/Color Group Settings
    fun updateGraphFilter(transform: (GraphFilterState) -> GraphFilterState) {
        var updated: GraphFilterState? = null
        var previous: GraphFilterState? = null
        _uiState.update { current ->
            previous = current.graphFilter
            val next = transform(current.graphFilter)
            updated = next
            current.copy(graphFilter = next)
        }
        val prev = previous
        val next = updated
        if (prev != null && next != null && hasPersistableGraphChange(prev, next)) {
            viewModelScope.launch {
                syncPrefs.saveGraphSettingsJson(encodeGraphSettings(next))
            }
        }
    }

    private fun hasPersistableGraphChange(a: GraphFilterState, b: GraphFilterState): Boolean {
        return a.showOrphans != b.showOrphans ||
            a.showUnresolved != b.showUnresolved ||
            a.showLabels != b.showLabels ||
            a.showTags != b.showTags ||
            a.showArrows != b.showArrows ||
            a.textFadeThreshold != b.textFadeThreshold ||
            a.nodeSizeScale != b.nodeSizeScale ||
            a.linkThicknessScale != b.linkThicknessScale ||
            a.centerForce != b.centerForce ||
            a.repelForce != b.repelForce ||
            a.linkForce != b.linkForce ||
            a.linkDistance != b.linkDistance ||
            a.colorGroups != b.colorGroups
    }

    private fun encodeGraphSettings(f: GraphFilterState): String {
        val groups = JSONArray()
        f.colorGroups.forEach { g ->
            groups.put(
                JSONObject().apply {
                    put("id", g.id)
                    put("query", g.query)
                    put("colorKey", g.colorKey)
                }
            )
        }
        return JSONObject().apply {
            put("showOrphans", f.showOrphans)
            put("showUnresolved", f.showUnresolved)
            put("showLabels", f.showLabels)
            put("showTags", f.showTags)
            put("showArrows", f.showArrows)
            put("textFadeThreshold", f.textFadeThreshold.toDouble())
            put("nodeSizeScale", f.nodeSizeScale.toDouble())
            put("linkThicknessScale", f.linkThicknessScale.toDouble())
            put("centerForce", f.centerForce.toDouble())
            put("repelForce", f.repelForce.toDouble())
            put("linkForce", f.linkForce.toDouble())
            put("linkDistance", f.linkDistance.toDouble())
            put("colorGroups", groups)
        }.toString()
    }

    private fun decodeGraphSettings(json: String?): GraphFilterState {
        if (json.isNullOrBlank()) return GraphFilterState()
        return runCatching {
            val obj = JSONObject(json)
            val arr = obj.optJSONArray("colorGroups") ?: JSONArray()
            val groups = buildList {
                for (i in 0 until arr.length()) {
                    val g = arr.optJSONObject(i) ?: continue
                    val query = g.optString("query").trim()
                    if (query.isEmpty()) continue
                    add(
                        GraphColorGroup(
                            id = g.optString("id", "g_$i"),
                            query = query,
                            colorKey = g.optString("colorKey", "amber")
                        )
                    )
                }
            }
            GraphFilterState(
                showOrphans = obj.optBoolean("showOrphans", true),
                showUnresolved = obj.optBoolean("showUnresolved", true),
                showLabels = obj.optBoolean("showLabels", true),
                showTags = obj.optBoolean("showTags", false),
                showArrows = obj.optBoolean("showArrows", false),
                textFadeThreshold = obj.optDouble("textFadeThreshold", 0.55).toFloat().coerceIn(0.2f, 2.2f),
                nodeSizeScale = obj.optDouble("nodeSizeScale", 1.0).toFloat().coerceIn(0.6f, 1.8f),
                linkThicknessScale = obj.optDouble("linkThicknessScale", 1.0).toFloat().coerceIn(0.5f, 2.2f),
                centerForce = obj.optDouble("centerForce", 0.58).toFloat().coerceIn(0.1f, 1.5f),
                repelForce = obj.optDouble("repelForce", 1.0).toFloat().coerceIn(0.4f, 2.2f),
                linkForce = obj.optDouble("linkForce", 1.0).toFloat().coerceIn(0.3f, 2.2f),
                linkDistance = obj.optDouble("linkDistance", 148.0).toFloat().coerceIn(70f, 260f),
                colorGroups = groups
            )
        }.getOrDefault(GraphFilterState())
    }

    // Multi-Vault Management & Folder Vault Import
    fun resolveFolderDisplayName(uri: Uri): String = safSyncManager.resolveFolderDisplayName(uri)

    fun switchVault(vaultId: String) {
        val currentId = vaultRegistry.activeVaultIdFlow.value
        if (vaultId == currentId) {
            if (_uiState.value.destination == WorkspaceDestination.VAULTS) {
                navigateTo(WorkspaceDestination.NOTES)
            }
            return
        }
        val target = vaultRegistry.profilesFlow.value.firstOrNull { it.id == vaultId } ?: return
        viewModelScope.launch {
            switchToVaultInternal(target, navigateToNotes = true)
            postMessage("Switched to \"${target.name}\"")
        }
    }

    private suspend fun switchToVaultInternal(target: VaultProfile, navigateToNotes: Boolean) {
        flushPendingSaveNow()
        autoSyncJob?.cancel()
        saveJob?.cancel()
        saveJob = null
        unlinkedJob?.cancel()
        quickSearchJob?.cancel()
        healthJob?.cancel()
        catalogJob?.cancel()
        lastAutoSyncAttemptMs = 0L

        val activated = vaultRegistry.setActiveVault(target.id) ?: target
        fileManager.switchToVault(activated)
        dao.clearIndexTables()
        vaultRepo.rebuildFullIndex()
        val loadedNotes = dao.countNotes()
        vaultRegistry.updateProfile(activated.id) {
            it.copy(noteCount = loadedNotes)
        }
        trashManager.purgeExpired()
        refreshFolders()
        refreshTrash()
        refreshTemplates()
        refreshVaultHealth()
        refreshPropertyCatalog()

        _uiState.update { current ->
            val nextDest = when {
                navigateToNotes -> WorkspaceDestination.NOTES
                current.destination == WorkspaceDestination.EDITOR -> WorkspaceDestination.NOTES
                else -> current.destination
            }
            current.copy(
                activeNote = null,
                activeNoteContent = "",
                activeNoteSnapshots = emptyList(),
                unlinkedMentions = emptyList(),
                searchQuery = "",
                activeTagFilter = null,
                activeFolderFilter = null,
                graphFilter = current.graphFilter.copy(
                    localOnly = false,
                    searchQuery = "",
                    tagFilter = null,
                    folderFilter = null
                ),
                isSaving = false,
                isSyncing = false,
                lastSyncReport = null,
                isRightSidebarOpen = false,
                vaultPathDisplay = vaultRepo.getVaultPathDisplay(),
                destination = nextDest
            )
        }

        if (activated.isLinked && activated.autoSyncEnabled) {
            requestAutoSync(reason = "switch", force = false)
        }
    }

    fun createVault(
        name: String,
        storageMode: VaultStorageMode,
        seedStarterNotes: Boolean,
        linkedTreeUri: Uri?
    ) {
        val cleanName = name.trim().ifBlank { "New Vault" }
        viewModelScope.launch {
            if (storageMode == VaultStorageMode.LINKED_FOLDER && linkedTreeUri == null) {
                postMessage("Choose a device folder for the synced vault")
                return@launch
            }
            val uriString = linkedTreeUri?.toString()
            if (uriString != null) {
                val duplicate = vaultRegistry.findByTreeUri(uriString)
                if (duplicate != null) {
                    switchToVaultInternal(duplicate, navigateToNotes = true)
                    postMessage("That folder is already connected as \"${duplicate.name}\"")
                    return@launch
                }
            }

            val id = vaultRegistry.generateVaultId()
            val displayName = if (linkedTreeUri != null) {
                safSyncManager.persistTreePermission(linkedTreeUri)
            } else null
            val markerId = if (linkedTreeUri != null) {
                safSyncManager.readOrWriteVaultMarker(linkedTreeUri, id)
            } else null

            val profile = VaultProfile(
                id = id,
                name = cleanName,
                storageMode = storageMode,
                usesLegacyRoot = false,
                syncTreeUri = uriString,
                syncDisplayName = displayName,
                syncMode = SyncMode.MERGE_NEWEST,
                autoSyncEnabled = true,
                lockedVaultMarkerId = markerId,
                lastOpenedAt = System.currentTimeMillis()
            )
            fileManager.ensureVaultDirectories(profile)

            if (seedStarterNotes) {
                StarterContent.starterNotesFor(cleanName).forEach { starter ->
                    fileManager.writeNoteFor(profile, starter.relativePath, starter.content)
                }
            }

            vaultRegistry.addProfile(profile, makeActive = false)
            switchToVaultInternal(profile, navigateToNotes = true)
            postMessage("Created vault \"$cleanName\"")
            if (profile.isLinked) {
                requestAutoSync(reason = "create_bind", force = true)
            }
        }
    }

    fun renameVault(vaultId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        vaultRegistry.updateProfile(vaultId) { it.copy(name = clean) }
        postMessage("Renamed vault to \"$clean\"")
    }

    fun startVaultImportScan(uri: Uri) {
        viewModelScope.launch {
            val folderName = safSyncManager.persistTreePermission(uri)
            _uiState.update { it.copy(vaultImportState = VaultImportState.Scanning(folderName)) }
            runCatching {
                val rawPreview = safSyncManager.scanVaultFolder(uri)
                val existing = vaultRegistry.findByTreeUri(uri.toString())
                rawPreview.copy(
                    duplicateExistingVaultId = existing?.id,
                    duplicateExistingVaultName = existing?.name
                )
            }.onSuccess { preview ->
                _uiState.update { it.copy(vaultImportState = VaultImportState.ReadyToConfirm(preview)) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        vaultImportState = VaultImportState.Error(
                            err.localizedMessage ?: "Could not scan the selected folder."
                        )
                    )
                }
            }
        }
    }

    fun confirmVaultImport(vaultName: String, linkAndSync: Boolean) {
        val state = _uiState.value.vaultImportState
        val preview = (state as? VaultImportState.ReadyToConfirm)?.preview ?: return
        val cleanName = vaultName.trim().ifBlank { preview.suggestedName.ifBlank { "Imported Vault" } }
        val treeUri = Uri.parse(preview.treeUri)

        viewModelScope.launch {
            _uiState.update { it.copy(vaultImportState = VaultImportState.Importing("Preparing vault…")) }
            val id = vaultRegistry.generateVaultId()
            val markerId = if (linkAndSync) {
                safSyncManager.readOrWriteVaultMarker(treeUri, id)
            } else null

            val targetProfile = VaultProfile(
                id = id,
                name = cleanName,
                storageMode = if (linkAndSync) VaultStorageMode.LINKED_FOLDER else VaultStorageMode.PRIVATE,
                usesLegacyRoot = false,
                syncTreeUri = if (linkAndSync) preview.treeUri else null,
                syncDisplayName = if (linkAndSync) preview.suggestedName else null,
                syncMode = SyncMode.MERGE_NEWEST,
                autoSyncEnabled = linkAndSync,
                lockedVaultMarkerId = markerId,
                lastSyncTime = if (linkAndSync) System.currentTimeMillis() else 0L,
                lastSyncSummary = if (linkAndSync) "Imported ${preview.markdownCount} notes" else "App-private vault",
                lastOpenedAt = System.currentTimeMillis()
            )

            runCatching {
                safSyncManager.importVaultFolderToProfile(
                    treeUri = treeUri,
                    targetProfile = targetProfile,
                    preview = preview,
                    onProgress = { label ->
                        _uiState.update { it.copy(vaultImportState = VaultImportState.Importing(label)) }
                    }
                )
            }.onSuccess { result ->
                if (!linkAndSync && vaultRegistry.findByTreeUri(preview.treeUri) == null) {
                    safSyncManager.releaseTreePermission(preview.treeUri)
                }
                vaultRegistry.addProfile(
                    targetProfile.copy(
                        noteCount = result.notesImported,
                        lastSyncSummary = if (linkAndSync) {
                            "Imported ${result.notesImported} notes"
                        } else {
                            "App-private vault"
                        }
                    ),
                    makeActive = false
                )
                switchToVaultInternal(targetProfile, navigateToNotes = true)
                _uiState.update { it.copy(vaultImportState = VaultImportState.Idle) }
                postMessage("Imported ${result.notesImported} notes into \"$cleanName\"")
            }.onFailure { err ->
                fileManager.deleteVaultFiles(targetProfile)
                _uiState.update {
                    it.copy(
                        vaultImportState = VaultImportState.Error(
                            err.localizedMessage ?: "Import failed. Please try again."
                        )
                    )
                }
            }
        }
    }

    fun dismissVaultImport() {
        val current = _uiState.value.vaultImportState
        if (current is VaultImportState.ReadyToConfirm) {
            val uri = current.preview.treeUri
            if (vaultRegistry.findByTreeUri(uri) == null) {
                safSyncManager.releaseTreePermission(uri)
            }
        }
        _uiState.update { it.copy(vaultImportState = VaultImportState.Idle) }
    }

    fun removeOrDeleteVault(vaultId: String) {
        val target = vaultRegistry.profilesFlow.value.firstOrNull { it.id == vaultId } ?: return
        viewModelScope.launch {
            val wasActive = vaultRegistry.activeVaultIdFlow.value == vaultId
            if (wasActive) {
                saveJob?.cancel()
                saveJob = null
                autoSyncJob?.cancel()
            }

            if (target.isLinked) {
                val otherUsesSameUri = vaultRegistry.profilesFlow.value.any {
                    it.id != target.id && it.syncTreeUri == target.syncTreeUri
                }
                if (!otherUsesSameUri) {
                    safSyncManager.releaseTreePermission(target.syncTreeUri)
                }
            }

            fileManager.deleteVaultFiles(target)
            val nextActive = vaultRegistry.removeProfile(target.id)
            if (nextActive != null) {
                if (wasActive) {
                    switchToVaultInternal(nextActive, navigateToNotes = false)
                }
            } else {
                dao.clearIndexTables()
                _uiState.update {
                    it.copy(
                        activeNote = null,
                        activeNoteContent = "",
                        activeNoteSnapshots = emptyList(),
                        unlinkedMentions = emptyList(),
                        folders = emptyList(),
                        trashItems = emptyList(),
                        destination = WorkspaceDestination.VAULTS
                    )
                }
            }
            postMessage(
                if (target.isLinked) "Removed \"${target.name}\" (device folder kept safe)"
                else "Deleted vault \"${target.name}\""
            )
        }
    }

    // SAF Per-Vault Sync Lock, Auto-Sync & Import/Export
    fun onSyncFolderPicked(uri: Uri) {
        viewModelScope.launch {
            val active = vaultRegistry.currentActiveVault ?: run {
                postMessage("Create or select a vault first")
                return@launch
            }
            if (active.isLinked) {
                postMessage("Unlink \"${active.syncDisplayName ?: active.name}\" first to connect another folder")
                return@launch
            }
            val duplicate = vaultRegistry.profilesFlow.value.firstOrNull {
                it.id != active.id && it.syncTreeUri == uri.toString()
            }
            if (duplicate != null) {
                postMessage("This folder is already linked to vault \"${duplicate.name}\"")
                return@launch
            }
            val displayName = safSyncManager.persistTreePermission(uri)
            val markerId = safSyncManager.readOrWriteVaultMarker(uri, active.id)
            vaultRegistry.updateProfile(active.id) {
                it.copy(
                    storageMode = VaultStorageMode.LINKED_FOLDER,
                    syncTreeUri = uri.toString(),
                    syncDisplayName = displayName,
                    lockedVaultMarkerId = markerId,
                    autoSyncEnabled = true
                )
            }
            syncPrefs.bindVaultFolder(uri.toString(), displayName, markerId)
            postMessage("Linked \"${active.name}\" to \"$displayName\"")
            requestAutoSync(reason = "bind", force = true)
        }
    }

    fun unlinkVault(clearLocalNotes: Boolean) {
        autoSyncJob?.cancel()
        viewModelScope.launch {
            val active = vaultRegistry.currentActiveVault ?: return@launch
            val previousUri = active.syncTreeUri
            val otherUsesSameUri = vaultRegistry.profilesFlow.value.any {
                it.id != active.id && it.syncTreeUri == previousUri
            }
            if (!otherUsesSameUri) {
                safSyncManager.releaseTreePermission(previousUri)
            }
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
            safSyncManager.clearAllRemoteDeletes()
            vaultRegistry.updateProfile(active.id) {
                it.copy(
                    storageMode = VaultStorageMode.PRIVATE,
                    syncTreeUri = null,
                    syncDisplayName = null,
                    lockedVaultMarkerId = null,
                    lastSyncTime = 0L,
                    lastSyncSummary = "Not synced yet"
                )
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
        val active = vaultRegistry.currentActiveVault ?: return
        vaultRegistry.updateProfile(active.id) { it.copy(syncMode = mode) }
        viewModelScope.launch {
            syncPrefs.setSyncMode(mode)
        }
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        val active = vaultRegistry.currentActiveVault ?: return
        vaultRegistry.updateProfile(active.id) { it.copy(autoSyncEnabled = enabled) }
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
                // Reload active note (or close editor if it was removed during sync)
                _uiState.value.activeNote?.let { act ->
                    val freshNote = vaultRepo.findNoteByRelativePath(act.relativePath)
                    if (freshNote != null) {
                        val fresh = vaultRepo.readNoteContent(freshNote.relativePath)
                        val freshSnaps = historyManager.listSnapshots(freshNote.id)
                        _uiState.update {
                            it.copy(
                                activeNote = freshNote,
                                activeNoteContent = fresh,
                                activeNoteSnapshots = freshSnaps
                            )
                        }
                    } else {
                        saveJob?.cancel()
                        saveJob = null
                        _uiState.update {
                            it.copy(
                                activeNote = null,
                                activeNoteContent = "",
                                activeNoteSnapshots = emptyList(),
                                destination = if (it.destination == WorkspaceDestination.EDITOR) {
                                    WorkspaceDestination.NOTES
                                } else it.destination
                            )
                        }
                    }
                }
                val syncTimestamp = if (report.errors == 0) System.currentTimeMillis() else settings.lastSyncTime
                vaultRegistry.currentActiveVault?.let { av ->
                    vaultRegistry.updateProfile(av.id) {
                        it.copy(
                            lastSyncTime = syncTimestamp,
                            lastSyncSummary = report.summaryLine()
                        )
                    }
                }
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

    suspend fun importImageAttachment(uri: Uri): String? = withContext(Dispatchers.IO) {
        val resolver = getApplication<Application>().contentResolver
        runCatching {
            val mime = resolver.getType(uri)
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                ?.takeIf { it.isNotBlank() }
                ?: "jpg"
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
            if (bytes.isEmpty()) return@withContext null
            fileManager.saveAttachmentFromBytes(bytes = bytes, extension = ext)
        }.getOrNull()
    }

    fun resolveAttachmentFile(rawRef: String): File? = fileManager.resolveAttachmentFile(rawRef)

    fun suggestBackupFileName(profile: VaultProfile? = null): String {
        val target = profile ?: vaultRegistry.currentActiveVault ?: _uiState.value.activeVault
        val slug = target?.name
            ?.lowercase(Locale.ROOT)
            ?.replace(Regex("""[^a-z0-9]+"""), "-")
            ?.trim('-')
            ?.ifBlank { "vault" }
            ?: "vault"
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return "uteku-$slug-$stamp.zip"
    }

    fun exportVaultBackupToUri(uri: Uri, targetVaultId: String? = null) {
        val profile = if (targetVaultId != null) {
            vaultRegistry.profilesFlow.value.firstOrNull { it.id == targetVaultId }
        } else {
            vaultRegistry.currentActiveVault ?: _uiState.value.activeVault
        } ?: run {
            postMessage("No vault selected to export")
            return
        }
        viewModelScope.launch {
            if (profile.id == _uiState.value.activeVault?.id) {
                flushPendingSaveNow()
            }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = getApplication<Application>().contentResolver
                    val out = resolver.openOutputStream(uri)
                        ?: error("Could not open backup destination")
                    out.use { stream ->
                        VaultBackupExporter.exportVaultToZip(
                            vaultRoot = fileManager.vaultRootFor(profile),
                            outputStream = stream
                        )
                    }
                }
            }
            result.onSuccess { summary ->
                val parts = buildList {
                    add("${summary.noteCount} note${if (summary.noteCount == 1) "" else "s"}")
                    if (summary.attachmentCount > 0) {
                        add("${summary.attachmentCount} image${if (summary.attachmentCount == 1) "" else "s"}")
                    }
                }.joinToString(" · ")
                postMessage("Exported \"${profile.name}\" ($parts)")
            }.onFailure {
                postMessage("Backup export failed")
            }
        }
    }

    fun rebuildVaultIndex() {
        viewModelScope.launch {
            vaultRepo.rebuildFullIndex()
            refreshFolders()
            postMessage("Re-indexed vault links & tags")
        }
    }

    fun setMcpServerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            if (enabled) {
                syncPrefs.ensureMcpToken()
                val port = syncPrefs.mcpPreferencesFlow.first().port
                McpServerStateHolder.clearError()
                syncPrefs.setMcpEnabled(true)
                McpForegroundService.start(app, port)
                postMessage("Starting local MCP server on port $port")
            } else {
                syncPrefs.setMcpEnabled(false)
                McpForegroundService.stop(app)
                postMessage("Stopped local MCP server")
            }
        }
    }

    fun setMcpServerPort(port: Int) {
        val safePort = port.coerceIn(McpPreferences.MIN_MCP_PORT, McpPreferences.MAX_MCP_PORT)
        viewModelScope.launch {
            syncPrefs.setMcpPort(safePort)
            if (McpServerStateHolder.state.value.isRunning) {
                McpForegroundService.start(getApplication(), safePort)
                postMessage("Restarting MCP server on port $safePort")
            } else {
                postMessage("MCP port saved ($safePort)")
            }
        }
    }

    fun rotateMcpApiToken() {
        viewModelScope.launch {
            syncPrefs.rotateMcpToken()
            postMessage("Rotated MCP API token — old tokens revoked")
        }
    }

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
    val appPrefs: AppPreferences
)
