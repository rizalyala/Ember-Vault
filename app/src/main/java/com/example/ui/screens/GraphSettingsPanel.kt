package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TagCount
import com.example.ui.state.GraphColorGroup
import com.example.ui.state.GraphFilterState
import com.example.ui.theme.EmberPalette
import com.example.ui.theme.PlusJakartaSansFontFamily
import java.util.Locale
import java.util.UUID

internal data class GraphSwatchOption(
    val key: String,
    val label: String
)

internal val GraphColorSwatches = listOf(
    GraphSwatchOption("sage", "Sage"),
    GraphSwatchOption("clay", "Clay"),
    GraphSwatchOption("teal", "Teal"),
    GraphSwatchOption("umber", "Umber"),
    GraphSwatchOption("rose", "Rose"),
    GraphSwatchOption("amber", "Amber"),
    GraphSwatchOption("coral", "Coral"),
    GraphSwatchOption("ink", "Ink")
)

internal fun graphSwatchColor(colorKey: String, palette: EmberPalette): Color {
    return when (colorKey.lowercase()) {
        "sage" -> palette.graphRoot
        "clay", "copper" -> palette.graphGuides
        "teal", "sky" -> palette.graphNotes
        "umber", "gold" -> palette.graphDaily
        "rose", "violet" -> palette.graphExtra
        "amber" -> palette.warning
        "coral" -> palette.error
        "ink" -> palette.inkPrimary
        else -> palette.primary
    }
}

