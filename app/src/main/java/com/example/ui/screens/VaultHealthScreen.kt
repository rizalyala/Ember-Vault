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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.NoteEntity
import com.example.data.parser.DuplicateGroup
import com.example.ui.components.FLOATING_TOP_BAR_CONTENT_PADDING
import com.example.ui.components.FloatingTopBarOverlay
import com.example.ui.components.rememberFloatingBarScrollController
import com.example.ui.state.VaultUiState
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

@Composable
fun VaultHealthScreen(
    state: VaultUiState,
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    onRefresh: () -> Unit,
    onOpenNote: (NoteEntity) -> Unit,
    onMoveNoteToTrash: (NoteEntity) -> Unit,
    onCleanDuplicateGroup: (String, List<NoteEntity>) -> Unit,
    onCleanAllDuplicates: () -> Unit,
    onCleanAllConflicts: () -> Unit,
    onCleanAllEmptyStubs: () -> Unit,
    onCreateFromBrokenLink: (String) -> Unit,
    onOpenTrash: () -> Unit,
    modifier: Modifier = Modifier
) {
    val report = state.healthReport
    val selectedKeepByHash = remember { mutableStateMapOf<String, String>() }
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
                // Summary Strip
                item(key = "health_summary") {
                    Column {
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            HealthMetric("Duplicates", report.extraDuplicateCount, Modifier.weight(1f))
                            HealthMetric("Conflicts", report.conflictCopies.size, Modifier.weight(1f))
                            HealthMetric("Empty", report.emptyStubs.size, Modifier.weight(1f))
                            HealthMetric("Orphans", report.orphanNotes.size, Modifier.weight(1f))
                            HealthMetric("Broken", report.brokenLinks.size, Modifier.weight(1f))
                        }
                        if (state.trashItems.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(EspressoSidebar.copy(alpha = 0.7f))
                                    .clickable(onClick = onOpenTrash)
                                    .padding(horizontal = 20.dp, vertical = 10.dp)
                                    .testTag("health_open_trash_banner")
                            ) {
                                Text(
                                    text = "${state.trashItems.size} item(s) safely in Trash (auto-purged after 30 days)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TaupeSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "View Trash",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AmberPrimary
                                )
                            }
                        }
                        HorizontalDivider(color = EspressoHairline)
                    }
                }

                // Spotless Empty State
                if (report.isSpotless) {
                    item(key = "health_spotless") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 64.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(SageSuccess.copy(alpha = 0.14f))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = SageSuccess,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                text = "Your vault is spotless",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ParchmentPrimary
                            )
                            Text(
                                text = "No duplicate notes, conflict copies, empty stubs, orphans, or broken links detected.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TaupeSecondary
                            )
                        }
                    }
                }

                // 1. Exact Duplicates
                if (report.duplicateGroups.isNotEmpty()) {
                    item(key = "sec_duplicates") {
                        HealthSectionHeader(
                            title = "DUPLICATE NOTES (${report.extraDuplicateCount} EXTRA)",
                            icon = Icons.Outlined.ContentCopy,
                            accent = AmberPrimary,
                            actionLabel = "Move All Extra",
                            onAction = onCleanAllDuplicates,
                            actionTestTag = "health_clean_all_duplicates"
                        )
                    }
                    items(report.duplicateGroups, key = { "dup_${it.hash}" }) { group ->
                        DuplicateGroupBlock(
                            group = group,
                            selectedKeepId = selectedKeepByHash[group.hash] ?: group.recommendedKeepId,
                            onSelectKeep = { selectedKeepByHash[group.hash] = it },
                            onOpenNote = onOpenNote,
                            onMoveExtraToTrash = {
                                val keep = selectedKeepByHash[group.hash] ?: group.recommendedKeepId
                                onCleanDuplicateGroup(keep, group.notes)
                            }
                        )
                        HorizontalDivider(color = EspressoHairline)
                    }
                }

                // 2. Conflict Copies
                if (report.conflictCopies.isNotEmpty()) {
                    item(key = "sec_conflicts") {
                        HealthSectionHeader(
                            title = "SYNC CONFLICT COPIES (${report.conflictCopies.size})",
                            icon = Icons.Outlined.WarningAmber,
                            accent = TerracottaError,
                            actionLabel = "Trash All",
                            onAction = onCleanAllConflicts,
                            actionTestTag = "health_clean_all_conflicts"
                        )
                    }
                    items(report.conflictCopies, key = { "conf_${it.id}" }) { note ->
                        HealthNoteRow(
                            note = note,
                            subtitleMeta = note.folderPath.ifBlank { "Root" },
                            onOpen = { onOpenNote(note) },
                            onTrash = { onMoveNoteToTrash(note) },
                            testTag = "health_conflict_row_${note.id}"
                        )
                        HorizontalDivider(color = EspressoHairline, modifier = Modifier.padding(start = 20.dp))
                    }
                }

                // 3. Empty / Stub Notes
                if (report.emptyStubs.isNotEmpty()) {
                    item(key = "sec_stubs") {
                        HealthSectionHeader(
                            title = "EMPTY STUBS (${report.emptyStubs.size})",
                            icon = Icons.Outlined.Description,
                            accent = UmberMuted,
                            actionLabel = "Trash All",
                            onAction = onCleanAllEmptyStubs,
                            actionTestTag = "health_clean_all_stubs"
                        )
                    }
                    items(report.emptyStubs, key = { "stub_${it.id}" }) { note ->
                        HealthNoteRow(
                            note = note,
                            subtitleMeta = "Blank or heading only · ${formatShortDate(note.modifiedAt)}",
                            onOpen = { onOpenNote(note) },
                            onTrash = { onMoveNoteToTrash(note) },
                            testTag = "health_stub_row_${note.id}"
                        )
                        HorizontalDivider(color = EspressoHairline, modifier = Modifier.padding(start = 20.dp))
                    }
                }

                // 4. Orphan Notes
                if (report.orphanNotes.isNotEmpty()) {
                    item(key = "sec_orphans") {
                        HealthSectionHeader(
                            title = "ORPHAN NOTES (${report.orphanNotes.size})",
                            icon = Icons.Outlined.LinkOff,
                            accent = TaupeSecondary,
                            actionLabel = null,
                            onAction = null
                        )
                    }
                    items(report.orphanNotes, key = { "orphan_${it.id}" }) { note ->
                        HealthNoteRow(
                            note = note,
                            subtitleMeta = "No incoming or outgoing [[links]]",
                            onOpen = { onOpenNote(note) },
                            onTrash = { onMoveNoteToTrash(note) },
                            testTag = "health_orphan_row_${note.id}"
                        )
                        HorizontalDivider(color = EspressoHairline, modifier = Modifier.padding(start = 20.dp))
                    }
                }

                // 5. Broken Wikilinks
                if (report.brokenLinks.isNotEmpty()) {
                    item(key = "sec_broken") {
                        HealthSectionHeader(
                            title = "BROKEN [[WIKILINKS]] (${report.brokenLinks.size})",
                            icon = Icons.Outlined.BrokenImage,
                            accent = TerracottaError,
                            actionLabel = null,
                            onAction = null
                        )
                    }
                    items(report.brokenLinks, key = { "broken_${it.normalizedTarget}" }) { issue ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                                .testTag("health_broken_row_${issue.normalizedTarget}")
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "[[${issue.displayTitle}]]",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = TerracottaError,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${issue.referenceCount} ref(s) from ${issue.referringNoteTitles.take(3).joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TaupeSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            TextButton(
                                onClick = { onCreateFromBrokenLink(issue.displayTitle) },
                                modifier = Modifier.testTag("health_create_link_${issue.normalizedTarget}")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = AmberPrimary)
                                Spacer(Modifier.width(4.dp))
                                Text("Create", color = AmberPrimary)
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
                    text = stringResource(R.string.nav_health),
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
                    onClick = onRefresh,
                    modifier = Modifier.testTag("health_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh_health),
                        tint = ParchmentPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun HealthMetric(label: String, count: Int, modifier: Modifier = Modifier) {
    val color = if (count == 0) SageSuccess else AmberPrimary
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TaupeSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HealthSectionHeader(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    actionTestTag: String = ""
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    letterSpacing = 1.0.sp
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = if (actionTestTag.isNotEmpty()) Modifier.testTag(actionTestTag) else Modifier
            ) {
                Text(actionLabel, color = TerracottaError)
            }
        }
    }
}

@Composable
private fun DuplicateGroupBlock(
    group: DuplicateGroup,
    selectedKeepId: String,
    onSelectKeep: (String) -> Unit,
    onOpenNote: (NoteEntity) -> Unit,
    onMoveExtraToTrash: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EspressoSidebar.copy(alpha = 0.35f))
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "${group.notes.size} identical copies",
                style = MaterialTheme.typography.labelMedium,
                color = TaupeSecondary
            )
            Text(
                text = group.hash.take(8),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = UmberMuted
            )
        }
        Spacer(Modifier.height(6.dp))
        group.notes.forEach { note ->
            val isKeep = note.id == selectedKeepId
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectKeep(note.id) }
                    .padding(vertical = 8.dp, horizontal = 4.dp)
            ) {
                Icon(
                    imageVector = if (isKeep) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = if (isKeep) "Keep this copy" else "Select to keep",
                    tint = if (isKeep) SageSuccess else UmberMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = note.title,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = ParchmentPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = if (isKeep) "KEEP" else "EXTRA",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isKeep) SageSuccess else AmberGlow,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isKeep) SageSuccess.copy(alpha = 0.14f) else AmberContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${note.folderPath.ifBlank { "Root" }} · ${formatShortDate(note.modifiedAt)} · ${note.wordCount} words",
                        style = MaterialTheme.typography.bodySmall,
                        color = UmberMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(onClick = { onOpenNote(note) }) {
                    Text("View", color = AmberPrimary)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = onMoveExtraToTrash,
            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = OnAmber),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("health_clean_group_${group.hash.take(8)}")
        ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Move ${group.notes.size - 1} Extra to Trash")
        }
    }
}

@Composable
private fun HealthNoteRow(
    note: NoteEntity,
    subtitleMeta: String,
    onOpen: () -> Unit,
    onTrash: () -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = note.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = ParchmentPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitleMeta,
                style = MaterialTheme.typography.bodySmall,
                color = TaupeSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onTrash,
            modifier = Modifier.testTag("${testTag}_trash")
        ) {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Move to Trash",
                tint = TerracottaError,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun formatShortDate(millis: Long): String {
    if (millis <= 0L) return "Unknown"
    return SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(millis))
}
