package com.example.data.export

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.File
import java.util.Locale

/**
 * Exports a Markdown note to Android's native Print / Save-as-PDF sheet using an ephemeral
 * off-screen WebView print adapter. Keeps zero external PDF library dependencies and works
 * completely offline (including local vault attachments via file:// URIs).
 */
object NotePdfExporter {

    private var activePrintWebView: WebView? = null

    fun printNoteAsPdf(
        context: Context,
        title: String,
        markdown: String,
        resolveAttachmentFile: (String) -> File?
    ) {
        val html = buildPrintableHtml(
            title = title,
            markdown = markdown,
            resolveAttachmentFile = resolveAttachmentFile
        )

        val webView = WebView(context)
        webView.settings.apply {
            allowFileAccess = true
            allowContentAccess = false
            javaScriptEnabled = false
            loadWithOverviewMode = true
            useWideViewPort = true
        }
        activePrintWebView = webView

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true

            override fun onPageFinished(view: WebView?, url: String?) {
                val target = view ?: return
                val printManager = context.getSystemService(PrintManager::class.java) ?: return
                val safeJobName = title.trim().ifBlank { "Uteku Note" }
                    .replace(Regex("""[\\/:*?"<>|]"""), "-")
                val adapter = target.createPrintDocumentAdapter(safeJobName)
                printManager.print(
                    safeJobName,
                    adapter,
                    PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                        .build()
                )
            }
        }

