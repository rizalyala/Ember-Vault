package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.parser.MarkdownParser
import com.example.ui.theme.DmSansFontFamily
import com.example.ui.theme.EmberPalette
import com.example.ui.theme.EmberTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private sealed class MdBlock {
    data class Frontmatter(val entries: List<Pair<String, String>>) : MdBlock()
    data class Heading(val level: Int, val text: String) : MdBlock()
    data class Paragraph(val text: String) : MdBlock()
    data class BulletItem(val text: String) : MdBlock()
    data class OrderedItem(val number: String, val text: String) : MdBlock()
    data class TaskItem(val index: Int, val checked: Boolean, val text: String) : MdBlock()
    data class Quote(val text: String) : MdBlock()
    data class Callout(val type: String, val title: String, val bodyLines: List<String>) : MdBlock()
    data class CodeBlock(val language: String, val code: String) : MdBlock()
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock()
    data class ImageBlock(val target: String, val caption: String) : MdBlock()
    data object Divider : MdBlock()
}

private data class PreviewTheme(
    val bgPrimary: Color,
    val bgSurface: Color,
    val bgElevated: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentAmber: Color,
    val accentCopper: Color,
    val accentSage: Color,
    val accentTerracotta: Color,
    val baseFontFamily: FontFamily = DmSansFontFamily,
    val baseFontSizeSp: Float = 15.5f,
    val baseLineHeight: Float = 1.62f
)

private fun EmberPalette.toPreviewTheme(preferredFontSizeSp: Float?): PreviewTheme = PreviewTheme(
    bgPrimary = canvas,
    bgSurface = card,
    bgElevated = elevated,
    borderSubtle = hairline,
    textPrimary = inkPrimary,
    textSecondary = inkSecondary,
    textMuted = inkMuted,
    accentAmber = primary,
    accentCopper = secondary,
    accentSage = success,
    accentTerracotta = error,
    baseFontSizeSp = preferredFontSizeSp ?: 15.5f
)

/**
 * Pure Jetpack Compose Markdown preview styled directly by the active app theme palette.
 * Provides instant live rendering with bundled Newsreader/DM Sans/JetBrains Mono fonts.
 */
