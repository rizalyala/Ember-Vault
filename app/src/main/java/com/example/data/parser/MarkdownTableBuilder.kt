package com.example.data.parser

enum class TableAlignment(val marker: String, val label: String) {
    LEFT(":---", "Left"),
    CENTER(":---:", "Center"),
    RIGHT("---:", "Right");

    fun next(): TableAlignment = when (this) {
        LEFT -> CENTER
        CENTER -> RIGHT
        RIGHT -> LEFT
    }
}

data class MarkdownTableDraft(
    val headers: List<String>,
    val rows: List<List<String>>,
    val alignments: List<TableAlignment>
) {
    val columnCount: Int get() = headers.size
    val bodyRowCount: Int get() = rows.size
}

/**
 * Pure Kotlin helper backing the visual Markdown Table Builder dialog.
 */
object MarkdownTableBuilder {
    const val MIN_COLUMNS = 2
    const val MAX_COLUMNS = 6
    const val MIN_BODY_ROWS = 1
    const val MAX_BODY_ROWS = 8

    fun createDraft(columns: Int = 3, bodyRows: Int = 2): MarkdownTableDraft {
        val cols = columns.coerceIn(MIN_COLUMNS, MAX_COLUMNS)
        val rCount = bodyRows.coerceIn(MIN_BODY_ROWS, MAX_BODY_ROWS)
        return MarkdownTableDraft(
            headers = List(cols) { idx -> "Column ${idx + 1}" },
            rows = List(rCount) { List(cols) { "" } },
            alignments = List(cols) { TableAlignment.LEFT }
        )
    }

    fun resize(
        draft: MarkdownTableDraft,
        columns: Int,
        bodyRows: Int
    ): MarkdownTableDraft {
        val cols = columns.coerceIn(MIN_COLUMNS, MAX_COLUMNS)
        val rCount = bodyRows.coerceIn(MIN_BODY_ROWS, MAX_BODY_ROWS)
        val nextHeaders = List(cols) { idx ->
            draft.headers.getOrNull(idx) ?: "Column ${idx + 1}"
        }
        val nextAlignments = List(cols) { idx ->
            draft.alignments.getOrNull(idx) ?: TableAlignment.LEFT
        }
        val nextRows = List(rCount) { rIdx ->
            val existingRow = draft.rows.getOrNull(rIdx).orEmpty()
            List(cols) { cIdx -> existingRow.getOrNull(cIdx).orEmpty() }
        }
        return MarkdownTableDraft(
            headers = nextHeaders,
            rows = nextRows,
            alignments = nextAlignments
        )
    }

    fun updateHeader(draft: MarkdownTableDraft, colIndex: Int, value: String): MarkdownTableDraft {
        if (colIndex !in draft.headers.indices) return draft
        val next = draft.headers.toMutableList().apply { this[colIndex] = value }
        return draft.copy(headers = next)
    }

    fun updateCell(
        draft: MarkdownTableDraft,
        rowIndex: Int,
        colIndex: Int,
        value: String
    ): MarkdownTableDraft {
        if (rowIndex !in draft.rows.indices || colIndex !in draft.headers.indices) return draft
        val nextRows = draft.rows.mapIndexed { rIdx, row ->
            if (rIdx == rowIndex) row.mapIndexed { cIdx, cell -> if (cIdx == colIndex) value else cell }
            else row
        }
        return draft.copy(rows = nextRows)
    }

    fun cycleAlignment(draft: MarkdownTableDraft, colIndex: Int): MarkdownTableDraft {
        if (colIndex !in draft.alignments.indices) return draft
        val next = draft.alignments.toMutableList().apply { this[colIndex] = this[colIndex].next() }
        return draft.copy(alignments = next)
    }

    fun sanitizeCell(raw: String): String =
        raw.replace("\r\n", " ")
            .replace("\n", " ")
            .replace("\r", " ")
            .replace("|", "\\|")
            .trim()

    fun toMarkdown(draft: MarkdownTableDraft): String {
        val cols = draft.headers.size
        if (cols == 0) return ""
        val headerCells = draft.headers.mapIndexed { idx, raw ->
            sanitizeCell(raw).ifBlank { "Column ${idx + 1}" }
        }
        val alignCells = List(cols) { idx ->
            draft.alignments.getOrNull(idx)?.marker ?: TableAlignment.LEFT.marker
        }
        val sb = StringBuilder()
        sb.append("| ").append(headerCells.joinToString(" | ")).append(" |\n")
        sb.append("| ").append(alignCells.joinToString(" | ")).append(" |\n")
        draft.rows.forEach { row ->
            val cells = List(cols) { idx -> sanitizeCell(row.getOrNull(idx).orEmpty()) }
            sb.append("| ").append(cells.joinToString(" | ")).append(" |\n")
        }
        return sb.toString()
    }
}
