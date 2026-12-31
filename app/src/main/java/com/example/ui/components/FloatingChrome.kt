package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmberTheme

/**
 * Crisp, flat, non-overlapping top header used across all workspace screens.
 * Sits in a Column *above* scrollable content so text is never obscured beneath floating chrome.
 */
@Composable
fun DockedTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    titleTestTag: String? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    showDivider: Boolean = true
) {
    val palette = EmberTheme.palette

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.canvas),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .height(56.dp)
                .padding(horizontal = 6.dp)
        ) {
            if (leading != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    leading()
                }
            } else {
                Spacer(Modifier.width(12.dp))
            }

            val titleModifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .let { base ->
                    if (onTitleClick != null) base.clickable(onClick = onTitleClick) else base
                }
                .let { base ->
                    if (titleTestTag != null) base.testTag(titleTestTag) else base
                }
                .padding(horizontal = 6.dp)

            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = titleModifier
            ) {
                title()
            }

            if (actions != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                    content = actions
                )
            } else {
                Spacer(Modifier.width(8.dp))
            }
        }

        if (showDivider) {
            HorizontalDivider(
                thickness = 0.75.dp,
                color = palette.hairline.copy(alpha = if (palette.isDark) 0.75f else 0.85f)
            )
        }
    }
}

/**
 * Lightweight flat pill container for canvas overlays (e.g., Graph bottom scope control)
 * using a crisp hairline border instead of heavy translucent layering or drop shadows.
 */
@Composable
fun FloatingPillSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(999.dp),
    shadowElevation: Dp = 1.dp,
    alphaOverride: Float? = null,
    content: @Composable () -> Unit
) {
    val palette = EmberTheme.palette
    val baseAlpha = alphaOverride ?: 0.96f
    Surface(
        modifier = modifier,
        shape = shape,
        color = palette.elevated.copy(alpha = baseAlpha),
        tonalElevation = 0.dp,
        shadowElevation = shadowElevation,
        border = BorderStroke(
            width = 0.75.dp,
            color = palette.hairline
        ),
        content = content
    )
}
