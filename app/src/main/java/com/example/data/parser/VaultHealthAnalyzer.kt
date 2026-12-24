package com.example.data.parser

import com.example.data.local.NoteEntity
import com.example.data.local.NoteLinkEntity
import java.util.Locale

data class DuplicateGroup(
    val hash: String,
    val notes: List<NoteEntity>,
    val recommendedKeepId: String
)

data class BrokenLinkIssue(
    val normalizedTarget: String,
    val displayTitle: String,
    val referringNoteTitles: List<String>,
    val referenceCount: Int
)

data class VaultHealthReport(
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val conflictCopies: List<NoteEntity> = emptyList(),
    val emptyStubs: List<NoteEntity> = emptyList(),
    val orphanNotes: List<NoteEntity> = emptyList(),
    val brokenLinks: List<BrokenLinkIssue> = emptyList(),
    val analyzedAt: Long = 0L
) {
    val extraDuplicateCount: Int
        get() = duplicateGroups.sumOf { (it.notes.size - 1).coerceAtLeast(0) }

    val totalActionableIssues: Int
        get() = extraDuplicateCount + conflictCopies.size + emptyStubs.size + orphanNotes.size + brokenLinks.size

    val isSpotless: Boolean
        get() = totalActionableIssues == 0
}

object VaultHealthAnalyzer {

    private val CONFLICT_PATTERN = Regex("""\(conflict\s+\d{4}-\d{2}-\d{2}""", RegexOption.IGNORE_CASE)
    private val FRONTMATTER_REGEX = Regex("""^---\r?\n([\s\S]*?)\r?\n---(?:\r?\n|$)""")
    private val TIMESTAMP_LINE_REGEX = Regex("""^(?:updated|modified|date|last_modified)\s*:.*$""", RegexOption.MULTILINE)
    private val HEADING_ONLY_REGEX = Regex("""^#{1,6}\s+.*$""")
    private val WS_REGEX = Regex("""\s+""")

    // Wait 5 minutes before flagging a brand-new empty note as a stub
    const val EMPTY_STUB_GRACE_MS = 5 * 60 * 1000L

    fun analyze(
        notes: List<NoteEntity>,
        links: List<NoteLinkEntity>,
        contentsByNoteId: Map<String, String>,
        nowMillis: Long = System.currentTimeMillis()
    ): VaultHealthReport {
        if (notes.isEmpty()) return VaultHealthReport(analyzedAt = nowMillis)

        val noteById = notes.associateBy { it.id }
        val normalizedTitles = notes.map { it.normalizedTitle }.toSet()

        // 1. Exact duplicate groups (normalized content ignoring trailing whitespace & volatile frontmatter timestamps)
        val duplicateGroups = notes
            .groupBy { note ->
                val raw = contentsByNoteId[note.id]
                if (raw != null) {
                    val normalized = normalizeForDuplicateHash(raw)
                    if (normalized.isBlank()) "EMPTY:${note.id}" else MarkdownParser.sha256(normalized)
                } else {
                    if (note.wordCount == 0 && note.excerpt.isBlank()) "EMPTY:${note.id}" else note.contentHash
                }
            }
            .filter { (key, group) -> !key.startsWith("EMPTY:") && group.size > 1 }
            .map { (hash, group) ->
                // Prefer newest non-conflict note, tie-broken by shorter path
                val sorted = group.sortedWith(
                    compareBy<NoteEntity> { isConflictCopy(it) }
                        .thenByDescending { it.modifiedAt }
                        .thenBy { it.relativePath.length }
                )
                DuplicateGroup(
                    hash = hash,
                    notes = sorted,
                    recommendedKeepId = sorted.first().id
                )
            }
            .sortedByDescending { it.notes.size }

        // 2. Sync conflict copies
        val conflictCopies = notes
            .filter { isConflictCopy(it) }
            .sortedByDescending { it.modifiedAt }

        // 3. Empty / stub notes (blank or heading-only body, older than grace period)
        val emptyStubs = notes
            .filter { note ->
                val content = contentsByNoteId[note.id]
                val tooFresh = note.modifiedAt > 0L && (nowMillis - note.modifiedAt) < EMPTY_STUB_GRACE_MS
                !tooFresh && !isConflictCopy(note) && isEmptyOrHeadingOnly(content, note)
            }
            .sortedBy { it.modifiedAt }

        // 4. Orphan notes (zero outgoing links AND zero incoming links)
        val outgoingIds = links.map { it.sourceNoteId }.toSet()
        val incomingIds = buildSet {
            links.forEach { link ->
                link.targetNoteId?.let { add(it) }
                notes.filter { it.normalizedTitle == link.targetNormalizedTitle }
                    .forEach { add(it.id) }
            }
        }
        val orphanNotes = notes
            .filter { it.id !in outgoingIds && it.id !in incomingIds }
            .sortedByDescending { it.modifiedAt }

        // 5. Broken / unresolved [[wikilinks]]
        val brokenLinks = links
            .filter { it.targetNoteId == null && it.targetNormalizedTitle !in normalizedTitles }
            .groupBy { it.targetNormalizedTitle }
            .map { (normTarget, rows) ->
                val refs = rows.mapNotNull { noteById[it.sourceNoteId]?.title }.distinct().sorted()
                BrokenLinkIssue(
                    normalizedTarget = normTarget,
                    displayTitle = rows.first().targetRawTitle.trim().ifBlank { normTarget },
                    referringNoteTitles = refs,
                    referenceCount = rows.size
                )
            }
            .sortedWith(compareByDescending<BrokenLinkIssue> { it.referenceCount }.thenBy { it.displayTitle.lowercase(Locale.ROOT) })

        return VaultHealthReport(
            duplicateGroups = duplicateGroups,
            conflictCopies = conflictCopies,
            emptyStubs = emptyStubs,
            orphanNotes = orphanNotes,
            brokenLinks = brokenLinks,
            analyzedAt = nowMillis
        )
    }

    fun isConflictCopy(note: NoteEntity): Boolean {
        return CONFLICT_PATTERN.containsMatchIn(note.title) ||
            CONFLICT_PATTERN.containsMatchIn(note.relativePath)
    }

    private fun normalizeForDuplicateHash(raw: String): String {
        val withoutFrontmatterTimestamps = FRONTMATTER_REGEX.replace(raw) { match ->
            val cleaned = TIMESTAMP_LINE_REGEX.replace(match.groupValues[1], "")
            "---\n$cleaned\n---\n"
        }
        return withoutFrontmatterTimestamps
            .replace("\r\n", "\n")
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .trim()
            .replace(WS_REGEX, " ")
    }

    private fun isEmptyOrHeadingOnly(content: String?, note: NoteEntity): Boolean {
        if (content == null) {
            return note.wordCount == 0 && note.excerpt.isBlank()
        }
        val body = FRONTMATTER_REGEX.replaceFirst(content, "")
        val meaningfulLines = body.lines()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() && !HEADING_ONLY_REGEX.matches(line) && line != "---"
            }
        return meaningfulLines.isEmpty()
    }
}
