package com.example

import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import com.example.ui.screens.NodePhysicsState
import com.example.ui.screens.buildGraphData
import com.example.ui.screens.computeFitTransform
import com.example.ui.screens.computeGraphBounds
import com.example.ui.screens.matchColorGroup
import com.example.ui.screens.matchesGraphQuery
import com.example.ui.screens.seedInitialPositions
import com.example.ui.screens.stepGraphPhysics
import com.example.ui.state.GraphColorGroup
import com.example.ui.state.GraphFilterState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphLayoutEngineTest {

    private fun note(id: String, title: String, folder: String = ""): NoteEntity = NoteEntity(
        id = id,
        title = title,
        normalizedTitle = title.lowercase(),
        relativePath = if (folder.isEmpty()) "$title.md" else "$folder/$title.md",
        folderPath = folder,
        excerpt = "Excerpt for $title",
        wordCount = 12,
        modifiedAt = 1000L,
        isPinned = false,
        contentHash = "hash-$id"
    )

    @Test
    fun `buildGraphData computes directed degrees and supports folder and local filters`() {
        val root = note("n1", "Home", folder = "")
        val projectA = note("n2", "Alpha", folder = "Projects")
        val projectNested = note("n3", "Beta", folder = "Projects/Q1")
        val orphan = note("n4", "Lone", folder = "Journal")

        val links = listOf(
            NoteLinkEntity(id = 1, sourceNoteId = "n1", targetRawTitle = "Alpha", targetNormalizedTitle = "alpha", targetNoteId = "n2", displayAlias = null, contextSnippet = ""),
            NoteLinkEntity(id = 2, sourceNoteId = "n2", targetRawTitle = "Beta", targetNormalizedTitle = "beta", targetNoteId = "n3", displayAlias = null, contextSnippet = ""),
            NoteLinkEntity(id = 3, sourceNoteId = "n2", targetRawTitle = "Future Idea", targetNormalizedTitle = "future idea", targetNoteId = null, displayAlias = null, contextSnippet = "")
        )

        // Global view with unresolved enabled and orphans hidden
        val (nodes, edges) = buildGraphData(
            allNotes = listOf(root, projectA, projectNested, orphan),
            allLinks = links,
            noteTagsMap = emptyMap(),
            filter = GraphFilterState(showOrphans = false, showUnresolved = true),
            localCenterNoteId = null
        )
        assertEquals(4, nodes.size) // n1, n2, n3, unresolved:future idea (orphan excluded)
        assertEquals(3, edges.size)
        val alpha = nodes.first { it.id == "n2" }
        assertEquals(1, alpha.inDegree)
        assertEquals(2, alpha.outDegree)
        assertEquals(3, alpha.degree)

        // Top-level folder filter matches nested subfolder Projects/Q1
        val (projNodes, projEdges) = buildGraphData(
            allNotes = listOf(root, projectA, projectNested, orphan),
            allLinks = links,
            noteTagsMap = emptyMap(),
            filter = GraphFilterState(folderFilter = "Projects", showUnresolved = false),
            localCenterNoteId = null
        )
        assertEquals(setOf("n2", "n3"), projNodes.map { it.id }.toSet())
        assertEquals(1, projEdges.size)

        // Local 1-hop graph keeps center node even when it has no links
        val (localOrphanNodes, localOrphanEdges) = buildGraphData(
            allNotes = listOf(root, projectA, projectNested, orphan),
            allLinks = links,
            noteTagsMap = emptyMap(),
            filter = GraphFilterState(localOnly = true, showOrphans = false, showUnresolved = false),
            localCenterNoteId = "n4"
        )
        assertEquals(listOf("n4"), localOrphanNodes.map { it.id })
        assertTrue(localOrphanEdges.isEmpty())
    }

    @Test
    fun `physics step remains finite and pins local center node`() {
        val a = note("n1", "Center")
        val b = note("n2", "Linked")
        val c = note("n3", "Other")
        val links = listOf(
            NoteLinkEntity(id = 1, sourceNoteId = "n1", targetRawTitle = "Linked", targetNormalizedTitle = "linked", targetNoteId = "n2", displayAlias = null, contextSnippet = ""),
            NoteLinkEntity(id = 2, sourceNoteId = "n1", targetRawTitle = "Other", targetNormalizedTitle = "other", targetNoteId = "n3", displayAlias = null, contextSnippet = "")
        )
        val (nodes, edges) = buildGraphData(
            allNotes = listOf(a, b, c),
            allLinks = links,
            noteTagsMap = emptyMap(),
            filter = GraphFilterState(),
            localCenterNoteId = "n1"
        )
        val positions = mutableMapOf<String, NodePhysicsState>()
        seedInitialPositions(nodes, positions, centerNodeId = "n1")

        repeat(40) {
            val energy = stepGraphPhysics(
                nodes = nodes,
                edges = edges,
                positions = positions,
                draggedNodeId = null,
                pinnedCenterId = "n1",
                dt = 0.016f
            )
            assertFalse(energy.isNaN())
            assertFalse(energy.isInfinite())
        }

        val centerPos = positions["n1"]!!
        assertEquals(0f, centerPos.x, 0.01f)
        assertEquals(0f, centerPos.y, 0.01f)

        val bounds = computeGraphBounds(nodes, positions)
        assertNotNull(bounds)
        val fit = computeFitTransform(bounds, viewportWidthPx = 1080f, viewportHeightPx = 1800f, paddingPx = 120f)
        assertTrue(fit.zoom in 0.42f..1.85f)
        assertFalse(fit.panX.isNaN())
        assertFalse(fit.panY.isNaN())
    }

    @Test
    fun `matchesGraphQuery supports path tag hash and plain text clauses`() {
        assertTrue(matchesGraphQuery("path:projects", "Sprint", "Projects/Q1", setOf("work")))
        assertFalse(matchesGraphQuery("path:journal", "Sprint", "Projects/Q1", setOf("work")))
        assertTrue(matchesGraphQuery("tag:work", "Sprint", "Projects/Q1", setOf("work")))
        assertTrue(matchesGraphQuery("#work", "Sprint", "Projects/Q1", setOf("work")))
        assertFalse(matchesGraphQuery("#personal", "Sprint", "Projects/Q1", setOf("work")))
        assertTrue(matchesGraphQuery("sprint", "Sprint Plan", "Projects/Q1", emptySet()))
    }

    @Test
    fun `buildGraphData creates tag nodes when showTags is enabled and filters by searchQuery`() {
        val a = note("n1", "Research", folder = "Lab")
        val b = note("n2", "Journal", folder = "Daily")
        val tagsMap = mapOf(
            "n1" to setOf("science", "notes"),
            "n2" to setOf("notes")
        )

        val (nodes, edges) = buildGraphData(
            allNotes = listOf(a, b),
            allLinks = emptyList(),
            noteTagsMap = tagsMap,
            filter = GraphFilterState(showTags = true, showOrphans = false),
            localCenterNoteId = null
        )
        assertEquals(2, nodes.count { !it.isTag })
        assertEquals(2, nodes.count { it.isTag })
        assertEquals(3, edges.count { it.isTagLink })

        val (filteredNodes, _) = buildGraphData(
            allNotes = listOf(a, b),
            allLinks = emptyList(),
            noteTagsMap = tagsMap,
            filter = GraphFilterState(searchQuery = "path:Lab", showTags = false),
            localCenterNoteId = null
        )
        assertEquals(listOf("n1"), filteredNodes.map { it.id })
    }

    @Test
    fun `matchColorGroup picks first matching rule and supports tunable forces`() {
        val a = note("n1", "Roadmap", folder = "Projects")
        val b = note("n2", "Reflection", folder = "Daily")
        val tagsMap = mapOf("n1" to setOf("active"))
        val (nodes, edges) = buildGraphData(
            allNotes = listOf(a, b),
            allLinks = listOf(
                NoteLinkEntity(id = 1, sourceNoteId = "n1", targetRawTitle = "Reflection", targetNormalizedTitle = "reflection", targetNoteId = "n2", displayAlias = null, contextSnippet = "")
            ),
            noteTagsMap = tagsMap,
            filter = GraphFilterState(),
            localCenterNoteId = null
        )
        val groups = listOf(
            GraphColorGroup(id = "g1", query = "#active", colorKey = "amber"),
            GraphColorGroup(id = "g2", query = "path:Projects", colorKey = "teal")
        )
        val roadmap = nodes.first { it.id == "n1" }
        val reflection = nodes.first { it.id == "n2" }
        assertEquals("amber", matchColorGroup(roadmap, tagsMap, groups)?.colorKey)
        assertNull(matchColorGroup(reflection, tagsMap, groups))

        val positions = mutableMapOf<String, NodePhysicsState>()
        seedInitialPositions(nodes, positions)
        val energy = stepGraphPhysics(
            nodes = nodes,
            edges = edges,
            positions = positions,
            draggedNodeId = null,
            pinnedCenterId = null,
            dt = 0.016f,
            centerForce = 1.2f,
            repelForce = 1.8f,
            linkForce = 1.6f,
            linkDistance = 90f,
            nodeSizeScale = 1.4f
        )
        assertFalse(energy.isNaN())
        assertTrue(energy >= 0f)
    }
}

