package com.example.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.example.ui.theme.EmberPalette
import com.example.ui.theme.LightEmberPalette

class MarkdownSyntaxTransformation(
    palette: EmberPalette = LightEmberPalette
) : VisualTransformation {

    private val headingStyle = SpanStyle(color = palette.primaryInk, fontWeight = FontWeight.SemiBold)
    private val quoteStyle = SpanStyle(color = palette.inkSecondary, fontStyle = FontStyle.Italic)
    private val fenceStyle = SpanStyle(color = palette.inkMuted)
    private val boldStyle = SpanStyle(color = palette.inkPrimary, fontWeight = FontWeight.Bold)
    private val codeStyle = SpanStyle(color = palette.primaryInk)
    private val wikiStyle = SpanStyle(color = palette.primary, fontWeight = FontWeight.Medium)
    private val tagStyle = SpanStyle(color = palette.secondary, fontWeight = FontWeight.Medium)

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) return TransformedText(text, OffsetMapping.Identity)

        val highlighted = buildAnnotatedString {
            append(raw)

            HEADING_REGEX.findAll(raw).forEach { m ->
                addStyle(headingStyle, m.range.first, m.range.last + 1)
            }
            BLOCKQUOTE_REGEX.findAll(raw).forEach { m ->
                addStyle(quoteStyle, m.range.first, m.range.last + 1)
            }
            FENCE_REGEX.findAll(raw).forEach { m ->
                addStyle(fenceStyle, m.range.first, m.range.last + 1)
            }
            BOLD_REGEX.findAll(raw).forEach { m ->
                addStyle(boldStyle, m.range.first, m.range.last + 1)
            }
            CODE_REGEX.findAll(raw).forEach { m ->
                addStyle(codeStyle, m.range.first, m.range.last + 1)
            }
            WIKILINK_REGEX.findAll(raw).forEach { m ->
                addStyle(wikiStyle, m.range.first, m.range.last + 1)
            }
            TAG_REGEX.findAll(raw).forEach { m ->
                val group = m.groups[1] ?: return@forEach
                addStyle(tagStyle, group.range.first, group.range.last + 1)
            }
        }
        return TransformedText(highlighted, OffsetMapping.Identity)
    }

    private companion object {
        val HEADING_REGEX = Regex("""^#{1,6}\s+.*$""", RegexOption.MULTILINE)
        val BLOCKQUOTE_REGEX = Regex("""^>.*$""", RegexOption.MULTILINE)
        val FENCE_REGEX = Regex("""^---\s*$""", RegexOption.MULTILINE)
        val BOLD_REGEX = Regex("""\*\*[^*\n]+\*\*""")
        val CODE_REGEX = Regex("""`[^`\n]+`""")
        val WIKILINK_REGEX = Regex("""\[\[[^\]\n]+\]\]""")
        val TAG_REGEX = Regex("""(?:^|[\s,;(])(#[A-Za-z][A-Za-z0-9_/-]*)""")
    }
}
