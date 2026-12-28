package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.parser.MarkdownTableBuilder
import com.example.data.parser.TableAlignment
import com.example.ui.theme.EmberTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily

@Composable
fun TableBuilderDialog(
    onInsert: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EmberTheme.palette
    var draft by remember { mutableStateOf(MarkdownTableBuilder.createDraft(columns = 3, bodyRows = 2)) }
    val previewMarkdown = remember(draft) { MarkdownTableBuilder.toMarkdown(draft) }
    var showPreview by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.elevated,
            border = BorderStroke(0.75.dp, palette.hairline),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("table_builder_dialog")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 14.dp, start = 16.dp, end = 16.dp)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.table_builder_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "${draft.columnCount} × ${draft.bodyRowCount} body rows",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("table_builder_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = palette.inkSecondary
                        )
                    }
                }

                // Visual Grid Size Picker + Steppers
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.sidebar.copy(alpha = 0.72f))
                        .border(0.75.dp, palette.hairline.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .padding(12.dp)
                ) {
                    // Compact tap-to-size matrix (up to 6x6)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (r in 1..6) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (c in 2..6) {
                                    val selected = r <= draft.bodyRowCount && c <= draft.columnCount
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(16.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                if (selected) palette.primary else palette.card
                                            )
                                            .border(
                                                0.75.dp,
                                                if (selected) palette.primary else palette.hairline,
                                                RoundedCornerShape(4.dp)
                                            )
                                            .clickable {
                                                draft = MarkdownTableBuilder.resize(
                                                    draft = draft,
                                                    columns = c,
                                                    bodyRows = r
                                                )
                                            }
                                            .testTag("table_matrix_${c}x$r")
                                    )
                                }
                            }
                        }
                    }

                    // Fine-grain Columns & Rows steppers (supports up to 8 body rows)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        SizeStepperRow(
                            label = stringResource(R.string.table_builder_columns),
                            value = draft.columnCount,
                            canDecrease = draft.columnCount > MarkdownTableBuilder.MIN_COLUMNS,
                            canIncrease = draft.columnCount < MarkdownTableBuilder.MAX_COLUMNS,
                            decreaseDesc = stringResource(R.string.cd_table_decrease_cols),
                            increaseDesc = stringResource(R.string.cd_table_increase_cols),
                            testTagPrefix = "table_cols",
                            onDecrease = {
                                draft = MarkdownTableBuilder.resize(draft, draft.columnCount - 1, draft.bodyRowCount)
                            },
                            onIncrease = {
                                draft = MarkdownTableBuilder.resize(draft, draft.columnCount + 1, draft.bodyRowCount)
                            }
                        )
                        SizeStepperRow(
                            label = stringResource(R.string.table_builder_rows),
                            value = draft.bodyRowCount,
                            canDecrease = draft.bodyRowCount > MarkdownTableBuilder.MIN_BODY_ROWS,
                            canIncrease = draft.bodyRowCount < MarkdownTableBuilder.MAX_BODY_ROWS,
                            decreaseDesc = stringResource(R.string.cd_table_decrease_rows),
                            increaseDesc = stringResource(R.string.cd_table_increase_rows),
                            testTagPrefix = "table_rows",
                            onDecrease = {
                                draft = MarkdownTableBuilder.resize(draft, draft.columnCount, draft.bodyRowCount - 1)
                            },
                            onIncrease = {
                                draft = MarkdownTableBuilder.resize(draft, draft.columnCount, draft.bodyRowCount + 1)
                            }
                        )
                    }
                }

                // Editable Header + Body Cell Grid
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .clip(RoundedCornerShape(14.dp))
                        .border(0.75.dp, palette.hairline, RoundedCornerShape(14.dp))
                ) {
                    // Header row with per-column alignment toggle
                    Row(modifier = Modifier.background(palette.primaryContainer.copy(alpha = 0.55f))) {
                        draft.headers.forEachIndexed { colIdx, headerText ->
                            val align = draft.alignments.getOrNull(colIdx) ?: TableAlignment.LEFT
                            val textAlign = when (align) {
                                TableAlignment.LEFT -> TextAlign.Start
                                TableAlignment.CENTER -> TextAlign.Center
                                TableAlignment.RIGHT -> TextAlign.End
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .width(140.dp)
                                    .border(0.5.dp, palette.hairline.copy(alpha = 0.7f))
                                    .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (headerText.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.table_builder_header_placeholder),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.inkMuted,
                                            maxLines = 1
                                        )
                                    }
                                    BasicTextField(
                                        value = headerText,
                                        onValueChange = { next ->
                                            draft = MarkdownTableBuilder.updateHeader(draft, colIdx, next)
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(
                                            color = palette.inkPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = textAlign
                                        ),
                                        cursorBrush = SolidColor(palette.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("table_header_$colIdx")
                                    )
                                }
                                IconButton(
                                    onClick = { draft = MarkdownTableBuilder.cycleAlignment(draft, colIdx) },
                                    modifier = Modifier.testTag("table_align_$colIdx")
                                ) {
                                    Icon(
                                        imageVector = when (align) {
                                            TableAlignment.LEFT -> Icons.AutoMirrored.Filled.FormatAlignLeft
                                            TableAlignment.CENTER -> Icons.Filled.FormatAlignCenter
                                            TableAlignment.RIGHT -> Icons.AutoMirrored.Filled.FormatAlignRight
                                        },
                                        contentDescription = "${stringResource(R.string.cd_cycle_alignment)} (${align.label})",
                                        tint = palette.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Body rows
                    draft.rows.forEachIndexed { rowIdx, row ->
                        Row(modifier = Modifier.background(palette.canvas.copy(alpha = 0.6f))) {
                            row.forEachIndexed { colIdx, cellValue ->
                                val align = draft.alignments.getOrNull(colIdx) ?: TableAlignment.LEFT
                                val textAlign = when (align) {
                                    TableAlignment.LEFT -> TextAlign.Start
                                    TableAlignment.CENTER -> TextAlign.Center
                                    TableAlignment.RIGHT -> TextAlign.End
                                }
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier
                                        .width(140.dp)
                                        .heightIn(min = 48.dp)
                                        .border(0.5.dp, palette.hairline.copy(alpha = 0.55f))
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    if (cellValue.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.table_builder_cell_placeholder),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkMuted.copy(alpha = 0.65f),
                                            maxLines = 1
                                        )
                                    }
                                    BasicTextField(
                                        value = cellValue,
                                        onValueChange = { next ->
                                            draft = MarkdownTableBuilder.updateCell(draft, rowIdx, colIdx, next)
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(
                                            color = palette.inkPrimary,
                                            textAlign = textAlign
                                        ),
                                        cursorBrush = SolidColor(palette.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("table_cell_${rowIdx}_$colIdx")
                                    )
                                }
                            }
                        }
                    }
                }

                // Toggleable compact Markdown preview
                if (showPreview) {
                    Text(
                        text = previewMarkdown.trimEnd(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = palette.inkSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.sidebar)
                            .horizontalScroll(rememberScrollState())
                            .padding(10.dp)
                    )
                }

                // Footer actions
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = { showPreview = !showPreview },
                        modifier = Modifier.testTag("table_builder_preview_toggle")
                    ) {
                        Text(
                            text = if (showPreview) "Hide preview" else stringResource(R.string.table_builder_preview),
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.action_cancel), color = palette.inkSecondary)
                        }
                        Button(
                            onClick = { onInsert(previewMarkdown) },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("table_builder_insert_button")
                        ) {
                            Text(stringResource(R.string.table_builder_insert))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SizeStepperRow(
    label: String,
    value: Int,
    canDecrease: Boolean,
    canIncrease: Boolean,
    decreaseDesc: String,
    increaseDesc: String,
    testTagPrefix: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    val palette = EmberTheme.palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkSecondary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        IconButton(
            onClick = onDecrease,
            enabled = canDecrease,
            modifier = Modifier.testTag("${testTagPrefix}_dec")
        ) {
            Icon(
                imageVector = Icons.Filled.Remove,
                contentDescription = decreaseDesc,
                tint = if (canDecrease) palette.inkPrimary else palette.inkMuted.copy(alpha = 0.4f),
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = "$value",
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = palette.inkPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(20.dp)
        )
        IconButton(
            onClick = onIncrease,
            enabled = canIncrease,
            modifier = Modifier.testTag("${testTagPrefix}_inc")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = increaseDesc,
                tint = if (canIncrease) palette.inkPrimary else palette.inkMuted.copy(alpha = 0.4f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