@Composable
internal fun GraphSettingsPanel(
    filter: GraphFilterState,
    tags: List<TagCount>,
    palette: EmberPalette,
    hasNonDefaultFilters: Boolean,
    onClose: () -> Unit,
    onUpdateFilter: ((GraphFilterState) -> GraphFilterState) -> Unit,
    onClearLocalCenter: () -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier
) {
    var newGroupQuery by remember { mutableStateOf("") }
    var newGroupColorKey by remember { mutableStateOf(GraphColorSwatches.first().key) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.elevated.copy(alpha = 0.97f),
        shadowElevation = 8.dp,
        modifier = modifier
            .width(304.dp)
            .heightIn(max = 470.dp)
            .border(0.75.dp, palette.hairline, RoundedCornerShape(18.dp))
            .testTag("graph_settings_panel")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Fixed header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Graph settings",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.inkPrimary
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("graph_settings_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = palette.inkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = palette.hairline.copy(alpha = 0.6f))

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                // --- Filters section ---
                GraphSectionHeader("Filters", palette)

                GraphFilterSwitchRow(
                    label = "Local graph only",
                    checked = filter.localOnly,
                    palette = palette,
                    testTag = "graph_toggle_local_only"
                ) { v ->
                    if (!v) onClearLocalCenter()
                    onUpdateFilter { it.copy(localOnly = v) }
                }
                GraphFilterSwitchRow(
                    label = "Show orphan notes",
                    checked = filter.showOrphans,
                    palette = palette,
                    testTag = "graph_toggle_orphans"
                ) { v ->
                    onUpdateFilter { it.copy(showOrphans = v) }
                }
                GraphFilterSwitchRow(
                    label = "Show missing links",
                    checked = filter.showUnresolved,
                    palette = palette,
                    testTag = "graph_toggle_unresolved"
                ) { v ->
                    onUpdateFilter { it.copy(showUnresolved = v) }
                }
                GraphFilterSwitchRow(
                    label = "Show tag nodes",
                    checked = filter.showTags,
                    palette = palette,
                    testTag = "graph_toggle_tags"
                ) { v ->
                    onUpdateFilter { it.copy(showTags = v) }
                }
                GraphFilterSwitchRow(
                    label = "Show link arrows",
                    checked = filter.showArrows,
                    palette = palette,
                    testTag = "graph_toggle_arrows"
                ) { v ->
                    onUpdateFilter { it.copy(showArrows = v) }
                }
                GraphFilterSwitchRow(
                    label = "Show note labels",
                    checked = filter.showLabels,
                    palette = palette,
                    testTag = "graph_toggle_labels"
                ) { v ->
                    onUpdateFilter { it.copy(showLabels = v) }
                }

                if (tags.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Filter by tag",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.inkMuted
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = filter.tagFilter == null,
                                onClick = { onUpdateFilter { it.copy(tagFilter = null) } },
                                label = { Text("All") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primaryContainer,
                                    selectedLabelColor = palette.primaryInk
                                )
                            )
                        }
                        items(tags.take(12), key = { it.tag }) { tagCount ->
                            FilterChip(
                                selected = filter.tagFilter == tagCount.tag,
                                onClick = {
                                    onUpdateFilter {
                                        it.copy(tagFilter = if (it.tagFilter == tagCount.tag) null else tagCount.tag)
                                    }
                                },
                                label = { Text("#${tagCount.tag}") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primaryContainer,
                                    selectedLabelColor = palette.primaryInk
                                )
                            )
                        }
                    }
                }

                HorizontalDivider(
                    color = palette.hairline.copy(alpha = 0.55f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                // --- Color Groups section ---
                GraphSectionHeader("Groups", palette)
                if (filter.colorGroups.isEmpty()) {
                    Text(
                        text = "Color nodes matching path:folder, #tag, or text.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        filter.colorGroups.forEach { group ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.card.copy(alpha = 0.7f))
                                    .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(graphSwatchColor(group.colorKey, palette))
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = group.query,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        onUpdateFilter { current ->
                                            current.copy(colorGroups = current.colorGroups.filterNot { it.id == group.id })
                                        }
                                    },
                                    modifier = Modifier.testTag("graph_remove_group_${group.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Remove color group",
                                        tint = palette.inkMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Add new group rule
                OutlinedTextField(
                    value = newGroupQuery,
                    onValueChange = { newGroupQuery = it },
                    placeholder = {
                        Text(
                            text = "path:Notes, #tag, or text",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.inkPrimary),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primary,
                        unfocusedBorderColor = palette.hairline,
                        focusedContainerColor = palette.canvas.copy(alpha = 0.6f),
                        unfocusedContainerColor = palette.canvas.copy(alpha = 0.4f),
                        cursorColor = palette.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("graph_group_query_input")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(GraphColorSwatches, key = { it.key }) { swatch ->
                            val swatchColor = graphSwatchColor(swatch.key, palette)
                            val isSelected = swatch.key == newGroupColorKey
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable { newGroupColorKey = swatch.key }
                                    .testTag("graph_swatch_${swatch.key}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(2.dp, palette.inkPrimary, CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = swatch.label,
                                            tint = if (palette.isDark && swatch.key == "ink") palette.canvas else palette.onPrimary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        val cleaned = newGroupQuery.trim()
                        if (cleaned.isNotEmpty()) {
                            val group = GraphColorGroup(
                                id = UUID.randomUUID().toString(),
                                query = cleaned,
                                colorKey = newGroupColorKey
                            )
                            onUpdateFilter { current ->
                                current.copy(colorGroups = current.colorGroups + group)
                            }
                            newGroupQuery = ""
                        }
                    },
                    enabled = newGroupQuery.trim().isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("graph_add_group_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Add color group")
                }

                HorizontalDivider(
                    color = palette.hairline.copy(alpha = 0.55f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                // --- Display sliders ---
                GraphSectionHeader("Display", palette)

                GraphSliderRow(
                    label = "Text fade threshold",
                    valueText = String.format(Locale.US, "%.2fx", filter.textFadeThreshold),
                    value = filter.textFadeThreshold,
                    range = 0.2f..2.0f,
                    palette = palette,
                    testTag = "graph_slider_text_fade",
                    onValueChange = { v -> onUpdateFilter { it.copy(textFadeThreshold = v) } }
                )
                GraphSliderRow(
                    label = "Node size",
                    valueText = String.format(Locale.US, "%.1fx", filter.nodeSizeScale),
                    value = filter.nodeSizeScale,
                    range = 0.6f..1.8f,
                    palette = palette,
                    testTag = "graph_slider_node_size",
                    onValueChange = { v -> onUpdateFilter { it.copy(nodeSizeScale = v) } }
                )
                GraphSliderRow(
                    label = "Link thickness",
                    valueText = String.format(Locale.US, "%.1fx", filter.linkThicknessScale),
                    value = filter.linkThicknessScale,
                    range = 0.5f..2.2f,
                    palette = palette,
                    testTag = "graph_slider_link_thickness",
                    onValueChange = { v -> onUpdateFilter { it.copy(linkThicknessScale = v) } }
                )

                HorizontalDivider(
                    color = palette.hairline.copy(alpha = 0.55f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                // --- Physics Forces sliders ---
                GraphSectionHeader("Forces", palette)

                GraphSliderRow(
                    label = "Center force",
                    valueText = String.format(Locale.US, "%.2f", filter.centerForce),
                    value = filter.centerForce,
                    range = 0.1f..1.5f,
                    palette = palette,
                    testTag = "graph_slider_center_force",
                    onValueChange = { v -> onUpdateFilter { it.copy(centerForce = v) } }
                )
                GraphSliderRow(
                    label = "Repel force",
                    valueText = String.format(Locale.US, "%.1fx", filter.repelForce),
                    value = filter.repelForce,
                    range = 0.4f..2.2f,
                    palette = palette,
                    testTag = "graph_slider_repel_force",
                    onValueChange = { v -> onUpdateFilter { it.copy(repelForce = v) } }
                )
                GraphSliderRow(
                    label = "Link force",
                    valueText = String.format(Locale.US, "%.1fx", filter.linkForce),
                    value = filter.linkForce,
                    range = 0.3f..2.2f,
                    palette = palette,
                    testTag = "graph_slider_link_force",
                    onValueChange = { v -> onUpdateFilter { it.copy(linkForce = v) } }
                )
                GraphSliderRow(
                    label = "Link distance",
                    valueText = "${filter.linkDistance.toInt()}",
                    value = filter.linkDistance,
                    range = 70f..260f,
                    palette = palette,
                    testTag = "graph_slider_link_distance",
                    onValueChange = { v -> onUpdateFilter { it.copy(linkDistance = v) } }
                )

                if (hasNonDefaultFilters) {
                    HorizontalDivider(
                        color = palette.hairline.copy(alpha = 0.55f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    OutlinedButton(
                        onClick = onResetDefaults,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("graph_reset_filters_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FilterAltOff,
                            contentDescription = null,
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Reset defaults", color = palette.inkPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun GraphSectionHeader(title: String, palette: EmberPalette) {
    Text(
        text = title.uppercase(Locale.US),
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Bold
        ),
        color = palette.inkMuted,
        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
    )
}

@Composable
private fun GraphFilterSwitchRow(
    label: String,
    checked: Boolean,
    palette: EmberPalette,
    testTag: String,
    onChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onChange(!checked) }
            .padding(horizontal = 4.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkPrimary
        )
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onPrimary,
                checkedTrackColor = palette.primary,
                uncheckedThumbColor = palette.inkSecondary,
                uncheckedTrackColor = palette.card
            )
        )
    }
}

@Composable
private fun GraphSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    palette: EmberPalette,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkPrimary
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.inkSecondary
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = palette.primary,
                activeTrackColor = palette.primary,
                inactiveTrackColor = palette.card
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
