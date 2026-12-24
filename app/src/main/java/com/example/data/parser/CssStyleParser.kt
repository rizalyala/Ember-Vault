package com.example.data.parser

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.example.data.local.CssSnippetEntity
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CopperSecondary
import com.example.ui.theme.DmSansFontFamily
import com.example.ui.theme.EspressoCanvas
import com.example.ui.theme.EspressoCard
import com.example.ui.theme.EspressoHairline
import com.example.ui.theme.EspressoSidebar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NewsreaderFontFamily
import com.example.ui.theme.ParchmentPrimary
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.TaupeSecondary
import com.example.ui.theme.TerracottaError
import com.example.ui.theme.UmberMuted
import java.util.Locale

data class ResolvedElementStyle(
    val color: Color? = null,
    val backgroundColor: Color? = null,
    val gradientEndColor: Color? = null,
    val borderColor: Color? = null,
    val borderLeftColor: Color? = null,
    val borderLeftWidthDp: Float? = null,
    val borderBottomColor: Color? = null,
    val borderBottomWidthDp: Float? = null,
    val borderWidthDp: Float? = null,
    val borderRadiusDp: Float? = null,
    val fontSizeSp: Float? = null,
    val lineHeightMultiplier: Float? = null,
    val letterSpacingSp: Float? = null,
    val fontWeight: FontWeight? = null,
    val fontStyle: FontStyle? = null,
    val fontFamily: FontFamily? = null,
    val textDecoration: TextDecoration? = null,
    val paddingVerticalDp: Float? = null,
    val paddingHorizontalDp: Float? = null,
    val marginVerticalDp: Float? = null
)

data class ResolvedPreviewTheme(
    val bgPrimary: Color = EspressoCanvas,
    val bgSurface: Color = EspressoSidebar,
    val bgElevated: Color = EspressoCard,
    val borderSubtle: Color = EspressoHairline,
    val textPrimary: Color = ParchmentPrimary,
    val textSecondary: Color = TaupeSecondary,
    val textMuted: Color = UmberMuted,
    val accentAmber: Color = AmberPrimary,
    val accentCopper: Color = CopperSecondary,
    val accentSage: Color = SageSuccess,
    val accentTerracotta: Color = TerracottaError,
    val baseFontSizeSp: Float = 15.5f,
    val baseLineHeight: Float = 1.62f,
    val baseFontFamily: FontFamily = DmSansFontFamily,
    val styles: Map<String, ResolvedElementStyle> = emptyMap()
) {
    fun forTag(vararg keys: String): ResolvedElementStyle {
        var merged = ResolvedElementStyle()
        keys.forEach { key ->
            styles[key]?.let { s -> merged = merged.mergeWith(s) }
        }
        return merged
    }
}

private fun ResolvedElementStyle.mergeWith(other: ResolvedElementStyle): ResolvedElementStyle {
    return ResolvedElementStyle(
        color = other.color ?: color,
        backgroundColor = other.backgroundColor ?: backgroundColor,
        gradientEndColor = other.gradientEndColor ?: gradientEndColor,
        borderColor = other.borderColor ?: borderColor,
        borderLeftColor = other.borderLeftColor ?: borderLeftColor,
        borderLeftWidthDp = other.borderLeftWidthDp ?: borderLeftWidthDp,
        borderBottomColor = other.borderBottomColor ?: borderBottomColor,
        borderBottomWidthDp = other.borderBottomWidthDp ?: borderBottomWidthDp,
        borderWidthDp = other.borderWidthDp ?: borderWidthDp,
        borderRadiusDp = other.borderRadiusDp ?: borderRadiusDp,
        fontSizeSp = other.fontSizeSp ?: fontSizeSp,
        lineHeightMultiplier = other.lineHeightMultiplier ?: lineHeightMultiplier,
        letterSpacingSp = other.letterSpacingSp ?: letterSpacingSp,
        fontWeight = other.fontWeight ?: fontWeight,
        fontStyle = other.fontStyle ?: fontStyle,
        fontFamily = other.fontFamily ?: fontFamily,
        textDecoration = other.textDecoration ?: textDecoration,
        paddingVerticalDp = other.paddingVerticalDp ?: paddingVerticalDp,
        paddingHorizontalDp = other.paddingHorizontalDp ?: paddingHorizontalDp,
        marginVerticalDp = other.marginVerticalDp ?: marginVerticalDp
    )
}

