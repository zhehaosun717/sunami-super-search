package com.sunami.supersearch.ui.search

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.util.MathEvaluator
import java.util.Locale

enum class InlineSyntaxKind {
    PREFIX_QUICK_TAG,
    SUFFIX_PROVIDER_FILTER,
}

data class LiveInlineSyntaxMatch(
    val kind: InlineSyntaxKind,
    val rawText: String,
    val highlightStart: Int,
    val highlightEndExclusive: Int,
    val targetProvider: SearchProviderEntity?,
    val effectiveCompletionQuery: String,
)

object InlineTagPillParser {

    /**
     * Detects live `{tag} ` / `{tag} {keyword}` (including single-character CJK/Hangul/Cyrillic tags
     * such as `ご `, `ㅈ `, `ㄱ `, `б `, `bl `, `ai `) and `{keyword}-{filter}` inline engine switch
     * syntax with exact 1:1 character index ranges in [rawText].
     */
    fun detect(
        rawText: String,
        enableQuickTagSearch: Boolean,
        matchQuickTag: (String) -> SearchProviderEntity?,
        filterProviders: (String) -> List<SearchProviderEntity>,
    ): LiveInlineSyntaxMatch? {
        if (rawText.isEmpty()) return null

        // 1. Prefix quick-tag `{tag} ` or `{tag} {keyword}` (activates as soon as space follows tag)
        if (enableQuickTagSearch && !rawText[0].isWhitespace() && rawText[0] != '\u3000') {
            val spaceIdx = rawText.indexOfFirst { it == ' ' || it == '\u3000' }
            if (spaceIdx > 0) {
                val tagCandidate = rawText.substring(0, spaceIdx)
                val matched = matchQuickTag(tagCandidate)
                if (matched != null) {
                    val kw = rawText.substring(spaceIdx + 1).trim()
                    return LiveInlineSyntaxMatch(
                        kind = InlineSyntaxKind.PREFIX_QUICK_TAG,
                        rawText = rawText,
                        highlightStart = 0,
                        highlightEndExclusive = spaceIdx,
                        targetProvider = matched,
                        effectiveCompletionQuery = kw,
                    )
                }
            }
        }

        // 2. Suffix inline engine filter `{keyword}-{filter}`
        val trimmed = rawText.trim()
        if (trimmed.isEmpty() ||
            trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.contains("://")
        ) {
            return null
        }

        // Never treat a valid arithmetic subtraction expression as an engine suffix
        if (MathEvaluator.evaluateOrNull(trimmed) != null) {
            return null
        }

        val sepIdx = findInlineSuffixSeparatorIndex(rawText) ?: return null
        val kwPart = rawText.substring(0, sepIdx).trim()
        if (kwPart.isEmpty()) return null

        val endExclusive = rawText.indexOfLast { !it.isWhitespace() }.let { lastNonWs ->
            if (lastNonWs >= sepIdx) lastNonWs + 1 else sepIdx + 1
        }.coerceAtMost(rawText.length)

        val filterText = rawText.substring(sepIdx + 1, endExclusive)
            .trimStart('\u2014', '-')
            .trim()
        if (filterText.length > 14) return null

        val matchedProviders = filterProviders(filterText)
        if (matchedProviders.isEmpty()) return null

        return LiveInlineSyntaxMatch(
            kind = InlineSyntaxKind.SUFFIX_PROVIDER_FILTER,
            rawText = rawText,
            highlightStart = sepIdx,
            highlightEndExclusive = endExclusive,
            targetProvider = if (filterText.isNotEmpty()) matchedProviders.firstOrNull() else null,
            effectiveCompletionQuery = kwPart,
        )
    }

    private fun findInlineSuffixSeparatorIndex(rawText: String): Int? {
        val emIdx = rawText.indexOf('\u2014')
        if (emIdx > 0) {
            val rest = rawText.substring(emIdx + 1)
            if (!rest.contains('\u2014')) return emIdx
        }
        val hyIdx = rawText.lastIndexOf('-')
        if (hyIdx > 0) {
            return hyIdx
        }
        return null
    }
}

/**
 * Derives a semantic/brand accent color from [provider] with readable contrast in both light and dark themes.
 */
