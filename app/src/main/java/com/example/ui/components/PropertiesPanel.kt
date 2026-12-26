package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Subject
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.parser.FrontmatterCodec
import com.example.data.parser.NoteProperty
import com.example.data.parser.PropertyType
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperContainer
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoOutlineStrong
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError
import com.example.ui.theme.UmberMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PropertiesPanel(
    properties: List<NoteProperty>,
    expanded: Boolean,
    showAddCreator: Boolean,
    isPreviewMode: Boolean,
    suggestedKeys: List<String>,
    existingVaultTags: List<String>,
    onToggleExpanded: () -> Unit,
    onShowAddCreatorChange: (Boolean) -> Unit,
    onAddProperty: (key: String, type: PropertyType) -> Unit,
    onUpdateProperty: (NoteProperty) -> Unit,
    onDeleteProperty: (String) -> Unit,
    onTagClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (properties.isEmpty() && !showAddCreator) return

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 0f else -90f,
        label = "properties_chevron"
    )

    var renameTarget by remember { mutableStateOf<NoteProperty?>(null) }
    var datePickerTarget by remember { mutableStateOf<NoteProperty?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(EspressoSidebar.copy(alpha = 0.9f))
            .border(0.75.dp, EspressoHairline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .testTag("properties_panel")
    ) {
        // Collapsible Properties Header Strip
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onToggleExpanded)
                .padding(start = 10.dp, end = 4.dp)
                .testTag("properties_header_toggle")
        ) {
            Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Collapse properties" else "Expand properties",
                tint = UmberMuted,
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
                color = TaupeSecondary,
                modifier = Modifier.weight(1f)
            )
            if (properties.isNotEmpty()) {
                Text(
                    text = properties.size.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = AmberGlow,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(AmberContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            IconButton(
                onClick = {
                    if (!expanded) onToggleExpanded()
                    onShowAddCreatorChange(true)
                },
                modifier = Modifier.testTag("properties_header_add_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add property",
                    tint = AmberPrimary,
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
                if (properties.isNotEmpty()) {
                    HorizontalDivider(color = EspressoHairline.copy(alpha = 0.45f))
                }

                properties.forEachIndexed { index, prop ->
                    PropertyRowItem(
                        property = prop,
                        isPreviewMode = isPreviewMode,
                        existingVaultTags = existingVaultTags,
                        onUpdate = onUpdateProperty,
                        onRequestRename = { renameTarget = prop },
                        onRequestDatePicker = { datePickerTarget = prop },
                        onDelete = { onDeleteProperty(prop.id) },
                        onTagClick = onTagClick
                    )
                    if (index < properties.lastIndex || showAddCreator) {
                        HorizontalDivider(
                            color = EspressoHairline.copy(alpha = 0.45f),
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
                        suggestedKeys = suggestedKeys,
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
                            tint = CopperSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Add property",
                            style = MaterialTheme.typography.labelLarge,
                            color = CopperSecondary
                        )
                    }
                }
            }
        }
    }

    // Rename Key Dialog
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

    // Native Material 3 Date Picker Dialog
    datePickerTarget?.let { target ->
        val initialMillis = remember(target.dateValue) { isoDateToUtcMillis(target.dateValue) }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { datePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selected = pickerState.selectedDateMillis
                        if (selected != null) {
                            onUpdateProperty(target.copy(dateValue = utcMillisToIsoDate(selected)))
                        }
                        datePickerTarget = null
                    }
                ) {
                    Text("Save", color = AmberPrimary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            onUpdateProperty(target.copy(dateValue = todayIsoDate()))
                            datePickerTarget = null
                        }
                    ) {
                        Text("Today", color = CopperSecondary)
                    }
                    if (target.dateValue.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onUpdateProperty(target.copy(dateValue = ""))
                                datePickerTarget = null
                            }
                        ) {
                            Text("Clear", color = TerracottaError)
                        }
                    }
                    TextButton(onClick = { datePickerTarget = null }) {
                        Text("Cancel", color = TaupeSecondary)
                    }
                }
            },
            colors = DatePickerDefaults.colors(containerColor = EspressoElevated)
        ) {
            DatePicker(
                state = pickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = EspressoElevated,
                    selectedDayContainerColor = AmberPrimary,
                    selectedDayContentColor = OnAmber,
                    todayContentColor = AmberPrimary,
                    todayDateBorderColor = AmberPrimary
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PropertyRowItem(
    property: NoteProperty,
    isPreviewMode: Boolean,
    existingVaultTags: List<String>,
    onUpdate: (NoteProperty) -> Unit,
    onRequestRename: () -> Unit,
    onRequestDatePicker: () -> Unit,
    onDelete: () -> Unit,
    onTagClick: (String) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isTagsKey = property.key.equals("tags", ignoreCase = true)

    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, end = 12.dp, top = 2.dp, bottom = 2.dp)
            .testTag("property_row_${property.key}")
    ) {
        // Type icon & context menu (change type / rename / delete)
        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.testTag("property_type_menu_${property.key}")
            ) {
                Icon(
                    imageVector = property.type.icon(),
                    contentDescription = "${property.key} (${property.type.label}) options",
                    tint = CopperSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = EspressoElevated
            ) {
                Text(
                    text = "TYPE",
                    style = MaterialTheme.typography.labelSmall,
                    color = UmberMuted,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                )
                PropertyType.entries.forEach { candidateType ->
                    val selected = candidateType == property.type
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = candidateType.label,
                                color = if (selected) AmberGlow else ParchmentPrimary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = candidateType.icon(),
                                contentDescription = null,
                                tint = if (selected) AmberPrimary else TaupeSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = if (selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(16.dp)) }
                        } else null,
                        onClick = {
                            menuExpanded = false
                            if (!selected) onUpdate(property.convertToType(candidateType))
                        }
                    )
                }
                HorizontalDivider(color = EspressoHairline)
                DropdownMenuItem(
                    text = { Text("Rename property", color = ParchmentPrimary) },
                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = TaupeSecondary, modifier = Modifier.size(18.dp)) },
                    onClick = {
                        menuExpanded = false
                        onRequestRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Remove property", color = TerracottaError) },
                    leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = TerracottaError, modifier = Modifier.size(18.dp)) },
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
                .width(96.dp)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onRequestRename)
                .padding(end = 8.dp)
        ) {
            Text(
                text = property.key,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = TaupeSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Value editor column tailored per type
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
        ) {
            when (property.type) {
                PropertyType.TEXT -> {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        if (property.textValue.isEmpty()) {
                            Text(
                                text = "Empty",
                                style = MaterialTheme.typography.bodyMedium,
                                color = UmberMuted
                            )
                        }
                        BasicTextField(
                            value = property.textValue,
                            onValueChange = { onUpdate(property.copy(textValue = it)) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = ParchmentPrimary),
                            cursorBrush = SolidColor(AmberPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("property_value_text_${property.key}")
                        )
                    }
                }

                PropertyType.NUMBER -> {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        if (property.numberValue.isEmpty()) {
                            Text(
                                text = "0",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = UmberMuted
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
                                color = ParchmentPrimary
                            ),
                            cursorBrush = SolidColor(AmberPrimary),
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
                            .clickable { onUpdate(property.copy(boolValue = !property.boolValue)) }
                    ) {
                        Checkbox(
                            checked = property.boolValue,
                            onCheckedChange = { onUpdate(property.copy(boolValue = it)) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = AmberPrimary,
                                checkmarkColor = OnAmber,
                                uncheckedColor = EspressoOutlineStrong
                            ),
                            modifier = Modifier.testTag("property_value_checkbox_${property.key}")
                        )
                        Text(
                            text = if (property.boolValue) "Yes" else "No",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (property.boolValue) ParchmentPrimary else UmberMuted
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
                            .background(EspressoCard)
                            .clickable(onClick = onRequestDatePicker)
                            .padding(horizontal = 11.dp, vertical = 7.dp)
                            .testTag("property_value_date_${property.key}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarToday,
                            contentDescription = null,
                            tint = if (property.dateValue.isNotBlank()) AmberPrimary else UmberMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = property.dateValue.ifBlank { "Pick date" },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = if (property.dateValue.isNotBlank()) ParchmentPrimary else UmberMuted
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
                        onItemsChange = { newItems -> onUpdate(property.copy(listValue = newItems)) },
                        onTagClick = onTagClick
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
    onItemsChange: (List<String>) -> Unit,
    onTagClick: (String) -> Unit
) {
    var draftItem by remember { mutableStateOf("") }
    var isAddingItem by remember { mutableStateOf(false) }

    fun commitItem(raw: String) {
        val clean = raw.trim().let { if (isTagsKey) it.removePrefix("#") else it }
        if (clean.isNotEmpty() && items.none { it.equals(clean, ignoreCase = true) }) {
            onItemsChange(items + clean)
        }
        draftItem = ""
    }

    val tagSuggestions = remember(draftItem, items, existingVaultTags, isTagsKey, isAddingItem) {
        if (!isTagsKey || !isAddingItem) emptyList()
        else {
            val q = draftItem.trim().removePrefix("#").lowercase(Locale.ROOT)
            val currentLower = items.map { it.lowercase(Locale.ROOT) }.toSet()
            existingVaultTags
                .filter { tag ->
                    tag.lowercase(Locale.ROOT) !in currentLower &&
                        (q.isEmpty() || tag.lowercase(Locale.ROOT).contains(q))
                }
                .take(5)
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
                        .background(if (isTagsKey) CopperContainer.copy(alpha = 0.65f) else EspressoCard)
                        .clickable(enabled = isTagsKey && isPreviewMode) {
                            onTagClick(item.removePrefix("#"))
                        }
                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Text(
                        text = if (isTagsKey) "#${item.removePrefix("#")}" else item,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isTagsKey) CopperSecondary else ParchmentPrimary,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove $item",
                        tint = if (isTagsKey) CopperSecondary else UmberMuted,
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
                        .background(EspressoElevated)
                        .clickable { isAddingItem = true }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("property_list_add_chip_$propertyKey")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = CopperSecondary, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Add", style = MaterialTheme.typography.labelSmall, color = TaupeSecondary)
                }
            }
        }

        if (isAddingItem) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(EspressoElevated)
                    .border(1.dp, AmberPrimary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(start = 10.dp, end = 2.dp)
            ) {
                Box(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                    if (draftItem.isEmpty()) {
                        Text(
                            text = if (isTagsKey) "Add tag…" else "Add value…",
                            style = MaterialTheme.typography.bodySmall,
                            color = UmberMuted
                        )
                    }
                    BasicTextField(
                        value = draftItem,
                        onValueChange = { draftItem = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = ParchmentPrimary),
                        cursorBrush = SolidColor(AmberPrimary),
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
                    Icon(Icons.Filled.Check, contentDescription = "Save item", tint = AmberPrimary, modifier = Modifier.size(18.dp))
                }
            }

            if (tagSuggestions.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    tagSuggestions.forEach { tag ->
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = CopperSecondary,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .background(EspressoCard)
                                .border(1.dp, EspressoHairline, RoundedCornerShape(999.dp))
                                .clickable { commitItem(tag) }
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
            .background(EspressoElevated.copy(alpha = 0.7f))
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
            placeholder = { Text("e.g. status, tags, due, rating") },
            singleLine = true,
            isError = isDuplicate,
            supportingText = if (isDuplicate) {
                { Text("Property \"$sanitized\" already exists.", color = TerracottaError) }
            } else null,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AmberPrimary,
                unfocusedBorderColor = EspressoOutlineStrong,
                focusedLabelColor = AmberPrimary,
                cursorColor = AmberPrimary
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
                        color = TaupeSecondary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(EspressoCard)
                            .border(1.dp, EspressoHairline, RoundedCornerShape(999.dp))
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
                        .background(if (selected) AmberContainer else EspressoCard)
                        .border(
                            1.dp,
                            if (selected) AmberPrimary else EspressoHairline,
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
                        tint = if (selected) AmberPrimary else TaupeSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = type.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (selected) AmberGlow else TaupeSecondary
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
                Text("Cancel", color = TaupeSecondary)
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { onAdd(sanitized, selectedType) },
                enabled = sanitized.isNotEmpty() && !isDuplicate,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberPrimary,
                    contentColor = OnAmber
                ),
                modifier = Modifier.testTag("add_property_confirm_button")
            ) {
                Text("Add")
            }
        }
    }
}

@Composable
private fun RenamePropertyKeyDialog(
    currentKey: String,
    existingKeys: Set<String>,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var value by remember(currentKey) { mutableStateOf(currentKey) }
    val sanitized = remember(value) { FrontmatterCodec.sanitizeKey(value) }
    val isDuplicate = sanitized.isNotEmpty() && sanitized.lowercase(Locale.ROOT) in existingKeys

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EspressoElevated,
        title = {
            Text(
                text = "Rename Property",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = ParchmentPrimary
            )
        },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                label = { Text("Property name") },
                isError = isDuplicate,
                supportingText = if (isDuplicate) {
                    { Text("That property already exists.", color = TerracottaError) }
                } else null,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AmberPrimary,
                    unfocusedBorderColor = EspressoOutlineStrong,
                    focusedLabelColor = AmberPrimary,
                    cursorColor = AmberPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(sanitized) },
                enabled = sanitized.isNotEmpty() && !isDuplicate,
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = OnAmber)
            ) {
                Text("Rename")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TaupeSecondary)
            }
        }
    )
}

private fun PropertyType.icon(): ImageVector {
    return when (this) {
        PropertyType.TEXT -> Icons.AutoMirrored.Filled.Subject
        PropertyType.LIST -> Icons.AutoMirrored.Filled.FormatListBulleted
        PropertyType.NUMBER -> Icons.Filled.Numbers
        PropertyType.CHECKBOX -> Icons.Filled.CheckBox
        PropertyType.DATE -> Icons.Filled.CalendarToday
    }
}

private fun todayIsoDate(): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return fmt.format(Date())
}

private fun utcMillisToIsoDate(utcMillis: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return fmt.format(Date(utcMillis))
}

private fun isoDateToUtcMillis(isoDate: String): Long? {
    if (!FrontmatterCodec.isIsoDate(isoDate)) return null
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return runCatching { fmt.parse(isoDate)?.time }.getOrNull()
}
