package com.example.ui.components

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.storage.McpPreferences
import com.example.mcp.McpForegroundService
import com.example.mcp.McpRuntimeState
import com.example.mcp.buildMcpClientConfigJson
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError
import com.example.ui.theme.UmberMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun McpSettingsSection(
    mcpPrefs: McpPreferences,
    runtimeState: McpRuntimeState,
    onToggleServer: (Boolean) -> Unit,
    onSavePort: (Int) -> Unit,
    onRotateToken: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var revealToken by remember { mutableStateOf(false) }
    var portInput by remember(mcpPrefs.port) { mutableStateOf(mcpPrefs.port.toString()) }
    var portError by remember { mutableStateOf<String?>(null) }

    val previewIp = remember(runtimeState.isRunning, runtimeState.bindUrl) {
        runtimeState.bindUrl ?: run {
            val ip = McpForegroundService.resolveLanIpv4Address() ?: "127.0.0.1"
            "http://$ip:${mcpPrefs.port}/mcp"
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleServer(true)
        } else {
            onShowMessage(context.getString(R.string.mcp_permission_needed))
        }
    }

    fun requestStartWithPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                onToggleServer(true)
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            onToggleServer(true)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        Text(
            text = stringResource(R.string.mcp_section_title),
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = UmberMuted,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(EspressoSidebar)
        ) {
            // Status + Master Toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(
                                    if (runtimeState.isRunning) SageSuccess else UmberMuted.copy(alpha = 0.6f)
                                )
                        )
                        Text(
                            text = stringResource(R.string.mcp_toggle_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = ParchmentPrimary
                        )
                        Text(
                            text = if (runtimeState.isRunning) "Running" else "Stopped",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (runtimeState.isRunning) SageSuccess else UmberMuted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (runtimeState.isRunning) SageSuccess.copy(alpha = 0.14f)
                                    else EspressoCard
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = if (runtimeState.isRunning) {
                            "Serving ${runtimeState.activeVaultName ?: "active vault"} · ${runtimeState.requestCount} req"
                        } else {
                            stringResource(R.string.mcp_toggle_subtitle)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TaupeSecondary
                    )
                }
                Switch(
                    checked = runtimeState.isRunning,
                    onCheckedChange = { shouldStart ->
                        if (shouldStart) requestStartWithPermission() else onToggleServer(false)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = OnAmber,
                        checkedTrackColor = AmberPrimary,
                        uncheckedThumbColor = TaupeSecondary,
                        uncheckedTrackColor = EspressoCard
                    ),
                    modifier = Modifier.testTag("mcp_server_toggle")
                )
            }

            // Error notice if bind failed
            runtimeState.errorMessage?.let { err ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TerracottaError.copy(alpha = 0.14f))
                        .border(0.75.dp, TerracottaError.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("mcp_error_banner")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = TerracottaError,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = TerracottaError
                    )
                }
            }

            HorizontalDivider(
                color = EspressoHairline.copy(alpha = 0.4f),
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            // Endpoint URL
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Endpoint URL",
                    style = MaterialTheme.typography.labelMedium,
                    color = UmberMuted
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(EspressoCard)
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Text(
                        text = previewIp,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = ParchmentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            copyTextToClipboard(context, "Uteku MCP URL", previewIp)
                            onShowMessage("Copied MCP endpoint URL")
                        },
                        modifier = Modifier.testTag("mcp_copy_url_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = stringResource(R.string.mcp_copy_url),
                            tint = AmberPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            HorizontalDivider(
                color = EspressoHairline.copy(alpha = 0.4f),
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            // Port control
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = portInput,
                        onValueChange = { raw ->
                            portInput = raw.filter { it.isDigit() }.take(5)
                            portError = null
                        },
                        label = { Text("Port (1024–65535)") },
                        singleLine = true,
                        isError = portError != null,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AmberPrimary,
                            unfocusedBorderColor = EspressoHairline,
                            focusedTextColor = ParchmentPrimary,
                            unfocusedTextColor = ParchmentPrimary,
                            focusedLabelColor = AmberGlow,
                            unfocusedLabelColor = UmberMuted
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mcp_port_input")
                    )
                    val parsedPort = portInput.toIntOrNull()
                    val isDirty = parsedPort != null && parsedPort != mcpPrefs.port
                    OutlinedButton(
                        onClick = {
                            val candidate = portInput.toIntOrNull()
                            if (candidate == null || candidate !in McpPreferences.MIN_MCP_PORT..McpPreferences.MAX_MCP_PORT) {
                                portError = "Use 1024–65535"
                            } else {
                                portError = null
                                onSavePort(candidate)
                            }
                        },
                        enabled = isDirty,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("mcp_save_port_button")
                    ) {
                        Text(if (runtimeState.isRunning) "Restart" else "Save")
                    }
                }
                if (portError != null) {
                    Text(
                        text = portError.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = TerracottaError
                    )
                }
            }

            HorizontalDivider(
                color = EspressoHairline.copy(alpha = 0.4f),
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            // API Bearer Token
            val displayToken = remember(mcpPrefs.apiToken, revealToken) {
                when {
                    mcpPrefs.apiToken.isBlank() -> "Generated on start"
                    revealToken -> mcpPrefs.apiToken
                    else -> "${mcpPrefs.apiToken.take(8)}••••••••••••••••"
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = null,
                        tint = AmberPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Bearer API token",
                        style = MaterialTheme.typography.labelMedium,
                        color = UmberMuted
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(EspressoCard)
                        .padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                ) {
                    Text(
                        text = displayToken,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = ParchmentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { revealToken = !revealToken },
                        enabled = mcpPrefs.apiToken.isNotBlank(),
                        modifier = Modifier.testTag("mcp_reveal_token_button")
                    ) {
                        Icon(
                            imageVector = if (revealToken) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (revealToken) "Hide token" else "Show token",
                            tint = TaupeSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            if (mcpPrefs.apiToken.isNotBlank()) {
                                copyTextToClipboard(context, "Uteku MCP Token", mcpPrefs.apiToken)
                                onShowMessage("Copied MCP API token")
                            }
                        },
                        enabled = mcpPrefs.apiToken.isNotBlank(),
                        modifier = Modifier.testTag("mcp_copy_token_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = stringResource(R.string.mcp_copy_token),
                            tint = AmberPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            if (mcpPrefs.apiToken.isBlank()) {
                                onShowMessage("Start the server once to generate your API token")
                            } else {
                                val configJson = buildMcpClientConfigJson(previewIp, mcpPrefs.apiToken)
                                copyTextToClipboard(context, "Uteku MCP Config", configJson)
                                onShowMessage("Copied MCP client config JSON")
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberPrimary,
                            contentColor = OnAmber
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("mcp_copy_config_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DataObject,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.mcp_copy_config),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onRotateToken,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("mcp_rotate_token_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.mcp_rotate_token),
                            tint = TaupeSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.mcp_scope_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = UmberMuted
                )
            }

            // Recent activity (never displays note bodies or tokens)
            if (runtimeState.recentActivity.isNotEmpty()) {
                HorizontalDivider(
                    color = EspressoHairline.copy(alpha = 0.4f),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.mcp_recent_activity),
                        style = MaterialTheme.typography.labelMedium,
                        color = UmberMuted
                    )
                    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
                    runtimeState.recentActivity.take(5).forEach { entry ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = timeFormat.format(Date(entry.timestampMs)),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = UmberMuted
                            )
                            Text(
                                text = entry.toolName,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = ParchmentPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = entry.statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (entry.isError) TerracottaError else SageSuccess,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (entry.isError) TerracottaError.copy(alpha = 0.14f)
                                        else AmberContainer.copy(alpha = 0.65f)
                                    )
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
