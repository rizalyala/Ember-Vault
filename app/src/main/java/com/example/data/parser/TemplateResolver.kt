package com.example.data.parser

import com.example.data.storage.VaultFileManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TemplateItem(
    val id: String,
    val title: String,
    val relativePath: String?,
    val content: String,
    val isBuiltIn: Boolean
)

data class SharePayload(
    val subject: String,
    val rawText: String,
    val extractedUrl: String?,
    val suggestedTitle: String
)

enum class ShareCaptureDestination(val label: String) {
    NEW_INBOX("Inbox Note"),
    DAILY_NOTE("Today's Daily"),
    TEMPLATE_NOTE("Template Note")
}

object TemplateResolver {

    private val URL_REGEX = Regex("""https?://[^\s<>\[\]()"]+""", RegexOption.IGNORE_CASE)

    val builtInTemplates: List<TemplateItem> = listOf(
        TemplateItem(
            id = "builtin_web_clip",
            title = "Web Clip",
            relativePath = null,
            content = """
                ---
                date: {{date}}
                tags: [inbox, reading]
                ---
                # {{title}}

                Source: {{url}}

                ## Key Takeaways
                - {{content}}

                ## Follow-Up
                - [ ] Review and link to [[ ]]
            """.trimIndent(),
            isBuiltIn = true
        ),
        TemplateItem(
            id = "builtin_quick_idea",
            title = "Quick Idea",
            relativePath = null,
            content = """
                ---
                date: {{date}}
                tags: [idea]
                ---
                # {{title}}

                {{content}}

                ## Connections
                - Related to [[ ]]
            """.trimIndent(),
            isBuiltIn = true
        ),
        TemplateItem(
            id = "builtin_meeting",
            title = "Meeting Notes",
            relativePath = null,
            content = """
                ---
                date: {{date}}
                tags: [meeting]
                ---
                # {{title}}

                *Captured {{date}} at {{time}}*

                ## Agenda & Notes
                {{content}}

                ## Action Items
                - [ ] 
            """.trimIndent(),
            isBuiltIn = true
        )
    )

    fun loadTemplates(fileManager: VaultFileManager): List<TemplateItem> {
        val customTemplates = fileManager.listAllMarkdownFiles()
            .filter { file ->
                file.folderPath.equals("Templates", ignoreCase = true) ||
                    file.folderPath.startsWith("Templates/", ignoreCase = true)
            }
            .map { file ->
                TemplateItem(
                    id = "custom_${file.relativePath}",
                    title = file.title,
                    relativePath = file.relativePath,
                    content = file.content,
                    isBuiltIn = false
                )
            }
        val customTitles = customTemplates.map { it.title.lowercase(Locale.ROOT) }.toSet()
        val builtins = builtInTemplates.filterNot { it.title.lowercase(Locale.ROOT) in customTitles }
        return customTemplates + builtins
    }

    fun parseShareIntent(subject: String?, text: String?): SharePayload? {
        val cleanText = text?.trim().orEmpty()
        val cleanSubject = subject?.trim().orEmpty()
        if (cleanText.isBlank() && cleanSubject.isBlank()) return null

        val urlMatch = URL_REGEX.find(cleanText)
        val extractedUrl = urlMatch?.value?.trimEnd('.', ',', ';', ')')
        val suggestedTitle = when {
            cleanSubject.isNotBlank() -> MarkdownParser.sanitizeFileName(cleanSubject)
            extractedUrl != null -> {
                val host = extractedUrl
                    .removePrefix("https://")
                    .removePrefix("http://")
                    .substringBefore('/')
                    .removePrefix("www.")
                MarkdownParser.sanitizeFileName("Clip from $host")
            }
            else -> {
                val firstLine = cleanText.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().take(52)
                MarkdownParser.sanitizeFileName(firstLine.ifBlank { "Shared Note" })
            }
        }

        return SharePayload(
            subject = cleanSubject,
            rawText = cleanText,
            extractedUrl = extractedUrl,
            suggestedTitle = suggestedTitle
        )
    }

