package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.FLOATING_TOP_BAR_CONTENT_PADDING
import com.example.ui.components.FloatingTopBarOverlay
import com.example.ui.components.rememberFloatingBarScrollController
import com.example.ui.state.VaultUiState
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.EspressoCanvas
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.UmberMuted

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagsBrowserScreen(
    state: VaultUiState,
    showMenuButton: Boolean,
    isRightSidebarOpen: Boolean = false,
    onOpenDrawer: () -> Unit,
    onToggleRightSidebar: () -> Unit = {},
    onSelectTag: (String) -> Unit,
    onOpenQuickSwitcher: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val barController = rememberFloatingBarScrollController(listState)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EspressoCanvas)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (state.tags.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.align(Alignment.Center).padding(32.dp)
                ) {
                    Icon(Icons.Filled.Tag, contentDescription = null, tint = UmberMuted, modifier = Modifier.size(44.dp))
                    Text("No tags yet", style = MaterialTheme.typography.headlineSmall, color = ParchmentPrimary)
                    Text(
                        "Add #tags inline or inside YAML frontmatter to organize notes across folders.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TaupeSecondary
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .nestedScroll(barController.nestedScrollConnection),
                    contentPadding = PaddingValues(top = FLOATING_TOP_BAR_CONTENT_PADDING, bottom = 116.dp)
                ) {
                    item {
                        Text(
                            text = "${state.tags.size} unique tags indexed across ${state.notes.size} notes",
                            style = MaterialTheme.typography.labelSmall,
                            color = UmberMuted,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                    }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            state.tags.forEach { tc ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(AmberContainer.copy(alpha = 0.72f))
                                        .clickable { onSelectTag(tc.tag) }
                                        .padding(horizontal = 13.dp, vertical = 9.dp)
                                        .testTag("tag_chip_${tc.tag}")
                                ) {
                                    Text("#${tc.tag}", style = MaterialTheme.typography.labelLarge, color = AmberGlow)
                                    Spacer(Modifier.width(6.dp))
                                    Text(tc.count.toString(), style = MaterialTheme.typography.labelSmall, color = TaupeSecondary)
                                }
                            }
                        }
                        HorizontalDivider(
                            color = EspressoHairline,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    item {
                        Text(
                            text = "INDEX",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = PlusJakartaSansFontFamily,
                                letterSpacing = 1.2.sp
                            ),
                            color = UmberMuted,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp)
                        )
                    }
                    itemsIndexed(state.tags, key = { _, it -> "tag_row_${it.tag}" }) { idx, tc ->
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectTag(tc.tag) }
                                    .padding(horizontal = 20.dp, vertical = 15.dp)
                            ) {
                                Icon(Icons.Filled.Tag, contentDescription = null, tint = CopperSecondary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = tc.tag,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ParchmentPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${tc.count} notes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = UmberMuted
                                )
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = UmberMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (idx < state.tags.lastIndex) {
                                HorizontalDivider(
                                    color = EspressoHairline,
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingTopBarOverlay(
            visible = barController.isVisible,
            isScrolled = barController.isScrolled,
            leading = if (showMenuButton) {
                {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.cd_open_sidebar),
                            tint = ParchmentPrimary
                        )
                    }
                }
            } else null,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Tags",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ParchmentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.tags.isNotEmpty()) {
                        Text(
                            text = "${state.tags.size}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = AmberGlow,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(AmberContainer.copy(alpha = 0.85f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            },
            actions = {
                IconButton(
                    onClick = onOpenQuickSwitcher,
                    modifier = Modifier.testTag("tags_quick_switcher_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Quick switcher",
                        tint = ParchmentPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onToggleRightSidebar,
                    modifier = Modifier.testTag("tags_toggle_context_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ViewSidebar,
                        contentDescription = stringResource(R.string.cd_open_context_sidebar),
                        tint = if (isRightSidebarOpen) AmberPrimary else TaupeSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}
