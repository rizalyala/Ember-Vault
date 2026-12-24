package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.parser.DiffLineType
import com.example.data.parser.LineDiffEngine
import com.example.data.storage.SnapshotEntry
import com.example.data.storage.SnapshotReason
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.EspressoCanvas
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionHistoryBottomSheet(
    noteTitle: String,
    currentContent: String,
    snapshots: List<SnapshotEntry>,
    onReadSnapshot: suspend (SnapshotEntry) -> String?,
    onSaveManualSnapshot: () -> Unit,
    onRestoreSnapshot: (SnapshotEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedSnapshot by remember { mutableStateOf<SnapshotEntry?>(null) }
    var selectedSnapshotText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedSnapshot) {
        val snap = selectedSnapshot
        selectedSnapshotText = if (snap == null) null else onReadSnapshot(snap)
    }

    val diffResult = remember(selectedSnapshotText, currentContent) {
        selectedSnapshotText?.let { snapText ->
            LineDiffEngine.diff(oldText = snapText, newText = currentContent)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = EspressoSidebar,
        contentColor = ParchmentPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            if (selectedSnapshot == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Version History",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = ParchmentPrimary
                        )
                        Text(
                            text = "${snapshots.size} snapshot(s) saved locally for \"$noteTitle\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = TaupeSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onSaveManualSnapshot,
                        modifier = Modifier.testTag("history_save_manual_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Snapshot", color = AmberPrimary)
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = EspressoHairline)

                if (snapshots.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = UmberMuted,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "No snapshots saved yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = ParchmentPrimary
                        )
                        Text(
                            text = "Tap Snapshot above to bookmark this version, or continue editing for automatic checkpoints.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TaupeSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                    ) {
                        items(snapshots, key = { it.id }) { entry ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedSnapshot = entry }
                                    .padding(vertical = 12.dp)
                                    .testTag("history_entry_${entry.id}")
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = formatSnapshotTime(entry.createdAt),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = PlusJakartaSansFontFamily,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = ParchmentPrimary
                                        )
                                        SnapshotReasonBadge(entry.reason)
                                    }
                                    Text(
                                        text = "${entry.wordCount} words · Tap to view diff",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TaupeSecondary
                                    )
                                }
                                Text(
                                    text = "Diff →",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AmberPrimary
                                )
                            }
                            HorizontalDivider(color = EspressoHairline)
                        }
                    }
                }
            } else {
                val snap = selectedSnapshot!!
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = { selectedSnapshot = null },
                        modifier = Modifier.testTag("history_diff_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to snapshot list",
                            tint = ParchmentPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatSnapshotTime(snap.createdAt),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = ParchmentPrimary
                        )
                        val deltaSummary = if (diffResult == null) {
                            "Loading diff…"
                        } else if (!diffResult.hasChanges) {
                            "Identical to your current draft"
                        } else {
                            "Snapshot → Current: +${diffResult.addedCount} added / -${diffResult.removedCount} removed"
                        }
                        Text(
                            text = deltaSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = TaupeSecondary
                        )
                    }
                    SnapshotReasonBadge(snap.reason)
                }

                Spacer(Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 320.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(EspressoCanvas)
                        .padding(8.dp)
                ) {
                    if (diffResult != null) {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(diffResult.lines.size) { index ->
                                val line = diffResult.lines[index]
                                val bg = when (line.type) {
                                    DiffLineType.ADDED -> SageSuccess.copy(alpha = 0.14f)
                                    DiffLineType.REMOVED -> TerracottaError.copy(alpha = 0.14f)
                                    DiffLineType.UNCHANGED -> Color.Transparent
                                }
                                val fg = when (line.type) {
                                    DiffLineType.ADDED -> SageSuccess
                                    DiffLineType.REMOVED -> TerracottaError
                                    DiffLineType.UNCHANGED -> TaupeSecondary
                                }
                                val prefix = when (line.type) {
                                    DiffLineType.ADDED -> "+ "
                                    DiffLineType.REMOVED -> "- "
                                    DiffLineType.UNCHANGED -> "  "
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(bg)
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "$prefix${line.text}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 12.sp
                                        ),
                                        color = fg
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Button(
                    onClick = {
                        onRestoreSnapshot(snap)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberPrimary,
                        contentColor = OnAmber
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_restore_button")
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Restore This Version")
                }
            }
        }
    }
}

@Composable
private fun SnapshotReasonBadge(reason: SnapshotReason) {
    val (bg, fg) = when (reason) {
        SnapshotReason.MANUAL -> AmberContainer to AmberGlow
        SnapshotReason.PRE_SYNC -> SageSuccess.copy(alpha = 0.14f) to SageSuccess
        SnapshotReason.PRE_ROLLBACK -> TerracottaError.copy(alpha = 0.14f) to TerracottaError
        SnapshotReason.PRE_COPILOT -> AmberPrimary.copy(alpha = 0.14f) to AmberPrimary
        SnapshotReason.AUTO -> EspressoCanvas to TaupeSecondary
    }
    Text(
        text = reason.label,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = fg,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    )
}

private fun formatSnapshotTime(millis: Long): String {
    if (millis <= 0L) return "Unknown time"
    return SimpleDateFormat("MMM d, HH:mm:ss", Locale.US).format(Date(millis))
}