object CssStyleParser {

    private val COMMENT_REGEX = Regex("""/\*[\s\S]*?\*/""")
    private val RULE_REGEX = Regex("""([^{}]+)\{([^{}]*)\}""")
    private val VAR_REF_REGEX = Regex("""var\(\s*(--[A-Za-z0-9_-]+)\s*(?:,\s*([^)]+))?\)""")
    private val WS_REGEX = Regex("""\s+""")
    private val FONT_SIZE_REGEX = Regex("""([0-9]+(?:\.[0-9]+)?)(px|em|rem|sp)?""")
    private val LENGTH_DP_REGEX = Regex("""([0-9]+(?:\.[0-9]+)?)(px|em|rem|dp)?""")
    private val LENGTH_SP_REGEX = Regex("""(-?[0-9]+(?:\.[0-9]+)?)(px|em|rem|sp)?""")
    private val COLOR_EXTRACT_REGEX = Regex("""rgba?\([^)]+\)|#[0-9a-fA-F]{3,8}""")
    private val COLOR_SPLIT_REGEX = Regex("""[\s,]+""")
    private val RGB_REGEX = Regex("""rgba?\(\s*([0-9.]+)\s*,\s*([0-9.]+)\s*,\s*([0-9.]+)(?:\s*,\s*([0-9.]+))?\s*\)""")

    private val NAMED_COLORS = mapOf(
        "transparent" to Color.Transparent,
        "white" to Color(0xFFFFFFFF),
        "ivory" to Color(0xFFFFFFF0),
        "cream" to Color(0xFFF5EBDC),
        "parchment" to Color(0xFFF2EAE1),
        "black" to Color(0xFF000000),
        "amber" to AmberPrimary,
        "gold" to Color(0xFFF4C46A),
        "orange" to Color(0xFFE58E35),
        "copper" to CopperSecondary,
        "coral" to Color(0xFFE07A5F),
        "red" to Color(0xFFD66A5C),
        "terracotta" to TerracottaError,
        "green" to SageSuccess,
        "sage" to SageSuccess,
        "emerald" to Color(0xFF6BA87D),
        "cyan" to Color(0xFF67B7B5),
        "teal" to Color(0xFF5FA8A5),
        "blue" to Color(0xFF6F9FD8),
        "violet" to Color(0xFFA78BFA),
        "purple" to Color(0xFF9F7AEA),
        "pink" to Color(0xFFDB8DA4),
        "gray" to Color(0xFF8C8C8C),
        "grey" to Color(0xFF8C8C8C),
        "brown" to Color(0xFF7B5740)
    )

