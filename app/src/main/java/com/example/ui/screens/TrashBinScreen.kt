package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.data.storage.TrashEntry
import com.example.data.storage.TrashManager
import com.example.ui.components.FLOATING_TOP_BAR_CONTENT_PADDING
import com.example.ui.components.FloatingTopBarOverlay
import com.example.ui.components.rememberFloatingBarScrollController
import com.example.ui.state.VaultUiState
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.EspressoCanvas
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError
import com.example.ui.theme.UmberMuted

@Composable
fun TrashBinScreen(
    state: VaultUiState,
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    onRestore: (TrashEntry) -> Unit,
    onDeleteForever: (TrashEntry) -> Unit,
    onEmptyTrash: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingPermanentDelete by remember { mutableStateOf<TrashEntry?>(null) }
    var showEmptyConfirm by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val barController = rememberFloatingBarScrollController(listState)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EspressoCanvas)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .nestedScroll(barController.nestedScrollConnection),
                contentPadding = PaddingValues(top = FLOATING_TOP_BAR_CONTENT_PADDING, bottom = 116.dp)
            ) {
                item(key = "trash_policy_banner") {
                    Column {
                        Text(
                            text = "Deleted notes stay here for ${TrashManager.RETENTION_DAYS} days before automatic cleanup. Trash stays private on-device and is excluded from folder sync.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TaupeSecondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EspressoSidebar.copy(alpha = 0.65f))
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                        HorizontalDivider(color = EspressoHairline)
                    }
                }

                if (state.trashItems.isEmpty()) {
                    item(key = "trash_empty_state") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 68.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(EspressoSidebar)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = UmberMuted,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = "Trash is empty",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ParchmentPrimary
                            )
                            Text(
                                text = "Notes removed from your editor or Vault Health can be restored here within ${TrashManager.RETENTION_DAYS} days.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TaupeSecondary
                            )
                        }
                    }
                } else {
                    items(state.trashItems, key = { it.id }) { entry ->
                        val daysLeft = entry.daysRemaining()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
                                .testTag("trash_item_${entry.id}")
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = entry.originalTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = PlusJakartaSansFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = ParchmentPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Text(
                                        text = "${daysLeft}d left",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = if (daysLeft <= 5) TerracottaError else UmberMuted,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(EspressoSidebar)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "${entry.folderPath.ifBlank { "Root" }} · ${entry.wordCount} words",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = UmberMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (entry.excerpt.isNotBlank()) {
                                    Text(
                                        text = entry.excerpt,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TaupeSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                            IconButton(
                                onClick = { onRestore(entry) },
                                modifier = Modifier.testTag("trash_restore_${entry.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RestoreFromTrash,
                                    contentDescription = stringResource(R.string.cd_restore_note),
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            IconButton(
                                onClick = { pendingPermanentDelete = entry },
                                modifier = Modifier.testTag("trash_delete_forever_${entry.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteForever,
                                    contentDescription = stringResource(R.string.cd_delete_forever),
                                    tint = TerracottaError,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = EspressoHairline, modifier = Modifier.padding(start = 20.dp))
                    }
                }
            }
        }

        FloatingTopBarOverlay(
            visible = barController.isVisible,
            isScrolled = barController.isScrolled,
            leading = if (showMenuButton) {
                {
                    IconButton(onClick = onOpenDrawer) {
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
                    text = stringResource(R.string.nav_trash),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ParchmentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            actions = if (state.trashItems.isNotEmpty()) {
                {
                    IconButton(
                        onClick = { showEmptyConfirm = true },
                        modifier = Modifier.testTag("trash_empty_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = stringResource(R.string.cd_empty_trash),
                            tint = TerracottaError,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else null,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    pendingPermanentDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingPermanentDelete = null },
            containerColor = EspressoElevated,
            title = { Text("Delete permanently?", color = ParchmentPrimary) },
            text = {
                Text(
                    "\"${target.originalTitle}\" will be removed forever and cannot be recovered.",
                    color = TaupeSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteForever(target)
                        pendingPermanentDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_forever_button")
                ) {
                    Text("Delete Forever", color = TerracottaError)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPermanentDelete = null }) {
                    Text("Cancel", color = TaupeSecondary)
                }
            }
        )
    }

    if (showEmptyConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyConfirm = false },
            containerColor = EspressoElevated,
            title = { Text("Empty Trash?", color = ParchmentPrimary) },
            text = {
                Text(
                    "Permanently delete all ${state.trashItems.size} note(s) in Trash? This cannot be undone.",
                    color = TaupeSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEmptyTrash()
                        showEmptyConfirm = false
                    },
                    modifier = Modifier.testTag("confirm_empty_trash_button")
                ) {
                    Text("Empty Trash", color = TerracottaError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyConfirm = false }) {
                    Text("Cancel", color = TaupeSecondary)
                }
            }
        )
    }
}
