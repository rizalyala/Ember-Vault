package com.example.ui.screens

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import com.example.ui.components.FloatingPillSurface
import com.example.ui.components.FloatingTopBarOverlay
import com.example.ui.state.GraphFilterState
import com.example.ui.state.VaultUiState
import com.example.ui.theme.EmberPalette
import com.example.ui.theme.EmberTheme
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

private const val DOUBLE_TAP_TIMEOUT_MS = 280L
private const val DOUBLE_TAP_SLOP_DP = 36f

@Composable
fun GraphViewScreen(
    state: VaultUiState,
    allLinks: List<NoteLinkEntity>,
    showMenuButton: Boolean,
    isRightSidebarOpen: Boolean = false,
    onOpenDrawer: () -> Unit,
    onToggleRightSidebar: () -> Unit = {},
    onOpenNote: (NoteEntity) -> Unit,
    onCreateUnresolvedNote: (String) -> Unit,
    onUpdateFilter: ((GraphFilterState) -> GraphFilterState) -> Unit,
    onOpenQuickSwitcher: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = EmberTheme.palette
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val filter = state.graphFilter
    var showFilterPanel by remember { mutableStateOf(false) }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }
    var localCenterOverrideId by remember { mutableStateOf<String?>(null) }

    val effectiveLocalCenterId = remember(localCenterOverrideId, state.activeNote?.id, state.notes) {
        when {
            localCenterOverrideId != null && state.notes.any { it.id == localCenterOverrideId } -> localCenterOverrideId
            state.activeNote != null -> state.activeNote.id
            else -> state.notes.firstOrNull()?.id
        }
    }

    var physicsEnergy by remember { mutableFloatStateOf(1f) }
    var frameTick by remember { mutableIntStateOf(0) }

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var draggedNodeId by remember { mutableStateOf<String?>(null) }
    var pendingAutoFit by remember { mutableStateOf(true) }

    // Build filtered nodes & edges
    val (nodes, edges) = remember(state.notes, allLinks, state.noteTagsMap, filter, effectiveLocalCenterId) {
        buildGraphData(state.notes, allLinks, state.noteTagsMap, filter, effectiveLocalCenterId)
    }

    // Actual top-level folders represented in the vault for dynamic interactive legend
    val vaultFolderBuckets = remember(state.notes) {
        val counts = linkedMapOf<String, Int>()
        state.notes.forEach { note ->
            val top = topFolderOf(note.folderPath)
            counts[top] = (counts[top] ?: 0) + 1
        }
        counts.entries
            .sortedWith(compareBy<Map.Entry<String, Int>> { it.key.isNotEmpty() }.thenByDescending { it.value })
            .map { it.key to it.value }
    }

    val adjacency = remember(edges) {
        val map = mutableMapOf<String, MutableSet<String>>()
        edges.forEach { edge ->
            map.getOrPut(edge.sourceId) { mutableSetOf() }.add(edge.targetId)
            map.getOrPut(edge.targetId) { mutableSetOf() }.add(edge.sourceId)
        }
        map
    }

    val positions = remember { mutableStateMapOf<String, NodePhysicsState>() }

    // Seed positions whenever the visible node set changes
    LaunchedEffect(nodes, filter.localOnly, effectiveLocalCenterId) {
        seedInitialPositions(
            nodes = nodes,
            positions = positions,
            centerNodeId = if (filter.localOnly) effectiveLocalCenterId else null
        )
        if (selectedNodeId != null && nodes.none { it.id == selectedNodeId }) {
            selectedNodeId = null
        }
        physicsEnergy = 1f
        frameTick++
        pendingAutoFit = true
    }

    fun animateCameraTo(targetZoom: Float, targetPan: Offset) {
        val startZoom = zoomScale
        val startPan = panOffset
        scope.launch {
            val steps = 16
            for (i in 1..steps) {
                val t = i / steps.toFloat()
                val eased = 1f - (1f - t) * (1f - t) * (1f - t)
                zoomScale = startZoom + (targetZoom - startZoom) * eased
                panOffset = Offset(
                    x = startPan.x + (targetPan.x - startPan.x) * eased,
                    y = startPan.y + (targetPan.y - startPan.y) * eased
                )
                delay(14L)
            }
        }
    }

    fun fitToViewport(animated: Boolean = true) {
        if (viewportSize.width == 0 || viewportSize.height == 0 || nodes.isEmpty()) return
        val paddingPx = with(density) { 64.dp.toPx() }
        val fit = computeFitTransform(
            bounds = computeGraphBounds(nodes, positions),
            viewportWidthPx = viewportSize.width.toFloat(),
            viewportHeightPx = viewportSize.height.toFloat(),
            paddingPx = paddingPx
        )
        val targetPan = Offset(fit.panX, fit.panY)
        if (animated) {
            animateCameraTo(fit.zoom, targetPan)
        } else {
            zoomScale = fit.zoom
            panOffset = targetPan
        }
    }

    // Damped force-directed physics loop
    LaunchedEffect(nodes, edges, physicsEnergy > 0.01f, draggedNodeId, filter.localOnly, effectiveLocalCenterId) {
        if (nodes.isEmpty()) return@LaunchedEffect
        var lastTime = 0L
        var settledFrames = 0
        while (physicsEnergy > 0.015f || draggedNodeId != null) {
            withFrameNanos { now ->
                if (lastTime == 0L) lastTime = now
                val dt = ((now - lastTime) / 1_000_000_000f).coerceIn(0.008f, 0.032f)
                lastTime = now
                physicsEnergy = stepGraphPhysics(
                    nodes = nodes,
                    edges = edges,
                    positions = positions,
                    draggedNodeId = draggedNodeId,
                    pinnedCenterId = if (filter.localOnly) effectiveLocalCenterId else null,
                    dt = dt
                )
                frameTick++
                settledFrames++
                if (pendingAutoFit && settledFrames >= 22 && draggedNodeId == null) {
                    pendingAutoFit = false
                    fitToViewport(animated = true)
                }
            }
        }
        if (pendingAutoFit && draggedNodeId == null) {
            pendingAutoFit = false
            fitToViewport(animated = true)
        }
    }

    val selectedNode = remember(selectedNodeId, nodes) {
        nodes.firstOrNull { it.id == selectedNodeId }
    }

    val hasNonDefaultFilters = filter.localOnly ||
        !filter.showOrphans ||
        !filter.showUnresolved ||
        !filter.showLabels ||
        filter.tagFilter != null ||
        filter.folderFilter != null

    // Keep latest references for single unified gesture handler so drags never cancel mid-gesture
    val latestNodes by rememberUpdatedState(nodes)
    val latestZoom by rememberUpdatedState(zoomScale)
    val latestPan by rememberUpdatedState(panOffset)
    val latestViewport by rememberUpdatedState(viewportSize)
    val latestOnOpenNote by rememberUpdatedState(onOpenNote)
    val latestOnCreateMissing by rememberUpdatedState(onCreateUnresolvedNote)

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }
    val labelBgPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val labelBgRect = remember { RectF() }
    val arrowPath = remember { Path() }

    val activeNoteId = state.activeNote?.id
    val localCenterId = if (filter.localOnly) effectiveLocalCenterId else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { newSize ->
                    if (viewportSize != newSize) {
                        viewportSize = newSize
                        if (pendingAutoFit && nodes.isNotEmpty()) {
                            fitToViewport(animated = false)
                        }
                    }
                }
        ) {
            val touchSlopPx = with(density) { 8.dp.toPx() }
            val doubleTapSlopPx = with(density) { DOUBLE_TAP_SLOP_DP.dp.toPx() }
            val minHitRadiusPx = with(density) { 26.dp.toPx() }
            val densityPx = density.density
            var lastTapTimeMs by remember { mutableStateOf(0L) }
            var lastTapPos by remember { mutableStateOf(Offset.Zero) }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        fun toWorld(screenPos: Offset): Offset {
                            val center = Offset(latestViewport.width / 2f, latestViewport.height / 2f)
                            return Offset(
                                x = (screenPos.x - center.x - latestPan.x) / latestZoom,
                                y = (screenPos.y - center.y - latestPan.y) / latestZoom
                            )
                        }

                        fun hitTestNode(worldPos: Offset): GraphNodeData? {
                            val baseHitWorld = minHitRadiusPx / latestZoom.coerceAtLeast(0.45f)
                            return latestNodes.asReversed().firstOrNull { node ->
                                val p = positions[node.id] ?: return@firstOrNull false
                                val r = nodeRadiusDp(node.degree, node.isUnresolved) * densityPx
                                hypot(worldPos.x - p.x, worldPos.y - p.y) <= max(r + 12f, baseHitWorld)
                            }
                        }

                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            val downPos = firstDown.position
                            val downHit = hitTestNode(toWorld(downPos))
                            var isMultiTouch = false
                            var movedBeyondSlop = false
                            var activeDragId: String? = null

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break

                                if (pressed.size >= 2) {
                                    isMultiTouch = true
                                    if (activeDragId != null) {
                                        activeDragId = null
                                        draggedNodeId = null
                                    }
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    val center = Offset(latestViewport.width / 2f, latestViewport.height / 2f)

                                    val oldZoom = latestZoom
                                    val newZoom = (oldZoom * zoomChange).coerceIn(0.35f, 3.0f)
                                    val scaleRatio = newZoom / oldZoom

                                    // Anchor pinch zoom cleanly around the user's fingers
                                    val centroidOffset = centroid - center
                                    val newPan = centroidOffset - (centroidOffset - latestPan) * scaleRatio + panChange
                                    zoomScale = newZoom
                                    panOffset = newPan
                                    pendingAutoFit = false
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                } else if (!isMultiTouch) {
                                    val change = pressed.first()
                                    val delta = change.position - change.previousPosition
                                    val totalDist = (change.position - downPos).getDistance()
                                    if (!movedBeyondSlop && totalDist > touchSlopPx) {
                                        movedBeyondSlop = true
                                        if (downHit != null) {
                                            activeDragId = downHit.id
                                            draggedNodeId = downHit.id
                                            selectedNodeId = downHit.id
                                            physicsEnergy = 1f
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        pendingAutoFit = false
                                    }
                                    if (movedBeyondSlop) {
                                        if (activeDragId != null) {
                                            positions[activeDragId]?.let {
                                                it.x += delta.x / latestZoom
                                                it.y += delta.y / latestZoom
                                                it.vx = 0f
                                                it.vy = 0f
                                            }
                                            physicsEnergy = 1f
                                            frameTick++
                                        } else {
                                            panOffset += delta
                                        }
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            }

                            if (activeDragId != null) {
                                draggedNodeId = null
                            } else if (!movedBeyondSlop && !isMultiTouch) {
                                val now = System.currentTimeMillis()
                                val isDoubleTap = (now - lastTapTimeMs) <= DOUBLE_TAP_TIMEOUT_MS &&
                                    (downPos - lastTapPos).getDistance() <= doubleTapSlopPx
                                lastTapTimeMs = now
                                lastTapPos = downPos

                                if (isDoubleTap) {
                                    if (downHit != null) {
                                        if (downHit.note != null) latestOnOpenNote(downHit.note)
                                        else latestOnCreateMissing(downHit.label)
                                    } else {
                                        fitToViewport(animated = true)
                                    }
                                    lastTapTimeMs = 0L
                                } else {
                                    selectedNodeId = downHit?.id
                                }
                            }
                        }
                    }
                    .testTag("graph_canvas")
            ) {
                // Observe physics ticks cleanly inside draw scope
                val _tick = frameTick
                val center = Offset(size.width / 2f, size.height / 2f)

                // Soft atmospheric radial wash
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.elevated, palette.canvas),
                        center = center + panOffset * 0.16f,
                        radius = max(size.width, size.height) * 0.78f
                    )
                )

                // Subtle architectural dot grid anchored in world space
                val gridStepWorld = 64f
                val gridStepScreen = gridStepWorld * zoomScale
                if (gridStepScreen >= 18f) {
                    val dotAlpha = ((gridStepScreen - 18f) / 36f).coerceIn(0f, 1f) *
                        (if (palette.isDark) 0.24f else 0.34f)
                    val dotColor = palette.outlineStrong.copy(alpha = dotAlpha)
                    val originX = (center.x + panOffset.x) % gridStepScreen
                    val originY = (center.y + panOffset.y) % gridStepScreen
                    var gx = if (originX < 0) originX + gridStepScreen else originX
                    while (gx <= size.width) {
                        var gy = if (originY < 0) originY + gridStepScreen else originY
                        while (gy <= size.height) {
                            drawCircle(
                                color = dotColor,
                                radius = (1.15f * densityPx).coerceIn(1f, 2.2f),
                                center = Offset(gx, gy)
                            )
                            gy += gridStepScreen
                        }
                        gx += gridStepScreen
                    }
                }

                val selectedNeighbors = selectedNodeId?.let { adjacency[it].orEmpty() + it }

                fun toScreen(worldX: Float, worldY: Float): Offset = Offset(
                    x = center.x + panOffset.x + worldX * zoomScale,
                    y = center.y + panOffset.y + worldY * zoomScale
                )

                // Draw edges (highlighted outgoing = primary, incoming = secondary)
                edges.forEach { edge ->
                    val a = positions[edge.sourceId] ?: return@forEach
                    val b = positions[edge.targetId] ?: return@forEach
                    val start = toScreen(a.x, a.y)
                    val end = toScreen(b.x, b.y)

                    val isOutgoing = selectedNodeId != null && edge.sourceId == selectedNodeId
                    val isIncoming = selectedNodeId != null && edge.targetId == selectedNodeId
                    val isHighlighted = selectedNodeId == null || isOutgoing || isIncoming

                    val edgeColor = when {
                        edge.isUnresolved && isHighlighted -> palette.error.copy(alpha = if (selectedNodeId != null) 0.78f else 0.48f)
                        isOutgoing -> palette.primary.copy(alpha = 0.88f)
                        isIncoming -> palette.secondary.copy(alpha = 0.88f)
                        selectedNodeId == null -> palette.graphEdgeHighlight.copy(alpha = 0.58f)
                        else -> palette.graphEdgeSubtle.copy(alpha = 0.34f)
                    }
                    val strokeW = (if (isOutgoing || isIncoming) 2.1f else 1.25f) *
                        densityPx * 0.55f * zoomScale.coerceIn(0.75f, 1.35f)

                    drawLine(
                        color = edgeColor,
                        start = start,
                        end = end,
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round,
                        pathEffect = if (edge.isUnresolved) {
                            PathEffect.dashPathEffect(floatArrayOf(6f * densityPx, 5f * densityPx))
                        } else null
                    )

                    // Subtle directional arrowhead along selected node edges
                    if ((isOutgoing || isIncoming) && !edge.isUnresolved) {
                        val targetNode = nodes.firstOrNull { it.id == edge.targetId }
                        val targetR = targetNode?.let {
                            nodeRadiusDp(it.degree, it.isUnresolved) * densityPx * zoomScale.coerceIn(0.65f, 1.45f)
                        } ?: 0f
                        val dx = end.x - start.x
                        val dy = end.y - start.y
                        val len = hypot(dx, dy)
                        if (len > targetR + 24f * densityPx) {
                            val angle = atan2(dy, dx)
                            val tipX = end.x - cos(angle) * (targetR + 4f * densityPx)
                            val tipY = end.y - sin(angle) * (targetR + 4f * densityPx)
                            val arrowLen = 7.5f * densityPx * zoomScale.coerceIn(0.8f, 1.15f)
                            val spread = 0.48f
                            arrowPath.reset()
                            arrowPath.moveTo(tipX, tipY)
                            arrowPath.lineTo(
                                tipX - cos(angle - spread) * arrowLen,
                                tipY - sin(angle - spread) * arrowLen
                            )
                            arrowPath.lineTo(
                                tipX - cos(angle + spread) * arrowLen,
                                tipY - sin(angle + spread) * arrowLen
                            )
                            arrowPath.close()
                            drawPath(path = arrowPath, color = edgeColor)
                        }
                    }
                }

                // Draw nodes
                val labelTextSize = 11.2f * densityPx * zoomScale.coerceIn(0.76f, 1.12f)
                val selectedTextSize = 12.8f * densityPx * zoomScale.coerceIn(0.84f, 1.18f)

                nodes.forEach { node ->
                    val p = positions[node.id] ?: return@forEach
                    val screenPos = toScreen(p.x, p.y)
                    val radius = nodeRadiusDp(node.degree, node.isUnresolved) *
                        densityPx * zoomScale.coerceIn(0.62f, 1.55f)
                    val isSelected = node.id == selectedNodeId
                    val isActiveNote = node.id == activeNoteId || node.id == localCenterId
                    val isNeighbor = selectedNeighbors == null || selectedNeighbors.contains(node.id)
                    val nodeColor = if (node.isUnresolved) {
                        palette.error
                    } else {
                        folderColor(node.topFolder, palette)
                    }
                    val alpha = if (isNeighbor) 1f else 0.22f

                    // Soft radial halo on selected, active, or hub nodes
                    if (isSelected || (isActiveNote && isNeighbor) || (node.degree >= 3 && isNeighbor)) {
                        val haloColor = if (isSelected) palette.primary else nodeColor
                        val haloAlpha = when {
                            isSelected -> 0.30f
                            isActiveNote -> 0.22f
                            else -> 0.14f
                        }
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(haloColor.copy(alpha = haloAlpha), Color.Transparent),
                                center = screenPos,
                                radius = radius * 2.6f
                            ),
                            radius = radius * 2.6f,
                            center = screenPos
                        )
                    }

                    if (node.isUnresolved) {
                        drawCircle(
                            color = palette.canvas.copy(alpha = if (isNeighbor) 0.96f else 0.5f),
                            radius = radius,
                            center = screenPos
                        )
                        drawCircle(
                            color = palette.error.copy(alpha = alpha * 0.14f),
                            radius = radius,
                            center = screenPos
                        )
                        drawCircle(
                            color = nodeColor.copy(alpha = alpha),
                            radius = radius,
                            center = screenPos,
                            style = Stroke(
                                width = 1.6f * densityPx,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * densityPx, 3.2f * densityPx))
                            )
                        )
                    } else {
                        // Subtle canvas halo ring separates node cleanly from overlapping edges
                        drawCircle(
                            color = palette.canvas.copy(alpha = if (isNeighbor) 0.9f else 0.4f),
                            radius = radius + 2.2f * densityPx,
                            center = screenPos
                        )
                        drawCircle(
                            color = nodeColor.copy(alpha = alpha),
                            radius = radius,
                            center = screenPos
                        )
                        if (isSelected || isActiveNote) {
                            drawCircle(
                                color = if (isSelected) palette.inkPrimary else palette.primary,
                                radius = radius + 3.2f * densityPx,
                                center = screenPos,
                                style = Stroke(
                                    width = (if (isSelected) 2.0f else 1.4f) * densityPx,
                                    pathEffect = if (!isSelected && isActiveNote) {
                                        PathEffect.dashPathEffect(floatArrayOf(4f * densityPx, 3f * densityPx))
                                    } else null
                                )
                            )
                        }
                    }

                    // Crisp pill-backed labels for effortless readability over edges
                    val showThisLabel = filter.showLabels &&
                        (isSelected || isActiveNote || isNeighbor && (zoomScale >= 0.62f || node.degree >= 2 || selectedNodeId != null))
                    if (showThisLabel) {
                        labelPaint.textSize = if (isSelected) selectedTextSize else labelTextSize
                        labelPaint.typeface = if (isSelected || isActiveNote) {
                            Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        } else {
                            Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                        }
                        val shortLabel = if (node.label.length > 24) node.label.take(22) + "…" else node.label
                        val textWidth = labelPaint.measureText(shortLabel)
                        val baselineY = screenPos.y + radius + (if (isSelected) 16f else 14f) * densityPx * zoomScale.coerceIn(0.8f, 1.1f)
                        val metrics = labelPaint.fontMetrics
                        val padH = 5.5f * densityPx
                        val padV = 2.0f * densityPx

                        labelBgRect.set(
                            screenPos.x - textWidth * 0.5f - padH,
                            baselineY + metrics.ascent - padV,
                            screenPos.x + textWidth * 0.5f + padH,
                            baselineY + metrics.descent + padV
                        )
                        val bgAlpha = when {
                            isSelected -> 0.94f
                            isNeighbor -> 0.78f
                            else -> 0.28f
                        }
                        labelBgPaint.color = palette.canvas.copy(alpha = bgAlpha).toArgb()
                        val cornerR = labelBgRect.height() * 0.5f
                        drawContext.canvas.nativeCanvas.drawRoundRect(labelBgRect, cornerR, cornerR, labelBgPaint)

                        val inkColor = if (node.isUnresolved) palette.error else palette.inkPrimary
                        labelPaint.color = inkColor.copy(alpha = (alpha * 0.95f).coerceIn(0f, 1f)).toArgb()
                        drawContext.canvas.nativeCanvas.drawText(shortLabel, screenPos.x, baselineY, labelPaint)
                    }
                }
            }

            // Dynamic, tappable folder legend row (top-left)
            if (vaultFolderBuckets.isNotEmpty() || filter.showUnresolved) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 68.dp)
                ) {
                    items(vaultFolderBuckets.take(5), key = { "legend_${it.first}" }) { (folder, count) ->
                        val isFolderSelected = filter.folderFilter == folder
                        LegendFilterPill(
                            color = folderColor(folder, palette),
                            label = if (folder.isEmpty()) "Root" else folder,
                            count = count,
                            selected = isFolderSelected,
                            palette = palette,
                            onClick = {
                                onUpdateFilter { current ->
                                    current.copy(folderFilter = if (current.folderFilter == folder) null else folder)
                                }
                            }
                        )
                    }
                    if (filter.showUnresolved) {
                        item(key = "legend_missing") {
                            LegendFilterPill(
                                color = palette.error,
                                label = "Missing",
                                count = null,
                                selected = false,
                                palette = palette,
                                isDashed = true,
                                onClick = {
                                    onUpdateFilter { it.copy(showUnresolved = !it.showUnresolved) }
                                }
                            )
                        }
                    }
                }
            }

            // Collapsible Graph Controls Card
            androidx.compose.animation.AnimatedVisibility(
                visible = showFilterPanel,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + slideInVertically { -it / 3 },
                exit = fadeOut() + slideOutVertically { -it / 3 },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 114.dp, end = 14.dp, start = 14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.elevated.copy(alpha = 0.96f),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .width(284.dp)
                        .border(0.75.dp, palette.hairline, RoundedCornerShape(18.dp))
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Display options",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.inkPrimary
                            )
                            IconButton(onClick = { showFilterPanel = false }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.cd_close),
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        FilterSwitchRow("Local graph only", filter.localOnly, palette) { v ->
                            if (!v) localCenterOverrideId = null
                            onUpdateFilter { it.copy(localOnly = v) }
                        }
                        FilterSwitchRow("Show orphan notes", filter.showOrphans, palette) { v ->
                            onUpdateFilter { it.copy(showOrphans = v) }
                        }
                        FilterSwitchRow("Show missing links", filter.showUnresolved, palette) { v ->
                            onUpdateFilter { it.copy(showUnresolved = v) }
                        }
                        FilterSwitchRow("Show note labels", filter.showLabels, palette) { v ->
                            onUpdateFilter { it.copy(showLabels = v) }
                        }

                        if (state.tags.isNotEmpty()) {
                            HorizontalDivider(
                                color = palette.hairline.copy(alpha = 0.55f),
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                            Text(
                                text = "Filter by tag",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.inkMuted
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = filter.tagFilter == null,
                                        onClick = { onUpdateFilter { it.copy(tagFilter = null) } },
                                        label = { Text("All") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = palette.primaryContainer,
                                            selectedLabelColor = palette.primaryInk
                                        )
                                    )
                                }
                                items(state.tags.take(10)) { tagCount ->
                                    FilterChip(
                                        selected = filter.tagFilter == tagCount.tag,
                                        onClick = {
                                            onUpdateFilter {
                                                it.copy(tagFilter = if (it.tagFilter == tagCount.tag) null else tagCount.tag)
                                            }
                                        },
                                        label = { Text("#${tagCount.tag}") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = palette.primaryContainer,
                                            selectedLabelColor = palette.primaryInk
                                        )
                                    )
                                }
                            }
                        }

                        if (hasNonDefaultFilters) {
                            HorizontalDivider(
                                color = palette.hairline.copy(alpha = 0.55f),
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                            OutlinedButton(
                                onClick = {
                                    localCenterOverrideId = null
                                    onUpdateFilter { GraphFilterState() }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("graph_reset_filters_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FilterAltOff,
                                    contentDescription = null,
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Reset filters", color = palette.inkPrimary)
                            }
                        }
                    }
                }
            }

            // Friendly Empty Graph State
            if (nodes.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(palette.primaryContainer.copy(alpha = 0.65f))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Hub,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = "No notes match this view",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.inkPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Try switching back to Global or clearing your folder and tag filters.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                        textAlign = TextAlign.Center
                    )
                    if (hasNonDefaultFilters) {
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = {
                                localCenterOverrideId = null
                                onUpdateFilter { GraphFilterState() }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primary,
                                contentColor = palette.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Reset filters")
                        }
                    }
                }
            }

            // One-thumb bottom-left Global / Local pill + floating Recenter control
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 16.dp, bottom = 22.dp)
            ) {
                FloatingPillSurface(shadowElevation = 4.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        GraphScopeChip(
                            label = "Global",
                            selected = !filter.localOnly,
                            palette = palette,
                            testTag = "graph_scope_global",
                            onClick = {
                                if (filter.localOnly) {
                                    localCenterOverrideId = null
                                    onUpdateFilter { it.copy(localOnly = false) }
                                }
                            }
                        )
                        GraphScopeChip(
                            label = "Local",
                            selected = filter.localOnly,
                            palette = palette,
                            testTag = "graph_scope_local",
                            onClick = {
                                if (!filter.localOnly) {
                                    if (selectedNode?.note != null) {
                                        localCenterOverrideId = selectedNode.id
                                    }
                                    onUpdateFilter { it.copy(localOnly = true) }
                                }
                            }
                        )
                    }
                }
                FloatingPillSurface(
                    shape = CircleShape,
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = {
                            resetRadialPositions(
                                nodes = nodes,
                                positions = positions,
                                centerNodeId = if (filter.localOnly) effectiveLocalCenterId else null
                            )
                            physicsEnergy = 1f
                            frameTick++
                            pendingAutoFit = true
                            fitToViewport(animated = true)
                        },
                        modifier = Modifier.testTag("graph_recenter_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CenterFocusStrong,
                            contentDescription = stringResource(R.string.cd_recenter_graph),
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Selected Node Peek Card (sits cleanly above the bottom pills and FAB)
            androidx.compose.animation.AnimatedVisibility(
                visible = selectedNode != null,
                enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 16.dp, end = 16.dp, bottom = 92.dp)
            ) {
                selectedNode?.let { node ->
                    val nodeAccent = if (node.isUnresolved) palette.error else folderColor(node.topFolder, palette)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.elevated.copy(alpha = 0.97f),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.75.dp, palette.hairline, RoundedCornerShape(18.dp))
                            .testTag("graph_selected_node_card")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(nodeAccent)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = node.label,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = PlusJakartaSansFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (node.isUnresolved) palette.error else palette.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (node.isUnresolved) {
                                            "Missing link · ${node.inDegree} ${if (node.inDegree == 1) "reference" else "references"}"
                                        } else {
                                            buildString {
                                                append("${node.inDegree} in · ${node.outDegree} out")
                                                if (node.folderPath.isNotEmpty()) append(" · ${node.folderPath}")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { selectedNodeId = null }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.cd_close),
                                        tint = palette.inkMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            node.note?.excerpt?.takeIf { it.isNotBlank() }?.let { excerpt ->
                                Text(
                                    text = excerpt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 8.dp)
                            ) {
                                if (!node.isUnresolved && !(filter.localOnly && localCenterId == node.id)) {
                                    OutlinedButton(
                                        onClick = {
                                            localCenterOverrideId = node.id
                                            onUpdateFilter { it.copy(localOnly = true) }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("graph_focus_local_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Hub,
                                            contentDescription = null,
                                            tint = palette.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Local graph", color = palette.inkPrimary, maxLines = 1)
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (node.note != null) onOpenNote(node.note)
                                        else onCreateUnresolvedNote(node.label)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (node.isUnresolved) palette.error else palette.primary,
                                        contentColor = palette.onPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("graph_open_selected_button")
                                ) {
                                    Icon(
                                        imageVector = if (node.isUnresolved) Icons.Filled.Add else Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (node.isUnresolved) "Create" else "Open", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating top pills stay stably visible on Graph View (dragging pans the canvas)
        FloatingTopBarOverlay(
            visible = true,
            isScrolled = false,
            scrimHeight = 76.dp,
            leading = if (showMenuButton) {
                {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("graph_open_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.cd_open_sidebar),
                            tint = palette.inkPrimary
                        )
                    }
                }
            } else null,
            title = {
                Column(verticalArrangement = Arrangement.Center) {
                    Text(
                        text = stringResource(R.string.nav_graph),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("${nodes.size} ${if (nodes.size == 1) "note" else "notes"}")
                            append(" · ${edges.size} ${if (edges.size == 1) "link" else "links"}")
                            if (filter.localOnly) append(" · Local")
                            else if (filter.folderFilter != null) {
                                append(" · ${filter.folderFilter.ifEmpty { "Root" }}")
                            }
                            if (filter.tagFilter != null) append(" · #${filter.tagFilter}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = onOpenQuickSwitcher,
                    modifier = Modifier.testTag("graph_quick_switcher_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onToggleRightSidebar,
                    modifier = Modifier.testTag("graph_toggle_context_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ViewSidebar,
                        contentDescription = stringResource(R.string.cd_open_context_sidebar),
                        tint = if (isRightSidebarOpen) palette.primary else palette.inkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box {
                    IconButton(
                        onClick = { showFilterPanel = !showFilterPanel },
                        modifier = Modifier.testTag("graph_filter_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Graph display options",
                            tint = if (showFilterPanel || hasNonDefaultFilters) palette.primary else palette.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (hasNonDefaultFilters && !showFilterPanel) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 10.dp, end = 10.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(palette.primary)
                        )
                    }
                }
            },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

private fun folderColor(topFolder: String, palette: EmberPalette): Color {
    return when (folderBucketIndex(topFolder)) {
        0 -> palette.graphRoot
        1 -> palette.graphGuides
        2 -> palette.graphNotes
        3 -> palette.graphDaily
        else -> palette.graphExtra
    }
}

@Composable
private fun LegendFilterPill(
    color: Color,
    label: String,
    count: Int?,
    selected: Boolean,
    palette: EmberPalette,
    isDashed: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) palette.primaryContainer else palette.elevated.copy(alpha = 0.88f))
            .border(
                width = if (selected) 1.dp else 0.75.dp,
                color = if (selected) palette.primary else palette.hairline,
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
    ) {
        if (isDashed) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, color, CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Text(
            text = if (count != null) "$label $count" else label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) palette.primaryInk else palette.inkSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun GraphScopeChip(
    label: String,
    selected: Boolean,
    palette: EmberPalette,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) palette.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            ),
            color = if (selected) palette.onPrimary else palette.inkSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun FilterSwitchRow(
    label: String,
    checked: Boolean,
    palette: EmberPalette,
    onChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = palette.inkPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onPrimary,
                checkedTrackColor = palette.primary,
                uncheckedThumbColor = palette.inkSecondary,
                uncheckedTrackColor = palette.card
            )
        )
    }
}
