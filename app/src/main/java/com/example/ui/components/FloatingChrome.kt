package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmberTheme
import kotlin.math.abs

/** Consistent top inset for scrollable lists so first items clear the floating pill bar. */
val FLOATING_TOP_BAR_CONTENT_PADDING: Dp = 76.dp

/** Extra top inset when a secondary floating pill row sits beneath the main top pills (e.g., Editor). */
val FLOATING_EDITOR_TOP_CONTENT_PADDING: Dp = 128.dp

/** Extra bottom inset in Editor write/split modes so the last line clears the keyboard-floating toolbar. */
val FLOATING_EDITOR_BOTTOM_CONTENT_PADDING: Dp = 96.dp

/**
 * Tracks scroll direction with gentle hysteresis so floating toolbars tuck away slightly
 * on downward scroll and spring right back on upward scroll or near the top edge.
 */
@Stable
class FloatingBarScrollController(
    private val hideThresholdPx: Float,
    private val showThresholdPx: Float
) {
    var isVisible by mutableStateOf(true)
        private set

    var isScrolled by mutableStateOf(false)
        private set

    private var accumulatedDelta by mutableFloatStateOf(0f)

    fun show() {
        accumulatedDelta = 0f
        isVisible = true
    }

    fun updateScrolledState(scrolled: Boolean) {
        isScrolled = scrolled
        if (!scrolled) {
            accumulatedDelta = 0f
            isVisible = true
        }
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val delta = available.y
            if (abs(delta) < 0.5f) return Offset.Zero

            if ((delta < 0f && accumulatedDelta > 0f) || (delta > 0f && accumulatedDelta < 0f)) {
                accumulatedDelta = 0f
            }
            accumulatedDelta += delta

            if (accumulatedDelta <= -hideThresholdPx && isScrolled) {
                isVisible = false
                accumulatedDelta = 0f
            } else if (accumulatedDelta >= showThresholdPx) {
                isVisible = true
                accumulatedDelta = 0f
            }
            return Offset.Zero
        }
    }
}

@Composable
fun rememberFloatingBarScrollController(
    hideThresholdDp: Dp = 28.dp,
    showThresholdDp: Dp = 10.dp
): FloatingBarScrollController {
    val density = LocalDensity.current
    val hidePx = with(density) { hideThresholdDp.toPx() }
    val showPx = with(density) { showThresholdDp.toPx() }
    return remember(hidePx, showPx) {
        FloatingBarScrollController(hideThresholdPx = hidePx, showThresholdPx = showPx)
    }
}

/**
 * Connects a [LazyListState] to a [FloatingBarScrollController] so scrolling back near
 * the top always reveals the floating bar and strengthens/relaxes the top scrim softly.
 */
@Composable
fun rememberFloatingBarScrollController(
    listState: LazyListState,
    hideThresholdDp: Dp = 28.dp,
    showThresholdDp: Dp = 10.dp
): FloatingBarScrollController {
    val controller = rememberFloatingBarScrollController(
        hideThresholdDp = hideThresholdDp,
        showThresholdDp = showThresholdDp
    )
    val isScrolled by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 12
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { isScrolled }.collect { scrolled ->
            controller.updateScrolledState(scrolled)
        }
    }
    return controller
}

/**
 * Shared translucent soft-pill container with whisper-thin hairline border and gentle shadow.
 * Avoids heavy real-time blur shaders so scrolling stays crisp across API 24–37+.
 */
@Composable
fun FloatingPillSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(999.dp),
    shadowElevation: Dp = 4.dp,
    alphaOverride: Float? = null,
    content: @Composable () -> Unit
) {
    val palette = EmberTheme.palette
    val baseAlpha = alphaOverride ?: if (palette.isDark) 0.86f else 0.90f
    Surface(
        modifier = modifier,
        shape = shape,
        color = palette.elevated.copy(alpha = baseAlpha),
        tonalElevation = 0.dp,
        shadowElevation = shadowElevation,
        border = BorderStroke(
            width = 0.75.dp,
            color = palette.hairline.copy(alpha = if (palette.isDark) 0.78f else 0.72f)
        ),
        content = content
    )
}

/**
 * Floating top chrome overlay with a gentle edge-fade scrim and detached translucent pill groups:
 * [Leading Nav Pill]  [Title Pill]  ...  [Actions Pill]
 * plus an optional [subRow] that glides cleanly together with the top bar.
 */
@Composable
fun FloatingTopBarOverlay(
    visible: Boolean = true,
    isScrolled: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    title: @Composable () -> Unit,
    onTitleClick: (() -> Unit)? = null,
    titleTestTag: String? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    subRow: (@Composable () -> Unit)? = null,
    scrimHeight: Dp = 84.dp,
    modifier: Modifier = Modifier
) {
    val palette = EmberTheme.palette
    val scrimTopAlpha by animateFloatAsState(
        targetValue = when {
            !visible -> 0f
            isScrolled -> if (palette.isDark) 0.88f else 0.92f
            else -> if (palette.isDark) 0.60f else 0.68f
        },
        animationSpec = tween(durationMillis = 200),
        label = "floating_scrim_alpha"
    )

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        // Soft edge-fade scrim so scrolled lines vanish gracefully beneath floating pills
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(scrimHeight)
                .background(
                    Brush.verticalGradient(
                        0f to palette.canvas.copy(alpha = scrimTopAlpha),
                        0.55f to palette.canvas.copy(alpha = scrimTopAlpha * 0.42f),
                        1f to Color.Transparent
                    )
                )
        )

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) { -it } + fadeIn(tween(170)),
            exit = slideOutVertically(
                animationSpec = tween(durationMillis = 210)
            ) { -it } + fadeOut(tween(160))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (leading != null) {
                        FloatingPillSurface(
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                leading()
                            }
                        }
                    }

                    val titlePillModifier = Modifier
                        .weight(1f, fill = false)
                        .height(48.dp)
                    val titleInnerModifier = Modifier
                        .let { base ->
                            if (onTitleClick != null) base.clickable(onClick = onTitleClick) else base
                        }
                        .let { base ->
                            if (titleTestTag != null) base.testTag(titleTestTag) else base
                        }
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(horizontal = 16.dp)

                    FloatingPillSurface(modifier = titlePillModifier) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = titleInnerModifier
                        ) {
                            title()
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (actions != null) {
                        FloatingPillSurface(
                            modifier = Modifier.height(48.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .padding(horizontal = 2.dp),
                                content = actions
                            )
                        }
                    }
                }

                if (subRow != null) {
                    subRow()
                }
            }
        }
    }
}
