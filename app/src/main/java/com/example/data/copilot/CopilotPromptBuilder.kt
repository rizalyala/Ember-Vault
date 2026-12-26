package com.example.data.copilot

import com.example.data.parser.MarkdownParser
import org.json.JSONObject
import java.net.URI
import java.util.Locale

data class ScopedContextPayload(
    val blockText: String,
    val includedTitles: List<String>,
    val totalChars: Int,
    val wasTruncated: Boolean
)

sealed class EndpointValidation {
    data class Valid(val normalizedBaseUrl: String) : EndpointValidation()
    data class Invalid(val reason: String) : EndpointValidation()
}

object CopilotPromptBuilder {

    const val MAX_CHARS_PER_NOTE = 16_000
    const val MAX_TOTAL_CONTEXT_CHARS = 40_000

    fun validateEndpointUrl(rawUrl: String, allowLocalHttp: Boolean): EndpointValidation {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            return EndpointValidation.Invalid("Endpoint URL cannot be empty.")
        }
        val uri = runCatching { URI(trimmed) }.getOrNull()
            ?: return EndpointValidation.Invalid("Endpoint URL is malformed.")
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        val host = uri.host?.lowercase(Locale.ROOT)
            ?: return EndpointValidation.Invalid("Endpoint URL must include a valid host.")
        if (scheme == "https") {
            return EndpointValidation.Valid(trimmed)
        }
        if (scheme == "http" && allowLocalHttp && isLoopbackOrPrivateHost(host)) {
            return EndpointValidation.Valid(trimmed)
        }
        return if (scheme == "http") {
            EndpointValidation.Invalid("Remote AI endpoints must use HTTPS (HTTP is only allowed for local/LAN servers).")
        } else {
            EndpointValidation.Invalid("Unsupported URL scheme \"$scheme\". Use https://.")
        }
    }

    private fun isLoopbackOrPrivateHost(host: String): Boolean {
        if (host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2" || host == "::1") {
            return true
        }
        if (host.startsWith("192.168.") || host.startsWith("10.")) return true
        val match172 = Regex("""^172\.(\d+)\.""").find(host)
        val secondOctet = match172?.groupValues?.get(1)?.toIntOrNull()
        return secondOctet != null && secondOctet in 16..31
    }

    /**
     * Builds the outbound prompt context strictly from [selectedNotes] (title -> markdown body).
     * Notes not present in [selectedNotes] are never read or transmitted.
     */
    fun buildScopedContext(selectedNotes: List<Pair<String, String>>): ScopedContextPayload {
        if (selectedNotes.isEmpty()) {
            return ScopedContextPayload(
                blockText = "",
                includedTitles = emptyList(),
                totalChars = 0,
                wasTruncated = false
            )
        }
        val sb = StringBuilder()
        val includedTitles = mutableListOf<String>()
        var remainingBudget = MAX_TOTAL_CONTEXT_CHARS
        var truncated = false

        selectedNotes.forEach { (title, rawContent) ->
            if (remainingBudget <= 0) {
                truncated = true
                return@forEach
            }
            val perNoteCap = minOf(MAX_CHARS_PER_NOTE, remainingBudget)
            val snippet = if (rawContent.length > perNoteCap) {
                truncated = true
                rawContent.take(perNoteCap) + "\n...[truncated for context limit]"
            } else {
                rawContent
            }
            includedTitles.add(title)
            sb.append("=== NOTE: ").append(title).append(" ===\n")
            sb.append(snippet.trimEnd()).append("\n\n")
            remainingBudget -= snippet.length
        }

        val text = sb.toString().trimEnd()
        return ScopedContextPayload(
            blockText = text,
            includedTitles = includedTitles,
            totalChars = text.length,
            wasTruncated = truncated
        )
    }

    fun buildChatSystemInstruction(contextPayload: ScopedContextPayload): String {
        return if (contextPayload.includedTitles.isEmpty()) {
            """
            You are EmberVault Assistant, a concise Markdown research and writing assistant.
            The user has NOT attached any vault notes to this request.
            Answer clearly in clean Markdown. Do not invent or pretend to know private notes that were not provided.
            """.trimIndent()
        } else {
            val titleList = contextPayload.includedTitles.joinToString(", ") { "[[$it]]" }
            """
            You are EmberVault Assistant, a concise Markdown writing and knowledge assistant.
            Answer using ONLY the explicitly attached notes below ($titleList).
            When referencing facts from an attached note, cite it inline using [[Note Title]] wikilink syntax.
            If the attached notes do not contain enough information, say so clearly instead of guessing.
            """.trimIndent()
        }
    }

    fun buildUserPromptWithContext(userPrompt: String, contextPayload: ScopedContextPayload): String {
        return if (contextPayload.blockText.isEmpty()) {
            userPrompt.trim()
        } else {
            """
            [ATTACHED VAULT NOTES — EXPLICITLY SELECTED BY USER]
            ${contextPayload.blockText}

            [USER REQUEST]
            ${userPrompt.trim()}
            """.trimIndent()
        }
    }

    fun buildNoteActionPrompt(
        action: CopilotNoteAction,
        noteTitle: String,
        noteContent: String
    ): Pair<String, String> {
        val system = """
            You are EmberVault Assistant, an editorial Markdown assistant.
            Return clean, well-structured Markdown ready to paste into a note.
            Do NOT wrap the entire response in ```markdown code fences.
            Preserve any existing [[wikilinks]] and #tags where appropriate.
        """.trimIndent()

        val directive = when (action) {
            CopilotNoteAction.SUMMARIZE ->
                "Summarize the note below into a crisp TL;DR and bulleted key takeaways."
            CopilotNoteAction.REWRITE ->
                "Rewrite the note below to improve clarity, flow, and structure while keeping all facts, [[wikilinks]], and #tags intact."
            CopilotNoteAction.EXPAND ->
                "Expand the note below by fleshing out key points, adding logical subheadings, and concrete follow-up bullets without changing its core voice."
        }

        val cappedBody = if (noteContent.length > MAX_CHARS_PER_NOTE) {
            noteContent.take(MAX_CHARS_PER_NOTE) + "\n...[truncated]"
        } else {
            noteContent
        }

        val user = """
            $directive

            === NOTE: $noteTitle ===
            $cappedBody
        """.trimIndent()
        return system to user
    }

    fun buildLinkTagSuggestionPrompt(
        noteTitle: String,
        noteContent: String,
        vaultTitles: List<String>,
        vaultTags: List<String>,
        existingLinksNormalized: Set<String>,
        existingNoteTags: Set<String>
    ): Pair<String, String> {
        val system = """
            You are a knowledge-graph assistant for a Markdown vault.
            Reply ONLY with valid JSON matching this exact schema (no markdown fences, no prose):
            {"links":[{"title":"Note Title","reason":"short 4-8 word reason"}],"tags":["tag-name"]}
        """.trimIndent()

        val candidateTitles = vaultTitles
            .filter {
                val norm = MarkdownParser.normalizeTitle(it)
                norm != MarkdownParser.normalizeTitle(noteTitle) && norm !in existingLinksNormalized
            }
            .take(80)

        val candidateTags = vaultTags
            .filter { it.lowercase(Locale.ROOT) !in existingNoteTags }
            .take(40)

        val cappedBody = if (noteContent.length > MAX_CHARS_PER_NOTE) {
            noteContent.take(MAX_CHARS_PER_NOTE)
        } else {
            noteContent
        }

        val user = """
            Analyze the note below and suggest up to 5 relevant [[wikilinks]] and up to 5 concise #tags.
            Prefer existing vault note titles when relevant, or propose at most 1-2 worthwhile new note titles.
            Do NOT repeat links or tags already present in the note.
            Tags must be lowercase alphanumeric/hyphenated without a leading '#'.

            Existing vault note titles (titles only): ${candidateTitles.joinToString(", ").ifEmpty { "(none)" }}
            Existing vault tags: ${candidateTags.joinToString(", ").ifEmpty { "(none)" }}

            === ACTIVE NOTE: $noteTitle ===
            $cappedBody
        """.trimIndent()
        return system to user
    }

    fun parseLinkTagSuggestions(
        rawResponse: String,
        sourceNoteId: String,
        sourceNoteTitle: String,
        existingVaultTitlesNormalized: Set<String>,
        existingVaultTags: Set<String>,
        alreadyLinkedNormalized: Set<String>,
        alreadyTaggedNormalized: Set<String>
    ): CopilotLinkTagSuggestions {
        val cleaned = extractJsonObjectString(rawResponse)
        val obj = runCatching { JSONObject(cleaned) }.getOrNull()
        val links = mutableListOf<SuggestedWikiLink>()
        val seenLinks = mutableSetOf<String>()
        val tags = mutableListOf<SuggestedTag>()
        val seenTags = mutableSetOf<String>()

        val linksArray = obj?.optJSONArray("links")
        if (linksArray != null) {
            for (i in 0 until linksArray.length()) {
                val item = linksArray.optJSONObject(i)
                val rawTitle = item?.optString("title")?.trim()
                    ?: linksArray.optString(i).trim()
                val cleanTitle = rawTitle.removePrefix("[[").removeSuffix("]]").trim()
                val norm = MarkdownParser.normalizeTitle(cleanTitle)
                if (cleanTitle.isNotBlank() &&
                    norm != MarkdownParser.normalizeTitle(sourceNoteTitle) &&
                    norm !in alreadyLinkedNormalized &&
                    seenLinks.add(norm)
                ) {
                    val reason = item?.optString("reason")?.trim().orEmpty()
                    links.add(
                        SuggestedWikiLink(
                            targetTitle = cleanTitle,
                            existsInVault = norm in existingVaultTitlesNormalized,
                            reason = reason
                        )
                    )
                }
            }
        }

        val tagsArray = obj?.optJSONArray("tags")
        if (tagsArray != null) {
            for (i in 0 until tagsArray.length()) {
                val rawTag = tagsArray.optString(i).trim().removePrefix("#").lowercase(Locale.ROOT)
                val valid = rawTag.matches(Regex("""[a-z][a-z0-9_/-]*"""))
                if (valid && rawTag !in alreadyTaggedNormalized && seenTags.add(rawTag)) {
                    tags.add(
                        SuggestedTag(
                            tag = rawTag,
                            existsInVault = rawTag in existingVaultTags
                        )
                    )
                }
            }
        }

        return CopilotLinkTagSuggestions(
            sourceNoteId = sourceNoteId,
            sourceNoteTitle = sourceNoteTitle,
            links = links.take(6),
            tags = tags.take(6)
        )
    }

    internal fun extractJsonObjectString(raw: String): String {
        val trimmed = raw.trim()
        val fenced = Regex("""```(?:json)?\s*([\s\S]*?)```""", RegexOption.IGNORE_CASE).find(trimmed)
        val inner = fenced?.groupValues?.get(1)?.trim() ?: trimmed
        val start = inner.indexOf('{')
        val end = inner.lastIndexOf('}')
        return if (start >= 0 && end > start) inner.substring(start, end + 1) else inner
    }

    fun applyAcceptedLinksAndTags(
        content: String,
        acceptedLinks: List<String>,
        acceptedTags: List<String>
    ): String {
        var updated = content
        val unlinkedForFooter = mutableListOf<String>()

        acceptedLinks.forEach { title ->
            val before = updated
            updated = MarkdownParser.linkFirstUnlinkedOccurrence(updated, title)
            val norm = MarkdownParser.normalizeTitle(title)
            val alreadyInContent = MarkdownParser.parse(updated).links.any { it.normalizedTitle == norm }
            if (updated == before && !alreadyInContent) {
                unlinkedForFooter.add("[[$title]]")
            }
        }

        val parsedAfterLinks = MarkdownParser.parse(updated)
        val existingTags = parsedAfterLinks.tags.map { it.lowercase(Locale.ROOT) }.toSet()
        val missingTags = acceptedTags
            .map { it.trim().removePrefix("#").lowercase(Locale.ROOT) }
            .filter { it.isNotBlank() && it !in existingTags }
            .distinct()
            .map { "#$it" }

        if (unlinkedForFooter.isNotEmpty() || missingTags.isNotEmpty()) {
            val sb = StringBuilder(updated.trimEnd())
            if (sb.isNotEmpty()) sb.append("\n\n")
            if (unlinkedForFooter.isNotEmpty()) {
                sb.append("Related: ").append(unlinkedForFooter.joinToString(" · "))
            }
            if (missingTags.isNotEmpty()) {
                if (unlinkedForFooter.isNotEmpty()) sb.append("\n")
                sb.append(missingTags.joinToString(" "))
            }
            sb.append("\n")
            updated = sb.toString()
        }
        return updated
    }

    fun sanitizeSingleTurnResponse(raw: String): String {
        val trimmed = raw.trim()
        val fencedMarkdown = Regex("""^```(?:markdown|md)?\r?\n([\s\S]*?)\r?\n```$""", RegexOption.IGNORE_CASE)
            .matchEntire(trimmed)
        return fencedMarkdown?.groupValues?.get(1)?.trim() ?: trimmed
    }
}
