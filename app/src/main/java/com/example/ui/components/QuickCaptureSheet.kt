package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.parser.ShareCaptureDestination
import com.example.data.parser.SharePayload
import com.example.data.parser.TemplateItem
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
import com.example.ui.theme.TaupeSecondary

private val QUICK_CAPTURE_TAGS = listOf("reading", "idea", "quote", "work", "todo")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickCaptureSheet(
    payload: SharePayload,
    templates: List<TemplateItem>,
    onSave: (
        title: String,
        bodyText: String,
        destination: ShareCaptureDestination,
        template: TemplateItem?,
        tags: List<String>,
        openAfterSave: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(payload) { mutableStateOf(payload.suggestedTitle) }
    var bodyText by remember(payload) { mutableStateOf(payload.rawText) }
    var destination by remember(payload) { mutableStateOf(ShareCaptureDestination.NEW_INBOX) }
    var selectedTemplate by remember(payload, templates) { mutableStateOf(templates.firstOrNull()) }
    val selectedTags = remember(payload) { mutableStateListOf<String>() }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AmberPrimary,
        unfocusedBorderColor = EspressoHairline,
        focusedLabelColor = AmberPrimary,
        unfocusedLabelColor = TaupeSecondary,
        focusedTextColor = ParchmentPrimary,
        unfocusedTextColor = ParchmentPrimary,
        cursorColor = AmberPrimary
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = EspressoSidebar,
        contentColor = ParchmentPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.BookmarkAdd, contentDescription = null, tint = AmberPrimary)
                Column {
                    Text(
                        text = "Quick Capture to Vault",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ParchmentPrimary
                    )
                    Text(
                        text = "100% local Markdown capture",
                        style = MaterialTheme.typography.bodySmall,
                        color = TaupeSecondary
                    )
                }
            }

            payload.extractedUrl?.let { url ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(EspressoCanvas)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(16.dp))
                    Text(
                        text = url,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = AmberPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Note Title") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_capture_title_input")
            )

            OutlinedTextField(
                value = bodyText,
                onValueChange = { bodyText = it },
                label = { Text("Captured Text / Quote") },
                minLines = 3,
                maxLines = 6,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_capture_body_input")
            )

            // Destination Pills
            Text("DESTINATION", style = MaterialTheme.typography.labelMedium, color = TaupeSecondary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShareCaptureDestination.entries.forEach { dest ->
                    val selected = destination == dest
                    FilterChip(
                        selected = selected,
                        onClick = { destination = dest },
                        label = { Text(dest.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberContainer,
                            selectedLabelColor = AmberGlow,
                            containerColor = EspressoCanvas,
                            labelColor = TaupeSecondary
                        ),
                        border = null,
                        modifier = Modifier.testTag("capture_dest_${dest.name}")
                    )
                }
            }

            if (destination == ShareCaptureDestination.TEMPLATE_NOTE && templates.isNotEmpty()) {
                Text("TEMPLATE", style = MaterialTheme.typography.labelMedium, color = TaupeSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    templates.forEach { item ->
                        val isChosen = selectedTemplate?.id == item.id
                        FilterChip(
                            selected = isChosen,
                            onClick = { selectedTemplate = item },
                            label = { Text(item.title) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberContainer,
                                selectedLabelColor = AmberGlow,
                                containerColor = EspressoCanvas,
                                labelColor = TaupeSecondary
                            ),
                            border = null
                        )
                    }
                }
            }

            // Quick Tags
            Text("TAGS", style = MaterialTheme.typography.labelMedium, color = TaupeSecondary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QUICK_CAPTURE_TAGS.forEach { tag ->
                    val active = tag in selectedTags
                    FilterChip(
                        selected = active,
                        onClick = {
                            if (active) selectedTags.remove(tag) else selectedTags.add(tag)
                        },
                        label = { Text("#$tag") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberContainer,
                            selectedLabelColor = AmberGlow,
                            containerColor = EspressoCanvas,
                            labelColor = TaupeSecondary
                        ),
                        border = null
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        onSave(
                            title,
                            bodyText,
                            destination,
                            selectedTemplate,
                            selectedTags.toList(),
                            true
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_capture_save_open_button")
                ) {
                    Text("Save & Open", color = ParchmentPrimary)
                }
                Button(
                    onClick = {
                        onSave(
                            title,
                            bodyText,
                            destination,
                            selectedTemplate,
                            selectedTags.toList(),
                            false
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberPrimary,
                        contentColor = OnAmber
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_capture_save_button")
                ) {
                    Text("Save to Vault")
                }
            }
        }
    }
}
