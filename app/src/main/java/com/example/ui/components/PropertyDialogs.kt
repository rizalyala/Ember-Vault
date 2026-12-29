package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.parser.FrontmatterCodec
import com.example.data.parser.NoteProperty
import com.example.ui.theme.EmberTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
internal fun RawYamlEditorPane(
    rawYamlDraft: String,
    validationError: String?,
    onDraftChange: (String) -> Unit,
    onRevert: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EmberTheme.palette

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("properties_raw_yaml_pane")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 110.dp, max = 260.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.canvas.copy(alpha = 0.85f))
                .border(
                    width = 1.dp,
                    color = if (validationError != null) palette.error else palette.hairline,
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(12.dp)
        ) {
            if (rawYamlDraft.isEmpty()) {
                Text(
                    text = "tags: [notes, ideas]\nstatus: draft\ndue: 2026-12-31",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = palette.inkMuted.copy(alpha = 0.65f)
                )
            }
            BasicTextField(
                value = rawYamlDraft,
                onValueChange = onDraftChange,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = palette.inkPrimary
                ),
                cursorBrush = SolidColor(palette.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("properties_raw_yaml_input")
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (validationError != null) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = if (validationError != null) palette.error else palette.success,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = validationError ?: "Valid YAML · synced",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (validationError != null) palette.error else palette.inkSecondary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (validationError != null) {
                    TextButton(
                        onClick = onRevert,
                        modifier = Modifier.testTag("properties_raw_yaml_revert")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Undo,
                            contentDescription = null,
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Revert", color = palette.inkSecondary)
                    }
                }
                TextButton(
                    onClick = onDone,
                    enabled = validationError == null,
                    modifier = Modifier.testTag("properties_raw_yaml_done")
                ) {
                    Text(
                        text = "Form view",
                        color = if (validationError == null) palette.primary else palette.inkMuted,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PropertyDatePickerDialog(
    property: NoteProperty,
    onSaveDate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EmberTheme.palette
    val initialMillis = remember(property.dateValue) { isoDateToUtcMillis(property.dateValue) }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val selected = pickerState.selectedDateMillis
                    if (selected != null) {
                        onSaveDate(utcMillisToIsoDate(selected))
                    }
                    onDismiss()
                }
            ) {
                Text("Save", color = palette.primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        onSaveDate(todayIsoDate())
                        onDismiss()
                    }
                ) {
                    Text("Today", color = palette.secondary)
                }
                if (property.dateValue.isNotBlank()) {
                    TextButton(
                        onClick = {
                            onSaveDate("")
                            onDismiss()
                        }
                    ) {
                        Text("Clear", color = palette.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = palette.inkSecondary)
                }
            }
        },
        colors = DatePickerDefaults.colors(containerColor = palette.elevated)
    ) {
        DatePicker(
            state = pickerState,
            colors = DatePickerDefaults.colors(
                containerColor = palette.elevated,
                selectedDayContainerColor = palette.primary,
                selectedDayContentColor = palette.onPrimary,
                todayContentColor = palette.primary,
                todayDateBorderColor = palette.primary
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PropertyDateTimePickerFlow(
    property: NoteProperty,
    onSaveDateTime: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EmberTheme.palette
    val initialParts = remember(property.dateTimeValue) { parseIsoDateTimeParts(property.dateTimeValue) }
    var step by remember { mutableIntStateOf(0) } // 0 = Date, 1 = Time
    var pickedDateIso by remember { mutableStateOf(initialParts.dateIso) }

    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = remember(pickedDateIso) { isoDateToUtcMillis(pickedDateIso) }
    )
    val timeState = rememberTimePickerState(
        initialHour = initialParts.hour,
        initialMinute = initialParts.minute,
        is24Hour = true
    )

    if (step == 0) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { millis ->
                            pickedDateIso = utcMillisToIsoDate(millis)
                        }
                        step = 1
                    }
                ) {
                    Text("Next", color = palette.primary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            onSaveDateTime(nowIsoDateTime())
                            onDismiss()
                        }
                    ) {
                        Text("Now", color = palette.secondary)
                    }
                    if (property.dateTimeValue.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onSaveDateTime("")
                                onDismiss()
                            }
                        ) {
                            Text("Clear", color = palette.error)
                        }
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.inkSecondary)
                    }
                }
            },
            colors = DatePickerDefaults.colors(containerColor = palette.elevated)
        ) {
            DatePicker(
                state = dateState,
                colors = DatePickerDefaults.colors(
                    containerColor = palette.elevated,
                    selectedDayContainerColor = palette.primary,
                    selectedDayContentColor = palette.onPrimary,
                    todayContentColor = palette.primary,
                    todayDateBorderColor = palette.primary
                )
            )
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = palette.elevated,
            title = {
                Text(
                    text = "Select time ($pickedDateIso)",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.inkPrimary
                )
            },
            text = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TimePicker(
                        state = timeState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = palette.card,
                            selectorColor = palette.primary,
                            containerColor = palette.elevated,
                            timeSelectorSelectedContainerColor = palette.primaryContainer,
                            timeSelectorUnselectedContainerColor = palette.card,
                            timeSelectorSelectedContentColor = palette.primaryInk,
                            timeSelectorUnselectedContentColor = palette.inkPrimary
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val hh = String.format(Locale.US, "%02d", timeState.hour)
                        val mm = String.format(Locale.US, "%02d", timeState.minute)
                        onSaveDateTime("${pickedDateIso}T$hh:$mm")
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary
                    )
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { step = 0 }) {
                        Text("Date", color = palette.secondary)
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = palette.inkSecondary)
                    }
                }
            }
        )
    }
}

