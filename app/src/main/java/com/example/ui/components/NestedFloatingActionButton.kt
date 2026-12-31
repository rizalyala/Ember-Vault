package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.EmberTheme
import com.example.ui.theme.PlusJakartaSansFontFamily

@Composable
fun NestedFloatingActionButton(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onNewNote: () -> Unit,
    onDailyNote: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EmberTheme.palette
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nested_fab_rotation"
    )

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.canvas.copy(alpha = 0.52f))
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onExpandedChange(false) }
                    )
                    .testTag("nested_fab_scrim")
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(end = 18.dp, bottom = 18.dp)
        ) {
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + slideInVertically { it / 2 } + scaleIn(initialScale = 0.92f),
                exit = fadeOut() + slideOutVertically { it / 2 } + scaleOut(targetScale = 0.92f)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NestedFabActionPill(
                        label = "Search",
                        icon = Icons.Filled.Search,
                        iconTint = palette.secondary,
                        iconContainer = palette.sidebar,
                        testTag = "nested_fab_action_search",
                        onClick = {
                            onExpandedChange(false)
                            onSearch()
                        }
                    )
                    NestedFabActionPill(
                        label = "Daily Note",
                        icon = Icons.Filled.Today,
                        iconTint = palette.primary,
                        iconContainer = palette.sidebar,
                        testTag = "nested_fab_action_daily_note",
                        onClick = {
                            onExpandedChange(false)
                            onDailyNote()
                        }
                    )
                    NestedFabActionPill(
                        label = "New Note",
                        icon = Icons.Filled.NoteAdd,
                        iconTint = palette.onPrimary,
                        iconContainer = palette.primary,
                        testTag = "nested_fab_action_new_note",
                        onClick = {
                            onExpandedChange(false)
                            onNewNote()
                        }
                    )
                }
            }

            Surface(
                onClick = { onExpandedChange(!expanded) },
                shape = RoundedCornerShape(16.dp),
                color = palette.primary,
                contentColor = palette.onPrimary,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .size(56.dp)
                    .testTag("nested_fab_toggle")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(
                            if (expanded) R.string.cd_nested_fab_close else R.string.cd_nested_fab_open
                        ),
                        tint = palette.onPrimary,
                        modifier = Modifier
                            .size(24.dp)
                            .rotate(rotation)
                    )
                }
            }
        }
    }
}

@Composable
private fun NestedFabActionPill(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    iconContainer: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = EmberTheme.palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(999.dp),
            color = palette.elevated,
            border = BorderStroke(0.75.dp, palette.hairline),
            shadowElevation = 1.dp,
            modifier = Modifier.height(48.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(start = 16.dp, end = 8.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Medium
                    ),
                    color = palette.inkPrimary
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(iconContainer)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
