package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.parser.TemplateItem
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TextPromptDialog(
    title: String,
    label: String,
    confirmText: String,
    initialValue: String = "",
    secondaryLabel: String? = null,
    secondaryInitialValue: String = "",
    supportingNote: String? = null,
    templates: List<TemplateItem> = emptyList(),
    onConfirmWithTemplate: ((primary: String, secondary: String, template: TemplateItem?) -> Unit)? = null,
    onConfirm: (primary: String, secondary: String) -> Unit,
    onDismiss: () -> Unit
) {
    var primary by remember(initialValue) { mutableStateOf(initialValue) }
    var secondary by remember(secondaryInitialValue) { mutableStateOf(secondaryInitialValue) }
    var chosenTemplate by remember { mutableStateOf<TemplateItem?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AmberPrimary,
        unfocusedBorderColor = EspressoHairline,
        focusedLabelColor = AmberPrimary,
        unfocusedLabelColor = TaupeSecondary,
        focusedTextColor = ParchmentPrimary,
        unfocusedTextColor = ParchmentPrimary,
        cursorColor = AmberPrimary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EspressoCard,
        titleContentColor = ParchmentPrimary,
        textContentColor = TaupeSecondary,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = primary,
                    onValueChange = { primary = it },
                    label = { Text(label) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_primary_input")
                )
                if (secondaryLabel != null) {
                    OutlinedTextField(
                        value = secondary,
                        onValueChange = { secondary = it },
                        label = { Text(secondaryLabel) },
                        singleLine = true,
                        placeholder = { Text("e.g. Notes or Projects") },
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_secondary_input")
                    )
                }
                if (templates.isNotEmpty() && onConfirmWithTemplate != null) {
                    Text(
                        text = "Template (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = TaupeSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = chosenTemplate == null,
                            onClick = { chosenTemplate = null },
                            label = { Text("Blank") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberContainer,
                                selectedLabelColor = AmberGlow,
                                containerColor = EspressoSidebar,
                                labelColor = TaupeSecondary
                            ),
                            border = null
                        )
                        templates.forEach { tpl ->
                            FilterChip(
                                selected = chosenTemplate?.id == tpl.id,
                                onClick = { chosenTemplate = tpl },
                                label = { Text(tpl.title) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AmberContainer,
                                    selectedLabelColor = AmberGlow,
                                    containerColor = EspressoSidebar,
                                    labelColor = TaupeSecondary
                                ),
                                border = null
                            )
                        }
                    }
                }
                if (supportingNote != null) {
                    Text(
                        text = supportingNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = TaupeSecondary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (primary.isNotBlank()) {
                        if (onConfirmWithTemplate != null) {
                            onConfirmWithTemplate(primary.trim(), secondary.trim(), chosenTemplate)
                        } else {
                            onConfirm(primary.trim(), secondary.trim())
                        }
                    }
                },
                enabled = primary.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberPrimary,
                    contentColor = OnAmber
                ),
                modifier = Modifier.testTag("dialog_confirm_button")
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TaupeSecondary)
            }
        }
    )
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmText: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EspressoCard,
        titleContentColor = ParchmentPrimary,
        textContentColor = TaupeSecondary,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) TerracottaError else AmberPrimary,
                    contentColor = OnAmber
                ),
                modifier = Modifier.testTag("confirm_dialog_button")
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TaupeSecondary)
            }
        }
    )
}