@Composable
internal fun RenamePropertyKeyDialog(
    currentKey: String,
    existingKeys: Set<String>,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = EmberTheme.palette
    var value by remember(currentKey) { mutableStateOf(currentKey) }
    val sanitized = remember(value) { FrontmatterCodec.sanitizeKey(value) }
    val isDuplicate = sanitized.isNotEmpty() && sanitized.lowercase(Locale.ROOT) in existingKeys

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.elevated,
        title = {
            Text(
                text = "Rename Property",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = palette.inkPrimary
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
                    { Text("That property already exists.", color = palette.error) }
                } else null,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.primary,
                    unfocusedBorderColor = palette.outlineStrong,
                    focusedLabelColor = palette.primary,
                    cursorColor = palette.primary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(sanitized) },
                enabled = sanitized.isNotEmpty() && !isDuplicate,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                )
            ) {
                Text("Rename")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.inkSecondary)
            }
        }
    )
}

internal data class DateTimeParts(
    val dateIso: String,
    val hour: Int,
    val minute: Int
)

internal fun formatDateTimeDisplay(raw: String): String {
    if (raw.isBlank()) return "Pick date & time"
    val normalized = FrontmatterCodec.normalizeIsoDateTime(raw)
    return normalized.replace('T', ' ')
}

internal fun todayIsoDate(): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return fmt.format(Date())
}

internal fun nowIsoDateTime(): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
    return fmt.format(Date())
}

internal fun utcMillisToIsoDate(utcMillis: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return fmt.format(Date(utcMillis))
}

internal fun isoDateToUtcMillis(isoDate: String): Long? {
    if (!FrontmatterCodec.isIsoDate(isoDate)) return null
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return runCatching { fmt.parse(isoDate)?.time }.getOrNull()
}

private fun parseIsoDateTimeParts(raw: String): DateTimeParts {
    val normalized = FrontmatterCodec.normalizeIsoDateTime(raw)
    val match = Regex("""^(\d{4}-\d{2}-\d{2})T(\d{2}):(\d{2})""").find(normalized)
    if (match != null) {
        return DateTimeParts(
            dateIso = match.groupValues[1],
            hour = match.groupValues[2].toIntOrNull()?.coerceIn(0, 23) ?: 9,
            minute = match.groupValues[3].toIntOrNull()?.coerceIn(0, 59) ?: 0
        )
    }
    val cal = Calendar.getInstance()
    return DateTimeParts(
        dateIso = todayIsoDate(),
        hour = cal.get(Calendar.HOUR_OF_DAY),
        minute = cal.get(Calendar.MINUTE)
    )
}
