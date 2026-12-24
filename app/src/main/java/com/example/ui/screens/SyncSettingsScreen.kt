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
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
    onDisconnectFolder: () -> Unit,
    onSelectSyncMode: (SyncMode) -> Unit,
    onRunSyncNow: () -> Unit,
    onImportMarkdown: () -> Unit,
    onRebuildIndex: () -> Unit,
    modifier: Modifier = Modifier
) {
    val syncSettings = state.syncSettings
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (syncSettings.folderUri != null) SageSuccess else UmberMuted)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Local Folder Sync",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ParchmentPrimary
                            )
                        }

                        Text(
                            text = if (syncSettings.folderUri != null) {
                                "Connected to \"${syncSettings.folderName ?: "Selected Folder"}\"\nLast sync: $lastSyncLabel · ${syncSettings.lastSyncSummary}"
                            } else {
                                "Choose any device folder (including Syncthing, Drive, or local Documents) to sync your plain .md vault using Android's folder picker. Concurrent edits create conflict copies safely."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TaupeSecondary
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onPickSyncFolder,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (syncSettings.folderUri == null) AmberPrimary else EspressoCard,
                                    contentColor = if (syncSettings.folderUri == null) OnAmber else ParchmentPrimary
                                ),
                                modifier = Modifier.weight(1f).testTag("pick_sync_folder_button")
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (syncSettings.folderUri == null) "Pick Folder" else "Change")
                            }

                            Button(
                                onClick = onRunSyncNow,
                                enabled = syncSettings.folderUri != null && !state.isSyncing,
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
                        }

                        if (syncSettings.folderUri != null) {
                            OutlinedButton(
                                onClick = onDisconnectFolder,
                                modifier = Modifier.fillMaxWidth().testTag("disconnect_sync_folder_button")
                            ) {
                                Icon(Icons.Filled.LinkOff, contentDescription = null, tint = TerracottaError, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Disconnect Folder", color = TerracottaError)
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
