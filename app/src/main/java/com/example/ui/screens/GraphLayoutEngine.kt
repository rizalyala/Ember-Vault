package com.example.ui.screens

import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import com.example.ui.state.GraphColorGroup
import com.example.ui.state.GraphFilterState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

internal data class GraphNodeData(
    val id: String,
    val label: String,
    val folderPath: String,
    val topFolder: String,
    val note: NoteEntity?,
    val isUnresolved: Boolean,
    val inDegree: Int,
    val outDegree: Int,
    val isTag: Boolean = false,
    val tagName: String? = null
) {
    val degree: Int get() = inDegree + outDegree
}

internal data class GraphEdgeData(
    val sourceId: String,
    val targetId: String,
    val isUnresolved: Boolean,
    val isTagLink: Boolean = false
)

internal class NodePhysicsState(
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f
)

internal data class GraphBounds(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float
) {
    val width: Float get() = max(maxX - minX, 1f)
    val height: Float get() = max(maxY - minY, 1f)
    val centerX: Float get() = (minX + maxX) * 0.5f
    val centerY: Float get() = (minY + maxY) * 0.5f
}

internal data class GraphFitTransform(
    val zoom: Float,
    val panX: Float,
    val panY: Float
)

internal fun nodeRadiusDp(
    degree: Int,
    isUnresolved: Boolean,
    isTag: Boolean = false,
    sizeScale: Float = 1f
): Float {
    val base = when {
        isTag -> 5.2f + degree.coerceAtMost(8) * 0.65f
        isUnresolved -> 5.5f
        else -> 5.8f + degree.coerceAtMost(12) * 1.15f
    }
    return (base * sizeScale).coerceIn(3f, 28f)
}

internal fun topFolderOf(folderPath: String): String {
    val clean = folderPath.trim().trim('/')
    return if (clean.isEmpty()) "" else clean.substringBefore('/')
}

internal fun folderBucketIndex(topFolder: String): Int {
    if (topFolder.isEmpty()) return 0
    return when {
        topFolder.equals("Guides", ignoreCase = true) -> 1
        topFolder.equals("Notes", ignoreCase = true) -> 2
        topFolder.equals("Daily", ignoreCase = true) -> 3
        else -> 4
    }
}

/**
 * Matches a single Obsidian-style graph query clause against a note or tag node.
 * Supports `path:<folder>`, `tag:<name>` / `#<name>`, and plain case-insensitive substring matching.
 */
internal fun matchesGraphQuery(
    queryRaw: String,
    title: String,
    folderPath: String,
    tags: Set<String>,
    isTagNode: Boolean = false,
    tagName: String? = null
): Boolean {
    val trimmed = queryRaw.trim()
    if (trimmed.isEmpty()) return true
    val lower = trimmed.lowercase()
    return when {
        lower.startsWith("path:") -> {
            val target = lower.removePrefix("path:").trim().trim('"')
            if (target.isEmpty()) true
            else !isTagNode && folderPath.lowercase().contains(target)
        }
        lower.startsWith("tag:") -> {
            val target = lower.removePrefix("tag:").trim().removePrefix("#").trim('"')
            if (target.isEmpty()) true
            else if (isTagNode) (tagName?.lowercase()?.contains(target) == true)
            else tags.any { it.lowercase().removePrefix("#").contains(target) }
        }
        lower.startsWith("#") -> {
            val target = lower.removePrefix("#").trim()
            if (target.isEmpty()) true
            else if (isTagNode) (tagName?.lowercase()?.contains(target) == true)
            else tags.any { it.lowercase().removePrefix("#").contains(target) }
        }
        else -> {
            title.lowercase().contains(lower) ||
                folderPath.lowercase().contains(lower) ||
                tags.any { it.lowercase().contains(lower) }
        }
    }
}