@Composable
fun MarkdownPreviewWebView(
    markdown: String,
    resolvedNormalizedTitles: Set<String>,
    onWikiLinkClick: (String) -> Unit,
    onTagClick: (String) -> Unit,
    onCheckboxToggle: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compactPreview: Boolean = false,
    preferredFontSizeSp: Float? = null,
    showFrontmatter: Boolean = true,
    scrollState: ScrollState = rememberScrollState(),
    topPadding: Dp? = null,
    bottomPadding: Dp? = null,
    resolveAttachmentFile: (String) -> File? = { null }
) {
    val activePalette = EmberTheme.palette
    val theme = remember(activePalette, preferredFontSizeSp) {
        activePalette.toPreviewTheme(preferredFontSizeSp)
    }
    val blocks = remember(markdown, showFrontmatter) {
        parseBlocks(markdown).let { parsed ->
            if (showFrontmatter) parsed else parsed.filterNot { it is MdBlock.Frontmatter }
        }
    }
    val horizontalPad = if (compactPreview) 14.dp else 20.dp
    val topPad = topPadding ?: if (compactPreview) 12.dp else 18.dp
    val bottomPad = bottomPadding ?: if (compactPreview) 18.dp else 88.dp

    Column(
        modifier = modifier
            .background(theme.bgPrimary)
            .verticalScroll(scrollState)
            .padding(start = horizontalPad, end = horizontalPad, top = topPad, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(if (compactPreview) 6.dp else 10.dp)
    ) {
        if (blocks.isEmpty()) {
            Text(
                text = "Nothing written yet. Switch to Write mode to start capturing ideas…",
                style = TextStyle(
                    fontFamily = theme.baseFontFamily,
                    fontSize = theme.baseFontSizeSp.sp,
                    fontStyle = FontStyle.Italic,
                    color = theme.textMuted
                ),
                modifier = Modifier.padding(top = 20.dp)
            )
        } else {
            blocks.forEach { block ->
                RenderMarkdownBlock(
                    block = block,
                    theme = theme,
                    resolvedTitles = resolvedNormalizedTitles,
                    compactPreview = compactPreview,
                    onWikiLinkClick = onWikiLinkClick,
                    onTagClick = onTagClick,
                    onCheckboxToggle = onCheckboxToggle,
                    resolveAttachmentFile = resolveAttachmentFile
                )
            }
        }
    }
}

@Composable
private fun RenderMarkdownBlock(
    block: MdBlock,
    theme: PreviewTheme,
    resolvedTitles: Set<String>,
    compactPreview: Boolean,
    onWikiLinkClick: (String) -> Unit,
    onTagClick: (String) -> Unit,
    onCheckboxToggle: (Int) -> Unit,
    resolveAttachmentFile: (String) -> File?
) {
    val scale = if (compactPreview) 0.9f else 1f

    when (block) {
        is MdBlock.Frontmatter -> {
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.bgSurface)
                    .border(1.dp, theme.borderSubtle, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                block.entries.forEach { (k, v) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = k,
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = (12f * scale).sp,
                                color = theme.accentCopper
                            ),
                            modifier = Modifier.width(74.dp)
                        )
                        Text(
                            text = v,
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = (12f * scale).sp,
                                color = theme.textSecondary
                            )
                        )
                    }
                }
            }
        }

        is MdBlock.Heading -> {
            val defaultSize = when (block.level) {
                1 -> 26f
                2 -> 21f
                3 -> 18f
                else -> 15.5f
            }
            val defaultColor = when (block.level) {
                1 -> theme.textPrimary
                2 -> theme.textPrimary
                3 -> theme.accentAmber
                else -> theme.textSecondary
            }

            val baseStyle = TextStyle(
                fontFamily = PlusJakartaSansFontFamily,
                fontSize = (defaultSize * scale).sp,
                lineHeight = (defaultSize * 1.28f * scale).sp,
                fontWeight = if (block.level <= 2) FontWeight.Bold else FontWeight.SemiBold,
                fontStyle = FontStyle.Normal,
                letterSpacing = (-0.15f).sp,
                color = defaultColor
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (block.level == 1) 2.dp else 8.dp)
            ) {
                InteractiveInlineText(
                    raw = block.text,
                    baseStyle = baseStyle,
                    theme = theme,
                    resolvedTitles = resolvedTitles,
                    onWikiLinkClick = onWikiLinkClick,
                    onTagClick = onTagClick
                )
                if (block.level == 1) {
                    Spacer(Modifier.height(5.dp))
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = theme.borderSubtle
                    )
                }
            }
        }

        is MdBlock.Paragraph -> {
            val fontSize = (theme.baseFontSizeSp * scale).sp
            val lineHeight = (theme.baseFontSizeSp * theme.baseLineHeight * scale).sp
            InteractiveInlineText(
                raw = block.text,
                baseStyle = TextStyle(
                    fontFamily = theme.baseFontFamily,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    fontWeight = FontWeight.Normal,
                    fontStyle = FontStyle.Normal,
                    color = theme.textPrimary
                ),
                theme = theme,
                resolvedTitles = resolvedTitles,
                onWikiLinkClick = onWikiLinkClick,
                onTagClick = onTagClick,
                modifier = Modifier.padding(vertical = 0.4.dp)
            )
        }

        is MdBlock.BulletItem -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, top = 0.3.dp)
            ) {
                Text(
                    text = "•",
                    style = TextStyle(color = theme.accentAmber, fontSize = (15f * scale).sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(end = 10.dp)
                )
                InteractiveInlineText(
                    raw = block.text,
                    baseStyle = TextStyle(
                        fontFamily = theme.baseFontFamily,
                        fontSize = (theme.baseFontSizeSp * scale).sp,
                        lineHeight = (theme.baseFontSizeSp * theme.baseLineHeight * scale).sp,
                        color = theme.textPrimary
                    ),
                    theme = theme,
                    resolvedTitles = resolvedTitles,
                    onWikiLinkClick = onWikiLinkClick,
                    onTagClick = onTagClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        is MdBlock.OrderedItem -> {
            Row(modifier = Modifier.fillMaxWidth().padding(start = 4.dp)) {
                Text(
                    text = "${block.number}.",
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = theme.accentAmber,
                        fontSize = (13.5f * scale).sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.width(26.dp)
                )
                InteractiveInlineText(
                    raw = block.text,
                    baseStyle = TextStyle(
                        fontFamily = theme.baseFontFamily,
                        fontSize = (theme.baseFontSizeSp * scale).sp,
                        lineHeight = (theme.baseFontSizeSp * theme.baseLineHeight * scale).sp,
                        color = theme.textPrimary
                    ),
                    theme = theme,
                    resolvedTitles = resolvedTitles,
                    onWikiLinkClick = onWikiLinkClick,
                    onTagClick = onTagClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        is MdBlock.TaskItem -> {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onCheckboxToggle(block.index) }
                    .padding(vertical = 4.dp, horizontal = 2.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(top = 2.dp, end = 10.dp)
                        .size(20.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (block.checked) theme.accentAmber else theme.bgElevated)
                        .border(
                            width = 1.5.dp,
                            color = if (block.checked) theme.accentAmber else theme.textMuted,
                            shape = RoundedCornerShape(5.dp)
                        )
                ) {
                    if (block.checked) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Completed task",
                            tint = theme.bgPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                InteractiveInlineText(
                    raw = block.text,
                    baseStyle = TextStyle(
                        fontFamily = theme.baseFontFamily,
                        fontSize = (theme.baseFontSizeSp * scale).sp,
                        lineHeight = (theme.baseFontSizeSp * theme.baseLineHeight * scale).sp,
                        color = if (block.checked) theme.textMuted else theme.textPrimary,
                        textDecoration = if (block.checked) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    theme = theme,
                    resolvedTitles = resolvedTitles,
                    onWikiLinkClick = onWikiLinkClick,
                    onTagClick = onTagClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        is MdBlock.Quote -> {
            val barColor = theme.accentCopper
            val barWidth = 3f
            val radius = 10.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topEnd = radius, bottomEnd = radius))
                    .background(theme.bgElevated.copy(alpha = 0.65f))
                    .drawBehind {
                        drawLine(
                            color = barColor,
                            start = Offset(barWidth.dp.toPx() / 2f, 0f),
                            end = Offset(barWidth.dp.toPx() / 2f, size.height),
                            strokeWidth = barWidth.dp.toPx()
                        )
                    }
                    .padding(start = 16.dp, end = 14.dp, top = 10.dp, bottom = 10.dp)
            ) {
                InteractiveInlineText(
                    raw = block.text,
                    baseStyle = TextStyle(
                        fontFamily = theme.baseFontFamily,
                        fontSize = (theme.baseFontSizeSp * scale).sp,
                        lineHeight = (theme.baseFontSizeSp * theme.baseLineHeight * scale).sp,
                        fontStyle = FontStyle.Normal,
                        color = theme.textSecondary
                    ),
                    theme = theme,
                    resolvedTitles = resolvedTitles,
                    onWikiLinkClick = onWikiLinkClick,
                    onTagClick = onTagClick
                )
            }
        }

        is MdBlock.Callout -> {
            val barColor = when (block.type) {
                "tip", "success" -> theme.accentSage
                "warning", "caution" -> theme.accentCopper
                "danger", "error" -> theme.accentTerracotta
                else -> theme.accentAmber
            }
            val barWidth = 4f
            val shape = RoundedCornerShape(10.dp)

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Brush.linearGradient(listOf(theme.bgSurface, theme.bgSurface)))
                    .border(width = 1.dp, color = theme.borderSubtle, shape = shape)
                    .drawBehind {
                        drawLine(
                            color = barColor,
                            start = Offset(barWidth.dp.toPx() / 2f, 0f),
                            end = Offset(barWidth.dp.toPx() / 2f, size.height),
                            strokeWidth = barWidth.dp.toPx()
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = block.title.uppercase(Locale.ROOT),
                    style = TextStyle(
                        fontFamily = theme.baseFontFamily,
                        fontSize = (11.5f * scale).sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        color = barColor
                    )
                )
                if (block.bodyLines.isNotEmpty()) {
                    InteractiveInlineText(
                        raw = block.bodyLines.joinToString("\n"),
                        baseStyle = TextStyle(
                            fontFamily = theme.baseFontFamily,
                            fontSize = ((theme.baseFontSizeSp - 0.5f) * scale).sp,
                            lineHeight = (theme.baseFontSizeSp * theme.baseLineHeight * scale).sp,
                            color = theme.textPrimary
                        ),
                        theme = theme,
                        resolvedTitles = resolvedTitles,
                        onWikiLinkClick = onWikiLinkClick,
                        onTagClick = onTagClick
                    )
                }
            }
        }

        is MdBlock.CodeBlock -> {
            val radius = 10.dp
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(radius))
                    .background(theme.bgSurface)
                    .border(width = 1.dp, color = theme.borderSubtle, shape = RoundedCornerShape(radius))
                    .padding(14.dp)
            ) {
                if (block.language.isNotBlank()) {
                    Text(
                        text = block.language.uppercase(Locale.ROOT),
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp,
                            color = theme.textMuted
                        ),
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                Text(
                    text = block.code,
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = (12.8f * scale).sp,
                        lineHeight = (12.8f * 1.48f * scale).sp,
                        color = theme.textPrimary
                    ),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                )
            }
        }

        is MdBlock.Table -> {
            val radius = 10.dp
            val tableBorderColor = theme.borderSubtle
            val rowBorderColor = tableBorderColor.copy(alpha = 0.6f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(radius))
                    .background(theme.bgSurface)
                    .border(width = 1.dp, color = tableBorderColor, shape = RoundedCornerShape(radius))
                    .horizontalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier
                        .background(theme.bgElevated)
                        .padding(vertical = 9.dp, horizontal = 12.dp)
                ) {
                    block.headers.forEach { header ->
                        Text(
                            text = header,
                            style = TextStyle(
                                fontFamily = theme.baseFontFamily,
                                fontSize = (13f * scale).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = theme.accentAmber
                            ),
                            modifier = Modifier.width(120.dp).padding(end = 8.dp)
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = tableBorderColor)
                block.rows.forEachIndexed { rIdx, row ->
                    Row(
                        modifier = Modifier
                            .background(Color.Transparent)
                            .padding(vertical = 8.dp, horizontal = 12.dp)
                    ) {
                        block.headers.indices.forEach { cIdx ->
                            InteractiveInlineText(
                                raw = row.getOrNull(cIdx).orEmpty(),
                                baseStyle = TextStyle(
                                    fontFamily = theme.baseFontFamily,
                                    fontSize = (12.8f * scale).sp,
                                    color = theme.textPrimary
                                ),
                                theme = theme,
                                resolvedTitles = resolvedTitles,
                                onWikiLinkClick = onWikiLinkClick,
                                onTagClick = onTagClick,
                                modifier = Modifier.width(120.dp).padding(end = 8.dp)
                            )
                        }
                    }
                    if (rIdx < block.rows.lastIndex) {
                        HorizontalDivider(thickness = 1.dp, color = rowBorderColor)
                    }
                }
            }
        }

        is MdBlock.ImageBlock -> {
            LocalVaultImage(
                target = block.target,
                caption = block.caption,
                theme = theme,
                resolveAttachmentFile = resolveAttachmentFile
            )
        }

        MdBlock.Divider -> {
            HorizontalDivider(
                thickness = 1.dp,
                color = theme.borderSubtle,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun LocalVaultImage(
    target: String,
    caption: String,
    theme: PreviewTheme,
    resolveAttachmentFile: (String) -> File?
) {
    val file = remember(target) { resolveAttachmentFile(target) }
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = file?.absolutePath, key2 = file?.lastModified()) {
        value = if (file != null && file.isFile) {
            withContext(Dispatchers.IO) { decodeSampledBitmap(file, maxDimPx = 1280) }
        } else {
            null
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = caption.ifBlank { target },
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(0.75.dp, theme.borderSubtle, RoundedCornerShape(12.dp))
            )
            if (caption.isNotBlank() && caption != target) {
                Text(
                    text = caption,
                    style = TextStyle(
                        fontFamily = theme.baseFontFamily,
                        fontSize = 12.sp,
                        fontStyle = FontStyle.Italic,
                        color = theme.textMuted
                    ),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.bgSurface)
                    .border(0.75.dp, theme.borderSubtle, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.BrokenImage,
                    contentDescription = null,
                    tint = theme.textMuted,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Image not found: ${caption.ifBlank { target }}",
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = theme.textMuted
                    )
                )
            }
        }
    }
}

private fun decodeSampledBitmap(file: File, maxDimPx: Int): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return@runCatching null
        var sample = 1
        while ((rawW / sample) > maxDimPx || (rawH / sample) > maxDimPx) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
    }.getOrNull()
}

