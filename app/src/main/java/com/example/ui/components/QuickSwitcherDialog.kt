package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.NoteEntity
import com.example.data.repository.SearchResultItem
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.UmberMuted

@Composable
fun QuickSwitcherDialog(
    query: String,
    recentNotes: List<NoteEntity>,
    searchResults: List<SearchResultItem>,
    onQueryChange: (String) -> Unit,
    onSelectNote: (NoteEntity) -> Unit,
    onCreateNoteWithTitle: (String) -> Unit,
    onOpenGraph: () -> Unit,
    onOpenDailyNote: () -> Unit,
    onOpenSnippets: () -> Unit,
    onOpenSync: () -> Unit,
    onDismiss: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val hasExactTitleMatch = remember(query, searchResults) {
        val q = query.trim().lowercase()
        q.isEmpty() || searchResults.any { it.note.title.lowercase() == q }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = EspressoElevated,
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 12.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 32.dp)
                .border(1.dp, EspressoHairline, RoundedCornerShape(22.dp))
                .testTag("quick_switcher_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Search Header Input
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Quick switcher search",
                        tint = AmberPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search titles, full text, #tags…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = UmberMuted
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = ParchmentPrimary),
                            cursorBrush = SolidColor(AmberPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("quick_switcher_input")
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = TaupeSecondary, modifier = Modifier.size(18.dp))
                        }
                    } else {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Close quick switcher", tint = TaupeSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                HorizontalDivider(color = EspressoHairline)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 430.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (query.isBlank()) {
                        item {
                            Text(
                                text = "RECENT NOTES",
                                style = MaterialTheme.typography.labelMedium,
                                color = UmberMuted,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        items(recentNotes.take(6), key = { "qs_recent_${it.id}" }) { note ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onDismiss()
                                        onSelectNote(note)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 12.dp)
                                    .testTag("qs_note_${note.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Article,
                                    contentDescription = null,
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(12.dp))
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
                                    if (note.folderPath.isNotEmpty()) {
                                        Text(
                                            text = note.folderPath,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CopperSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                                Text(
                                    text = "${note.wordCount}w",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = UmberMuted
                                )
                            }
                        }

                        item {
                            HorizontalDivider(color = EspressoHairline, modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp))
                            Text(
                                text = "QUICK COMMANDS",
                                style = MaterialTheme.typography.labelMedium,
                                color = UmberMuted,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        item {
                            QuickCommandRow("Open Graph View", Icons.Filled.Hub) {
                                onDismiss(); onOpenGraph()
                            }
                        }
                        item {
                            QuickCommandRow("Today's Daily Note", Icons.Filled.Today) {
                                onDismiss(); onOpenDailyNote()
                            }
                        }
                        item {
                            QuickCommandRow("Custom CSS Snippets", Icons.Filled.Palette) {
                                onDismiss(); onOpenSnippets()
                            }
                        }
                        item {
                            QuickCommandRow("Local Folder Sync & Vault", Icons.Filled.Sync) {
                                onDismiss(); onOpenSync()
                            }
                        }
                    } else {
                        if (!hasExactTitleMatch) {
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(AmberContainer.copy(alpha = 0.55f))
                                        .border(1.dp, AmberPrimary.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                        .clickable {
                                            val title = query.trim()
                                            onDismiss()
                                            onCreateNoteWithTitle(title)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 12.dp)
                                        .testTag("qs_create_note_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Create note \"${query.trim()}\"",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = AmberPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (searchResults.isNotEmpty()) {
                            item {
                                Text(
                                    text = "MATCHES (${searchResults.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = UmberMuted,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            items(searchResults, key = { "qs_res_${it.note.id}" }) { result ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onDismiss()
                                            onSelectNote(result.note)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = highlightQuery(result.note.title, query),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = PlusJakartaSansFontFamily,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = ParchmentPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (result.matchLineNumber != null) {
                                            Text(
                                                text = "L${result.matchLineNumber}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CopperSecondary
                                            )
                                        }
                                    }
                                    if (result.matchSnippet.isNotBlank()) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = highlightQuery(result.matchSnippet, query),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TaupeSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    HorizontalDivider(
                                        color = EspressoHairline,
                                        modifier = Modifier.padding(top = 10.dp)
                                    )
                                }
                            }
                        } else if (hasExactTitleMatch) {
                            item {
                                Text(
                                    text = "No matching notes found.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = UmberMuted,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCommandRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = CopperSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = ParchmentPrimary)
    }
}

@Composable
private fun highlightQuery(source: String, query: String) = run {
    val highlightColor = AmberGlow
    val highlightBg = AmberContainer
    buildAnnotatedString {
        val q = query.trim()
        if (q.isEmpty()) {
            append(source)
            return@buildAnnotatedString
        }
        val lowSource = source.lowercase()
        val lowQuery = q.lowercase()
        var cursor = 0
        while (cursor < source.length) {
            val idx = lowSource.indexOf(lowQuery, cursor)
            if (idx < 0) {
                append(source.substring(cursor))
                break
            }
            if (idx > cursor) append(source.substring(cursor, idx))
            withStyle(SpanStyle(color = highlightColor, background = highlightBg, fontWeight = FontWeight.SemiBold)) {
                append(source.substring(idx, idx + q.length))
            }
            cursor = idx + q.length
        }
    }
}
