package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.storage.AppThemeMode
import com.example.data.storage.EditorTextScale
import com.example.data.storage.SyncMode
import com.example.ui.components.DockedTopBar
import com.example.ui.components.McpSettingsSection
import com.example.ui.components.UtekuBrandLogo
import com.example.ui.state.EditorMode
import com.example.ui.state.VaultUiState
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EspressoCanvas
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError
import com.example.ui.theme.UmberMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    state: VaultUiState,
    showMenuButton: Boolean,
    isRightSidebarOpen: Boolean,
    onOpenDrawer: () -> Unit,
    onToggleRightSidebar: () -> Unit,
    // Editor defaults & appearance
    onSetDefaultEditorMode: (EditorMode) -> Unit,
    onSetEditorTextScale: (EditorTextScale) -> Unit,
    onSetCompactNoteRows: (Boolean) -> Unit,
    onSetSmartListContinuation: (Boolean) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    // Sync lock
    onPickSyncFolder: () -> Unit,
    onUnlinkVault: (Boolean) -> Unit,
    onSelectSyncMode: (SyncMode) -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onRunSyncNow: () -> Unit,
    // Tucked tools & maintenance
    onOpenVaults: () -> Unit,
    onOpenVaultHealth: () -> Unit,
    onOpenTrash: () -> Unit,
    onImportMarkdown: () -> Unit,
    onExportVaultBackup: () -> Unit = {},
    onRebuildIndex: () -> Unit,
    onReplayOnboarding: () -> Unit = {},
    // Local MCP agent access
    onSetMcpServerEnabled: (Boolean) -> Unit = {},
    onSetMcpServerPort: (Int) -> Unit = {},
    onRotateMcpToken: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val prefs = state.appPreferences
    val syncSettings = state.syncSettings
    val listState = rememberLazyListState()

    var showUnlinkDialog by remember { mutableStateOf(false) }

    val lastSyncLabel = remember(syncSettings.lastSyncTime) {
        if (syncSettings.lastSyncTime <= 0L) "Never"
        else SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(syncSettings.lastSyncTime))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EspressoCanvas)
    ) {
        DockedTopBar(
            leading = if (showMenuButton) {
                {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("settings_open_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.cd_open_sidebar),
                            tint = ParchmentPrimary
                        )
                    }
                }
            } else null,
            title = {
                Text(
                    text = stringResource(R.string.nav_settings),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ParchmentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            actions = {
                IconButton(
                    onClick = onToggleRightSidebar,
                    modifier = Modifier.testTag("settings_toggle_context_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ViewSidebar,
                        contentDescription = stringResource(R.string.cd_open_context_sidebar),
                        tint = if (isRightSidebarOpen) AmberPrimary else TaupeSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 700.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. APPEARANCE
                item(key = "section_appearance") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsSectionHeader(title = "Appearance")
                        SettingsGroupCard {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(
                                    text = "Theme",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ParchmentPrimary
                                )
                                SegmentedChoiceRow(
                                    options = listOf(
                                        AppThemeMode.SYSTEM.label to Icons.Filled.BrightnessAuto,
                                        AppThemeMode.LIGHT.label to Icons.Filled.LightMode,
                                        AppThemeMode.DARK.label to Icons.Filled.DarkMode
                                    ),
                                    selectedIndex = AppThemeMode.entries.indexOf(prefs.themeMode).coerceAtLeast(0),
                                    onSelect = { idx -> onSetThemeMode(AppThemeMode.entries[idx]) },
                                    testTagPrefix = "settings_theme_mode"
                                )
                            }
                            HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsSwitchRow(
                                title = "Compact notes list",
                                subtitle = "Hide excerpts on the home screen",
                                checked = prefs.compactNoteRows,
                                onCheckedChange = onSetCompactNoteRows,
                                testTag = "settings_compact_list_switch",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                // 2. EDITOR
                item(key = "section_editor") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsSectionHeader(title = "Editor")
                        SettingsGroupCard {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(
                                    text = "Open notes in",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ParchmentPrimary
                                )
                                SegmentedChoiceRow(
                                    options = listOf("Preview" to Icons.Filled.Visibility, "Write" to Icons.Filled.Edit),
                                    selectedIndex = if (prefs.defaultEditorMode == "WRITE") 1 else 0,
                                    onSelect = { idx ->
                                        onSetDefaultEditorMode(if (idx == 1) EditorMode.WRITE else EditorMode.PREVIEW)
                                    },
                                    testTagPrefix = "settings_default_mode"
                                )
                            }
                            HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 16.dp))
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text(
                                    text = "Text size",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ParchmentPrimary
                                )
                                SegmentedChoiceRow(
                                    options = EditorTextScale.entries.map { it.label to null },
                                    selectedIndex = EditorTextScale.entries.indexOf(prefs.editorTextScale).coerceAtLeast(1),
                                    onSelect = { idx -> onSetEditorTextScale(EditorTextScale.entries[idx]) },
                                    testTagPrefix = "settings_text_scale"
                                )
                            }
                            HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsSwitchRow(
                                title = "Smart lists",
                                subtitle = "Continue bullets, numbers, and checkboxes on Enter",
                                checked = prefs.smartListContinuation,
                                onCheckedChange = onSetSmartListContinuation,
                                testTag = "settings_smart_lists_switch",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                // 3. SYNC
                item(key = "section_sync") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsSectionHeader(title = "Sync")
                        SettingsGroupCard {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(if (syncSettings.isVaultLocked) SageSuccess else UmberMuted.copy(alpha = 0.6f))
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = syncSettings.folderName ?: "On this device only",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ParchmentPrimary
                                        )
                                    }
                                    if (syncSettings.isVaultLocked) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(SageSuccess.copy(alpha = 0.14f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Icon(Icons.Filled.Lock, contentDescription = null, tint = SageSuccess, modifier = Modifier.size(12.dp))
                                            Text("Linked", style = MaterialTheme.typography.labelSmall, color = SageSuccess)
                                        }
                                    }
                                }

                                if (syncSettings.isVaultLocked) {
                                    Text(
                                        text = "Last sync: $lastSyncLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TaupeSecondary
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        Button(
                                            onClick = onRunSyncNow,
                                            enabled = !state.isSyncing,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = AmberPrimary,
                                                contentColor = OnAmber
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("settings_sync_now_button")
                                        ) {
                                            if (state.isSyncing) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = OnAmber
                                                )
                                            } else {
                                                Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(17.dp))
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (state.isSyncing) "Syncing…" else "Sync now")
                                        }
                                        OutlinedButton(
                                            onClick = { showUnlinkDialog = true },
                                            enabled = !state.isSyncing,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("settings_unlink_vault_button")
                                        ) {
                                            Icon(Icons.Filled.LinkOff, contentDescription = null, tint = TerracottaError, modifier = Modifier.size(17.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Unlink", color = TerracottaError)
                                        }
                                    }

                                    HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f))

                                    SettingsSwitchRow(
                                        title = "Auto-sync",
                                        subtitle = "Sync quietly after edits and when opening the app",
                                        checked = syncSettings.autoSyncEnabled,
                                        onCheckedChange = onToggleAutoSync,
                                        testTag = "settings_auto_sync_switch"
                                    )

                                    HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f))

                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Conflict handling",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = UmberMuted
                                        )
                                        SyncMode.entries.forEach { mode ->
                                            val selected = syncSettings.syncMode == mode
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { onSelectSyncMode(mode) }
                                                    .padding(vertical = 4.dp)
                                                    .testTag("settings_sync_mode_${mode.name}")
                                            ) {
                                                RadioButton(
                                                    selected = selected,
                                                    onClick = { onSelectSyncMode(mode) },
                                                    colors = RadioButtonDefaults.colors(
                                                        selectedColor = AmberPrimary,
                                                        unselectedColor = UmberMuted
                                                    )
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = mode.label,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = if (selected) ParchmentPrimary else TaupeSecondary
                                                    )
                                                    Text(
                                                        text = mode.description,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = UmberMuted
                                                    )
                                                }
                                                if (selected) {
                                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Connect a folder (local, Syncthing, or Drive) to keep notes backed up.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TaupeSecondary
                                    )
                                    Button(
                                        onClick = onPickSyncFolder,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AmberPrimary,
                                            contentColor = OnAmber
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("settings_connect_vault_button")
                                    ) {
                                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Connect folder")
                                    }
                                }
                            }
                        }
                    }
                }

                // 3b. AGENT ACCESS (MCP)
                item(key = "section_mcp") {
                    McpSettingsSection(
                        mcpPrefs = state.mcpPreferences,
                        runtimeState = state.mcpRuntimeState,
                        onToggleServer = onSetMcpServerEnabled,
                        onSavePort = onSetMcpServerPort,
                        onRotateToken = onRotateMcpToken,
                        onShowMessage = onShowMessage
                    )
                }

                // 4. VAULT TOOLS
                item(key = "section_vault_tools") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsSectionHeader(title = "Vault tools")
                        SettingsGroupCard {
                            SettingsNavActionRow(
                                icon = Icons.Filled.FolderOpen,
                                iconTint = SageSuccess,
                                title = stringResource(R.string.vault_manager_title),
                                subtitle = state.activeVault?.name ?: "Manage vaults & folder imports",
                                badge = state.vaults.size.takeIf { it > 1 }?.toString(),
                                testTag = "settings_nav_vaults",
                                onClick = onOpenVaults
                            )
                            HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsNavActionRow(
                                icon = Icons.Filled.HealthAndSafety,
                                iconTint = CopperSecondary,
                                title = stringResource(R.string.nav_health),
                                subtitle = if (state.healthReport.totalActionableIssues > 0) {
                                    "${state.healthReport.totalActionableIssues} items to review"
                                } else {
                                    "Everything looks healthy"
                                },
                                badge = state.healthReport.totalActionableIssues.takeIf { it > 0 }?.toString(),
                                testTag = "settings_nav_health",
                                onClick = onOpenVaultHealth
                            )
                            HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsNavActionRow(
                                icon = Icons.Filled.DeleteOutline,
                                iconTint = CopperSecondary,
                                title = stringResource(R.string.nav_trash),
                                subtitle = if (state.trashItems.isNotEmpty()) "${state.trashItems.size} deleted notes" else "Empty",
                                badge = state.trashItems.size.takeIf { it > 0 }?.toString(),
                                testTag = "settings_nav_trash",
                                onClick = onOpenTrash
                            )
                            HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsNavActionRow(
                                icon = Icons.Filled.FileUpload,
                                iconTint = TaupeSecondary,
                                title = "Import .md file",
                                subtitle = "Add Markdown notes from your device",
                                testTag = "settings_import_md",
                                onClick = onImportMarkdown
                            )
                            HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsNavActionRow(
                                icon = Icons.Filled.Archive,
                                iconTint = AmberPrimary,
                                title = stringResource(R.string.settings_export_zip_title),
                                subtitle = stringResource(R.string.settings_export_zip_subtitle),
                                testTag = "settings_export_zip_backup",
                                onClick = onExportVaultBackup
                            )
                            HorizontalDivider(color = EspressoHairline.copy(alpha = 0.4f), modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsNavActionRow(
                                icon = Icons.Filled.Refresh,
                                iconTint = TaupeSecondary,
                                title = "Rebuild index",
                                subtitle = "Refresh links and tags across ${state.notes.size} notes",
                                testTag = "settings_rebuild_index",
                                onClick = onRebuildIndex
                            )
                        }
                    }
                }

                // 5. ABOUT UTEKU
                item(key = "section_about") {
                    AboutUtekuSection(onReplayOnboarding = onReplayOnboarding)
                }

                item(key = "vault_footer_path") {
                    Text(
                        text = state.vaultPathDisplay,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = UmberMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }

    if (showUnlinkDialog) {
        AlertDialog(
            onDismissRequest = { showUnlinkDialog = false },
            containerColor = EspressoElevated,
            title = {
                Text(
                    text = "Unlink Vault Folder?",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ParchmentPrimary
                )
            },
            text = {
                Text(
                    text = "Choose whether to keep your synced notes inside Uteku or move them to Trash so you can connect a completely fresh vault folder.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TaupeSecondary
                )
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            showUnlinkDialog = false
                            onUnlinkVault(false)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = OnAmber),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Unlink & Keep Local Notes")
                    }
                    OutlinedButton(
                        onClick = {
                            showUnlinkDialog = false
                            onUnlinkVault(true)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Unlink & Move Notes to Trash", color = TerracottaError)
                    }
                    TextButton(
                        onClick = { showUnlinkDialog = false },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Cancel", color = TaupeSecondary)
                    }
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(
    title: String
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.SemiBold
        ),
        color = UmberMuted,
        modifier = Modifier.padding(horizontal = 8.dp)
    )
}

@Composable
private fun SettingsGroupCard(
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(EspressoSidebar)
    ) {
        content()
    }
}

