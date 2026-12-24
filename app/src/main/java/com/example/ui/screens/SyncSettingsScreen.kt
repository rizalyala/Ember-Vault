package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.NoteLinkEntity
import com.example.data.storage.SyncMode
import com.example.ui.state.VaultUiState
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EspressoCanvas
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncSettingsScreen(
    state: VaultUiState,
    allLinks: List<NoteLinkEntity>,
    activeSnippetsCount: Int,
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    onPickSyncFolder: () -> Unit,
    onUnlinkVault: (Boolean) -> Unit,
    onSelectSyncMode: (SyncMode) -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onRunSyncNow: () -> Unit,
    onImportMarkdown: () -> Unit,
    onRebuildIndex: () -> Unit,
    onOpenVaultHealth: () -> Unit = {},
    onOpenTrash: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val syncSettings = state.syncSettings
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
        TopAppBar(
            title = {
                Text(
                    text = "Sync & Vault",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ParchmentPrimary
                )
            },
            navigationIcon = {
                if (showMenuButton) {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.cd_open_sidebar),
                            tint = ParchmentPrimary
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = EspressoCanvas)
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 116.dp)
            ) {
                // Minimal Vault Stats Strip (borderless columns with bottom divider)
                item {
                    Column {
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            StatColumn("Notes", state.notes.size.toString(), Modifier.weight(1f))
                            StatColumn("Links", allLinks.size.toString(), Modifier.weight(1f))
                            StatColumn("Tags", state.tags.size.toString(), Modifier.weight(1f))
                            StatColumn("CSS", activeSnippetsCount.toString(), Modifier.weight(1f))
                        }
                        HorizontalDivider(color = EspressoHairline)
                    }
                }

                // Connected Local Folder Sync Section
                item {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp)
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
                                        .background(if (syncSettings.isVaultLocked) SageSuccess else UmberMuted)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Single-Vault Sync",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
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
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = SageSuccess, modifier = Modifier.size(13.dp))
                                    Text("Locked", style = MaterialTheme.typography.labelSmall, color = SageSuccess)
                                }
                            }
                        }

                        Text(
                            text = if (syncSettings.isVaultLocked) {
                                "Bound to \"${syncSettings.folderName ?: "Selected Folder"}\". Sync is locked to this single vault so separate folders can never mix.\nLast sync: $lastSyncLabel · ${syncSettings.lastSyncSummary}"
                            } else {
                                "Connect one device folder (local Documents, Syncthing, or Drive). EmberVault locks sync to that single vault until you explicitly unlink it."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TaupeSecondary
                        )

                        if (!syncSettings.isVaultLocked) {
                            Button(
                                onClick = onPickSyncFolder,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmberPrimary,
                                    contentColor = OnAmber
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("pick_sync_folder_button")
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Connect Vault Folder")
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = onRunSyncNow,
                                    enabled = !state.isSyncing,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AmberPrimary,
                                        contentColor = OnAmber
                                    ),
                                    modifier = Modifier.weight(1f).testTag("sync_now_button")
                                ) {
                                    if (state.isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = OnAmber
                                        )
                                    } else {
                                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (state.isSyncing) "Syncing…" else "Sync Now")
                                }
                                OutlinedButton(
                                    onClick = { showUnlinkDialog = true },
                                    modifier = Modifier.weight(1f).testTag("disconnect_sync_folder_button")
                                ) {
                                    Icon(Icons.Filled.LinkOff, contentDescription = null, tint = TerracottaError, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Unlink Vault", color = TerracottaError)
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Smart Auto-Sync",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ParchmentPrimary
                                    )
                                    Text(
                                        text = "Sync quietly on launch and shortly after edits save.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TaupeSecondary
                                    )
                                }
                                Switch(
                                    checked = syncSettings.autoSyncEnabled,
                                    onCheckedChange = onToggleAutoSync,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = OnAmber,
                                        checkedTrackColor = AmberPrimary
                                    ),
                                    modifier = Modifier.testTag("auto_sync_switch")
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = EspressoHairline)
                }

                // Sync Mode Selection
                item {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Text(
                            text = "SYNC STRATEGY",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                letterSpacing = 1.2.sp
                            ),
                            color = UmberMuted,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        SyncMode.entries.forEach { mode ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectSyncMode(mode) }
                                    .padding(vertical = 8.dp)
                                    .testTag("sync_mode_${mode.name}")
                            ) {
                                RadioButton(
                                    selected = syncSettings.syncMode == mode,
                                    onClick = { onSelectSyncMode(mode) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = AmberPrimary,
                                        unselectedColor = UmberMuted
                                    )
                                )
                                Column(modifier = Modifier.padding(start = 4.dp)) {
                                    Text(mode.label, style = MaterialTheme.typography.titleSmall, color = ParchmentPrimary)
                                    Text(mode.description, style = MaterialTheme.typography.bodySmall, color = TaupeSecondary)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = EspressoHairline)
                }

                // Last Sync File Log
                state.lastSyncReport?.let { report ->
                    item {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EspressoSidebar.copy(alpha = 0.65f))
                                .padding(horizontal = 20.dp, vertical = 18.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = when {
                                        report.errors > 0 -> TerracottaError
                                        report.conflicts > 0 -> AmberPrimary
                                        else -> SageSuccess
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (report.conflicts > 0) "Sync Report (${report.conflicts} conflict copy)" else "Last Sync Report",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ParchmentPrimary
                                )
                            }
                            Text(
                                text = report.summaryLine(),
                                style = MaterialTheme.typography.labelSmall,
                                color = CopperSecondary
                            )
                            if (report.details.isNotEmpty()) {
                                HorizontalDivider(color = EspressoHairline, modifier = Modifier.padding(vertical = 4.dp))
                                report.details.forEach { line ->
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TaupeSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = EspressoHairline)
                    }
                }

                // Maintenance & Single File Import
                item {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Text(
                            text = "VAULT TOOLS",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                letterSpacing = 1.2.sp
                            ),
                            color = UmberMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onImportMarkdown,
                                modifier = Modifier.weight(1f).testTag("sync_import_md_button")
                            ) {
                                Icon(Icons.Filled.FileUpload, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import .md", color = ParchmentPrimary)
                            }
                            OutlinedButton(
                                onClick = onRebuildIndex,
                                modifier = Modifier.weight(1f).testTag("sync_rebuild_index_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = CopperSecondary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Re-index", color = ParchmentPrimary)
                            }
                        }
                        HorizontalDivider(color = EspressoHairline, modifier = Modifier.padding(top = 4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenVaultHealth)
                                .padding(vertical = 10.dp)
                                .testTag("sync_open_health_row")
                        ) {
                            Icon(Icons.Filled.HealthAndSafety, contentDescription = null, tint = if (state.healthReport.isSpotless) SageSuccess else AmberPrimary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Vault Health", style = MaterialTheme.typography.titleSmall, color = ParchmentPrimary)
                                Text(
                                    text = if (state.healthReport.isSpotless) "No duplicates or issues found" else "${state.healthReport.totalActionableIssues} item(s) to review",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TaupeSecondary
                                )
                            }
                            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = UmberMuted)
                        }
                        HorizontalDivider(color = EspressoHairline)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenTrash)
                                .padding(vertical = 10.dp)
                                .testTag("sync_open_trash_row")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = CopperSecondary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Trash", style = MaterialTheme.typography.titleSmall, color = ParchmentPrimary)
                                Text(
                                    text = "${state.trashItems.size} item(s) · 30-day recovery",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TaupeSecondary
                                )
                            }
                            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = UmberMuted)
                        }
                        Text(
                            text = "Private Vault: ${state.vaultPathDisplay}",
                            style = MaterialTheme.typography.labelSmall,
                            color = UmberMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showUnlinkDialog) {
        AlertDialog(
            onDismissRequest = { showUnlinkDialog = false },
            containerColor = EspressoElevated,
            title = { Text("Unlink vault folder?", color = ParchmentPrimary) },
            text = {
                Text(
                    "\"${syncSettings.folderName ?: "Current folder"}\" is currently locked for sync. Unlinking allows connecting a different folder.\n\nYou can keep your local notes or move them safely to Trash before linking a new vault.",
                    color = TaupeSecondary
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            onUnlinkVault(true)
                            showUnlinkDialog = false
                        },
                        modifier = Modifier.testTag("confirm_unlink_clear_button")
                    ) {
                        Text("Unlink & Trash Notes", color = TerracottaError)
                    }
                    TextButton(
                        onClick = {
                            onUnlinkVault(false)
                            showUnlinkDialog = false
                        },
                        modifier = Modifier.testTag("confirm_unlink_keep_button")
                    ) {
                        Text("Unlink Only", color = AmberPrimary)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnlinkDialog = false }) {
                    Text("Cancel", color = TaupeSecondary)
                }
            }
        )
    }
}

@Composable
private fun StatColumn(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(vertical = 4.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = AmberPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TaupeSecondary
        )
    }
}
