package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import com.example.ui.state.GraphFilterState
import com.example.ui.state.VaultUiState
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.EmberTheme
import com.example.ui.theme.EspressoCanvas
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.GraphNodeDaily
import com.example.ui.theme.GraphNodeExtra
import com.example.ui.theme.GraphNodeGuides
import com.example.ui.theme.GraphNodeNotes
import com.example.ui.theme.GraphNodeRoot
import com.example.ui.theme.OnAmber
import com.example.ui.theme.ParchmentPrimary
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError
import com.example.ui.theme.UmberMuted
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

private data class GraphNodeData(
    val id: String,
    val label: String,
    val folderPath: String,
    val note: NoteEntity?,
    val isUnresolved: Boolean,
    val degree: Int
)

private class NodePhysicsState(
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f
)

private data class GraphEdgeData(
    val sourceId: String,
    val targetId: String,
    val isUnresolved: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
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
    val filter = state.graphFilter
    var showFilterPanel by remember { mutableStateOf(false) }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }
    var physicsEnergy by remember { mutableFloatStateOf(1f) }
    var frameTick by remember { mutableIntStateOf(0) }

    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var draggedNodeId by remember { mutableStateOf<String?>(null) }
    var canvasCenter by remember { mutableStateOf(Offset.Zero) }

    // Build filtered nodes & edges
    val (nodes, edges) = remember(state.notes, allLinks, state.noteTagsMap, filter, state.activeNote?.id) {
        buildGraphData(state.notes, allLinks, state.noteTagsMap, filter, state.activeNote?.id)
    }

    val adjacency = remember(edges) {
        val map = mutableMapOf<String, MutableSet<String>>()
        edges.forEach { edge ->
            map.getOrPut(edge.sourceId) { mutableSetOf() }.add(edge.targetId)
            map.getOrPut(edge.targetId) { mutableSetOf() }.add(edge.sourceId)
        }
        map
    }

    // Physics positions map
    val positions = remember { mutableStateMapOf<String, NodePhysicsState>() }

    // Initialize or reconcile node coordinates cleanly on a golden-ratio spiral
    LaunchedEffect(nodes) {
        val activeIds = nodes.map { it.id }.toSet()
        positions.keys.filterNot { activeIds.contains(it) }.forEach { positions.remove(it) }
        nodes.forEachIndexed { idx, node ->
            if (!positions.containsKey(node.id)) {
                val angle = idx * 2.39996f // golden angle
                val radius = 55f + idx * 26f
                positions[node.id] = NodePhysicsState(
                    x = cos(angle) * radius,
                    y = sin(angle) * radius
                )
            }
        }
        physicsEnergy = 1f
        frameTick++
    }

    // Damped force-directed physics loop
    LaunchedEffect(nodes, edges, physicsEnergy > 0.01f, draggedNodeId) {
        if (nodes.isEmpty()) return@LaunchedEffect
        var lastTime = 0L
        while (physicsEnergy > 0.008f || draggedNodeId != null) {
            withFrameNanos { now ->
                if (lastTime == 0L) lastTime = now
                val dt = ((now - lastTime) / 1_000_000_000f).coerceIn(0.008f, 0.032f)
                lastTime = now

                val repulsion = 42000f
                val springLen = 148f
                val springStiffness = 2.6f
                val gravity = 0.65f
                val damping = 0.82f

                // Pairwise repulsion
                for (i in nodes.indices) {
                    val ni = positions[nodes[i].id] ?: continue
                    for (j in i + 1 until nodes.size) {
                        val nj = positions[nodes[j].id] ?: continue
                        val dx = ni.x - nj.x
                        val dy = ni.y - nj.y
                        val distSq = max(dx * dx + dy * dy, 900f)
                        val dist = kotlin.math.sqrt(distSq)
                        val force = repulsion / distSq
                        val fx = (dx / dist) * force * dt
                        val fy = (dy / dist) * force * dt
                        if (nodes[i].id != draggedNodeId) {
                            ni.vx += fx
                            ni.vy += fy
                        }
                        if (nodes[j].id != draggedNodeId) {
                            nj.vx -= fx
                            nj.vy -= fy
                        }
                    }
                }

                // Spring attraction along edges
                edges.forEach { edge ->
                    val a = positions[edge.sourceId] ?: return@forEach
                    val b = positions[edge.targetId] ?: return@forEach
                    val dx = b.x - a.x
                    val dy = b.y - a.y
                    val dist = max(hypot(dx, dy), 1f)
                    val displacement = dist - springLen
                    val force = displacement * springStiffness * dt
                    val fx = (dx / dist) * force
                    val fy = (dy / dist) * force
                    if (edge.sourceId != draggedNodeId) {
                        a.vx += fx
                        a.vy += fy
                    }
                    if (edge.targetId != draggedNodeId) {
                        b.vx -= fx
                        b.vy -= fy
                    }
                }

                // Center gravity & integration
                var totalMove = 0f
                nodes.forEach { node ->
                    val p = positions[node.id] ?: return@forEach
                    if (node.id != draggedNodeId) {
                        p.vx += -p.x * gravity * dt
                        p.vy += -p.y * gravity * dt
                        p.vx *= damping
                        p.vy *= damping
                        p.x += p.vx
                        p.y += p.vy
                        totalMove += hypot(p.vx, p.vy)
                    }
                }

                physicsEnergy = if (draggedNodeId != null) 0.8f else (totalMove / max(nodes.size, 1))
                frameTick++
            }
        }
    }

    val selectedNode = remember(selectedNodeId, nodes) {
        nodes.firstOrNull { it.id == selectedNodeId }
    }

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }

    fun screenToWorld(screenPos: Offset): Offset {
        return Offset(
            x = (screenPos.x - canvasCenter.x - panOffset.x) / zoomScale,
            y = (screenPos.y - canvasCenter.y - panOffset.y) / zoomScale
        )
    }

    fun findHitNode(worldPos: Offset): GraphNodeData? {
        val hitRadiusBase = 34f / zoomScale.coerceAtLeast(0.5f)
        return nodes.asReversed().firstOrNull { node ->
            val p = positions[node.id] ?: return@firstOrNull false
            val nodeRadius = nodeRadiusPx(node.degree, node.isUnresolved)
            hypot(worldPos.x - p.x, worldPos.y - p.y) <= max(nodeRadius + 16f, hitRadiusBase)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EspressoCanvas)
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = "Knowledge Graph",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = ParchmentPrimary
                    )
                    Text(
                        text = "${nodes.size} nodes · ${edges.size} links" +
                            if (filter.localOnly) " · Local" else " · Global",
                        style = MaterialTheme.typography.labelSmall,
                        color = UmberMuted
                    )
                }
            },
            navigationIcon = {
                if (showMenuButton) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("graph_open_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.cd_open_sidebar),
                            tint = ParchmentPrimary
                        )
                    }
                }
            },
            actions = {
                IconButton(
                    onClick = onOpenQuickSwitcher,
                    modifier = Modifier.testTag("graph_quick_switcher_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Quick switcher",
                        tint = ParchmentPrimary
                    )
                }
                IconButton(
                    onClick = onToggleRightSidebar,
                    modifier = Modifier.testTag("graph_toggle_context_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ViewSidebar,
                        contentDescription = stringResource(R.string.cd_open_context_sidebar),
                        tint = if (isRightSidebarOpen) AmberPrimary else TaupeSecondary
                    )
                }
                IconButton(
                    onClick = {
                        panOffset = Offset.Zero
                        zoomScale = 1f
                        nodes.forEachIndexed { idx, node ->
                            val angle = idx * (2.0 * PI / max(nodes.size, 1)).toFloat()
                            val r = if (nodes.size > 1) 110f + (idx % 3) * 45f else 0f
                            positions[node.id]?.let {
                                it.x = cos(angle) * r
                                it.y = sin(angle) * r
                                it.vx = 0f
                                it.vy = 0f
                            }
                        }
                        physicsEnergy = 1f
                    },
                    modifier = Modifier.testTag("graph_recenter_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CenterFocusStrong,
                        contentDescription = stringResource(R.string.cd_recenter_graph),
                        tint = TaupeSecondary
                    )
                }
                IconButton(
                    onClick = { showFilterPanel = !showFilterPanel },
                    modifier = Modifier.testTag("graph_filter_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Graph display options",
                        tint = if (showFilterPanel) AmberPrimary else ParchmentPrimary
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = EspressoCanvas)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val graphPalette = EmberTheme.palette
            // Subtle theme-adaptive radial atmosphere
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(nodes, zoomScale, panOffset) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            if (draggedNodeId == null) {
                                zoomScale = (zoomScale * zoom).coerceIn(0.35f, 2.8f)
                                panOffset += pan
                            }
                        }
                    }
                    .pointerInput(nodes, zoomScale, panOffset) {
                        detectTapGestures(
                            onTap = { pos ->
                                val hit = findHitNode(screenToWorld(pos))
                                selectedNodeId = hit?.id
                            },
                            onDoubleTap = { pos ->
                                val hit = findHitNode(screenToWorld(pos))
                                if (hit != null) {
                                    if (hit.note != null) onOpenNote(hit.note)
                                    else onCreateUnresolvedNote(hit.label)
                                }
                            }
                        )
                    }
                    .pointerInput(nodes, zoomScale, panOffset) {
                        detectDragGestures(
                            onDragStart = { start ->
                                val hit = findHitNode(screenToWorld(start))
                                if (hit != null) {
                                    draggedNodeId = hit.id
                                    selectedNodeId = hit.id
                                    physicsEnergy = 1f
                                }
                            },
                            onDrag = { change, dragAmount ->
                                val dId = draggedNodeId
                                if (dId != null) {
                                    change.consume()
                                    positions[dId]?.let {
                                        it.x += dragAmount.x / zoomScale
                                        it.y += dragAmount.y / zoomScale
                                        it.vx = 0f
                                        it.vy = 0f
                                    }
                                    physicsEnergy = 1f
                                    frameTick++
                                } else {
                                    panOffset += dragAmount
                                }
                            },
                            onDragEnd = { draggedNodeId = null },
                            onDragCancel = { draggedNodeId = null }
                        )
                    }
                    .testTag("graph_canvas")
            ) {
                // Force recomposition on physics ticks
                val _tick = frameTick
                canvasCenter = Offset(size.width / 2f, size.height / 2f)

                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(graphPalette.elevated, graphPalette.canvas),
                        center = canvasCenter + panOffset * 0.2f,
                        radius = max(size.width, size.height) * 0.72f
                    )
                )

                val selectedNeighbors = selectedNodeId?.let { adjacency[it].orEmpty() + it }

                fun toScreen(world: Offset): Offset = Offset(
                    x = canvasCenter.x + panOffset.x + world.x * zoomScale,
                    y = canvasCenter.y + panOffset.y + world.y * zoomScale
                )

                // Draw Edges
                edges.forEach { edge ->
                    val a = positions[edge.sourceId] ?: return@forEach
                    val b = positions[edge.targetId] ?: return@forEach
                    val isHighlighted = selectedNodeId == null ||
                        edge.sourceId == selectedNodeId || edge.targetId == selectedNodeId
                    val edgeColor = when {
                        edge.isUnresolved && isHighlighted -> graphPalette.error.copy(alpha = 0.55f)
                        selectedNodeId != null && isHighlighted -> graphPalette.primary.copy(alpha = 0.85f)
                        isHighlighted -> graphPalette.graphEdgeHighlight.copy(alpha = 0.72f)
                        else -> graphPalette.graphEdgeSubtle.copy(alpha = 0.5f)
                    }
                    drawLine(
                        color = edgeColor,
                        start = toScreen(Offset(a.x, a.y)),
                        end = toScreen(Offset(b.x, b.y)),
                        strokeWidth = (if (selectedNodeId != null && isHighlighted) 2.2f else 1.4f) *
                            zoomScale.coerceIn(0.75f, 1.4f),
                        pathEffect = if (edge.isUnresolved) PathEffect.dashPathEffect(floatArrayOf(8f, 8f)) else null
                    )
                }

                // Draw Nodes
                nodes.forEach { node ->
                    val p = positions[node.id] ?: return@forEach
                    val screenPos = toScreen(Offset(p.x, p.y))
                    val radius = nodeRadiusPx(node.degree, node.isUnresolved) * zoomScale.coerceIn(0.65f, 1.6f)
                    val isSelected = node.id == selectedNodeId
                    val isNeighbor = selectedNeighbors == null || selectedNeighbors.contains(node.id)
                    val baseColor = when {
                        node.isUnresolved -> graphPalette.error
                        node.folderPath.isEmpty() -> graphPalette.graphRoot
                        node.folderPath.startsWith("Guides") -> graphPalette.graphGuides
                        node.folderPath.startsWith("Notes") -> graphPalette.graphNotes
                        node.folderPath.startsWith("Daily") -> graphPalette.graphDaily
                        else -> graphPalette.graphExtra
                    }
                    val alpha = if (isNeighbor) 1f else 0.24f

                    // Soft radial glow on hubs and selected node
                    if (isSelected || (node.degree >= 3 && isNeighbor)) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    (if (isSelected) graphPalette.primaryInk else baseColor).copy(alpha = if (isSelected) 0.38f else 0.18f),
                                    Color.Transparent
                                ),
                                center = screenPos,
                                radius = radius * 2.8f
                            ),
                            radius = radius * 2.8f,
                            center = screenPos
                        )
                    }

                    if (node.isUnresolved) {
                        drawCircle(
                            color = graphPalette.canvas,
                            radius = radius,
                            center = screenPos
                        )
                        drawCircle(
                            color = baseColor.copy(alpha = alpha),
                            radius = radius,
                            center = screenPos,
                            style = Stroke(
                                width = 2.2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                            )
                        )
                    } else {
                        drawCircle(
                            color = baseColor.copy(alpha = alpha),
                            radius = radius,
                            center = screenPos
                        )
                        if (isSelected) {
                            drawCircle(
                                color = graphPalette.inkPrimary,
                                radius = radius + 3.5f,
                                center = screenPos,
                                style = Stroke(width = 2.2f)
                            )
                        }
                    }

                    // Labels (theme-adaptive ink for sharp Light & Dark legibility)
                    if (filter.showLabels && (zoomScale >= 0.62f || isSelected || node.degree >= 2)) {
                        labelPaint.textSize = (if (isSelected) 34f else 28f) * zoomScale.coerceIn(0.7f, 1.15f)
                        val labelBase = if (node.isUnresolved) graphPalette.error else graphPalette.inkPrimary
                        labelPaint.color = labelBase.copy(alpha = (alpha * 0.92f).coerceIn(0f, 1f)).toArgb()
                        val shortLabel = if (node.label.length > 22) node.label.take(20) + "…" else node.label
                        drawContext.canvas.nativeCanvas.drawText(
                            shortLabel,
                            screenPos.x,
                            screenPos.y + radius + 30f * zoomScale.coerceIn(0.75f, 1.1f),
                            labelPaint
                        )
                    }
                }
            }

            // Legend Pill in Top-Left
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(EspressoSidebar.copy(alpha = 0.88f))
                    .border(1.dp, EspressoHairline, RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                LegendDot(GraphNodeRoot, "Vault")
                LegendDot(GraphNodeGuides, "Guides")
                LegendDot(GraphNodeNotes, "Notes")
                if (filter.showUnresolved) {
                    LegendDot(TerracottaError, "Missing")
                }
            }

            // Collapsible Graph Controls Overlay
            androidx.compose.animation.AnimatedVisibility(
                visible = showFilterPanel,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .width(268.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(EspressoSidebar.copy(alpha = 0.96f))
                        .border(1.dp, EspressoHairline, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Graph Controls", style = MaterialTheme.typography.titleMedium, color = ParchmentPrimary)
                        IconButton(onClick = { showFilterPanel = false }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close), tint = TaupeSecondary, modifier = Modifier.size(18.dp))
                        }
                    }

                    FilterSwitchRow("Local graph only", filter.localOnly) { v ->
                        onUpdateFilter { it.copy(localOnly = v) }
                    }
                    FilterSwitchRow("Show orphan notes", filter.showOrphans) { v ->
                        onUpdateFilter { it.copy(showOrphans = v) }
                    }
                    FilterSwitchRow("Show missing links", filter.showUnresolved) { v ->
                        onUpdateFilter { it.copy(showUnresolved = v) }
                    }
                    FilterSwitchRow("Show note labels", filter.showLabels) { v ->
                        onUpdateFilter { it.copy(showLabels = v) }
                    }

                    if (state.tags.isNotEmpty()) {
                        Text("FILTER BY TAG", style = MaterialTheme.typography.labelMedium, color = UmberMuted)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = filter.tagFilter == null,
                                    onClick = { onUpdateFilter { it.copy(tagFilter = null) } },
                                    label = { Text("All") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AmberContainer,
                                        selectedLabelColor = AmberPrimary
                                    )
                                )
                            }
                            items(state.tags.take(8)) { tagCount ->
                                FilterChip(
                                    selected = filter.tagFilter == tagCount.tag,
                                    onClick = {
                                        onUpdateFilter {
                                            it.copy(tagFilter = if (it.tagFilter == tagCount.tag) null else tagCount.tag)
                                        }
                                    },
                                    label = { Text("#${tagCount.tag}") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AmberContainer,
                                        selectedLabelColor = AmberPrimary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Empty graph state
            if (nodes.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp)
                ) {
                    Text("No nodes match this filter", style = MaterialTheme.typography.headlineSmall, color = ParchmentPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Try disabling Local Graph or clearing the tag filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TaupeSecondary
                    )
                }
            }

            // Selected Node Peek Card
            androidx.compose.animation.AnimatedVisibility(
                visible = selectedNode != null,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 92.dp)
            ) {
                selectedNode?.let { node ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(EspressoCard.copy(alpha = 0.96f))
                            .border(1.dp, EspressoHairline, RoundedCornerShape(16.dp))
                            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
                            .testTag("graph_selected_node_card")
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = node.label,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (node.isUnresolved) TerracottaError else ParchmentPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (node.isUnresolved) {
                                    "Unresolved link · ${node.degree} reference(s)"
                                } else {
                                    "${node.degree} connection(s)" + if (node.folderPath.isNotEmpty()) " · ${node.folderPath}" else ""
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TaupeSecondary,
                                maxLines = 1
                            )
                            node.note?.excerpt?.takeIf { it.isNotBlank() }?.let { excerpt ->
                                Text(
                                    text = excerpt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = UmberMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (node.note != null) onOpenNote(node.note)
                                else onCreateUnresolvedNote(node.label)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (node.isUnresolved) TerracottaError else AmberPrimary,
                                contentColor = OnAmber
                            ),
                            modifier = Modifier.testTag("graph_open_selected_button")
                        ) {
                            Icon(
                                imageVector = if (node.isUnresolved) Icons.Filled.Add else Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (node.isUnresolved) "Create" else "Open")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TaupeSecondary)
    }
}

