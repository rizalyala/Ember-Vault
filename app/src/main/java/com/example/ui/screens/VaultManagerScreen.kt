package com.example.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFolderUpload
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.storage.VaultProfile
import com.example.ui.components.FLOATING_TOP_BAR_CONTENT_PADDING
import com.example.ui.components.FloatingPillSurface
import com.example.ui.components.FloatingTopBarOverlay
import com.example.ui.components.VaultMonogramAvatar
import com.example.ui.components.VaultStorageChip
import com.example.ui.components.rememberFloatingBarScrollController
import com.example.ui.theme.EmberTheme

@Composable
fun VaultManagerScreen(
    vaults: List<VaultProfile>,
    activeVaultId: String?,
    onBack: () -> Unit,
    onSelectVault: (String) -> Unit,
    onNewVaultClick: () -> Unit,
    onImportObsidianClick: () -> Unit,
    onRenameVaultClick: (VaultProfile) -> Unit,
    onDeleteVaultClick: (VaultProfile) -> Unit,
    onSyncVaultClick: (VaultProfile) -> Unit,
    onExportVaultBackup: (VaultProfile) -> Unit = {},
    onOpenSyncSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EmberTheme.palette
    val listState = rememberLazyListState()
    val scrollController = rememberFloatingBarScrollController(listState)
    val sortedVaults = remember(vaults, activeVaultId) {
        vaults.sortedWith(
            compareByDescending<VaultProfile> { it.id == activeVaultId }
                .thenByDescending { it.lastOpenedAt }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas)
            .nestedScroll(scrollController.nestedScrollConnection)
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = FLOATING_TOP_BAR_CONTENT_PADDING,
                bottom = 112.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            if (sortedVaults.isEmpty()) {
                item(key = "empty_vaults") {
                    VaultManagerEmptyCard(
                        onNewVaultClick = onNewVaultClick,
                        onImportObsidianClick = onImportObsidianClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .padding(top = 36.dp)
                    )
                }
            } else {
                item(key = "intro_caption") {
                    Text(
                        text = stringResource(R.string.vault_manager_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .padding(horizontal = 4.dp)
                    )
                }

                items(sortedVaults, key = { it.id }) { profile ->
                    val isActive = profile.id == activeVaultId
                    VaultProfileCard(
                        profile = profile,
                        isActive = isActive,
                        onSelect = { onSelectVault(profile.id) },
                        onRename = { onRenameVaultClick(profile) },
                        onSyncNow = { onSyncVaultClick(profile) },
                        onExportBackup = { onExportVaultBackup(profile) },
                        onManageSync = onOpenSyncSettings,
                        onDelete = { onDeleteVaultClick(profile) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                    )
                }
            }
        }

        FloatingTopBarOverlay(
            visible = scrollController.isVisible,
            isScrolled = scrollController.isScrolled,
            leading = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("vault_manager_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.inkPrimary
                    )
                }
            },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.vault_manager_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.primaryContainer
                    ) {
                        Text(
                            text = "${vaults.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primaryInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            },
            actions = {
                TextButton(
                    onClick = onNewVaultClick,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("vault_manager_top_new_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.vault_action_new_short),
                        color = palette.primaryInk,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )

        // Floating bottom quick-action pill bar
        FloatingPillSurface(
            shape = RoundedCornerShape(999.dp),
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .widthIn(max = 520.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Button(
                    onClick = onNewVaultClick,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("vault_manager_new_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.vault_action_new))
                }
                OutlinedButton(
                    onClick = onImportObsidianClick,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(0.75.dp, palette.outlineStrong),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("vault_manager_import_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DriveFolderUpload,
                        contentDescription = null,
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.vault_action_import_obsidian),
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultProfileCard(
    profile: VaultProfile,
    isActive: Boolean,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onSyncNow: () -> Unit,
    onExportBackup: () -> Unit,
    onManageSync: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EmberTheme.palette
    var menuExpanded by remember { mutableStateOf(false) }
    val relativeOpened = remember(profile.lastOpenedAt) {
        DateUtils.getRelativeTimeSpanString(
            profile.lastOpenedAt,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS
        ).toString()
    }

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) palette.primaryContainer.copy(alpha = 0.42f) else palette.elevated,
        border = BorderStroke(
            width = if (isActive) 1.25.dp else 0.75.dp,
            color = if (isActive) palette.primary.copy(alpha = 0.55f) else palette.hairline
        ),
        shadowElevation = if (isActive) 2.dp else 0.dp,
        modifier = modifier.testTag("vault_card_${profile.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VaultMonogramAvatar(
                    initials = profile.initials(),
                    isActive = isActive,
                    isLinked = profile.isLinked
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isActive) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(palette.primary)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = stringResource(R.string.vault_active_cd),
                                    tint = palette.onPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VaultStorageChip(isLinked = profile.isLinked)
                        Text(
                            text = relativeOpened,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("vault_card_menu_${profile.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.vault_menu_cd),
                            tint = palette.inkSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = palette.elevated
                    ) {
                        if (!isActive) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.vault_action_switch)) },
                                leadingIcon = { Icon(Icons.Outlined.FolderOpen, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onSelect()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.vault_action_rename)) },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.vault_action_export_zip)) },
                            leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onExportBackup()
                            },
                            modifier = Modifier.testTag("vault_card_export_zip_${profile.id}")
                        )
                        if (profile.isLinked) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.vault_action_sync_now)) },
                                leadingIcon = { Icon(Icons.Outlined.Sync, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onSyncNow()
                                }
                            )
                        }
                        if (isActive) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(
                                            if (profile.isLinked) R.string.vault_action_manage_sync
                                            else R.string.vault_action_link_folder
                                        )
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (profile.isLinked) Icons.Outlined.LinkOff else Icons.Outlined.FolderOpen,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onManageSync()
                                }
                            )
                        }
                        HorizontalDivider(color = palette.hairline)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(
                                        if (profile.isLinked) R.string.vault_action_remove_from_app
                                        else R.string.vault_action_delete_vault
                                    ),
                                    color = if (profile.isLinked) palette.inkPrimary else palette.error
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = if (profile.isLinked) palette.inkSecondary else palette.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = palette.hairline.copy(alpha = 0.7f))
            Spacer(Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = palette.inkMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${profile.noteCount} note${if (profile.noteCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkSecondary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Code,
                        contentDescription = null,
                        tint = palette.inkMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "${profile.snippetCount} snippet${if (profile.snippetCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkSecondary
                    )
                }
                Spacer(Modifier.weight(1f))
                if (profile.isLinked && !profile.syncDisplayName.isNullOrBlank()) {
                    Text(
                        text = profile.syncDisplayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultManagerEmptyCard(
    onNewVaultClick: () -> Unit,
    onImportObsidianClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EmberTheme.palette
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.elevated,
        border = BorderStroke(0.75.dp, palette.hairline),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(palette.primaryContainer)
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = stringResource(R.string.vault_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.inkPrimary
            )
            Text(
                text = stringResource(R.string.vault_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onNewVaultClick,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(stringResource(R.string.vault_action_new))
                }
                OutlinedButton(
                    onClick = onImportObsidianClick,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(stringResource(R.string.vault_action_import), color = palette.inkPrimary)
                }
            }
        }
    }
}
