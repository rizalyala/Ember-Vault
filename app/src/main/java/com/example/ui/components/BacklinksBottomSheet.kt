package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BacklinkRow
import com.example.data.local.NoteLinkEntity
import com.example.data.repository.UnlinkedMention
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError
import com.example.ui.theme.UmberMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BacklinksBottomSheet(
    noteTitle: String,
    outgoingLinks: List<NoteLinkEntity>,
    backlinks: List<BacklinkRow>,
    unlinkedMentions: List<UnlinkedMention>,
    onOpenNoteId: (String) -> Unit,
    onOpenOrCreateTitle: (String) -> Unit,
    onConvertUnlinked: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
            Text(
                text = "Connections",
                style = MaterialTheme.typography.headlineSmall,
                color = ParchmentPrimary
            )
            Text(
                text = "Links surrounding \"$noteTitle\"",
                style = MaterialTheme.typography.bodySmall,
                color = TaupeSecondary,
                modifier = Modifier.padding(top = 2.dp, bottom = 14.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Linked Mentions (Backlinks)
                item {
                    SectionLabel("LINKED MENTIONS (${backlinks.size})", AmberPrimary)
                }
                if (backlinks.isEmpty()) {
                    item {
                        EmptySectionHint("No notes link to this page yet. Reference [[$noteTitle]] from another note.")
                    }
                } else {
                    items(backlinks) { row ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(EspressoCard)
                                .border(1.dp, EspressoHairline, RoundedCornerShape(12.dp))
                                .clickable {
                                    onDismiss()
                                    onOpenNoteId(row.sourceNoteId)
                                }
                                .padding(12.dp)
                                .testTag("backlink_item_${row.sourceNoteId}")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Link,
                                    contentDescription = null,
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = row.sourceTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ParchmentPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (row.contextSnippet.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = row.contextSnippet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TaupeSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                item { HorizontalDivider(color = EspressoHairline, modifier = Modifier.padding(vertical = 4.dp)) }

                // Outgoing Links
                item {
                    SectionLabel("OUTGOING LINKS (${outgoingLinks.size})", CopperSecondary)
                }
                if (outgoingLinks.isEmpty()) {
                    item {
                        EmptySectionHint("Type [[Note Name]] in Write mode to connect ideas.")
                    }
                } else {
                    items(outgoingLinks) { link ->
                        val resolved = link.targetNoteId != null
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(EspressoCard)
                                .border(1.dp, EspressoHairline, RoundedCornerShape(12.dp))
                                .clickable {
                                    onDismiss()
                                    if (resolved) onOpenNoteId(link.targetNoteId)
                                    else onOpenOrCreateTitle(link.targetRawTitle)
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = if (resolved) Icons.AutoMirrored.Filled.ArrowForward else Icons.Filled.LinkOff,
                                contentDescription = null,
                                tint = if (resolved) AmberPrimary else TerracottaError,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = link.targetRawTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (resolved) ParchmentPrimary else TerracottaError,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!resolved) {
                                Text(
                                    text = "Create",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TerracottaError,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(TerracottaError.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                item { HorizontalDivider(color = EspressoHairline, modifier = Modifier.padding(vertical = 4.dp)) }

                // Unlinked Mentions
                item {
                    SectionLabel("UNLINKED MENTIONS (${unlinkedMentions.size})", TaupeSecondary)
                }
                if (unlinkedMentions.isEmpty()) {
                    item {
                        EmptySectionHint("All plain-text mentions of this note are already linked.")
                    }
                } else {
                    items(unlinkedMentions) { mention ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(EspressoCard)
                                .border(1.dp, EspressoHairline, RoundedCornerShape(12.dp))
                                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mention.noteTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ParchmentPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = mention.snippet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = UmberMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { onConvertUnlinked(mention.noteId) },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AmberContainer.copy(alpha = 0.55f))
                                    .testTag("link_mention_${mention.noteId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AddLink,
                                    contentDescription = null,
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Link", color = AmberPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun EmptySectionHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = UmberMuted,
        modifier = Modifier.padding(vertical = 4.dp)
    )
}