fun resolveProviderBrandAccent(provider: SearchProviderEntity?, isDark: Boolean): Color {
    if (provider == null) {
        return if (isDark) Color(0xFF8AB4F8) else Color(0xFF1A73E8)
    }
    val lowerName = provider.name.lowercase(Locale.ROOT)
    val lowerUrl = provider.url.lowercase(Locale.ROOT)
    return when {
        provider.type == SearchProviderEntity.TYPE_GOOGLE || lowerName.contains("google") -> {
            if (isDark) Color(0xFF8AB4F8) else Color(0xFF1A73E8)
        }
        provider.type == SearchProviderEntity.TYPE_BING || lowerName.contains("bing") -> {
            if (isDark) Color(0xFF6CC1FF) else Color(0xFF0078D4)
        }
        provider.type == SearchProviderEntity.TYPE_BAIDU || lowerName.contains("百度") -> {
            if (isDark) Color(0xFF93A3FF) else Color(0xFF2932E1)
        }
        lowerName.contains("哔哩") || lowerName.contains("bili") || lowerUrl.startsWith("bilibili://") -> {
            if (isDark) Color(0xFFFF7DA9) else Color(0xFFD43F72)
        }
        lowerName.contains("淘宝") || lowerName.contains("天猫") || lowerName.contains("京东") || lowerUrl.startsWith("taobao://") -> {
            if (isDark) Color(0xFFFF9E6D) else Color(0xFFD65A18)
        }
        lowerName.contains("小红书") || lowerUrl.startsWith("xhs") -> {
            if (isDark) Color(0xFFFF858F) else Color(0xFFD12638)
        }
        lowerName.contains("知乎") || lowerUrl.contains("zhihu.com") -> {
            if (isDark) Color(0xFF79B4FF) else Color(0xFF056DE8)
        }
        (lowerName.contains("naver") || lowerUrl.contains("naver.com")) &&
            !lowerUrl.contains("dict.naver.com") && !lowerName.contains("사전") && !lowerName.contains("韩语") && !lowerName.contains("韓語") -> {
            if (isDark) Color(0xFF2EE078) else Color(0xFF03C75A)
        }
        lowerName.contains("yahoo") || lowerUrl.contains("yahoo.co.jp") -> {
            if (isDark) Color(0xFFFF5C77) else Color(0xFFFF0033)
        }
        lowerName.contains("duckduckgo") || lowerUrl.contains("duckduckgo.com") -> {
            if (isDark) Color(0xFFFF8E6E) else Color(0xFFDE5833)
        }
        lowerName.contains("daum") || lowerUrl.contains("daum.net") -> {
            if (isDark) Color(0xFF76A9FF) else Color(0xFF3B82F6)
        }
        lowerName.contains("reddit") || lowerUrl.contains("reddit.com") -> {
            if (isDark) Color(0xFFFF7A45) else Color(0xFFFF4500)
        }
        lowerName.contains("youtube") || lowerUrl.contains("youtube.com") -> {
            if (isDark) Color(0xFFFF6B6B) else Color(0xFFFF0000)
        }
        lowerName.contains("wikipedia") || lowerUrl.contains("wikipedia.org") -> {
            if (isDark) Color(0xFFD5DCE6) else Color(0xFF475569)
        }
        lowerName.contains("amazon") || lowerName.contains("coupang") || lowerUrl.contains("amazon.") || lowerUrl.contains("coupang.com") -> {
            if (isDark) Color(0xFFFFB454) else Color(0xFFD97706)
        }
        lowerName.contains("github") || lowerUrl.contains("github.com") -> {
            if (isDark) Color(0xFFC9D1D9) else Color(0xFF3B434D)
        }
        lowerName.contains("perplexity") || lowerName.contains("ai") -> {
            if (isDark) Color(0xFF63D9CB) else Color(0xFF0F8578)
        }
        lowerName.contains("goo") || lowerName.contains("weblio") || lowerName.contains("naver") ||
            lowerName.contains("bkrs") || lowerName.contains("collins") ||
            lowerName.contains("cambridge") || lowerName.contains("词霸") -> {
            if (isDark) Color(0xFFB7AAFF) else Color(0xFF5A48B0)
        }
        else -> {
            val palette = if (isDark) {
                listOf(
                    Color(0xFF7FD1B9),
                    Color(0xFFFFB27D),
                    Color(0xFF9AC0FF),
                    Color(0xFFE59EFF),
                )
            } else {
                listOf(
                    Color(0xFF177E69),
                    Color(0xFFC45B1A),
                    Color(0xFF2364C7),
                    Color(0xFF8338A8),
                )
            }
            palette[(provider.name.hashCode() and 0x7FFFFFFF) % palette.size]
        }
    }
}

/**
 * Strict 1:1 `OffsetMapping.Identity` visual transformation that styles live `{tag}` prefixes
 * and `-{filter}` suffixes without inserting or removing a single character, guaranteeing cursor
 * placement and single-backspace deletion never shift.
 */
