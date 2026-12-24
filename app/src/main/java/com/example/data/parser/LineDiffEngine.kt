package com.example.data.parser

enum class DiffLineType {
    UNCHANGED,
    ADDED,
    REMOVED
}

data class DiffLine(
    val type: DiffLineType,
    val text: String
)

data class DiffResult(
    val lines: List<DiffLine>,
    val addedCount: Int,
    val removedCount: Int
) {
    val hasChanges: Boolean
        get() = addedCount > 0 || removedCount > 0
}

object LineDiffEngine {

    private const val MAX_DP_CELLS = 250_000

    /**
     * Computes a clean line-by-line diff transforming [oldText] (snapshot) into [newText] (current).
     * Uses exact LCS on typical Markdown notes and falls back to bounded prefix/suffix + Myers-free
     * line matching on very large documents so memory stays small.
     */
    fun diff(oldText: String, newText: String): DiffResult {
        val oldLines = if (oldText.isEmpty()) emptyList() else oldText.replace("\r\n", "\n").split("\n")
        val newLines = if (newText.isEmpty()) emptyList() else newText.replace("\r\n", "\n").split("\n")

        if (oldLines == newLines) {
            return DiffResult(
                lines = oldLines.map { DiffLine(DiffLineType.UNCHANGED, it) },
                addedCount = 0,
                removedCount = 0
            )
        }

        // Trim matching prefix & suffix first to keep DP matrix tiny on typical edits
        var prefix = 0
        while (prefix < oldLines.size && prefix < newLines.size && oldLines[prefix] == newLines[prefix]) {
            prefix++
        }
        var suffix = 0
        while (
            suffix < (oldLines.size - prefix) &&
            suffix < (newLines.size - prefix) &&
            oldLines[oldLines.size - 1 - suffix] == newLines[newLines.size - 1 - suffix]
        ) {
            suffix++
        }

        val midOld = oldLines.subList(prefix, oldLines.size - suffix)
        val midNew = newLines.subList(prefix, newLines.size - suffix)

        val midDiff = if (midOld.size.toLong() * midNew.size.toLong() <= MAX_DP_CELLS) {
            computeLcsDiff(midOld, midNew)
        } else {
            midOld.map { DiffLine(DiffLineType.REMOVED, it) } +
                midNew.map { DiffLine(DiffLineType.ADDED, it) }
        }

        val result = buildList {
            for (i in 0 until prefix) {
                add(DiffLine(DiffLineType.UNCHANGED, oldLines[i]))
            }
            addAll(midDiff)
            for (i in (oldLines.size - suffix) until oldLines.size) {
                add(DiffLine(DiffLineType.UNCHANGED, oldLines[i]))
            }
        }

        return DiffResult(
            lines = result,
            addedCount = result.count { it.type == DiffLineType.ADDED },
            removedCount = result.count { it.type == DiffLineType.REMOVED }
        )
    }

    private fun computeLcsDiff(a: List<String>, b: List<String>): List<DiffLine> {
        val n = a.size
        val m = b.size
        if (n == 0) return b.map { DiffLine(DiffLineType.ADDED, it) }
        if (m == 0) return a.map { DiffLine(DiffLineType.REMOVED, it) }

        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (a[i] == b[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    maxOf(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val out = mutableListOf<DiffLine>()
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                a[i] == b[j] -> {
                    out.add(DiffLine(DiffLineType.UNCHANGED, a[i]))
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    out.add(DiffLine(DiffLineType.REMOVED, a[i]))
                    i++
                }
                else -> {
                    out.add(DiffLine(DiffLineType.ADDED, b[j]))
                    j++
                }
            }
        }
        while (i < n) {
            out.add(DiffLine(DiffLineType.REMOVED, a[i++]))
        }
        while (j < m) {
            out.add(DiffLine(DiffLineType.ADDED, b[j++]))
        }
        return out
    }
}