@Composable
private fun FilterSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = ParchmentPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnAmber,
                checkedTrackColor = AmberPrimary,
                uncheckedThumbColor = TaupeSecondary,
                uncheckedTrackColor = EspressoCard
            )
        )
    }
}

private fun nodeRadiusPx(degree: Int, isUnresolved: Boolean): Float {
    if (isUnresolved) return 11f
    return (12f + degree.coerceAtMost(8) * 2.8f)
}

private fun buildGraphData(
    allNotes: List<NoteEntity>,
    allLinks: List<NoteLinkEntity>,
    noteTagsMap: Map<String, Set<String>>,
    filter: GraphFilterState,
    activeNoteId: String?
): Pair<List<GraphNodeData>, List<GraphEdgeData>> {
    val notesById = allNotes.associateBy { it.id }

    // Build initial tag-filtered set
    var candidateNoteIds = allNotes
        .filter { note ->
            filter.tagFilter == null || noteTagsMap[note.id].orEmpty().contains(filter.tagFilter)
        }
        .map { it.id }
        .toSet()

    // Optionally restrict to 1-hop local graph around active note
    if (filter.localOnly && activeNoteId != null && notesById.containsKey(activeNoteId)) {
        val localSet = mutableSetOf(activeNoteId)
        allLinks.forEach { link ->
            if (link.sourceNoteId == activeNoteId && link.targetNoteId != null) {
                localSet.add(link.targetNoteId)
            }
            if (link.targetNoteId == activeNoteId) {
                localSet.add(link.sourceNoteId)
            }
        }
        candidateNoteIds = candidateNoteIds.intersect(localSet)
    }

    val unresolvedNodes = mutableMapOf<String, GraphNodeData>()
    val degreeMap = mutableMapOf<String, Int>()
    val edgeSet = linkedSetOf<Pair<String, String>>()
    val edges = mutableListOf<GraphEdgeData>()

    allLinks.forEach { link ->
        if (!candidateNoteIds.contains(link.sourceNoteId)) return@forEach
        val targetNoteId = link.targetNoteId
        if (targetNoteId != null && candidateNoteIds.contains(targetNoteId) && targetNoteId != link.sourceNoteId) {
            val key = if (link.sourceNoteId < targetNoteId) link.sourceNoteId to targetNoteId else targetNoteId to link.sourceNoteId
            if (edgeSet.add(key)) {
                edges.add(GraphEdgeData(link.sourceNoteId, targetNoteId, isUnresolved = false))
                degreeMap[link.sourceNoteId] = (degreeMap[link.sourceNoteId] ?: 0) + 1
                degreeMap[targetNoteId] = (degreeMap[targetNoteId] ?: 0) + 1
            }
        } else if (targetNoteId == null && filter.showUnresolved) {
            val phantomId = "unresolved:${link.targetNormalizedTitle}"
            unresolvedNodes.putIfAbsent(
                phantomId,
                GraphNodeData(
                    id = phantomId,
                    label = link.targetRawTitle,
                    folderPath = "",
                    note = null,
                    isUnresolved = true,
                    degree = 0
                )
            )
            val key = link.sourceNoteId to phantomId
            if (edgeSet.add(key)) {
                edges.add(GraphEdgeData(link.sourceNoteId, phantomId, isUnresolved = true))
                degreeMap[link.sourceNoteId] = (degreeMap[link.sourceNoteId] ?: 0) + 1
                degreeMap[phantomId] = (degreeMap[phantomId] ?: 0) + 1
            }
        }
    }

    val realNodes = candidateNoteIds.mapNotNull { id ->
        val note = notesById[id] ?: return@mapNotNull null
        val deg = degreeMap[id] ?: 0
        if (!filter.showOrphans && deg == 0) return@mapNotNull null
        GraphNodeData(
            id = note.id,
            label = note.title,
            folderPath = note.folderPath,
            note = note,
            isUnresolved = false,
            degree = deg
        )
    }

    val missingNodes = unresolvedNodes.values.map { it.copy(degree = degreeMap[it.id] ?: 1) }
    return (realNodes + missingNodes) to edges
}