        webView.loadDataWithBaseURL("file:///", html, "text/html", "UTF-8", null)
    }

    internal fun buildPrintableHtml(
        title: String,
        markdown: String,
        resolveAttachmentFile: (String) -> File? = { null }
    ): String {
        val bodyHtml = markdownToHtml(markdown, resolveAttachmentFile)
        val escapedTitle = escapeHtml(title.ifBlank { "Note" })
        return """
            <!doctype html>
            <html>
            <head>
              <meta charset="utf-8" />
              <title>$escapedTitle</title>
              <style>
                @page { margin: 18mm 16mm; }
                body {
                  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Georgia, serif;
                  color: #1F241F;
                  font-size: 11pt;
                  line-height: 1.62;
                  margin: 0;
                }
                h1 { font-size: 20pt; margin: 0 0 10pt 0; padding-bottom: 5pt; border-bottom: 1px solid #DCD4C6; color: #1F241F; }
                h2 { font-size: 15pt; margin: 16pt 0 6pt 0; color: #1F4733; }
                h3 { font-size: 12.5pt; margin: 12pt 0 4pt 0; color: #2F6349; }
                h4, h5, h6 { font-size: 11pt; margin: 10pt 0 4pt 0; color: #4F564E; }
                p { margin: 6pt 0; }
                ul, ol { margin: 6pt 0; padding-left: 18pt; }
                li { margin: 2pt 0; }
                .task { list-style: none; margin-left: -14pt; }
                blockquote {
                  margin: 10pt 0;
                  padding: 8pt 12pt;
                  border-left: 3px solid #9C5A3C;
                  background: #F7F4EE;
                  color: #4F564E;
                }
                .callout {
                  margin: 10pt 0;
                  padding: 10pt 12pt;
                  border-left: 4px solid #2F6349;
                  background: #DFECE4;
                  border-radius: 4pt;
                }
                .callout-title {
                  font-weight: 700;
                  font-size: 9pt;
                  letter-spacing: 0.6pt;
                  text-transform: uppercase;
                  color: #1F4733;
                  margin-bottom: 3pt;
                }
                pre {
                  background: #EFEAE0;
                  border: 1px solid #DCD4C6;
                  border-radius: 4pt;
                  padding: 9pt 10pt;
                  overflow-wrap: break-word;
                  white-space: pre-wrap;
                  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
                  font-size: 9pt;
                  line-height: 1.45;
                }
                code {
                  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
                  font-size: 9.5pt;
                  background: #EFEAE0;
                  padding: 1pt 3pt;
                  border-radius: 3pt;
                }
                pre code { background: transparent; padding: 0; }
                table { border-collapse: collapse; width: 100%; margin: 10pt 0; font-size: 9.5pt; }
                th, td { border: 1px solid #DCD4C6; padding: 5pt 7pt; text-align: left; }
                th { background: #EFEAE0; color: #1F4733; font-weight: 600; }
                hr { border: none; border-top: 1px solid #DCD4C6; margin: 14pt 0; }
                img { max-width: 100%; height: auto; border-radius: 4pt; margin: 8pt 0; display: block; }
                .wikilink { color: #2F6349; font-weight: 600; }
                .tag { color: #9C5A3C; font-size: 9.5pt; }
                .meta {
                  background: #F7F4EE;
                  border: 1px solid #DCD4C6;
                  border-radius: 4pt;
                  padding: 7pt 10pt;
                  margin-bottom: 12pt;
                  font-size: 9pt;
                  color: #4F564E;
                }
                .doc-footer {
                  margin-top: 22pt;
                  padding-top: 8pt;
                  border-top: 1px solid #DCD4C6;
                  font-size: 8.5pt;
                  color: #686E65;
                }
              </style>
            </head>
            <body>
              <h1>$escapedTitle</h1>
              $bodyHtml
              <div class="doc-footer">Exported from Uteku</div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun markdownToHtml(
        markdown: String,
        resolveAttachmentFile: (String) -> File?
    ): String {
        val lines = markdown.replace("\r\n", "\n").lines()
        val out = StringBuilder()
        var i = 0

        if (lines.isNotEmpty() && lines[0].trim() == "---") {
            val endIdx = lines.drop(1).indexOfFirst { it.trim() == "---" }
            if (endIdx >= 0) {
                val metaLines = lines.subList(1, endIdx + 1)
                    .mapNotNull { fm ->
                        val colon = fm.indexOf(':')
                        if (colon > 0) "<strong>${escapeHtml(fm.substring(0, colon).trim())}:</strong> ${escapeHtml(fm.substring(colon + 1).trim())}"
                        else null
                    }
                if (metaLines.isNotEmpty()) {
                    out.append("<div class=\"meta\">").append(metaLines.joinToString(" &nbsp;·&nbsp; ")).append("</div>\n")
                }
                i = endIdx + 2
            }
        }

        while (i < lines.size) {
            val trimmed = lines[i].trim()
            if (trimmed.isEmpty()) {
                i++
                continue
            }

            if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
                val fence = trimmed.take(3)
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith(fence)) {
                    codeLines.add(lines[i])
                    i++
                }
                if (i < lines.size) i++
                out.append("<pre><code>").append(escapeHtml(codeLines.joinToString("\n"))).append("</code></pre>\n")
                continue
            }

            if (trimmed.matches(Regex("""^(-{3,}|\*{3,}|_{3,})$"""))) {
                out.append("<hr />\n")
                i++
                continue
            }

            val heading = Regex("""^(#{1,6})\s+(.*)$""").find(trimmed)
            if (heading != null) {
                val level = heading.groupValues[1].length
                out.append("<h$level>").append(renderInline(heading.groupValues[2], resolveAttachmentFile)).append("</h$level>\n")
                i++
                continue
            }

            val obsImg = Regex("""^!\[\[([^\]]+)\]\]$""").find(trimmed)
            if (obsImg != null) {
                val target = obsImg.groupValues[1].substringBefore('|').trim()
                val file = resolveAttachmentFile(target)
                if (file != null && file.exists()) {
                    out.append("<img src=\"${file.toURI()}\" alt=\"${escapeHtml(target)}\" />\n")
                } else {
                    out.append("<p><em>[Image: ${escapeHtml(target)}]</em></p>\n")
                }
                i++
                continue
            }

            val mdImg = Regex("""^!\[([^\]]*)\]\(([^)]+)\)$""").find(trimmed)
            if (mdImg != null) {
                val alt = mdImg.groupValues[1]
                val path = mdImg.groupValues[2].trim()
                val file = resolveAttachmentFile(path)
                if (file != null && file.exists()) {
                    out.append("<img src=\"${file.toURI()}\" alt=\"${escapeHtml(alt)}\" />\n")
                } else {
                    out.append("<p><em>[Image: ${escapeHtml(alt.ifBlank { path })}]</em></p>\n")
                }
                i++
                continue
            }

            if (trimmed.startsWith(">")) {
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoteLines.add(lines[i].trim().removePrefix(">").removePrefix(" "))
                    i++
                }
                val first = quoteLines.firstOrNull().orEmpty()
                val callout = Regex("""^\[!([A-Za-z]+)\]\s*(.*)$""").find(first)
                if (callout != null) {
                    val type = callout.groupValues[1].lowercase(Locale.ROOT)
                    val calloutTitle = callout.groupValues[2].ifBlank { type.replaceFirstChar { it.uppercase() } }
                    val body = quoteLines.drop(1).joinToString("<br />") { renderInline(it, resolveAttachmentFile) }
                    out.append("<div class=\"callout\"><div class=\"callout-title\">${escapeHtml(calloutTitle)}</div>$body</div>\n")
                } else {
                    val body = quoteLines.joinToString("<br />") { renderInline(it, resolveAttachmentFile) }
                    out.append("<blockquote>$body</blockquote>\n")
                }
                continue
            }

            if (trimmed.contains("|") && i + 1 < lines.size &&
                lines[i + 1].trim().matches(Regex("""^\|?[\s:|-]+\|[\s:|-]*$""")) &&
                lines[i + 1].contains("-")
            ) {
                val headers = splitTable(trimmed)
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size && lines[i].trim().contains("|") && lines[i].trim().isNotEmpty()) {
                    rows.add(splitTable(lines[i].trim()))
                    i++
                }
                out.append("<table><thead><tr>")
                headers.forEach { out.append("<th>").append(renderInline(it, resolveAttachmentFile)).append("</th>") }
                out.append("</tr></thead><tbody>")
                rows.forEach { row ->
                    out.append("<tr>")
                    headers.indices.forEach { idx ->
                        out.append("<td>").append(renderInline(row.getOrNull(idx).orEmpty(), resolveAttachmentFile)).append("</td>")
                    }
                    out.append("</tr>")
                }
                out.append("</tbody></table>\n")
                continue
            }

            if (trimmed.matches(Regex("""^[-*+]\s+.*"""))) {
                out.append("<ul>\n")
                while (i < lines.size && lines[i].trim().matches(Regex("""^[-*+]\s+.*"""))) {
                    val itemText = lines[i].trim().replaceFirst(Regex("""^[-*+]\s+"""), "")
                    val task = Regex("""^\[([ xX])\]\s*(.*)$""").find(itemText)
                    if (task != null) {
                        val box = if (task.groupValues[1].equals("x", true)) "&#9745;" else "&#9744;"
                        out.append("<li class=\"task\">$box ").append(renderInline(task.groupValues[2], resolveAttachmentFile)).append("</li>\n")
                    } else {
                        out.append("<li>").append(renderInline(itemText, resolveAttachmentFile)).append("</li>\n")
                    }
                    i++
                }
                out.append("</ul>\n")
                continue
            }

            if (trimmed.matches(Regex("""^\d+\.\s+.*"""))) {
                out.append("<ol>\n")
                while (i < lines.size && lines[i].trim().matches(Regex("""^\d+\.\s+.*"""))) {
                    val itemText = lines[i].trim().replaceFirst(Regex("""^\d+\.\s+"""), "")
                    out.append("<li>").append(renderInline(itemText, resolveAttachmentFile)).append("</li>\n")
                    i++
                }
                out.append("</ol>\n")
                continue
            }

            val para = mutableListOf<String>()
            while (i < lines.size) {
                val cur = lines[i].trim()
                if (cur.isEmpty() || cur.startsWith("#") || cur.startsWith("```") ||
                    cur.startsWith("~~~") || cur.startsWith(">") ||
                    cur.startsWith("![[") || cur.matches(Regex("""^!\[.*\]\(.*\)$""")) ||
                    cur.matches(Regex("""^[-*+]\s+.*""")) ||
                    cur.matches(Regex("""^\d+\.\s+.*""")) ||
                    cur.matches(Regex("""^(-{3,}|\*{3,}|_{3,})$"""))
                ) break
                para.add(cur)
                i++
            }
            if (para.isNotEmpty()) {
                out.append("<p>").append(para.joinToString("<br />") { renderInline(it, resolveAttachmentFile) }).append("</p>\n")
            }
        }
        return out.toString()
    }

    private fun renderInline(raw: String, resolveAttachmentFile: (String) -> File?): String {
        val sb = StringBuilder()
        var cursor = 0
        val regex = Regex(
            """(`[^`\n]+`)|(\[\[([^\]|#]+)(?:#[^\]|]*)?(?:\|([^\]]+))?\]\])|(\[([^\]]+)\]\((https?://[^)\s]+)\))|(\*\*([^*]+)\*\*)|(__([^_]+)__)|(\*([^*\n]+)\*)|(~~([^~]+)~~)|(==([^=]+)==)|((?:(?<=^)|(?<=[\s,;(]))#([A-Za-z][A-Za-z0-9_/-]*))"""
        )
        regex.findAll(raw).forEach { m ->
            if (m.range.first > cursor) {
                sb.append(escapeHtml(raw.substring(cursor, m.range.first)))
            }
            when {
                m.groups[1] != null -> sb.append("<code>").append(escapeHtml(m.groups[1]!!.value.removeSurrounding("`"))).append("</code>")
                m.groups[2] != null -> {
                    val label = m.groups[4]?.value?.trim()?.takeIf { it.isNotEmpty() } ?: m.groups[3]!!.value.trim()
                    sb.append("<span class=\"wikilink\">").append(escapeHtml(label)).append("</span>")
                }
                m.groups[5] != null -> sb.append(escapeHtml(m.groups[6]!!.value))
                m.groups[8] != null -> sb.append("<strong>").append(escapeHtml(m.groups[9]!!.value)).append("</strong>")
                m.groups[10] != null -> sb.append("<strong>").append(escapeHtml(m.groups[11]!!.value)).append("</strong>")
                m.groups[12] != null -> sb.append("<em>").append(escapeHtml(m.groups[13]!!.value)).append("</em>")
                m.groups[14] != null -> sb.append("<del>").append(escapeHtml(m.groups[15]!!.value)).append("</del>")
                m.groups[16] != null -> sb.append("<mark>").append(escapeHtml(m.groups[17]!!.value)).append("</mark>")
                m.groups[18] != null -> sb.append("<span class=\"tag\">#").append(escapeHtml(m.groups[19]!!.value)).append("</span>")
            }
            cursor = m.range.last + 1
        }
        if (cursor < raw.length) sb.append(escapeHtml(raw.substring(cursor)))
        return sb.toString()
    }

    private fun splitTable(line: String): List<String> =
        line.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() }

    private fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
