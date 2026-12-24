package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.filled.Article
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.state.WorkspaceDestination
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.EspressoElevated
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.TaupeSecondary

@Composable
fun FloatingBottomPillBar(
    currentDestination: WorkspaceDestination,
    onNavigate: (WorkspaceDestination) -> Unit,
    onOpenQuickSwitcher: () -> Unit,
    onNewNote: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Main navigation pill capsule
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = EspressoElevated.copy(alpha = 0.96f),
                shadowElevation = 10.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .border(1.dp, EspressoHairline, RoundedCornerShape(999.dp))
                    .testTag("floating_bottom_pill_bar")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    PillNavItem(
                        label = "Notes",
                        icon = if (currentDestination == WorkspaceDestination.NOTES) Icons.Filled.Article else Icons.Outlined.Article,
                        selected = currentDestination == WorkspaceDestination.NOTES,
                        testTag = "pill_nav_notes",
                        onClick = { onNavigate(WorkspaceDestination.NOTES) }
                    )
                    PillNavItem(
                        label = "Graph",
                        icon = if (currentDestination == WorkspaceDestination.GRAPH) Icons.Filled.Hub else Icons.Outlined.Hub,
                        selected = currentDestination == WorkspaceDestination.GRAPH,
                        testTag = "pill_nav_graph",
                        onClick = { onNavigate(WorkspaceDestination.GRAPH) }
                    )
                    PillNavItem(
                        label = "Tags",
                        icon = if (currentDestination == WorkspaceDestination.TAGS) Icons.Filled.Tag else Icons.Outlined.Tag,
                        selected = currentDestination == WorkspaceDestination.TAGS,
                        testTag = "pill_nav_tags",
                        onClick = { onNavigate(WorkspaceDestination.TAGS) }
                    )
                    PillNavItem(
                        label = "Find",
                        icon = Icons.Filled.Search,
                        selected = false,
                        testTag = "pill_nav_search",
                        onClick = onOpenQuickSwitcher
                    )
                }
            }

            // Companion circular New Note button
            Surface(
                onClick = onNewNote,
                shape = CircleShape,
                color = AmberPrimary,
                contentColor = OnAmber,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .size(56.dp)
                    .testTag("pill_new_note_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "New note",
                        tint = OnAmber,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PillNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) AmberContainer else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) AmberGlow else TaupeSecondary,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pill_fg"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = ParchmentPrimary.copy(alpha = 0.14f)),
                onClick = onClick
            )
            .padding(horizontal = if (selected) 14.dp else 12.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            if (selected) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = contentColor,
                    maxLines = 1
                )
            }
        }
    }
}