@Suppress("DEPRECATION")
@Composable
private fun InteractiveInlineText(
    raw: String,
    baseStyle: TextStyle,
    theme: PreviewTheme,
    resolvedTitles: Set<String>,
    onWikiLinkClick: (String) -> Unit,
    onTagClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current

    val annotated = remember(raw, resolvedTitles, theme) {
        buildInlineAnnotatedString(
            raw = raw,
            theme = theme,
            resolvedTitles = resolvedTitles,
            wikiColor = theme.accentAmber,
            wikiBg = theme.accentAmber.copy(alpha = 0.13f),
            wikiDecoration = TextDecoration.Underline,
            wikiWeight = FontWeight.Medium,
            tagColor = theme.accentCopper,
            tagBg = theme.accentCopper.copy(alpha = 0.14f),
            tagWeight = FontWeight.Medium,
            tagFontSize = null,
            codeColor = theme.accentAmber,
            codeBg = theme.bgElevated,
            codeFontSize = 13.sp
        )
    }

    ClickableText(
        text = annotated,
        style = baseStyle,
        modifier = modifier,
        onClick = { offset ->
            annotated.getStringAnnotations(offset, offset).firstOrNull()?.let { ann ->
                when (ann.tag) {
                    "WIKI" -> onWikiLinkClick(ann.item)
                    "TAG" -> onTagClick(ann.item)
                    "URL" -> runCatching { uriHandler.openUri(ann.item) }
                }
            }
        }
    )
}