internal fun matchColorGroup(
    node: GraphNodeData,
    noteTagsMap: Map<String, Set<String>>,
    groups: List<GraphColorGroup>
): GraphColorGroup? {
    if (groups.isEmpty()) return null
    val tags = if (node.isTag && node.tagName != null) {
        setOf(node.tagName)
    } else {
        noteTagsMap[node.id].orEmpty()
    }
    return groups.firstOrNull { group ->
        group.query.isNotBlank() && matchesGraphQuery(
            queryRaw = group.query,
            title = node.label,
            folderPath = node.folderPath,
            tags = tags,
            isTagNode = node.isTag,
            tagName = node.tagName
        )
    }
}

internal fun buildGraphData(
    allNotes: List<NoteEntity>,
    allLinks: List<NoteLinkEntity>,
    noteTagsMap: Map<String, Set<String>>,
    filter: GraphFilterState,
    localCenterNoteId: String?
): Pair<List<GraphNodeData>, List<GraphEdgeData>> {
    val notesById = allNotes.associateBy { it.id }

    var candidateNoteIds = allNotes
        .filter { note ->
            val tags = noteTagsMap[note.id].orEmpty()
            val matchesTag = filter.tagFilter == null || tags.contains(filter.tagFilter)
            val matchesFolder = filter.folderFilter == null ||
                (if (filter.folderFilter.isEmpty()) {
                    note.folderPath.isEmpty()
                } else {
                    topFolderOf(note.folderPath).equals(filter.folderFilter, ignoreCase = true)
                })
            val matchesSearch = matchesGraphQuery(
                queryRaw = filter.searchQuery,
                title = note.title,
                folderPath = note.folderPath,
                tags = tags
            )
            matchesTag && matchesFolder && matchesSearch
        }
        .map { it.id }
        .toSet()

    // Restrict to 1-hop local neighborhood around localCenterNoteId when localOnly is active
    if (filter.localOnly && localCenterNoteId != null && notesById.containsKey(localCenterNoteId)) {
        val localSet = mutableSetOf(localCenterNoteId)
        allLinks.forEach { link ->
            if (link.sourceNoteId == localCenterNoteId && link.targetNoteId != null) {
                localSet.add(link.targetNoteId)
            }
            if (link.targetNoteId == localCenterNoteId) {
                localSet.add(link.sourceNoteId)
            }
        }
        candidateNoteIds = candidateNoteIds.intersect(localSet)
        if (!candidateNoteIds.contains(localCenterNoteId)) {
            candidateNoteIds = candidateNoteIds + localCenterNoteId
        }
    }

    val unresolvedNodes = mutableMapOf<String, GraphNodeData>()
    val inDegreeMap = mutableMapOf<String, Int>()
    val outDegreeMap = mutableMapOf<String, Int>()
    val directedEdgeSet = linkedSetOf<Pair<String, String>>()
    val edges = mutableListOf<GraphEdgeData>()

    allLinks.forEach { link ->
        if (!candidateNoteIds.contains(link.sourceNoteId)) return@forEach
        val targetNoteId = link.targetNoteId
        if (targetNoteId != null && candidateNoteIds.contains(targetNoteId) && targetNoteId != link.sourceNoteId) {
            val key = link.sourceNoteId to targetNoteId
            if (directedEdgeSet.add(key)) {
                edges.add(GraphEdgeData(link.sourceNoteId, targetNoteId, isUnresolved = false))
                outDegreeMap[link.sourceNoteId] = (outDegreeMap[link.sourceNoteId] ?: 0) + 1
                inDegreeMap[targetNoteId] = (inDegreeMap[targetNoteId] ?: 0) + 1
            }
        } else if (targetNoteId == null && filter.showUnresolved) {
            val phantomId = "unresolved:${link.targetNormalizedTitle}"
            unresolvedNodes.putIfAbsent(
                phantomId,
                GraphNodeData(
                    id = phantomId,
                    label = link.targetRawTitle,
                    folderPath = "",
                    topFolder = "",
                    note = null,
                    isUnresolved = true,
                    inDegree = 0,
                    outDegree = 0
                )
            )
            val key = link.sourceNoteId to phantomId
            if (directedEdgeSet.add(key)) {
                edges.add(GraphEdgeData(link.sourceNoteId, phantomId, isUnresolved = true))
                outDegreeMap[link.sourceNoteId] = (outDegreeMap[link.sourceNoteId] ?: 0) + 1
                inDegreeMap[phantomId] = (inDegreeMap[phantomId] ?: 0) + 1
            }
        }
    }

    // Optional Obsidian-style tag nodes linked to visible notes carrying each tag
    val tagNodeIds = linkedMapOf<String, String>() // tagNodeId -> tagName
    if (filter.showTags) {
        candidateNoteIds.forEach { noteId ->
            val tags = noteTagsMap[noteId].orEmpty()
            tags.forEach { rawTag ->
                val cleanTag = rawTag.trim().removePrefix("#")
                if (cleanTag.isEmpty()) return@forEach
                val tagNodeId = "tag:${cleanTag.lowercase()}"
                tagNodeIds.putIfAbsent(tagNodeId, cleanTag)
                val key = noteId to tagNodeId
                if (directedEdgeSet.add(key)) {
                    edges.add(
                        GraphEdgeData(
                            sourceId = noteId,
                            targetId = tagNodeId,
                            isUnresolved = false,
                            isTagLink = true
                        )
                    )
                    outDegreeMap[noteId] = (outDegreeMap[noteId] ?: 0) + 1
                    inDegreeMap[tagNodeId] = (inDegreeMap[tagNodeId] ?: 0) + 1
                }
            }
        }
    }

    val realNodes = candidateNoteIds.mapNotNull { id ->
        val note = notesById[id] ?: return@mapNotNull null
        val inDeg = inDegreeMap[id] ?: 0
        val outDeg = outDegreeMap[id] ?: 0
        val total = inDeg + outDeg
        if (!filter.showOrphans && total == 0 && !(filter.localOnly && id == localCenterNoteId)) {
            return@mapNotNull null
        }
        GraphNodeData(
            id = note.id,
            label = note.title,
            folderPath = note.folderPath,
            topFolder = topFolderOf(note.folderPath),
            note = note,
            isUnresolved = false,
            inDegree = inDeg,
            outDegree = outDeg
        )
    }

    val missingNodes = unresolvedNodes.values.map {
        it.copy(
            inDegree = inDegreeMap[it.id] ?: 1,
            outDegree = 0
        )
    }

    val visibleNoteIds = realNodes.map { it.id }.toSet()
    val filteredEdges = edges.filter { edge ->
        (visibleNoteIds.contains(edge.sourceId) || edge.sourceId.startsWith("tag:")) &&
            (visibleNoteIds.contains(edge.targetId) || unresolvedNodes.containsKey(edge.targetId) || tagNodeIds.containsKey(edge.targetId))
    }

    val tagNodes = tagNodeIds.mapNotNull { (id, cleanTag) ->
        val inDeg = inDegreeMap[id] ?: 0
        if (inDeg == 0) return@mapNotNull null
        GraphNodeData(
            id = id,
            label = "#$cleanTag",
            folderPath = "",
            topFolder = "",
            note = null,
            isUnresolved = false,
            inDegree = inDeg,
            outDegree = 0,
            isTag = true,
            tagName = cleanTag
        )
    }

    return (realNodes + missingNodes + tagNodes) to filteredEdges
}