@Composable
private fun SegmentedChoiceRow(
    options: List<Pair<String, ImageVector?>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    testTagPrefix: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(EspressoCard.copy(alpha = 0.7f))
            .padding(4.dp)
    ) {
        options.forEachIndexed { index, (label, icon) ->
            val selected = index == selectedIndex
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .height(38.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) AmberPrimary else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 8.dp)
                    .testTag("${testTagPrefix}_$index")
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) OnAmber else TaupeSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (selected) OnAmber else TaupeSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = ParchmentPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TaupeSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnAmber,
                checkedTrackColor = AmberPrimary,
                uncheckedThumbColor = TaupeSecondary,
                uncheckedTrackColor = EspressoCard
            )
        )
    }
}

@Composable
private fun SettingsNavActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    badge: String? = null,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = ParchmentPrimary)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TaupeSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (badge != null) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = AmberGlow,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(AmberContainer)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = UmberMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AboutUtekuSection(
    onReplayOnboarding: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsSectionHeader(title = stringResource(R.string.about_section_title))
        SettingsGroupCard {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .padding(16.dp)
                    .testTag("settings_about_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    UtekuBrandLogo(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.size(60.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ParchmentPrimary
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = AmberGlow,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(AmberContainer)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.app_tagline),
                            style = MaterialTheme.typography.bodySmall,
                            color = TaupeSecondary
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.app_description_full),
                    style = MaterialTheme.typography.bodySmall,
                    color = TaupeSecondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Offline .md", "Link Graph", "YAML Properties", "Folder Sync").forEach { tag ->
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentPrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(EspressoCard)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            HorizontalDivider(
                color = EspressoHairline.copy(alpha = 0.4f),
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            SettingsNavActionRow(
                icon = Icons.Filled.AutoAwesome,
                iconTint = AmberPrimary,
                title = stringResource(R.string.about_replay_onboarding),
                subtitle = stringResource(R.string.about_replay_onboarding_subtitle),
                testTag = "settings_replay_onboarding",
                onClick = onReplayOnboarding
            )
        }
    }
}