private fun buildInlineAnnotatedString(
    raw: String,
    theme: PreviewTheme,
    resolvedTitles: Set<String>,
    wikiColor: Color,
    wikiBg: Color,
    wikiDecoration: TextDecoration,
    wikiWeight: FontWeight,
    tagColor: Color,
    tagBg: Color,
    tagWeight: FontWeight,
    tagFontSize: androidx.compose.ui.unit.TextUnit?,
    codeColor: Color,
    codeBg: Color,
    codeFontSize: androidx.compose.ui.unit.TextUnit
): AnnotatedString {
    return buildAnnotatedString {
        var cursor = 0
        INLINE_MARKDOWN_REGEX.findAll(raw).forEach { m ->
            if (m.range.first > cursor) {
                append(raw.substring(cursor, m.range.first))
            }
            when {
                // Inline code `...`
                m.groups[1] != null -> {
                    val inner = m.groups[1]!!.value.removeSurrounding("`")
                    val start = length
                    append(" $inner ")
                    addStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = codeFontSize,
                            color = codeColor,
                            background = codeBg
                        ),
                        start,
                        length
                    )
                }
                // [[Wikilink]]
                m.groups[2] != null -> {
                    val target = m.groups[3]!!.value.trim()
                    val display = m.groups[4]?.value?.trim()?.takeIf { it.isNotEmpty() } ?: target
                    val resolved = resolvedTitles.contains(MarkdownParser.normalizeTitle(target))
                    val linkColor = if (resolved) wikiColor else theme.accentTerracotta
                    val linkBg = if (resolved) wikiBg else theme.accentTerracotta.copy(alpha = 0.13f)
                    val start = length
                    append(display)
                    addStyle(
                        SpanStyle(
                            color = linkColor,
                            background = linkBg,
                            fontWeight = wikiWeight,
                            textDecoration = wikiDecoration
                        ),
                        start,
                        length
                    )
                    addStringAnnotation("WIKI", target, start, length)
                }
                // [label](url)
                m.groups[5] != null -> {
                    val label = m.groups[6]!!.value
                    val url = m.groups[7]!!.value
                    val start = length
                    append(label)
                    addStyle(
                        SpanStyle(
                            color = wikiColor,
                            textDecoration = TextDecoration.Underline
                        ),
                        start,
                        length
                    )
                    addStringAnnotation("URL", url, start, length)
                }
                // **bold**
                m.groups[8] != null -> {
                    val start = length
                    append(m.groups[9]!!.value)
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = theme.textPrimary), start, length)
                }
                // __bold__
                m.groups[10] != null -> {
                    val start = length
                    append(m.groups[11]!!.value)
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = theme.textPrimary), start, length)
                }
                // *italic*
                m.groups[12] != null -> {
                    val start = length
                    append(m.groups[13]!!.value)
                    addStyle(SpanStyle(fontStyle = FontStyle.Italic, color = theme.textSecondary), start, length)
                }
                // ~~strike~~
                m.groups[14] != null -> {
                    val start = length
                    append(m.groups[15]!!.value)
                    addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = theme.textMuted), start, length)
                }
                // ==highlight==
                m.groups[16] != null -> {
                    val start = length
                    append(m.groups[17]!!.value)
                    addStyle(SpanStyle(background = wikiColor.copy(alpha = 0.2f), color = theme.textPrimary), start, length)
                }
                // #tag
                m.groups[18] != null -> {
                    val tagText = m.groups[19]!!.value
                    val start = length
                    append(" #$tagText ")
                    addStyle(
                        SpanStyle(
                            color = tagColor,
                            background = tagBg,
                            fontWeight = tagWeight,
                            fontSize = tagFontSize ?: androidx.compose.ui.unit.TextUnit.Unspecified
                        ),
                        start,
                        length
                    )
                    addStringAnnotation("TAG", tagText.lowercase(Locale.ROOT), start, length)
                }
            }
            cursor = m.range.last + 1
        }
        if (cursor < raw.length) {
            append(raw.substring(cursor))
        }
    }
}

