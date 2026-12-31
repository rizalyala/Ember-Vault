package com.example

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.export.NotePdfExporter
import com.example.data.local.NoteEntity
import com.example.data.storage.VaultProfile
import com.example.data.storage.VaultStorageMode
import com.example.ui.components.BacklinksBottomSheet
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.CreateVaultDialog
import com.example.ui.components.DeleteFolderChoiceDialog
import com.example.ui.components.DeleteVaultConfirmDialog
import com.example.ui.components.MoveDestinationPickerDialog
import com.example.ui.components.MoveNoteToFolderDialog
import com.example.ui.components.NestedFloatingActionButton
import com.example.ui.components.VaultImportPreviewDialog
import com.example.ui.components.QuickCaptureSheet
import com.example.ui.components.QuickSwitcherDialog
import com.example.ui.components.RenameVaultDialog
import com.example.ui.components.RightContextSidebarContent
import com.example.ui.components.SidebarDrawerContent
import com.example.ui.components.TextPromptDialog
import com.example.ui.components.VaultSwitcherSheet
import com.example.ui.screens.GraphViewScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.NotesOverviewScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TagsBrowserScreen
import com.example.ui.screens.TrashBinScreen
import com.example.ui.screens.VaultHealthScreen
import com.example.ui.screens.VaultManagerScreen
import com.example.ui.state.WorkspaceDestination
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.EmberVaultTheme
import com.example.ui.theme.EspressoCanvas
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.viewmodel.VaultViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: VaultViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        handleShareIntent(intent)
        setContent {
            EmberVaultApp(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(incomingIntent: Intent?) {
        if (incomingIntent?.action != Intent.ACTION_SEND) return
        val type = incomingIntent.type.orEmpty()
        if (!type.startsWith("text/")) return
        val subject = incomingIntent.getStringExtra(Intent.EXTRA_SUBJECT)
            ?: incomingIntent.getStringExtra(Intent.EXTRA_TITLE)
        val text = incomingIntent.getStringExtra(Intent.EXTRA_TEXT)
        if (!text.isNullOrBlank() || !subject.isNullOrBlank()) {
            viewModel.onShareIntentReceived(subject, text)
            incomingIntent.action = Intent.ACTION_MAIN
        }
    }
}

@Composable
private fun EmberVaultApp(viewModel: VaultViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val allLinks by viewModel.allLinks.collectAsStateWithLifecycle()
    val activeOutgoing by viewModel.activeOutgoingLinks.collectAsStateWithLifecycle()
    val activeBacklinks by viewModel.activeBacklinks.collectAsStateWithLifecycle()

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showNewNoteDialog by remember { mutableStateOf(false) }
    var newNoteTargetFolder by remember { mutableStateOf<String?>(null) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newSubfolderParent by remember { mutableStateOf<String?>(null) }
    var moveFolderTarget by remember { mutableStateOf<String?>(null) }
    var batchMoveNoteIds by remember { mutableStateOf<Set<String>?>(null) }
    var batchDeleteNoteIds by remember { mutableStateOf<Set<String>?>(null) }
    var folderExpandRequest by remember { mutableStateOf<Pair<String, Long>?>(null) }
    var clearSelectionToken by remember { mutableStateOf(0L) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var renameFolderTarget by remember { mutableStateOf<String?>(null) }
    var deleteFolderTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var moveNoteTarget by remember { mutableStateOf<NoteEntity?>(null) }
    var deleteNoteTarget by remember { mutableStateOf<NoteEntity?>(null) }
    var showBacklinksSheet by remember { mutableStateOf(false) }
    var isNestedFabExpanded by remember { mutableStateOf(false) }

    // Multi-vault UI state
    var showVaultSwitcherSheet by remember { mutableStateOf(false) }
    var showCreateVaultDialog by remember { mutableStateOf(false) }
    var createVaultFolderUri by remember { mutableStateOf<Uri?>(null) }
    var createVaultFolderName by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    var renameVaultTarget by remember { mutableStateOf<VaultProfile?>(null) }
    var deleteVaultTarget by remember { mutableStateOf<VaultProfile?>(null) }
    var pendingInsertedImagePath by remember { mutableStateOf<String?>(null) }
    var pendingBackupVaultId by remember { mutableStateOf<String?>(null) }
    var isOnboardingReplayOpen by remember { mutableStateOf(false) }

    // Zero-permission SAF launchers
    val pickSyncFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.onSyncFolderPicked(uri)
        }
    }

    val pickImportVaultFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.startVaultImportScan(uri)
        }
    }

    val pickCreateVaultFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            createVaultFolderUri = uri
            createVaultFolderName = viewModel.resolveFolderDisplayName(uri)
        }
    }

    val importMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importMarkdownUri(uri)
        }
    }

    val exportMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) {
            viewModel.exportActiveNoteToUri(uri)
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = viewModel.importImageAttachment(uri)
                if (savedPath != null) {
                    pendingInsertedImagePath = savedPath
                } else {
                    viewModel.postMessage("Could not embed selected image")
                }
            }
        }
    }

    val exportVaultZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val targetId = pendingBackupVaultId
        pendingBackupVaultId = null
        if (uri != null) {
            viewModel.exportVaultBackupToUri(uri, targetId)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.requestAutoSyncOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.isInitialized, state.syncSettings.folderUri, state.syncSettings.autoSyncEnabled) {
        if (state.isInitialized && state.syncSettings.isVaultLocked && state.syncSettings.autoSyncEnabled) {
            viewModel.requestAutoSyncOnResume()
        }
    }

    LaunchedEffect(state.destination, state.isRightSidebarOpen) {
        isNestedFabExpanded = false
    }

    LaunchedEffect(state.snackbarMessage, state.snackbarUndoTrashEntry) {
        val message = state.snackbarMessage
        if (message != null) {
            val undoEntry = state.snackbarUndoTrashEntry
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = if (undoEntry != null) "Undo" else null,
                duration = if (undoEntry != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && undoEntry != null) {
                viewModel.restoreTrashEntry(undoEntry)
            }
            viewModel.consumeSnackbar()
        }
    }

    EmberVaultTheme(themeMode = state.appPreferences.themeMode) {
        if (!state.isInitialized) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(EspressoCanvas)
            )
            return@EmberVaultTheme
        }

        val showOnboarding = !state.appPreferences.hasCompletedOnboarding || isOnboardingReplayOpen

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EspressoCanvas)
        ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(EspressoCanvas)
        ) {
        val isExpandedWidth = maxWidth >= 840.dp

        // Handle system Back cleanly across nested FAB, sidebars, and sub-screens
        BackHandler(
            enabled = !showOnboarding && (
                isNestedFabExpanded ||
                    state.isRightSidebarOpen ||
                    (!isExpandedWidth && drawerState.isOpen) ||
                    state.destination != WorkspaceDestination.NOTES
                )
        ) {
            when {
                isNestedFabExpanded -> isNestedFabExpanded = false
                state.isRightSidebarOpen -> viewModel.setRightSidebarOpen(false)
                !isExpandedWidth && drawerState.isOpen -> scope.launch { drawerState.close() }
                else -> viewModel.navigateBack()
            }
        }

        val drawerContent: @Composable () -> Unit = {
            SidebarDrawerContent(
                state = state,
                onNavigate = { dest ->
                    viewModel.navigateTo(dest)
                    if (!isExpandedWidth) scope.launch { drawerState.close() }
                },
                onSelectNote = { note ->
                    viewModel.openNote(note)
                    if (!isExpandedWidth) scope.launch { drawerState.close() }
                },
                onSearchChange = { viewModel.updateSearchQuery(it) },
                onRequestNewFolder = {
                    if (!isExpandedWidth) scope.launch { drawerState.close() }
                    showNewFolderDialog = true
                },
                onRequestNewNote = {
                    if (!isExpandedWidth) scope.launch { drawerState.close() }
                    newNoteTargetFolder = null
                    showNewNoteDialog = true
                },
                onMoveNoteToFolder = { note, targetFolder ->
                    viewModel.moveNoteToFolder(note, targetFolder)
                },
                onMoveFolderToParent = { sourceFolder, targetParent ->
                    viewModel.moveFolder(sourceFolder, targetParent)
                },
                onRequestNewNoteInFolder = { folder ->
                    if (!isExpandedWidth) scope.launch { drawerState.close() }
                    newNoteTargetFolder = folder
                    showNewNoteDialog = true
                },
                onRequestNewSubfolder = { parentFolder ->
                    if (!isExpandedWidth) scope.launch { drawerState.close() }
                    newSubfolderParent = parentFolder
                },
                onRequestMoveFolderDialog = { folder ->
                    if (!isExpandedWidth) scope.launch { drawerState.close() }
                    moveFolderTarget = folder
                },
                onRequestRenameFolder = { folder ->
                    if (!isExpandedWidth) scope.launch { drawerState.close() }
                    renameFolderTarget = folder
                },
                onRequestDeleteFolder = { folder, noteCount ->
                    if (!isExpandedWidth) scope.launch { drawerState.close() }
                    deleteFolderTarget = folder to noteCount
                },
                onRequestMoveNoteDialog = { note ->
                    if (!isExpandedWidth) scope.launch { drawerState.close() }
                    moveNoteTarget = note
                },
                onDuplicateNote = { note ->
                    viewModel.duplicateNote(note)
                },
                onRequestDeleteNote = { note ->
                    if (!isExpandedWidth) scope.launch { drawerState.close() }
                    deleteNoteTarget = note
                },
                onRequestBatchMoveNotes = { noteIds ->
                    if (!isExpandedWidth) scope.launch { drawerState.close() }
                    batchMoveNoteIds = noteIds
                },
                onRequestBatchDeleteNotes = { noteIds ->
                    if (!isExpandedWidth) scope.launch { drawerState.close() }
                    batchDeleteNoteIds = noteIds
                },
                onOpenVaultSwitcher = {
                    if (!isExpandedWidth) scope.launch { drawerState.close() }
                    showVaultSwitcherSheet = true
                },
                folderExpandRequest = folderExpandRequest,
                clearSelectionToken = clearSelectionToken
            )
        }

        val rightSidebarPanel: @Composable () -> Unit = {
            RightContextSidebarContent(
                state = state,
                allLinks = allLinks,
                outgoingLinks = activeOutgoing,
                backlinks = activeBacklinks,
                unlinkedMentions = state.unlinkedMentions,
                onClose = { viewModel.setRightSidebarOpen(false) },
                onJumpToHeading = { heading ->
                    viewModel.jumpToNoteHeading(heading.charOffset)
                    if (!isExpandedWidth) viewModel.setRightSidebarOpen(false)
                },
                onOpenNote = { note ->
                    viewModel.openNote(note)
                    if (!isExpandedWidth) viewModel.setRightSidebarOpen(false)
                },
                onOpenNoteId = { noteId ->
                    viewModel.openNoteById(noteId)
                    if (!isExpandedWidth) viewModel.setRightSidebarOpen(false)
                },
                onOpenOrCreateTitle = { title ->
                    viewModel.openOrPromptWikiLink(title)
                    if (!isExpandedWidth) viewModel.setRightSidebarOpen(false)
                },
                onConvertUnlinked = { sourceId -> viewModel.convertUnlinkedMention(sourceId) },
                onSelectTag = { tag ->
                    viewModel.setTagFilter(tag, navigateToNotes = true)
                    if (!isExpandedWidth) viewModel.setRightSidebarOpen(false)
                }
            )
        }

        val workspaceContent: @Composable () -> Unit = {
            val showNestedFab = state.destination != WorkspaceDestination.EDITOR &&
                state.destination != WorkspaceDestination.VAULTS

            Scaffold(
                containerColor = EspressoCanvas,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (showNestedFab) 84.dp else 12.dp)
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = ParchmentPrimary,
                            contentColor = OnAmber,
                            actionColor = AmberPrimary
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        val showMenu = !isExpandedWidth
                        val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
                        val toggleRightSidebar: () -> Unit = { viewModel.toggleRightSidebar() }

                        when (state.destination) {
                            WorkspaceDestination.NOTES -> {
                                NotesOverviewScreen(
                                    state = state,
                                    allLinks = allLinks,
                                    showMenuButton = showMenu,
                                    isRightSidebarOpen = state.isRightSidebarOpen,
                                    onOpenDrawer = openDrawer,
                                    onToggleRightSidebar = toggleRightSidebar,
                                    onSelectNote = { viewModel.openNote(it) },
                                    onTogglePin = { viewModel.togglePinNote(it) },
                                    onSearchChange = { viewModel.updateSearchQuery(it) },
                                    onNavigate = { viewModel.navigateTo(it) },
                                    onOpenDailyNote = { viewModel.openDailyNote() },
                                    onClearTagFilter = {
                                        viewModel.setTagFilter(null)
                                        viewModel.updateSearchQuery("")
                                    },
                                    onSelectTagFilter = { viewModel.setTagFilter(it) },
                                    onSelectFolderFilter = { viewModel.setFolderFilter(it) },
                                    onCreateFirstNote = { showNewNoteDialog = true },
                                    onImportMarkdown = {
                                        importMarkdownLauncher.launch(arrayOf("text/markdown", "text/plain", "*/*"))
                                    },
                                    onSortOrderChange = { order -> viewModel.setNoteSortOrder(order) },
                                    onViewModeChange = { mode -> viewModel.setNoteViewMode(mode) }
                                )
                            }

                            WorkspaceDestination.EDITOR -> {
                                NoteEditorScreen(
                                    state = state,
                                    outgoingLinks = activeOutgoing,
                                    backlinks = activeBacklinks,
                                    isWideScreen = isExpandedWidth,
                                    isRightSidebarOpen = state.isRightSidebarOpen,
                                    onBack = { viewModel.navigateBack() },
                                    onToggleRightSidebar = toggleRightSidebar,
                                    onConsumeJumpOffset = { viewModel.consumeEditorJumpOffset() },
                                    onModeChange = { viewModel.setEditorMode(it) },
                                    onContentChange = { viewModel.onEditorContentChanged(it) },
                                    onWikiLinkClick = { viewModel.openOrPromptWikiLink(it) },
                                    onTagClick = { tag -> viewModel.setTagFilter(tag, navigateToNotes = true) },
                                    onCheckboxToggle = { idx -> viewModel.toggleTaskCheckbox(idx) },
                                    onOpenBacklinks = {
                                        viewModel.loadUnlinkedMentions()
                                        showBacklinksSheet = true
                                    },
                                    onRequestRename = { showRenameDialog = true },
                                    onTogglePin = { viewModel.togglePinActiveNote() },
                                    onOpenLocalGraph = {
                                        viewModel.updateGraphFilter { it.copy(localOnly = true) }
                                        viewModel.navigateTo(WorkspaceDestination.GRAPH)
                                    },
                                    onExportMarkdown = {
                                        val name = "${state.activeNote?.title ?: "note"}.md"
                                        exportMarkdownLauncher.launch(name)
                                    },
                                    onRequestDelete = { showDeleteDialog = true },
                                    onOpenQuickSwitcher = { viewModel.openQuickSwitcher() },
                                    onReadSnapshot = { entry -> viewModel.readSnapshotContent(entry.noteId, entry) },
                                    onSaveManualSnapshot = { viewModel.saveManualSnapshot() },
                                    onRestoreSnapshot = { entry -> viewModel.restoreSnapshot(entry) },
                                    onPickImage = {
                                        pickImageLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    pendingInsertedImagePath = pendingInsertedImagePath,
                                    onConsumeInsertedImagePath = { pendingInsertedImagePath = null },
                                    onExportPdf = { title, markdown ->
                                        NotePdfExporter.printNoteAsPdf(
                                            context = context,
                                            title = title,
                                            markdown = markdown,
                                            resolveAttachmentFile = { ref -> viewModel.resolveAttachmentFile(ref) }
                                        )
                                    },
                                    resolveAttachmentFile = { ref -> viewModel.resolveAttachmentFile(ref) }
                                )
                            }

                            WorkspaceDestination.GRAPH -> {
                                GraphViewScreen(
                                    state = state,
                                    allLinks = allLinks,
                                    showMenuButton = showMenu,
                                    isRightSidebarOpen = state.isRightSidebarOpen,
                                    onOpenDrawer = openDrawer,
                                    onToggleRightSidebar = toggleRightSidebar,
                                    onOpenNote = { viewModel.openNote(it) },
                                    onCreateUnresolvedNote = { title -> viewModel.createNote(title) },
                                    onUpdateFilter = { viewModel.updateGraphFilter(it) },
                                    onOpenQuickSwitcher = { viewModel.openQuickSwitcher() }
                                )
                            }

                            WorkspaceDestination.TAGS -> {
                                TagsBrowserScreen(
                                    state = state,
                                    showMenuButton = showMenu,
                                    isRightSidebarOpen = state.isRightSidebarOpen,
                                    onOpenDrawer = openDrawer,
                                    onToggleRightSidebar = toggleRightSidebar,
                                    onSelectTag = { tag -> viewModel.setTagFilter(tag, navigateToNotes = true) },
                                    onOpenQuickSwitcher = { viewModel.openQuickSwitcher() }
                                )
                            }

                            WorkspaceDestination.HEALTH -> {
                                VaultHealthScreen(
                                    state = state,
                                    showMenuButton = showMenu,
                                    onOpenDrawer = openDrawer,
                                    onRefresh = { viewModel.refreshVaultHealth() },
                                    onOpenNote = { viewModel.openNote(it) },
                                    onMoveNoteToTrash = { viewModel.deleteNote(it) },
                                    onCleanDuplicateGroup = { keepId, notes -> viewModel.cleanDuplicateGroup(keepId, notes) },
                                    onCleanAllDuplicates = { viewModel.cleanAllDuplicates() },
                                    onCleanAllConflicts = { viewModel.cleanAllConflictCopies() },
                                    onCleanAllEmptyStubs = { viewModel.cleanAllEmptyStubs() },
                                    onCreateFromBrokenLink = { title -> viewModel.createNoteFromBrokenLink(title) },
                                    onOpenTrash = { viewModel.navigateTo(WorkspaceDestination.TRASH) }
                                )
                            }

                            WorkspaceDestination.TRASH -> {
                                TrashBinScreen(
                                    state = state,
                                    showMenuButton = showMenu,
                                    onOpenDrawer = openDrawer,
                                    onRestore = { viewModel.restoreTrashEntry(it) },
                                    onDeleteForever = { viewModel.deleteTrashForever(it) },
                                    onEmptyTrash = { viewModel.emptyTrash() }
                                )
                            }

                            WorkspaceDestination.VAULTS -> {
                                VaultManagerScreen(
                                    vaults = state.vaults,
                                    activeVaultId = state.activeVault?.id,
                                    onBack = { viewModel.navigateBack() },
                                    onSelectVault = { vaultId -> viewModel.switchVault(vaultId) },
                                    onNewVaultClick = {
                                        createVaultFolderUri = null
                                        createVaultFolderName = null
                                        showCreateVaultDialog = true
                                    },
                                    onImportVaultClick = {
                                        pickImportVaultFolderLauncher.launch(null)
                                    },
                                    onRenameVaultClick = { profile -> renameVaultTarget = profile },
                                    onDeleteVaultClick = { profile -> deleteVaultTarget = profile },
                                    onSyncVaultClick = { profile ->
                                        if (profile.id == state.activeVault?.id) {
                                            viewModel.runFolderSync()
                                        } else {
                                            viewModel.switchVault(profile.id)
                                        }
                                    },
                                    onExportVaultBackup = { profile ->
                                        pendingBackupVaultId = profile.id
                                        exportVaultZipLauncher.launch(viewModel.suggestBackupFileName(profile))
                                    },
                                    onOpenSyncSettings = { viewModel.navigateTo(WorkspaceDestination.SETTINGS) }
                                )
                            }

                            WorkspaceDestination.SETTINGS,
                            WorkspaceDestination.SYNC -> {
                                SettingsScreen(
                                    state = state,
                                    showMenuButton = showMenu,
                                    isRightSidebarOpen = state.isRightSidebarOpen,
                                    onOpenDrawer = openDrawer,
                                    onToggleRightSidebar = toggleRightSidebar,
                                    onSetDefaultEditorMode = { viewModel.setDefaultEditorMode(it) },
                                    onSetEditorTextScale = { viewModel.setEditorTextScale(it) },
                                    onSetCompactNoteRows = { viewModel.setCompactNoteRows(it) },
                                    onSetSmartListContinuation = { viewModel.setSmartListContinuation(it) },
                                    onSetThemeMode = { viewModel.setThemeMode(it) },
                                    onPickSyncFolder = { pickSyncFolderLauncher.launch(null) },
                                    onUnlinkVault = { clearNotes -> viewModel.unlinkVault(clearNotes) },
                                    onSelectSyncMode = { viewModel.setSyncMode(it) },
                                    onToggleAutoSync = { viewModel.setAutoSyncEnabled(it) },
                                    onRunSyncNow = { viewModel.runFolderSync() },
                                    onOpenVaults = { viewModel.navigateTo(WorkspaceDestination.VAULTS) },
                                    onOpenVaultHealth = { viewModel.navigateTo(WorkspaceDestination.HEALTH) },
                                    onOpenTrash = { viewModel.navigateTo(WorkspaceDestination.TRASH) },
                                    onImportMarkdown = {
                                        importMarkdownLauncher.launch(arrayOf("text/markdown", "text/plain", "*/*"))
                                    },
                                    onExportVaultBackup = {
                                        pendingBackupVaultId = state.activeVault?.id
                                        exportVaultZipLauncher.launch(viewModel.suggestBackupFileName(state.activeVault))
                                    },
                                    onRebuildIndex = { viewModel.rebuildVaultIndex() },
                                    onReplayOnboarding = { isOnboardingReplayOpen = true },
                                    onSetMcpServerEnabled = { viewModel.setMcpServerEnabled(it) },
                                    onSetMcpServerPort = { viewModel.setMcpServerPort(it) },
                                    onRotateMcpToken = { viewModel.rotateMcpApiToken() },
                                    onShowMessage = { viewModel.postMessage(it) }
                                )
                            }
                        }

                        // Expandable Nested Floating Button for one-thumb control
                        if (showNestedFab) {
                            NestedFloatingActionButton(
                                expanded = isNestedFabExpanded,
                                onExpandedChange = { isNestedFabExpanded = it },
                                onNewNote = { showNewNoteDialog = true },
                                onDailyNote = { viewModel.openDailyNote() },
                                onSearch = { viewModel.openQuickSwitcher() }
                            )
                        }

                        // Phone / medium slide-over Right Context Sidebar
                        if (!isExpandedWidth) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = state.isRightSidebarOpen,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                val scrimSource = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(EspressoCanvas.copy(alpha = 0.65f))
                                        .clickable(
                                            interactionSource = scrimSource,
                                            indication = null,
                                            onClick = { viewModel.setRightSidebarOpen(false) }
                                        )
                                )
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = state.isRightSidebarOpen,
                                enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                                exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
                                modifier = Modifier.align(Alignment.CenterEnd)
                            ) {
                                rightSidebarPanel()
                            }
                        }
                    }

                    // Tablet / wide-screen docked Right Context Sidebar
                    if (isExpandedWidth) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = state.isRightSidebarOpen,
                            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
                        ) {
                            rightSidebarPanel()
                        }
                    }
                }
            }
        }

        if (isExpandedWidth) {
            PermanentNavigationDrawer(
                drawerContent = drawerContent,
                content = workspaceContent
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = state.destination != WorkspaceDestination.GRAPH && !state.isRightSidebarOpen,
                drawerContent = drawerContent,
                content = workspaceContent
            )
        }
    }

    // Backlinks Bottom Sheet
    if (showBacklinksSheet && state.activeNote != null) {
        BacklinksBottomSheet(
            noteTitle = state.activeNote!!.title,
            outgoingLinks = activeOutgoing,
            backlinks = activeBacklinks,
            unlinkedMentions = state.unlinkedMentions,
            onOpenNoteId = { viewModel.openNoteById(it) },
            onOpenOrCreateTitle = { viewModel.openOrPromptWikiLink(it) },
            onConvertUnlinked = { srcId -> viewModel.convertUnlinkedMention(srcId) },
            onDismiss = { showBacklinksSheet = false }
        )
    }

    // New Note Dialog (supports optional local Template)
    if (showNewNoteDialog) {
        TextPromptDialog(
            title = "New Markdown Note",
            label = "Note Title",
            secondaryLabel = "Folder (optional)",
            secondaryInitialValue = newNoteTargetFolder ?: state.activeFolderFilter.orEmpty(),
            confirmText = "Create",
            supportingNote = "Saved directly as a plain .md file inside your local vault.",
            templates = state.templates,
            onConfirmWithTemplate = { title, folder, template ->
                showNewNoteDialog = false
                newNoteTargetFolder = null
                viewModel.createNote(title = title, folderPath = folder, template = template)
            },
            onConfirm = { title, folder ->
                showNewNoteDialog = false
                newNoteTargetFolder = null
                viewModel.createNote(title, folder)
            },
            onDismiss = {
                showNewNoteDialog = false
                newNoteTargetFolder = null
            }
        )
    }

    // New Folder Dialog
    if (showNewFolderDialog) {
        TextPromptDialog(
            title = "New Folder",
            label = "Folder Name or Path",
            confirmText = "Create Folder",
            supportingNote = "Use slashes for nested folders (e.g. Projects/2026).",
            onConfirm = { path, _ ->
                showNewFolderDialog = false
                viewModel.createFolder(path)
                folderExpandRequest = path to System.currentTimeMillis()
            },
            onDismiss = { showNewFolderDialog = false }
        )
    }

    // New Subfolder Dialog (scoped inside chosen parent)
    newSubfolderParent?.let { parentPath ->
        TextPromptDialog(
            title = "New Subfolder",
            label = "Subfolder Name",
            confirmText = "Create",
            supportingNote = "Created inside \"$parentPath\".",
            onConfirm = { childName, _ ->
                newSubfolderParent = null
                viewModel.createSubfolder(parentPath, childName)
                folderExpandRequest = parentPath to System.currentTimeMillis()
            },
            onDismiss = { newSubfolderParent = null }
        )
    }

    // Move Folder Dialog (hierarchical picker with cycle protection)
    moveFolderTarget?.let { folderPath ->
        val currentParent = com.example.data.storage.FolderTreeEngine.parentPath(folderPath)
        val folderName = com.example.data.storage.FolderTreeEngine.leafName(folderPath)
        MoveDestinationPickerDialog(
            title = "Move folder",
            subtitle = "Choose a destination for \"$folderName\"",
            currentFolderPath = currentParent,
            folders = state.folders,
            blockedSubtreePath = folderPath,
            onSelectFolder = { destinationParent ->
                moveFolderTarget = null
                viewModel.moveFolder(folderPath, destinationParent)
                if (destinationParent.isNotEmpty()) {
                    folderExpandRequest = destinationParent to System.currentTimeMillis()
                }
            },
            onDismiss = { moveFolderTarget = null }
        )
    }

    // Batch Move Notes Dialog
    batchMoveNoteIds?.let { ids ->
        val count = ids.size
        MoveDestinationPickerDialog(
            title = "Move $count note${if (count == 1) "" else "s"}",
            subtitle = "Choose a destination folder for the selected notes.",
            currentFolderPath = "__none__",
            folders = state.folders,
            blockedSubtreePath = null,
            onSelectFolder = { destination ->
                batchMoveNoteIds = null
                clearSelectionToken = System.currentTimeMillis()
                viewModel.batchMoveNotes(ids, destination)
                if (destination.isNotEmpty()) {
                    folderExpandRequest = destination to System.currentTimeMillis()
                }
            },
            onDismiss = { batchMoveNoteIds = null }
        )
    }

    // Batch Delete Notes Confirmation Dialog
    batchDeleteNoteIds?.let { ids ->
        val count = ids.size
        ConfirmActionDialog(
            title = "Move $count note${if (count == 1) "" else "s"} to Trash?",
            message = "You can restore trashed notes for 30 days before automatic cleanup.",
            confirmText = "Move to Trash",
            isDestructive = true,
            onConfirm = {
                batchDeleteNoteIds = null
                clearSelectionToken = System.currentTimeMillis()
                viewModel.batchDeleteNotes(ids)
            },
            onDismiss = { batchDeleteNoteIds = null }
        )
    }

    // Rename Note Dialog (auto-updates inbound [[wikilinks]])
    if (showRenameDialog && state.activeNote != null) {
        TextPromptDialog(
            title = "Rename Note",
            label = "New Title",
            initialValue = state.activeNote!!.title,
            confirmText = "Rename",
            supportingNote = "All inbound [[wikilinks]] referencing this note across your vault will update automatically.",
            onConfirm = { newTitle, _ ->
                showRenameDialog = false
                viewModel.renameActiveNote(newTitle)
            },
            onDismiss = { showRenameDialog = false }
        )
    }

    // Move Note to Trash Dialog
    if (showDeleteDialog && state.activeNote != null) {
        ConfirmActionDialog(
            title = "Move to Trash?",
            message = "Move \"${state.activeNote!!.relativePath}\" to Trash? You can restore it for 30 days before automatic cleanup.",
            confirmText = "Move to Trash",
            isDestructive = true,
            onConfirm = {
                showDeleteDialog = false
                viewModel.deleteActiveNote()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    // Rename Folder Dialog (from sidebar hold menu)
    renameFolderTarget?.let { folderPath ->
        TextPromptDialog(
            title = "Rename Folder",
            label = "Folder Name",
            initialValue = folderPath.substringAfterLast('/'),
            confirmText = "Rename",
            supportingNote = "Notes inside this folder (and its subfolders) will update automatically.",
            onConfirm = { newName, _ ->
                renameFolderTarget = null
                viewModel.renameFolder(folderPath, newName)
            },
            onDismiss = { renameFolderTarget = null }
        )
    }

    // Delete Folder Dialog (from sidebar hold menu)
    deleteFolderTarget?.let { (folderPath, noteCount) ->
        if (noteCount <= 0) {
            ConfirmActionDialog(
                title = "Delete folder?",
                message = "Delete the empty folder \"$folderPath\"?",
                confirmText = "Delete Folder",
                isDestructive = true,
                onConfirm = {
                    deleteFolderTarget = null
                    viewModel.deleteFolder(folderPath, moveNotesToTrash = false)
                },
                onDismiss = { deleteFolderTarget = null }
            )
        } else {
            DeleteFolderChoiceDialog(
                folderPath = folderPath,
                noteCount = noteCount,
                onMoveNotesToTrash = {
                    deleteFolderTarget = null
                    viewModel.deleteFolder(folderPath, moveNotesToTrash = true)
                },
                onKeepNotesInRoot = {
                    deleteFolderTarget = null
                    viewModel.deleteFolder(folderPath, moveNotesToTrash = false)
                },
                onDismiss = { deleteFolderTarget = null }
            )
        }
    }

    // Move Note to Folder Dialog (from sidebar hold menu)
    moveNoteTarget?.let { targetNote ->
        MoveNoteToFolderDialog(
            noteTitle = targetNote.title,
            currentFolderPath = targetNote.folderPath,
            folders = state.folders,
            onSelectFolder = { destination ->
                moveNoteTarget = null
                viewModel.moveNoteToFolder(targetNote, destination)
            },
            onDismiss = { moveNoteTarget = null }
        )
    }

    // Delete Note Dialog (from sidebar hold menu)
    deleteNoteTarget?.let { targetNote ->
        ConfirmActionDialog(
            title = "Move to Trash?",
            message = "Move \"${targetNote.relativePath}\" to Trash? You can restore it for 30 days before automatic cleanup.",
            confirmText = "Move to Trash",
            isDestructive = true,
            onConfirm = {
                deleteNoteTarget = null
                viewModel.deleteNote(targetNote)
            },
            onDismiss = { deleteNoteTarget = null }
        )
    }

    // Unresolved [[wikilink]] prompt
    state.pendingUnresolvedTitle?.let { missingTitle ->
        ConfirmActionDialog(
            title = "Create \"$missingTitle\"?",
            message = "This [[wikilink]] does not exist yet in your vault. Create it now and connect both notes?",
            confirmText = "Create Note",
            onConfirm = {
                viewModel.dismissUnresolvedPrompt()
                viewModel.createNote(missingTitle)
            },
            onDismiss = { viewModel.dismissUnresolvedPrompt() }
        )
    }

    // Floating Quick Switcher & Full-Text Search
    if (state.isQuickSwitcherOpen) {
        QuickSwitcherDialog(
            query = state.quickSwitcherQuery,
            recentNotes = state.notes,
            searchResults = state.quickSwitcherResults,
            onQueryChange = { viewModel.onQuickSwitcherQueryChange(it) },
            onSelectNote = { note -> viewModel.openNote(note) },
            onCreateNoteWithTitle = { title -> viewModel.createNote(title) },
            onOpenGraph = { viewModel.navigateTo(WorkspaceDestination.GRAPH) },
            onOpenDailyNote = { viewModel.openDailyNote() },
            onOpenSync = { viewModel.navigateTo(WorkspaceDestination.SETTINGS) },
            onDismiss = { viewModel.closeQuickSwitcher() }
        )
    }

    // Android Share Sheet Quick Capture Modal
    state.pendingSharePayload?.let { payload ->
        QuickCaptureSheet(
            payload = payload,
            templates = state.templates,
            onSave = { title, bodyText, destination, template, tags, openAfterSave ->
                viewModel.saveShareCapture(
                    title = title,
                    bodyText = bodyText,
                    destination = destination,
                    template = template,
                    tags = tags,
                    openAfterSave = openAfterSave
                )
            },
            onDismiss = { viewModel.dismissShareCapture() }
        )
    }

    // Vault Switcher Sheet
    if (showVaultSwitcherSheet) {
        VaultSwitcherSheet(
            vaults = state.vaults,
            activeVaultId = state.activeVault?.id,
            onSelectVault = { vaultId -> viewModel.switchVault(vaultId) },
            onNewVaultClick = {
                createVaultFolderUri = null
                createVaultFolderName = null
                showCreateVaultDialog = true
            },
            onImportVaultClick = {
                pickImportVaultFolderLauncher.launch(null)
            },
            onManageVaultsClick = {
                viewModel.navigateTo(WorkspaceDestination.VAULTS)
            },
            onDismiss = { showVaultSwitcherSheet = false }
        )
    }

    // Create New Vault Dialog
    if (showCreateVaultDialog) {
        CreateVaultDialog(
            selectedFolderUri = createVaultFolderUri,
            selectedFolderName = createVaultFolderName,
            onPickFolder = { pickCreateVaultFolderLauncher.launch(null) },
            onCreate = { name, mode, seedStarterNotes, folderUri ->
                showCreateVaultDialog = false
                createVaultFolderUri = null
                createVaultFolderName = null
                viewModel.createVault(
                    name = name,
                    storageMode = mode,
                    seedStarterNotes = seedStarterNotes,
                    linkedTreeUri = if (mode == com.example.data.storage.VaultStorageMode.LINKED_FOLDER) folderUri else null
                )
            },
            onDismiss = {
                showCreateVaultDialog = false
                createVaultFolderUri = null
                createVaultFolderName = null
            }
        )
    }

    // Vault Import Preview / Progress Dialog
    VaultImportPreviewDialog(
        state = state.vaultImportState,
        onConfirmImport = { name, linkAndSync ->
            viewModel.confirmVaultImport(name, linkAndSync)
        },
        onOpenExistingVault = { existingId ->
            viewModel.switchVault(existingId)
        },
        onDismiss = { viewModel.dismissVaultImport() }
    )

    // Rename Vault Dialog
    renameVaultTarget?.let { profile ->
        RenameVaultDialog(
            profile = profile,
            onRename = { newName ->
                renameVaultTarget = null
                viewModel.renameVault(profile.id, newName)
            },
            onDismiss = { renameVaultTarget = null }
        )
    }

    // Remove / Delete Vault Confirmation Dialog
    deleteVaultTarget?.let { profile ->
        DeleteVaultConfirmDialog(
            profile = profile,
            onConfirm = {
                deleteVaultTarget = null
                viewModel.removeOrDeleteVault(profile.id)
            },
            onDismiss = { deleteVaultTarget = null }
        )
    }

    AnimatedVisibility(
        visible = showOnboarding,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        OnboardingScreen(
            currentThemeMode = state.appPreferences.themeMode,
            activeVaultName = state.activeVault?.name ?: "My Vault",
            activeVaultNoteCount = state.notes.size,
            isReplayMode = isOnboardingReplayOpen && state.appPreferences.hasCompletedOnboarding,
            onSelectThemeMode = { mode -> viewModel.setThemeMode(mode) },
            onCompleteWithCurrentVault = {
                isOnboardingReplayOpen = false
                viewModel.setOnboardingCompleted(true)
            },
            onCompleteWithNewVault = { name, includeStarterNotes ->
                isOnboardingReplayOpen = false
                viewModel.setOnboardingCompleted(true)
                viewModel.createVault(
                    name = name,
                    storageMode = VaultStorageMode.PRIVATE,
                    seedStarterNotes = includeStarterNotes,
                    linkedTreeUri = null
                )
            },
            onCompleteAndImportVault = {
                isOnboardingReplayOpen = false
                viewModel.setOnboardingCompleted(true)
                pickImportVaultFolderLauncher.launch(null)
            },
            onSkipOrDismiss = {
                isOnboardingReplayOpen = false
                if (!state.appPreferences.hasCompletedOnboarding) {
                    viewModel.setOnboardingCompleted(true)
                }
            }
        )
    }
    }
    }
}