internal fun seedInitialPositions(
    nodes: List<GraphNodeData>,
    positions: MutableMap<String, NodePhysicsState>,
    centerNodeId: String? = null
) {
    val activeIds = nodes.map { it.id }.toSet()
    positions.keys.filterNot { activeIds.contains(it) }.forEach { positions.remove(it) }

    val sorted = nodes.sortedWith(
        compareByDescending<GraphNodeData> { it.id == centerNodeId }
            .thenByDescending { it.degree }
            .thenBy { it.label.lowercase() }
    )

    sorted.forEachIndexed { idx, node ->
        if (!positions.containsKey(node.id)) {
            if (node.id == centerNodeId || (idx == 0 && sorted.size == 1)) {
                positions[node.id] = NodePhysicsState(x = 0f, y = 0f)
            } else {
                val angle = idx * 2.3999632f // golden angle in radians
                val radius = 78f + sqrt(idx.toFloat()) * 68f
                positions[node.id] = NodePhysicsState(
                    x = cos(angle) * radius,
                    y = sin(angle) * radius
                )
            }
        }
    }
}

internal fun resetRadialPositions(
    nodes: List<GraphNodeData>,
    positions: MutableMap<String, NodePhysicsState>,
    centerNodeId: String? = null
) {
    if (nodes.isEmpty()) return
    val centerNode = centerNodeId?.let { id -> nodes.firstOrNull { it.id == id } }
    val ringNodes = if (centerNode != null) nodes.filterNot { it.id == centerNode.id } else nodes
    centerNode?.let {
        val state = positions[it.id]
        if (state != null) {
            state.x = 0f
            state.y = 0f
            state.vx = 0f
            state.vy = 0f
        } else {
            positions[it.id] = NodePhysicsState(0f, 0f)
        }
    }
    ringNodes.sortedByDescending { it.degree }.forEachIndexed { idx, node ->
        val angle = idx * (2.0 * PI / max(ringNodes.size, 1)).toFloat()
        val ringRadius = when {
            ringNodes.size <= 1 -> 120f
            centerNode != null -> 150f + (idx % 2) * 34f
            else -> 95f + sqrt(idx.toFloat()) * 62f
        }
        val state = positions[node.id]
        if (state != null) {
            state.x = cos(angle) * ringRadius
            state.y = sin(angle) * ringRadius
            state.vx = 0f
            state.vy = 0f
        } else {
            positions[node.id] = NodePhysicsState(cos(angle) * ringRadius, sin(angle) * ringRadius)
        }
    }
}