    fun resolve(enabledSnippets: List<CssSnippetEntity>): ResolvedPreviewTheme {
        val variables = mutableMapOf(
            "--bg-primary" to "#FBF8F3",
            "--bg-surface" to "#F4EFE6",
            "--bg-elevated" to "#F1EBE1",
            "--border-subtle" to "#E2D7C7",
            "--text-primary" to "#211B16",
            "--text-secondary" to "#5E5247",
            "--text-muted" to "#8A7C6E",
            "--accent-amber" to "#A84A1A",
            "--accent-copper" to "#B86B1F",
            "--accent-sage" to "#3F6A4A",
            "--accent-terracotta" to "#B0413E",
            "--line-height" to "1.65",
            "--font-serif" to "serif",
            "--font-sans" to "sans",
            "--font-mono" to "mono"
        )

        val rawCombined = enabledSnippets.joinToString("\n") { it.cssContent }
        val cleaned = COMMENT_REGEX.replace(rawCombined, "")
        val elementStyles = mutableMapOf<String, ResolvedElementStyle>()

        // Pass 1: collect :root CSS custom properties
        RULE_REGEX.findAll(cleaned).forEach { match ->
            val selectors = match.groupValues[1].trim()
            val body = match.groupValues[2]
            if (selectors.split(",").any { it.trim().equals(":root", ignoreCase = true) }) {
                parseDeclarations(body).forEach { (prop, value) ->
                    if (prop.startsWith("--")) {
                        variables[prop.lowercase(Locale.ROOT)] = value.trim()
                    }
                }
            }
        }

        // Pass 2: resolve element rules
        RULE_REGEX.findAll(cleaned).forEach { match ->
            val selectorsRaw = match.groupValues[1]
            val declarations = parseDeclarations(match.groupValues[2])
            selectorsRaw.split(",").forEach { rawSel ->
                val sel = normalizeSelector(rawSel)
                if (sel.isEmpty() || sel == ":root") return@forEach
                val parsed = buildElementStyle(declarations, variables)
                val existing = elementStyles[sel]
                elementStyles[sel] = if (existing == null) parsed else existing.mergeWith(parsed)
            }
        }

        val bodyStyle = elementStyles["body"]
        val bgPrimary = bodyStyle?.backgroundColor
            ?: parseColor(variables["--bg-primary"], variables)
            ?: EspressoCanvas
        val textPrimary = bodyStyle?.color
            ?: parseColor(variables["--text-primary"], variables)
            ?: ParchmentPrimary
        val baseLineHeight = variables["--line-height"]?.toFloatOrNull()
            ?: bodyStyle?.lineHeightMultiplier
            ?: 1.62f
        val baseFontSize = bodyStyle?.fontSizeSp ?: 15.5f
        val baseFontFamily = bodyStyle?.fontFamily ?: DmSansFontFamily

        return ResolvedPreviewTheme(
            bgPrimary = bgPrimary,
            bgSurface = parseColor(variables["--bg-surface"], variables) ?: EspressoSidebar,
            bgElevated = parseColor(variables["--bg-elevated"], variables) ?: EspressoCard,
            borderSubtle = parseColor(variables["--border-subtle"], variables) ?: EspressoHairline,
            textPrimary = textPrimary,
            textSecondary = parseColor(variables["--text-secondary"], variables) ?: TaupeSecondary,
            textMuted = parseColor(variables["--text-muted"], variables) ?: UmberMuted,
            accentAmber = parseColor(variables["--accent-amber"], variables) ?: AmberPrimary,
            accentCopper = parseColor(variables["--accent-copper"], variables) ?: CopperSecondary,
            accentSage = parseColor(variables["--accent-sage"], variables) ?: SageSuccess,
            accentTerracotta = parseColor(variables["--accent-terracotta"], variables) ?: TerracottaError,
            baseFontSizeSp = baseFontSize.coerceIn(11f, 26f),
            baseLineHeight = baseLineHeight.coerceIn(1.15f, 2.3f),
            baseFontFamily = baseFontFamily,
            styles = elementStyles
        )
    }

    private fun normalizeSelector(raw: String): String {
        val clean = raw.trim().lowercase(Locale.ROOT)
        return when {
            clean == "a.wikilink" -> ".wikilink"
            clean == "a.tag-pill" -> ".tag-pill"
            clean == "pre code" -> "pre-code"
            clean == "main.note-content" -> "body"
            else -> clean.replace(Regex("""\s+"""), " ")
        }
    }

    private fun parseDeclarations(body: String): List<Pair<String, String>> {
        return body.split(";")
            .mapNotNull { entry ->
                val colon = entry.indexOf(':')
                if (colon <= 0) null
                else entry.substring(0, colon).trim().lowercase(Locale.ROOT) to
                    entry.substring(colon + 1).trim().removeSuffix("!important").trim()
            }
    }