class InlineSyntaxVisualTransformation(
    private val match: LiveInlineSyntaxMatch?,
    private val accentColor: Color,
    private val overflowFallbackBg: Boolean,
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val m = match
        if (m == null || m.rawText != text.text) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val start = m.highlightStart.coerceIn(0, text.length)
        val end = m.highlightEndExclusive.coerceIn(start, text.length)
        if (end <= start) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val styled = buildAnnotatedString {
            append(text.text)
            val spanBg = if (overflowFallbackBg) accentColor.copy(alpha = 0.20f) else Color.Transparent
            when (m.kind) {
                InlineSyntaxKind.PREFIX_QUICK_TAG -> {
                    addStyle(
                        style = SpanStyle(
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold,
                            background = spanBg,
                        ),
                        start = start,
                        end = end,
                    )
                }
                InlineSyntaxKind.SUFFIX_PROVIDER_FILTER -> {
                    addStyle(
                        style = SpanStyle(
                            color = accentColor,
                            fontWeight = FontWeight.Medium,
                            background = spanBg,
                        ),
                        start = start,
                        end = end,
                    )
                }
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

/**
 * Draws a crisp `RoundedCornerShape(6.dp)` filled tinted micro-pill behind `{tag}` or subtle
 * rounded accent tint behind `-{filter}` using [TextLayoutResult] glyph bounding boxes.
 */
fun Modifier.drawInlineSyntaxPills(
    match: LiveInlineSyntaxMatch?,
    textLayoutResult: TextLayoutResult?,
    accentColor: Color,
    isDark: Boolean,
): Modifier = this.drawBehind {
    val m = match ?: return@drawBehind
    val layout = textLayoutResult ?: return@drawBehind
    val laidOutText = layout.layoutInput.text.text
    if (laidOutText != m.rawText || laidOutText.isEmpty()) return@drawBehind

    // When single-line text overflows width and horizontally scrolls, SpanStyle fallback handles tint cleanly
    if (layout.lineCount > 0 && layout.getLineRight(0) > size.width + 4f) return@drawBehind

    val start = m.highlightStart.coerceIn(0, laidOutText.length)
    val end = m.highlightEndExclusive.coerceIn(start, laidOutText.length)
    if (end <= start) return@drawBehind

    var minLeft = Float.POSITIVE_INFINITY
    var maxRight = Float.NEGATIVE_INFINITY
    for (idx in start until end) {
        val box = layout.getBoundingBox(idx)
        val h0 = layout.getHorizontalPosition(idx, usePrimaryDirection = true)
        val h1 = layout.getHorizontalPosition(idx + 1, usePrimaryDirection = true)
        val charLeft = if (box.width > 0.5f) minOf(box.left, minOf(h0, h1)) else minOf(h0, h1)
        val charRight = if (box.width > 0.5f) maxOf(box.right, maxOf(h0, h1)) else maxOf(h0, h1)
        if (charLeft < minLeft) minLeft = charLeft
        if (charRight > maxRight) maxRight = charRight
    }
    if (!minLeft.isFinite() || !maxRight.isFinite() || maxRight <= minLeft) return@drawBehind

    val lineIdx = layout.getLineForOffset(start)
    val lineTop = layout.getLineTop(lineIdx)
    val lineBottom = layout.getLineBottom(lineIdx)

    val padX = 4.5.dp.toPx()
    val padY = 2.dp.toPx()
    val pillLeft = minLeft - padX
    val pillTop = lineTop - padY
    val pillWidth = (maxRight - minLeft) + padX * 2f
    val pillHeight = (lineBottom - lineTop) + padY * 2f
    val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

    when (m.kind) {
        InlineSyntaxKind.PREFIX_QUICK_TAG -> {
            drawRoundRect(
                color = accentColor.copy(alpha = if (isDark) 0.24f else 0.15f),
                topLeft = Offset(pillLeft, pillTop),
                size = Size(pillWidth, pillHeight),
                cornerRadius = corner,
            )
            drawRoundRect(
                color = accentColor.copy(alpha = if (isDark) 0.48f else 0.34f),
                topLeft = Offset(pillLeft, pillTop),
                size = Size(pillWidth, pillHeight),
                cornerRadius = corner,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        InlineSyntaxKind.SUFFIX_PROVIDER_FILTER -> {
            drawRoundRect(
                color = accentColor.copy(alpha = if (isDark) 0.18f else 0.11f),
                topLeft = Offset(pillLeft, pillTop),
                size = Size(pillWidth, pillHeight),
                cornerRadius = corner,
            )
        }
    }
}
