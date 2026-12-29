package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Subject
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.parser.FrontmatterCodec
import com.example.data.parser.NoteProperty
import com.example.data.parser.PropertyType
import com.example.data.parser.VaultPropertyCatalog
import com.example.ui.theme.EmberTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PropertiesPanel(
    properties: List<NoteProperty>,
    expanded: Boolean,
    showAddCreator: Boolean,
    isPreviewMode: Boolean,
    isRawYamlMode: Boolean,
    rawYamlDraft: String,
    rawYamlError: String?,
    propertyCatalog: VaultPropertyCatalog,
    existingVaultTags: List<String>,
    onToggleExpanded: () -> Unit,
    onShowAddCreatorChange: (Boolean) -> Unit,
    onToggleRawYamlMode: () -> Unit,
    onRawYamlDraftChange: (String) -> Unit,
    onRevertRawYaml: () -> Unit,
    onAddProperty: (key: String, type: PropertyType) -> Unit,
    onUpdateProperty: (NoteProperty) -> Unit,
    onReorderProperties: (List<NoteProperty>) -> Unit,
    onDeleteProperty: (String) -> Unit,
    onTagClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (properties.isEmpty() && !showAddCreator && !isRawYamlMode) return

    val palette = EmberTheme.palette
    val haptic = LocalHapticFeedback.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 0f else -90f,
        label = "properties_chevron"
    )

    var renameTarget by remember { mutableStateOf<NoteProperty?>(null) }
    var datePickerTarget by remember { mutableStateOf<NoteProperty?>(null) }
    var dateTimePickerTarget by remember { mutableStateOf<NoteProperty?>(null) }

    // Live drag-and-drop working list & row heights
    val workingProperties = remember { mutableStateListOf<NoteProperty>() }
    val rowHeights = remember { mutableStateMapOf<String, Int>() }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(properties, draggedId) {
        if (draggedId == null) {
            workingProperties.clear()
            workingProperties.addAll(properties)
        }
    }

    val displayedProperties = if (draggedId != null && workingProperties.isNotEmpty()) {
        workingProperties
    } else {
        properties
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.sidebar.copy(alpha = 0.94f))
            .border(0.75.dp, palette.hairline.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .testTag("properties_panel")
    ) {
        // Collapsible Properties Header Strip
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onToggleExpanded)
                .padding(start = 10.dp, end = 2.dp)
                .testTag("properties_header_toggle")
        ) {
            Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Collapse properties" else "Expand properties",
                tint = palette.inkMuted,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(chevronRotation)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Properties",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.inkSecondary,
                modifier = Modifier.weight(1f)
            )
            if (properties.isNotEmpty()) {
                Text(
                    text = properties.size.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = palette.primaryInk,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.primaryContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            IconButton(
                onClick = {
                    if (!expanded) onToggleExpanded()
                    onToggleRawYamlMode()
                },
                modifier = Modifier.testTag("properties_yaml_toggle")
            ) {
                Icon(
                    imageVector = if (isRawYamlMode) Icons.Filled.Tune else Icons.Filled.Code,
                    contentDescription = if (isRawYamlMode) "Switch to form view" else "Edit raw YAML",
                    tint = if (isRawYamlMode) palette.primary else palette.inkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = {
                    if (!expanded) onToggleExpanded()
                    if (isRawYamlMode) onToggleRawYamlMode()
                    onShowAddCreatorChange(true)
                },
                modifier = Modifier.testTag("properties_header_add_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add property",
                    tint = palette.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = palette.hairline.copy(alpha = 0.45f))

                Crossfade(targetState = isRawYamlMode, label = "properties_yaml_crossfade") { rawMode ->
                    if (rawMode) {
                        RawYamlEditorPane(
                            rawYamlDraft = rawYamlDraft,
                            validationError = rawYamlError,
                            onDraftChange = onRawYamlDraftChange,
                            onRevert = onRevertRawYaml,
                            onDone = onToggleRawYamlMode
                        )
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            displayedProperties.forEachIndexed { index, prop ->
                                val isDragged = draggedId == prop.id
                                PropertyRowItem(
                                    property = prop,
                                    canMoveUp = index > 0,
                                    canMoveDown = index < displayedProperties.lastIndex,
                                    showDragHandle = displayedProperties.size > 1,
                                    isDragged = isDragged,
                                    isPreviewMode = isPreviewMode,
                                    propertyCatalog = propertyCatalog,
                                    existingVaultTags = existingVaultTags,
                                    onUpdate = onUpdateProperty,
                                    onRequestRename = { renameTarget = prop },
                                    onRequestDatePicker = { datePickerTarget = prop },
                                    onRequestDateTimePicker = { dateTimePickerTarget = prop },
                                    onMoveStep = { delta ->
                                        val targetIdx = (index + delta).coerceIn(0, properties.lastIndex)
                                        if (targetIdx != index) {
                                            val mutable = properties.toMutableList()
                                            val moved = mutable.removeAt(index)
                                            mutable.add(targetIdx, moved)
                                            onReorderProperties(mutable)
                                        }
                                    },
                                    onDelete = { onDeleteProperty(prop.id) },
                                    onTagClick = onTagClick,
                                    onDragStart = {
                                        workingProperties.clear()
                                        workingProperties.addAll(properties)
                                        draggedId = prop.id
                                        dragOffsetY = 0f
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDragDelta = { dy ->
                                        if (draggedId != prop.id) return@PropertyRowItem
                                        dragOffsetY += dy
                                        var idx = workingProperties.indexOfFirst { it.id == prop.id }
                                        while (idx in workingProperties.indices && idx < workingProperties.lastIndex && dragOffsetY > 0f) {
                                            val nextId = workingProperties[idx + 1].id
                                            val nextH = (rowHeights[nextId] ?: 112).toFloat()
                                            if (dragOffsetY > nextH * 0.5f) {
                                                val swapped = workingProperties.removeAt(idx)
                                                workingProperties.add(idx + 1, swapped)
                                                dragOffsetY -= nextH
                                                idx++
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } else {
                                                break
                                            }
                                        }
                                        while (idx > 0 && dragOffsetY < 0f) {
                                            val prevId = workingProperties[idx - 1].id
                                            val prevH = (rowHeights[prevId] ?: 112).toFloat()
                                            if (dragOffsetY < -prevH * 0.5f) {
                                                val swapped = workingProperties.removeAt(idx)
                                                workingProperties.add(idx - 1, swapped)
                                                dragOffsetY += prevH
                                                idx--
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } else {
                                                break
                                            }
                                        }
                                    },
                                    onDragFinish = {
                                        if (draggedId == prop.id) {
                                            val reordered = workingProperties.toList()
                                            draggedId = null
                                            dragOffsetY = 0f
                                            if (reordered.map { it.id } != properties.map { it.id }) {
                                                onReorderProperties(reordered)
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .zIndex(if (isDragged) 2f else 0f)
                                        .onSizeChanged { rowHeights[prop.id] = it.height }
                                        .graphicsLayer {
                                            if (isDragged) {
                                                translationY = dragOffsetY
                                                scaleX = 1.015f
                                                scaleY = 1.015f
                                                shadowElevation = 10f
                                            }
                                        }
                                )
                                if (index < displayedProperties.lastIndex || showAddCreator) {
                                    HorizontalDivider(
                                        color = palette.hairline.copy(alpha = 0.45f),
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = showAddCreator,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                AddPropertyInlineCard(
                                    existingKeys = properties.map { it.key.lowercase(Locale.ROOT) }.toSet(),
                                    suggestedKeys = propertyCatalog.allKeys,
                                    onAdd = { key, type ->
                                        onAddProperty(key, type)
                                        onShowAddCreatorChange(false)
                                    },
                                    onCancel = { onShowAddCreatorChange(false) }
                                )
                            }

                            if (!showAddCreator) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { onShowAddCreatorChange(true) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("properties_add_row_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        tint = palette.secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Add property",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        RenamePropertyKeyDialog(
            currentKey = target.key,
            existingKeys = properties
                .filter { it.id != target.id }
                .map { it.key.lowercase(Locale.ROOT) }
                .toSet(),
            onConfirm = { newKey ->
                onUpdateProperty(target.copy(key = newKey))
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }

    datePickerTarget?.let { target ->
        PropertyDatePickerDialog(
            property = target,
            onSaveDate = { iso -> onUpdateProperty(target.copy(dateValue = iso)) },
            onDismiss = { datePickerTarget = null }
        )
    }

    dateTimePickerTarget?.let { target ->
        PropertyDateTimePickerFlow(
            property = target,
            onSaveDateTime = { isoDateTime -> onUpdateProperty(target.copy(dateTimeValue = isoDateTime)) },
            onDismiss = { dateTimePickerTarget = null }
        )
    }
}

@Composable
private fun PropertyRowItem(
    property: NoteProperty,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    showDragHandle: Boolean,
    isDragged: Boolean,
    isPreviewMode: Boolean,
    propertyCatalog: VaultPropertyCatalog,
    existingVaultTags: List<String>,
    onUpdate: (NoteProperty) -> Unit,
    onRequestRename: () -> Unit,
    onRequestDatePicker: () -> Unit,
    onRequestDateTimePicker: () -> Unit,
    onMoveStep: (Int) -> Unit,
    onDelete: () -> Unit,
    onTagClick: (String) -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EmberTheme.palette
    var menuExpanded by remember { mutableStateOf(false) }
    val isTagsKey = property.key.equals("tags", ignoreCase = true)

    Row(
        verticalAlignment = Alignment.Top,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isDragged) {
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.elevated)
                        .border(1.dp, palette.primary.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                } else {
                    Modifier
                }
            )
            .padding(end = 12.dp, top = 2.dp, bottom = 2.dp)
            .testTag("property_row_${property.key}")
    ) {
        if (showDragHandle) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 36.dp, height = 48.dp)
                    .minimumInteractiveComponentSize()
                    .pointerInput(property.id) {
                        detectDragGestures(
                            onDragStart = { onDragStart() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                onDragDelta(dragAmount.y)
                            },
                            onDragEnd = { onDragFinish() },
                            onDragCancel = { onDragFinish() }
                        )
                    }
                    .testTag("property_drag_handle_${property.key}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DragIndicator,
                    contentDescription = "Reorder ${property.key}",
                    tint = if (isDragged) palette.primary else palette.inkMuted.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        } else {
            Spacer(Modifier.width(4.dp))
        }

        // Type icon & context menu (change type / reorder / rename / delete)
        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.testTag("property_type_menu_${property.key}")
            ) {
                Icon(
                    imageVector = property.type.icon(),
                    contentDescription = "${property.key} (${property.type.label}) options",
                    tint = palette.secondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = palette.elevated
            ) {
                Text(
                    text = "TYPE",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                )
                PropertyType.entries.forEach { candidateType ->
                    val selected = candidateType == property.type
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = candidateType.label,
                                color = if (selected) palette.primaryInk else palette.inkPrimary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = candidateType.icon(),
                                contentDescription = null,
                                tint = if (selected) palette.primary else palette.inkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = if (selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, tint = palette.primary, modifier = Modifier.size(16.dp)) }
                        } else null,
                        onClick = {
                            menuExpanded = false
                            if (!selected) onUpdate(property.convertToType(candidateType))
                        }
                    )
                }
                if (canMoveUp || canMoveDown) {
                    HorizontalDivider(color = palette.hairline)
                    if (canMoveUp) {
                        DropdownMenuItem(
                            text = { Text("Move up", color = palette.inkPrimary) },
                            leadingIcon = { Icon(Icons.Filled.ArrowUpward, contentDescription = null, tint = palette.inkSecondary, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                menuExpanded = false
                                onMoveStep(-1)
                            }
                        )
                    }
                    if (canMoveDown) {
                        DropdownMenuItem(
                            text = { Text("Move down", color = palette.inkPrimary) },
                            leadingIcon = { Icon(Icons.Filled.ArrowDownward, contentDescription = null, tint = palette.inkSecondary, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                menuExpanded = false
                                onMoveStep(1)
                            }
                        )
                    }
                }
                HorizontalDivider(color = palette.hairline)
                DropdownMenuItem(
                    text = { Text("Rename property", color = palette.inkPrimary) },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = palette.inkSecondary, modifier = Modifier.size(18.dp)) },
                    onClick = {
                        menuExpanded = false
                        onRequestRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Remove property", color = palette.error) },
                    leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = palette.error, modifier = Modifier.size(18.dp)) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }

        // Key label column
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .width(92.dp)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onRequestRename)
                .padding(end = 8.dp)
        ) {
            Text(
                text = property.key,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Value editor column tailored per type (always editable in both Write & Read modes)
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
        ) {
            when (property.type) {
                PropertyType.TEXT -> {
                    TextPropertyEditor(
                        property = property,
                        propertyCatalog = propertyCatalog,
                        onUpdate = onUpdate
                    )
                }

                PropertyType.NUMBER -> {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        if (property.numberValue.isEmpty()) {
                            Text(
                                text = "0",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = palette.inkMuted
                            )
                        }
                        BasicTextField(
                            value = property.numberValue,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() || it == '.' || it == '-' }
                                onUpdate(property.copy(numberValue = filtered))
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                color = palette.inkPrimary
                            ),
                            cursorBrush = SolidColor(palette.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("property_value_number_${property.key}")
                        )
                    }
                }

                PropertyType.CHECKBOX -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onUpdate(property.copy(boolValue = !property.boolValue)) }
                    ) {
                        Checkbox(
                            checked = property.boolValue,
                            onCheckedChange = { onUpdate(property.copy(boolValue = it)) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = palette.primary,
                                checkmarkColor = palette.onPrimary,
                                uncheckedColor = palette.outlineStrong
                            ),
                            modifier = Modifier.testTag("property_value_checkbox_${property.key}")
                        )
                        Text(
                            text = if (property.boolValue) "Yes" else "No",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (property.boolValue) palette.inkPrimary else palette.inkMuted
                        )
                    }
                }

                PropertyType.DATE -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.card)
                            .clickable(onClick = onRequestDatePicker)
                            .padding(horizontal = 11.dp, vertical = 7.dp)
                            .testTag("property_value_date_${property.key}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarToday,
                            contentDescription = null,
                            tint = if (property.dateValue.isNotBlank()) palette.primary else palette.inkMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = property.dateValue.ifBlank { "Pick date" },
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = if (property.dateValue.isNotBlank()) palette.inkPrimary else palette.inkMuted
                        )
                    }
                }

                PropertyType.DATETIME -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.card)
                            .clickable(onClick = onRequestDateTimePicker)
                            .padding(horizontal = 11.dp, vertical = 7.dp)
                            .testTag("property_value_datetime_${property.key}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = if (property.dateTimeValue.isNotBlank()) palette.primary else palette.inkMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = formatDateTimeDisplay(property.dateTimeValue),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = if (property.dateTimeValue.isNotBlank()) palette.inkPrimary else palette.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                PropertyType.LIST -> {
                    ListPropertyEditor(
                        items = property.listValue,
                        isTagsKey = isTagsKey,
                        isPreviewMode = isPreviewMode,
                        existingVaultTags = existingVaultTags,
                        propertyKey = property.key,
                        propertyCatalog = propertyCatalog,
                        onItemsChange = { newItems -> onUpdate(property.copy(listValue = newItems)) },
                        onTagClick = onTagClick
                    )
                }
            }
        }
    }
}