/**
 * Advances one damped force-directed layout step and returns the mean displacement energy.
 */
internal fun stepGraphPhysics(
    nodes: List<GraphNodeData>,
    edges: List<GraphEdgeData>,
    positions: Map<String, NodePhysicsState>,
    draggedNodeId: String?,
    pinnedCenterId: String?,
    dt: Float,
    centerForce: Float = 0.58f,
    repelForce: Float = 1.0f,
    linkForce: Float = 1.0f,
    linkDistance: Float = 148f,
    nodeSizeScale: Float = 1.0f
): Float {
    if (nodes.isEmpty()) return 0f

    val repulsion = 52000f * repelForce.coerceIn(0.2f, 3.0f)
    val springLen = linkDistance.coerceIn(50f, 320f)
    val springStiffness = 3.1f * linkForce.coerceIn(0.1f, 3.0f)
    val gravity = centerForce.coerceIn(0.05f, 2.5f)
    val damping = 0.80f
    val maxSpeed = 48f

    // Pairwise Coulomb repulsion with soft hub padding to avoid label crowding
    for (i in nodes.indices) {
        val nodeA = nodes[i]
        val ni = positions[nodeA.id] ?: continue
        val padA = nodeRadiusDp(nodeA.degree, nodeA.isUnresolved, nodeA.isTag, nodeSizeScale) * 2.2f
        for (j in i + 1 until nodes.size) {
            val nodeB = nodes[j]
            val nj = positions[nodeB.id] ?: continue
            val padB = nodeRadiusDp(nodeB.degree, nodeB.isUnresolved, nodeB.isTag, nodeSizeScale) * 2.2f
            var dx = ni.x - nj.x
            var dy = ni.y - nj.y
            val distSqRaw = dx * dx + dy * dy
            if (distSqRaw < 1f) {
                dx = ((i % 7) - 3).toFloat().takeIf { it != 0f } ?: 1f
                dy = ((j % 5) - 2).toFloat().takeIf { it != 0f } ?: -1f
            }
            val minDist = padA + padB + 40f
            val distSq = max(dx * dx + dy * dy, 625f)
            val dist = sqrt(distSq)
            val overlapBoost = if (dist < minDist) (minDist - dist) * 24f else 0f
            val force = (repulsion / distSq) + overlapBoost
            val fx = (dx / dist) * force * dt
            val fy = (dy / dist) * force * dt
            if (nodeA.id != draggedNodeId && nodeA.id != pinnedCenterId) {
                ni.vx += fx
                ni.vy += fy
            }
            if (nodeB.id != draggedNodeId && nodeB.id != pinnedCenterId) {
                nj.vx -= fx
                nj.vy -= fy
            }
        }
    }

    // Hooke spring attraction along directed links (skipping duplicate opposite pairs inside physics)
    val seenUndirected = mutableSetOf<Pair<String, String>>()
    edges.forEach { edge ->
        val undirected = if (edge.sourceId < edge.targetId) {
            edge.sourceId to edge.targetId
        } else {
            edge.targetId to edge.sourceId
        }
        if (!seenUndirected.add(undirected)) return@forEach

        val a = positions[edge.sourceId] ?: return@forEach
        val b = positions[edge.targetId] ?: return@forEach
        val dx = b.x - a.x
        val dy = b.y - a.y
        val dist = max(hypot(dx, dy), 1f)
        val displacement = dist - springLen
        val force = displacement * springStiffness * dt
        val fx = (dx / dist) * force
        val fy = (dy / dist) * force
        if (edge.sourceId != draggedNodeId && edge.sourceId != pinnedCenterId) {
            a.vx += fx
            a.vy += fy
        }
        if (edge.targetId != draggedNodeId && edge.targetId != pinnedCenterId) {
            b.vx -= fx
            b.vy -= fy
        }
    }

    var totalMove = 0f
    nodes.forEach { node ->
        val p = positions[node.id] ?: return@forEach
        if (node.id == pinnedCenterId && node.id != draggedNodeId) {
            p.vx = 0f
            p.vy = 0f
            p.x *= 0.85f
            p.y *= 0.85f
        } else if (node.id != draggedNodeId) {
            p.vx += -p.x * gravity * dt
            p.vy += -p.y * gravity * dt
            p.vx *= damping
            p.vy *= damping
            val speed = hypot(p.vx, p.vy)
            if (speed > maxSpeed) {
                val scale = maxSpeed / speed
                p.vx *= scale
                p.vy *= scale
            }
            p.x += p.vx
            p.y += p.vy
            totalMove += hypot(p.vx, p.vy)
        }
    }

    return if (draggedNodeId != null) 0.85f else (totalMove / max(nodes.size, 1))
}

