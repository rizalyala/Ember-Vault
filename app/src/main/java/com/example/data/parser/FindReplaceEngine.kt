package com.example.data.parser

/**
 * Pure Kotlin helper for in-note Find & Replace operations.
 * Keeps match computation and replacement logic fast and unit-testable.
 */
object FindReplaceEngine {

    fun findMatches(
        text: String,
        query: String,
        caseSensitive: Boolean = false
    ): List<IntRange> {
        if (query.isEmpty() || text.isEmpty()) return emptyList()
        val matches = mutableListOf<IntRange>()
        var startIndex = 0
        while (startIndex <= text.length - query.length) {
            val found = text.indexOf(
                string = query,
                startIndex = startIndex,
                ignoreCase = !caseSensitive
            )
            if (found < 0) break
            matches.add(found until (found + query.length))
            startIndex = found + query.length.coerceAtLeast(1)
        }
        return matches
    }

    fun replaceOne(
        text: String,
        range: IntRange,
        replacement: String
    ): Pair<String, Int> {
        if (range.first < 0 || range.last >= text.length || range.first > range.last) {
            return text to range.first.coerceIn(0, text.length)
        }
        val updated = text.replaceRange(range, replacement)
        return updated to (range.first + replacement.length)
    }

    fun replaceAll(
        text: String,
        query: String,
        replacement: String,
        caseSensitive: Boolean = false
    ): Pair<String, Int> {
        val matches = findMatches(text, query, caseSensitive)
        if (matches.isEmpty()) return text to 0
        val sb = StringBuilder(text.length)
        var cursor = 0
        for (range in matches) {
            sb.append(text, cursor, range.first)
            sb.append(replacement)
            cursor = range.last + 1
        }
        sb.append(text, cursor, text.length)
        return sb.toString() to matches.size
    }
}