@Composable
private fun TextPropertyEditor(
    property: NoteProperty,
    propertyCatalog: VaultPropertyCatalog,
    onUpdate: (NoteProperty) -> Unit
) {
    val palette = EmberTheme.palette
    var isFocused by remember { mutableStateOf(false) }

    val suggestions = remember(isFocused, property.key, property.textValue, propertyCatalog) {
        if (!isFocused) emptyList()
        else propertyCatalog.suggestValues(
            key = property.key,
            query = property.textValue,
            exclude = setOf(property.textValue),
            limit = 6
        )
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) {
            if (property.textValue.isEmpty()) {
                Text(
                    text = "Empty",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkMuted
                )
            }
            BasicTextField(
                value = property.textValue,
                onValueChange = { onUpdate(property.copy(textValue = it)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.inkPrimary),
                cursorBrush = SolidColor(palette.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isFocused = it.isFocused }
                    .testTag("property_value_text_${property.key}")
            )
        }

        if (suggestions.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .horizontalScroll(rememberScrollState())
            ) {
                suggestions.forEach { candidate ->
                    Text(
                        text = candidate,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.card)
                            .border(0.75.dp, palette.hairline, RoundedCornerShape(999.dp))
                            .clickable { onUpdate(property.copy(textValue = candidate)) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListPropertyEditor(
    items: List<String>,
    isTagsKey: Boolean,
    isPreviewMode: Boolean,
    existingVaultTags: List<String>,
    propertyKey: String,
    propertyCatalog: VaultPropertyCatalog,
    onItemsChange: (List<String>) -> Unit,
    onTagClick: (String) -> Unit
) {
    val palette = EmberTheme.palette
    var draftItem by remember { mutableStateOf("") }
    var isAddingItem by remember { mutableStateOf(false) }

    fun commitItem(raw: String) {
        val clean = raw.trim().let { if (isTagsKey) it.removePrefix("#") else it }
        if (clean.isNotEmpty() && items.none { it.equals(clean, ignoreCase = true) }) {
            onItemsChange(items + clean)
        }
        draftItem = ""
    }

    val valueSuggestions = remember(draftItem, items, existingVaultTags, isTagsKey, isAddingItem, propertyKey, propertyCatalog) {
        if (!isAddingItem) emptyList()
        else if (isTagsKey) {
            val q = draftItem.trim().removePrefix("#").lowercase(Locale.ROOT)
            val currentLower = items.map { it.lowercase(Locale.ROOT) }.toSet()
            val merged = (propertyCatalog.suggestValues(propertyKey, q, items.toSet(), limit = 8) + existingVaultTags)
                .distinctBy { it.lowercase(Locale.ROOT) }
            merged
                .filter { tag ->
                    tag.lowercase(Locale.ROOT) !in currentLower &&
                        (q.isEmpty() || tag.lowercase(Locale.ROOT).contains(q))
                }
                .take(6)
        } else {
            propertyCatalog.suggestValues(
                key = propertyKey,
                query = draftItem,
                exclude = items.toSet(),
                limit = 6
            )
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEach { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isTagsKey) palette.secondaryContainer.copy(alpha = 0.72f) else palette.card)
                        .clickable(enabled = isTagsKey && isPreviewMode) {
                            onTagClick(item.removePrefix("#"))
                        }
                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Text(
                        text = if (isTagsKey) "#${item.removePrefix("#")}" else item,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isTagsKey) palette.secondary else palette.inkPrimary,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove $item",
                        tint = if (isTagsKey) palette.secondary else palette.inkMuted,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onItemsChange(items - item) }
                            .padding(2.dp)
                            .size(14.dp)
                    )
                }
            }

            if (!isAddingItem) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.elevated)
                        .clickable { isAddingItem = true }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("property_list_add_chip_$propertyKey")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Add", style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
                }
            }
        }

        if (isAddingItem) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.elevated)
                    .border(1.dp, palette.primary.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(start = 10.dp, end = 2.dp)
            ) {
                Box(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                    if (draftItem.isEmpty()) {
                        Text(
                            text = if (isTagsKey) "Add tag…" else "Add value…",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted
                        )
                    }
                    BasicTextField(
                        value = draftItem,
                        onValueChange = { draftItem = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.inkPrimary),
                        cursorBrush = SolidColor(palette.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (draftItem.isNotBlank()) commitItem(draftItem)
                            else isAddingItem = false
                        }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("property_list_input_$propertyKey")
                    )
                }
                IconButton(onClick = {
                    commitItem(draftItem)
                    isAddingItem = false
                }) {
                    Icon(Icons.Filled.Check, contentDescription = "Save item", tint = palette.primary, modifier = Modifier.size(18.dp))
                }
            }

            if (valueSuggestions.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    valueSuggestions.forEach { candidate ->
                        Text(
                            text = if (isTagsKey) "#$candidate" else candidate,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isTagsKey) palette.secondary else palette.inkSecondary,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.card)
                                .border(1.dp, palette.hairline, RoundedCornerShape(999.dp))
                                .clickable { commitItem(candidate) }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddPropertyInlineCard(
    existingKeys: Set<String>,
    suggestedKeys: List<String>,
    onAdd: (String, PropertyType) -> Unit,
    onCancel: () -> Unit
) {
    val palette = EmberTheme.palette
    var keyText by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(PropertyType.TEXT) }
    var manuallyPickedType by remember { mutableStateOf(false) }

    val sanitized = remember(keyText) { FrontmatterCodec.sanitizeKey(keyText) }
    val isDuplicate = sanitized.isNotEmpty() && sanitized.lowercase(Locale.ROOT) in existingKeys

    val availableSuggestions = remember(suggestedKeys, existingKeys, keyText) {
        val q = keyText.trim().lowercase(Locale.ROOT)
        suggestedKeys
            .filter { it.lowercase(Locale.ROOT) !in existingKeys }
            .filter { q.isEmpty() || it.lowercase(Locale.ROOT).contains(q) }
            .take(8)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.elevated.copy(alpha = 0.72f))
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag("add_property_inline_card")
    ) {
        OutlinedTextField(
            value = keyText,
            onValueChange = { raw ->
                keyText = raw
                if (!manuallyPickedType) {
                    selectedType = FrontmatterCodec.defaultTypeForKey(raw)
                }
            },
            label = { Text("Property name") },
            placeholder = { Text("e.g. status, tags, due, reminder") },
            singleLine = true,
            isError = isDuplicate,
            supportingText = if (isDuplicate) {
                { Text("Property \"$sanitized\" already exists.", color = palette.error) }
            } else null,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.primary,
                unfocusedBorderColor = palette.outlineStrong,
                focusedLabelColor = palette.primary,
                cursorColor = palette.primary
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                if (sanitized.isNotEmpty() && !isDuplicate) onAdd(sanitized, selectedType)
            }),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_property_key_input")
        )

        if (availableSuggestions.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                availableSuggestions.forEach { suggestion ->
                    Text(
                        text = suggestion,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.card)
                            .border(1.dp, palette.hairline, RoundedCornerShape(999.dp))
                            .clickable {
                                keyText = suggestion
                                selectedType = FrontmatterCodec.defaultTypeForKey(suggestion)
                                manuallyPickedType = false
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Property type selector pills
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            PropertyType.entries.forEach { type ->
                val selected = type == selectedType
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) palette.primaryContainer else palette.card)
                        .border(
                            1.dp,
                            if (selected) palette.primary else palette.hairline,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            selectedType = type
                            manuallyPickedType = true
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("add_property_type_${type.name}")
                ) {
                    Icon(
                        imageVector = type.icon(),
                        contentDescription = null,
                        tint = if (selected) palette.primary else palette.inkSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = type.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (selected) palette.primaryInk else palette.inkSecondary
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            TextButton(onClick = onCancel) {
                Text("Cancel", color = palette.inkSecondary)
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { onAdd(sanitized, selectedType) },
                enabled = sanitized.isNotEmpty() && !isDuplicate,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                ),
                modifier = Modifier.testTag("add_property_confirm_button")
            ) {
                Text("Add")
            }
        }
    }
}

private fun PropertyType.icon(): ImageVector {
    return when (this) {
        PropertyType.TEXT -> Icons.AutoMirrored.Filled.Subject
        PropertyType.LIST -> Icons.AutoMirrored.Filled.FormatListBulleted
        PropertyType.NUMBER -> Icons.Filled.Numbers
        PropertyType.CHECKBOX -> Icons.Filled.CheckBox
        PropertyType.DATE -> Icons.Filled.CalendarToday
        PropertyType.DATETIME -> Icons.Filled.Schedule
    }
}