internal fun computeGraphBounds(
    nodes: List<GraphNodeData>,
    positions: Map<String, NodePhysicsState>
): GraphBounds? {
    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    var found = false
    nodes.forEach { node ->
        val p = positions[node.id] ?: return@forEach
        found = true
        if (p.x < minX) minX = p.x
        if (p.x > maxX) maxX = p.x
        if (p.y < minY) minY = p.y
        if (p.y > maxY) maxY = p.y
    }
    if (!found) return null
    return GraphBounds(minX, maxX, minY, maxY)
}

internal fun computeFitTransform(
    bounds: GraphBounds?,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    paddingPx: Float
): GraphFitTransform {
    if (bounds == null || viewportWidthPx <= 0f || viewportHeightPx <= 0f) {
        return GraphFitTransform(zoom = 1f, panX = 0f, panY = 0f)
    }
    val usableW = max(viewportWidthPx - paddingPx * 2f, 120f)
    val usableH = max(viewportHeightPx - paddingPx * 2f, 120f)
    val paddedW = max(bounds.width + 120f, 180f)
    val paddedH = max(bounds.height + 120f, 180f)
    val fitZoom = minOf(usableW / paddedW, usableH / paddedH).coerceIn(0.42f, 1.85f)
    return GraphFitTransform(
        zoom = fitZoom,
        panX = -bounds.centerX * fitZoom,
        panY = -bounds.centerY * fitZoom
    )
}