    fun expandTemplate(
        templateContent: String,
        title: String,
        sharedText: String = "",
        sharedUrl: String? = null,
        extraTags: List<String> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(Date(nowMillis))
        val dateTimeStr = "$dateStr $timeStr"
        val urlText = sharedUrl?.takeIf { it.isNotBlank() } ?: "—"
        val bodyText = sharedText.ifBlank { "" }

        var expanded = templateContent
            .replace("{{datetime}}", dateTimeStr)
            .replace("{{date}}", dateStr)
            .replace("{{time}}", timeStr)
            .replace("{{title}}", title)
            .replace("{{url}}", urlText)
            .replace("{{content}}", bodyText)

        if (extraTags.isNotEmpty()) {
            val tagLine = extraTags.distinct().joinToString(" ") { "#${it.removePrefix("#").trim()}" }
            expanded = "$expanded\n\n$tagLine"
        }
        return expanded.trimEnd() + "\n"
    }

    fun formatInboxClip(
        title: String,
        rawText: String,
        extractedUrl: String?,
        tags: List<String>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(Date(nowMillis))
        val cleanTags = (listOf("inbox") + tags.map { it.removePrefix("#").trim().lowercase(Locale.ROOT) })
            .filter { it.isNotBlank() }
            .distinct()

        return buildString {
            appendLine("---")
            appendLine("captured: $dateStr $timeStr")
            appendLine("tags: [${cleanTags.joinToString(", ")}]")
            appendLine("---")
            appendLine("# $title")
            appendLine()
            if (!extractedUrl.isNullOrBlank()) {
                appendLine("> [!INFO] Source Link")
                appendLine("> [$extractedUrl]($extractedUrl)")
                appendLine()
            }
            val bodyWithoutDuplicateUrl = if (!extractedUrl.isNullOrBlank() && rawText.trim() == extractedUrl) {
                ""
            } else {
                rawText.trim()
            }
            if (bodyWithoutDuplicateUrl.isNotEmpty()) {
                appendLine(bodyWithoutDuplicateUrl)
            }
        }.trimEnd() + "\n"
    }

    fun appendClipToDailyContent(
        existingDailyContent: String,
        title: String,
        rawText: String,
        extractedUrl: String?,
        tags: List<String>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(Date(nowMillis))
        val tagSuffix = tags
            .map { "#${it.removePrefix("#").trim().lowercase(Locale.ROOT)}" }
            .filter { it.length > 1 }
            .distinct()
            .joinToString(" ")

        val clipBlock = buildString {
            append("- **$timeStr — $title**")
            if (tagSuffix.isNotEmpty()) append(" $tagSuffix")
            appendLine()
            if (!extractedUrl.isNullOrBlank()) {
                appendLine("  - Link: [$extractedUrl]($extractedUrl)")
            }
            val body = if (!extractedUrl.isNullOrBlank() && rawText.trim() == extractedUrl) "" else rawText.trim()
            if (body.isNotEmpty()) {
                body.lines().forEach { line ->
                    if (line.isNotBlank()) appendLine("  - $line")
                }
            }
        }.trimEnd()

        val notesHeadingRegex = Regex("""(^##\s+Notes\s*$)""", RegexOption.MULTILINE)
        val match = notesHeadingRegex.find(existingDailyContent)
        return if (match != null) {
            val insertAt = match.range.last + 1
            val before = existingDailyContent.substring(0, insertAt).trimEnd('\n')
            val after = existingDailyContent.substring(insertAt).trimStart('\n')
            if (after.isEmpty()) {
                "$before\n$clipBlock\n"
            } else {
                "$before\n$clipBlock\n\n$after"
            }
        } else {
            "${existingDailyContent.trimEnd()}\n\n## Captured\n$clipBlock\n"
        }
    }
}