private val INLINE_MARKDOWN_REGEX = Regex(
    """(`[^`\n]+`)|(\[\[([^\]|#]+)(?:#[^\]|]*)?(?:\|([^\]]+))?\]\])|(\[([^\]]+)\]\((https?://[^)\s]+)\))|(\*\*([^*]+)\*\*)|(__([^_]+)__)|(\*([^*\n]+)\*)|(~~([^~]+)~~)|(==([^=]+)==)|((?:(?<=^)|(?<=[\s,;(]))#([A-Za-z][A-Za-z0-9_/-]*))"""
)

private fun parseBlocks(markdown: String): List<MdBlock> {
    if (markdown.isBlank()) return emptyList()
    val lines = markdown.replace("\r\n", "\n").lines()
    val blocks = mutableListOf<MdBlock>()
    var i = 0
    var taskIndex = 0

    // YAML Frontmatter
    if (lines.isNotEmpty() && lines[0].trim() == "---") {
        val endIdx = lines.drop(1).indexOfFirst { it.trim() == "---" }
        if (endIdx >= 0) {
            val entries = lines.subList(1, endIdx + 1)
                .mapNotNull { fm ->
                    val colon = fm.indexOf(':')
                    if (colon > 0) fm.substring(0, colon).trim() to fm.substring(colon + 1).trim()
                    else null
                }
            if (entries.isNotEmpty()) blocks.add(MdBlock.Frontmatter(entries))
            i = endIdx + 2
        }
    }

    while (i < lines.size) {
        val trimmed = lines[i].trim()
        if (trimmed.isEmpty()) {
            i++
            continue
        }

        // Fenced code block
        if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
            val fence = trimmed.take(3)
            val lang = trimmed.removePrefix(fence).trim()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith(fence)) {
                codeLines.add(lines[i])
                i++
            }
            if (i < lines.size) i++
            blocks.add(MdBlock.CodeBlock(lang, codeLines.joinToString("\n")))
            continue
        }

        // Horizontal rule
        if (trimmed.matches(Regex("""^(-{3,}|\*{3,}|_{3,})$"""))) {
            blocks.add(MdBlock.Divider)
            i++
            continue
        }

        // Heading
        val heading = Regex("""^(#{1,6})\s+(.*)$""").find(trimmed)
        if (heading != null) {
            blocks.add(MdBlock.Heading(heading.groupValues[1].length, heading.groupValues[2]))
            i++
            continue
        }

        // Obsidian image embed: ![[attachments/photo.jpg]] or ![[photo.jpg|Caption]]
        val obsImg = Regex("""^!\[\[([^\]]+)\]\]$""").find(trimmed)
        if (obsImg != null) {
            val raw = obsImg.groupValues[1]
            val target = raw.substringBefore('|').trim()
            val caption = if (raw.contains('|')) raw.substringAfter('|').trim() else ""
            blocks.add(MdBlock.ImageBlock(target = target, caption = caption))
            i++
            continue
        }

        // Standard Markdown image: ![alt](attachments/photo.jpg)
        val mdImg = Regex("""^!\[([^\]]*)\]\(([^)]+)\)$""").find(trimmed)
        if (mdImg != null) {
            blocks.add(
                MdBlock.ImageBlock(
                    target = mdImg.groupValues[2].trim(),
                    caption = mdImg.groupValues[1].trim()
                )
            )
            i++
            continue
        }

        // Blockquote / Obsidian Callout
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
                val title = callout.groupValues[2].ifBlank { type.replaceFirstChar { it.uppercase() } }
                blocks.add(MdBlock.Callout(type, title, quoteLines.drop(1)))
            } else {
                blocks.add(MdBlock.Quote(quoteLines.joinToString("\n")))
            }
            continue
        }

        // GFM Table
        if (trimmed.contains("|") && i + 1 < lines.size &&
            lines[i + 1].trim().matches(Regex("""^\|?[\s:|-]+\|[\s:|-]*$""")) &&
            lines[i + 1].contains("-")
        ) {
            val headers = splitTableRow(trimmed)
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && lines[i].trim().contains("|") && lines[i].trim().isNotEmpty()) {
                rows.add(splitTableRow(lines[i].trim()))
                i++
            }
            blocks.add(MdBlock.Table(headers, rows))
            continue
        }

        // Unordered list or task checkbox
        if (trimmed.matches(Regex("""^[-*+]\s+.*"""))) {
            val itemText = trimmed.replaceFirst(Regex("""^[-*+]\s+"""), "")
            val task = Regex("""^\[([ xX])\]\s*(.*)$""").find(itemText)
            if (task != null) {
                val checked = task.groupValues[1].equals("x", ignoreCase = true)
                blocks.add(MdBlock.TaskItem(taskIndex++, checked, task.groupValues[2]))
            } else {
                blocks.add(MdBlock.BulletItem(itemText))
            }
            i++
            continue
        }

        // Ordered list
        val ordered = Regex("""^(\d+)\.\s+(.*)$""").find(trimmed)
        if (ordered != null) {
            blocks.add(MdBlock.OrderedItem(ordered.groupValues[1], ordered.groupValues[2]))
            i++
            continue
        }

        // Paragraph
        val para = mutableListOf<String>()
        while (i < lines.size) {
            val cur = lines[i].trim()
            if (cur.isEmpty() ||
                cur.startsWith("#") ||
                cur.startsWith("```") ||
                cur.startsWith("~~~") ||
                cur.startsWith(">") ||
                cur.startsWith("![[") ||
                cur.matches(Regex("""^!\[.*\]\(.*\)$""")) ||
                cur.matches(Regex("""^[-*+]\s+.*""")) ||
                cur.matches(Regex("""^\d+\.\s+.*""")) ||
                cur.matches(Regex("""^(-{3,}|\*{3,}|_{3,})$"""))
            ) break
            para.add(cur)
            i++
        }
        if (para.isNotEmpty()) {
            blocks.add(MdBlock.Paragraph(para.joinToString("\n")))
        }
    }

    return blocks
}

private fun splitTableRow(line: String): List<String> {
    return line.trim()
        .removePrefix("|")
        .removeSuffix("|")
        .split("|")
        .map { it.trim() }
}
