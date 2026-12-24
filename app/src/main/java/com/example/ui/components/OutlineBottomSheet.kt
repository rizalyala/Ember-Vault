package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.UmberMuted

data class OutlineHeading(
    val level: Int,
    val text: String,
    val charOffset: Int
)

fun extractMarkdownOutline(content: String): List<OutlineHeading> {
    val headings = mutableListOf<OutlineHeading>()
    val regex = Regex("""^(#{1,6})\s+(.+)$""")
    var offset = 0
    var inCodeFence = false
    content.split("\n").forEach { line ->
        val trimmed = line.trim()
        if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
            inCodeFence = !inCodeFence
        } else if (!inCodeFence) {
            val match = regex.find(trimmed)
            if (match != null) {
                headings.add(
                    OutlineHeading(
                        level = match.groupValues[1].length,
                        text = match.groupValues[2].trim(),
                        charOffset = offset
                    )
                )
            }
        }
        offset += line.length + 1
    }
    return headings
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutlineBottomSheet(
    noteTitle: String,
    content: String,
    onJumpToHeading: (OutlineHeading) -> Unit,
    onDismiss: () -> Unit
) {
    val headings = remember(content) { extractMarkdownOutline(content) }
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
                text = "Heading Outline",
                style = MaterialTheme.typography.headlineSmall,
                color = ParchmentPrimary
            )
            Text(
                text = "${headings.size} heading(s) in \"$noteTitle\"",
                style = MaterialTheme.typography.bodySmall,
                color = TaupeSecondary,
                modifier = Modifier.padding(top = 2.dp, bottom = 14.dp)
            )

            if (headings.isEmpty()) {
                Text(
                    text = "Add Markdown headings (# Title, ## Section) in Write mode to build a navigable outline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = UmberMuted,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(headings, key = { "${it.charOffset}_${it.text}" }) { heading ->
                        val indent = ((heading.level - 1) * 16).dp
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(EspressoCard)
                                .border(1.dp, EspressoHairline, RoundedCornerShape(10.dp))
                                .clickable {
                                    onDismiss()
                                    onJumpToHeading(heading)
                                }
                                .padding(start = 12.dp + indent, end = 12.dp, top = 12.dp, bottom = 12.dp)
                                .testTag("outline_heading_${heading.level}")
                        ) {
                            Text(
                                text = "H${heading.level}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (heading.level <= 2) AmberPrimary else CopperSecondary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = heading.text,
                                style = if (heading.level == 1) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                                color = ParchmentPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