    private fun buildElementStyle(
        decls: List<Pair<String, String>>,
        vars: Map<String, String>
    ): ResolvedElementStyle {
        var color: Color? = null
        var bg: Color? = null
        var gradEnd: Color? = null
        var borderColor: Color? = null
        var borderLeftColor: Color? = null
        var borderLeftWidth: Float? = null
        var borderBottomColor: Color? = null
        var borderBottomWidth: Float? = null
        var borderWidth: Float? = null
        var borderRadius: Float? = null
        var fontSizeSp: Float? = null
        var lineHeight: Float? = null
        var letterSpacingSp: Float? = null
        var fontWeight: FontWeight? = null
        var fontStyle: FontStyle? = null
        var fontFamily: FontFamily? = null
        var textDecoration: TextDecoration? = null
        var paddingV: Float? = null
        var paddingH: Float? = null
        var marginV: Float? = null

        decls.forEach { (prop, rawVal) ->
            val v = resolveVars(rawVal, vars)
            when (prop) {
                "color" -> color = parseColor(v, vars)
                "background-color" -> bg = parseColor(v, vars)
                "background" -> {
                    val gradientColors = extractAllColors(v, vars)
                    if (v.contains("gradient", ignoreCase = true) && gradientColors.size >= 2) {
                        bg = gradientColors.first()
                        gradEnd = gradientColors.last()
                    } else if (gradientColors.isNotEmpty()) {
                        bg = gradientColors.first()
                    }
                }
                "border" -> {
                    parseLengthDp(v)?.let { borderWidth = it }
                    extractAllColors(v, vars).firstOrNull()?.let { borderColor = it }
                }
                "border-left" -> {
                    parseLengthDp(v)?.let { borderLeftWidth = it }
                    extractAllColors(v, vars).firstOrNull()?.let { borderLeftColor = it }
                }
                "border-bottom" -> {
                    parseLengthDp(v)?.let { borderBottomWidth = it }
                    extractAllColors(v, vars).firstOrNull()?.let { borderBottomColor = it }
                }
                "border-color" -> borderColor = parseColor(v, vars)
                "border-radius" -> parseLengthDp(v)?.let { borderRadius = it }
                "font-size" -> parseFontSizeSp(v)?.let { fontSizeSp = it }
                "line-height" -> v.toFloatOrNull()?.let { lineHeight = it }
                "letter-spacing" -> parseLengthSp(v)?.let { letterSpacingSp = it }
                "font-weight" -> fontWeight = parseFontWeight(v)
                "font-style" -> {
                    fontStyle = if (v.contains("italic", ignoreCase = true) || v.contains("oblique", ignoreCase = true)) {
                        FontStyle.Italic
                    } else FontStyle.Normal
                }
                "font-family" -> fontFamily = parseFontFamily(v)
                "text-decoration" -> {
                    textDecoration = when {
                        v.contains("underline", true) -> TextDecoration.Underline
                        v.contains("line-through", true) -> TextDecoration.LineThrough
                        v.contains("none", true) -> TextDecoration.None
                        else -> null
                    }
                }
                "padding" -> {
                    val parts = v.split(Regex("""\s+""")).mapNotNull { parseLengthDp(it) }
                    if (parts.size == 1) {
                        paddingV = parts[0]
                        paddingH = parts[0]
                    } else if (parts.size >= 2) {
                        paddingV = parts[0]
                        paddingH = parts[1]
                    }
                }
                "padding-bottom", "padding-top" -> parseLengthDp(v)?.let { paddingV = it }
                "padding-left", "padding-right" -> parseLengthDp(v)?.let { paddingH = it }
                "margin" -> {
                    val parts = v.split(Regex("""\s+""")).mapNotNull { parseLengthDp(it) }
                    if (parts.isNotEmpty()) marginV = parts[0]
                }
                "margin-top", "margin-bottom" -> parseLengthDp(v)?.let { marginV = it }
            }
        }

        return ResolvedElementStyle(
            color = color,
            backgroundColor = bg,
            gradientEndColor = gradEnd,
            borderColor = borderColor,
            borderLeftColor = borderLeftColor,
            borderLeftWidthDp = borderLeftWidth,
            borderBottomColor = borderBottomColor,
            borderBottomWidthDp = borderBottomWidth,
            borderWidthDp = borderWidth,
            borderRadiusDp = borderRadius,
            fontSizeSp = fontSizeSp,
            lineHeightMultiplier = lineHeight,
            letterSpacingSp = letterSpacingSp,
            fontWeight = fontWeight,
            fontStyle = fontStyle,
            fontFamily = fontFamily,
            textDecoration = textDecoration,
            paddingVerticalDp = paddingV,
            paddingHorizontalDp = paddingH,
            marginVerticalDp = marginV
        )
    }

    private fun resolveVars(raw: String, vars: Map<String, String>, depth: Int = 0): String {
        if (depth > 3 || !raw.contains("var(")) return raw
        val replaced = VAR_REF_REGEX.replace(raw) { m ->
            val key = m.groupValues[1].lowercase(Locale.ROOT)
            val fallback = m.groupValues.getOrNull(2)?.trim().orEmpty()
            vars[key] ?: fallback.ifEmpty { m.value }
        }
        return if (replaced == raw) replaced else resolveVars(replaced, vars, depth + 1)
    }

    private fun parseFontWeight(v: String): FontWeight? {
        return when (v.lowercase(Locale.ROOT).trim()) {
            "100", "200", "300", "light" -> FontWeight.Light
            "400", "normal" -> FontWeight.Normal
            "500", "medium" -> FontWeight.Medium
            "600", "semibold" -> FontWeight.SemiBold
            "700", "bold" -> FontWeight.Bold
            "800", "900", "bolder" -> FontWeight.ExtraBold
            else -> null
        }
    }

