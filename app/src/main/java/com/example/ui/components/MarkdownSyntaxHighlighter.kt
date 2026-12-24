package com.example.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.UmberMuted

class MarkdownSyntaxTransformation : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) return TransformedText(text, OffsetMapping.Identity)

        val highlighted = buildAnnotatedString {
            append(raw)

            HEADING_REGEX.findAll(raw).forEach { m ->
                addStyle(HEADING_STYLE, m.range.first, m.range.last + 1)
            }
            BLOCKQUOTE_REGEX.findAll(raw).forEach { m ->
                addStyle(QUOTE_STYLE, m.range.first, m.range.last + 1)
            }
            FENCE_REGEX.findAll(raw).forEach { m ->
                addStyle(FENCE_STYLE, m.range.first, m.range.last + 1)
            }
            BOLD_REGEX.findAll(raw).forEach { m ->
                addStyle(BOLD_STYLE, m.range.first, m.range.last + 1)
            }
            CODE_REGEX.findAll(raw).forEach { m ->
                addStyle(CODE_STYLE, m.range.first, m.range.last + 1)
            }
            WIKILINK_REGEX.findAll(raw).forEach { m ->
                addStyle(WIKI_STYLE, m.range.first, m.range.last + 1)
            }
            TAG_REGEX.findAll(raw).forEach { m ->
                val group = m.groups[1] ?: return@forEach
                addStyle(TAG_STYLE, group.range.first, group.range.last + 1)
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

        val HEADING_STYLE = SpanStyle(color = AmberGlow, fontWeight = FontWeight.SemiBold)
        val QUOTE_STYLE = SpanStyle(color = TaupeSecondary, fontStyle = FontStyle.Italic)
        val FENCE_STYLE = SpanStyle(color = UmberMuted)
        val BOLD_STYLE = SpanStyle(color = ParchmentPrimary, fontWeight = FontWeight.Bold)
        val CODE_STYLE = SpanStyle(color = AmberGlow)
        val WIKI_STYLE = SpanStyle(color = AmberPrimary, fontWeight = FontWeight.Medium)
        val TAG_STYLE = SpanStyle(color = CopperSecondary, fontWeight = FontWeight.Medium)
    }
}
