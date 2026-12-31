package com.example.ui.state

import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import com.example.data.local.TagCount
import com.example.data.parser.SharePayload
import com.example.data.parser.TemplateItem
import com.example.data.parser.TemplateResolver
import com.example.data.parser.VaultHealthReport
import com.example.data.parser.VaultPropertyCatalog
import com.example.data.repository.SearchResultItem
import com.example.data.repository.UnlinkedMention
import com.example.data.storage.AppPreferences
import com.example.data.storage.McpPreferences
import com.example.data.storage.SnapshotEntry
import com.example.data.storage.SyncReport
import com.example.data.storage.SyncSettings
import com.example.data.storage.TrashEntry
import com.example.data.storage.VaultImportState
import com.example.data.storage.VaultProfile
import com.example.mcp.McpRuntimeState

enum class WorkspaceDestination {
    NOTES,
    EDITOR,
    GRAPH,
    TAGS,
    HEALTH,
    TRASH,
    VAULTS,
    SYNC,
    SETTINGS
}

enum class EditorMode {
    WRITE,
    PREVIEW,
    SPLIT
}

data class GraphColorGroup(
    val id: String,
    val query: String,
    val colorKey: String
)

data class GraphFilterState(
    val localOnly: Boolean = false,
    val showOrphans: Boolean = true,
    val showUnresolved: Boolean = true,
    val showLabels: Boolean = true,
    val showTags: Boolean = false,
    val showArrows: Boolean = false,
    val searchQuery: String = "",
    val textFadeThreshold: Float = 0.55f,
    val nodeSizeScale: Float = 1.0f,
    val linkThicknessScale: Float = 1.0f,
    val centerForce: Float = 0.58f,
    val repelForce: Float = 1.0f,
    val linkForce: Float = 1.0f,
    val linkDistance: Float = 148f,
    val colorGroups: List<GraphColorGroup> = emptyList(),
    val tagFilter: String? = null,
    val folderFilter: String? = null
)

data class VaultUiState(
    val isInitialized: Boolean = false,
    val destination: WorkspaceDestination = WorkspaceDestination.NOTES,
    val previousDestination: WorkspaceDestination = WorkspaceDestination.NOTES,
    val editorMode: EditorMode = EditorMode.PREVIEW,
    val notes: List<NoteEntity> = emptyList(),
    val folders: List<String> = emptyList(),
    val tags: List<TagCount> = emptyList(),
    val noteTagsMap: Map<String, Set<String>> = emptyMap(),
    val searchQuery: String = "",
    val activeTagFilter: String? = null,
    val activeFolderFilter: String? = null,
    val activeNote: NoteEntity? = null,
    val activeNoteContent: String = "",
    val activeNoteOutgoingLinks: List<NoteLinkEntity> = emptyList(),
    val activeNoteBacklinksCount: Int = 0,
    val activeNoteSnapshots: List<SnapshotEntry> = emptyList(),
    val unlinkedMentions: List<UnlinkedMention> = emptyList(),
    val isSaving: Boolean = false,
    val lastSavedTime: Long = 0L,
    val vaultPathDisplay: String = "",
    val syncSettings: SyncSettings = SyncSettings(),
    val appPreferences: AppPreferences = AppPreferences(),
    val mcpPreferences: McpPreferences = McpPreferences(),
    val mcpRuntimeState: McpRuntimeState = McpRuntimeState(),
    val isSyncing: Boolean = false,
    val lastSyncReport: SyncReport? = null,
    val graphFilter: GraphFilterState = GraphFilterState(),
    val pendingUnresolvedTitle: String? = null,
    val isQuickSwitcherOpen: Boolean = false,
    val quickSwitcherQuery: String = "",
    val quickSwitcherResults: List<SearchResultItem> = emptyList(),
    val isRightSidebarOpen: Boolean = false,
    val pendingEditorJumpOffset: Int? = null,
    val healthReport: VaultHealthReport = VaultHealthReport(),
    val trashItems: List<TrashEntry> = emptyList(),
    val templates: List<TemplateItem> = TemplateResolver.builtInTemplates,
    val pendingSharePayload: SharePayload? = null,
    val vaults: List<VaultProfile> = emptyList(),
    val activeVault: VaultProfile? = null,
    val vaultImportState: VaultImportState = VaultImportState.Idle,
    val propertyCatalog: VaultPropertyCatalog = VaultPropertyCatalog(),
    val snackbarMessage: String? = null,
    val snackbarUndoTrashEntry: TrashEntry? = null
)