    private fun parseFontFamily(v: String): FontFamily? {
        val low = v.lowercase(Locale.ROOT)
        return when {
            low.contains("mono") || low.contains("code") || low.contains("jetbrains") || low.contains("courier") -> JetBrainsMonoFontFamily
            low.contains("jakarta") || low.contains("geometric") -> PlusJakartaSansFontFamily
            low.contains("serif") || low.contains("georgia") || low.contains("newsreader") || low.contains("times") -> NewsreaderFontFamily
            low.contains("dm sans") || low.contains("sans") || low.contains("inter") || low.contains("roboto") || low.contains("system") -> DmSansFontFamily
            else -> null
        }
    }

    private fun parseFontSizeSp(v: String): Float? {
        val m = FONT_SIZE_REGEX.find(v) ?: return null
        val num = m.groupValues[1].toFloatOrNull() ?: return null
        val unit = m.groupValues[2].lowercase(Locale.ROOT)
        return when (unit) {
            "em", "rem" -> (num * 15.5f).coerceIn(10f, 38f)
            else -> num.coerceIn(10f, 38f)
        }
    }

    private fun parseLengthDp(v: String): Float? {
        val m = LENGTH_DP_REGEX.find(v) ?: return null
        val num = m.groupValues[1].toFloatOrNull() ?: return null
        val unit = m.groupValues[2].lowercase(Locale.ROOT)
        return when (unit) {
            "em", "rem" -> (num * 15f).coerceIn(0f, 48f)
            else -> num.coerceIn(0f, 48f)
        }
    }

    private fun parseLengthSp(v: String): Float? {
        val m = LENGTH_SP_REGEX.find(v) ?: return null
        val num = m.groupValues[1].toFloatOrNull() ?: return null
        val unit = m.groupValues[2].lowercase(Locale.ROOT)
        return when (unit) {
            "em", "rem" -> (num * 15f).coerceIn(-2f, 6f)
            else -> num.coerceIn(-2f, 6f)
        }
    }

    private fun extractAllColors(value: String, vars: Map<String, String>): List<Color> {
        val resolved = resolveVars(value, vars)
        val found = mutableListOf<Color>()
        COLOR_EXTRACT_REGEX.findAll(resolved).forEach { m ->
            parseColor(m.value, vars)?.let { found.add(it) }
        }
        if (found.isEmpty()) {
            resolved.split(COLOR_SPLIT_REGEX).forEach { token ->
                NAMED_COLORS[token.lowercase(Locale.ROOT)]?.let { found.add(it) }
            }
        }
        return found
    }

    private fun parseColor(raw: String?, vars: Map<String, String>): Color? {
        if (raw.isNullOrBlank()) return null
        val v = resolveVars(raw.trim(), vars).lowercase(Locale.ROOT)
        NAMED_COLORS[v]?.let { return it }

        if (v.startsWith("#")) {
            val hex = v.removePrefix("#")
            return runCatching {
                when (hex.length) {
                    3 -> {
                        val r = hex[0].toString().repeat(2)
                        val g = hex[1].toString().repeat(2)
                        val b = hex[2].toString().repeat(2)
                        Color(android.graphics.Color.parseColor("#$r$g$b"))
                    }
                    6 -> Color(android.graphics.Color.parseColor("#$hex"))
                    8 -> {
                        // CSS #RRGGBBAA -> Android #AARRGGBB
                        val rrggbb = hex.substring(0, 6)
                        val aa = hex.substring(6, 8)
                        Color(android.graphics.Color.parseColor("#$aa$rrggbb"))
                    }
                    else -> null
                }
            }.getOrNull()
        }

        val rgbMatch = RGB_REGEX.find(v)
        if (rgbMatch != null) {
            val r = rgbMatch.groupValues[1].toFloatOrNull()?.toInt()?.coerceIn(0, 255) ?: return null
            val g = rgbMatch.groupValues[2].toFloatOrNull()?.toInt()?.coerceIn(0, 255) ?: return null
            val b = rgbMatch.groupValues[3].toFloatOrNull()?.toInt()?.coerceIn(0, 255) ?: return null
            val a = rgbMatch.groupValues.getOrNull(4)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
            return Color(r / 255f, g / 255f, b / 255f, a)
        }

        return null
    }
}
