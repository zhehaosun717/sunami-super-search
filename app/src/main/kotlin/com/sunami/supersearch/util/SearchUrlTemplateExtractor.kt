package com.sunami.supersearch.util

import java.net.URLDecoder
import java.util.Locale

/**
 * Pure Kotlin search URL template extractor (`0 B` external dependencies, zero `android.net.Uri` usage).
 *
 * Converts real search result URLs pasted by users (such as Zhihu, YouTube, Xiaohongshu, Baidu,
 * Google, dictionaries, or app deep links) into `%s` search templates, extracts the sample keyword,
 * suggests a host-derived engine name, and formats readable live preview targets.
 */
object SearchUrlTemplateExtractor {

    enum class MatchSource {
        QUERY_PARAM,
        FRAGMENT_QUERY_PARAM,
        TRAILING_PATH_SEGMENT,
    }

    data class ExtractionResult(
        val originalUrl: String,
        val templateUrl: String,
        val detectedKeyword: String,
        val matchedParameterOrSegment: String,
        val matchSource: MatchSource,
        val suggestedName: String?,
    )

    /**
     * Ordered by specificity so primary search keys (`search_query`, `keyword`, `query`, `wd`, `word`, `q`)
     * win over short generic parameters (`w`, `k`, `s`) when multiple query parameters coexist.
     */
    private val SEARCH_QUERY_KEYS: List<String> = listOf(
        "search_query",
        "keyword",
        "keywords",
        "query",
        "wd",
        "word",
        "words",
        "q",
        "term",
        "text",
        "w",
        "k",
        "s",
    )

    private val PATH_SEARCH_MARKERS: Set<String> = setOf(
        "search",
        "srch",
        "results",
        "result",
        "search_result",
        "search_results",
        "query",
        "find",
        "content_find",
        "word",
        "words",
        "wiki",
        "dictionary",
        "dict",
        "define",
        "lookup",
        "slovo",
    )

    private val IGNORED_TERMINAL_SEGMENTS: Set<String> = setOf(
        "index",
        "index.html",
        "index.htm",
        "index.php",
        "search.html",
        "search.htm",
        "search.php",
        "search.action",
    )

    private val schemeRegex = Regex("^[a-zA-Z][a-zA-Z0-9+.-]{1,24}://.+$")
    private val bareDomainUrlRegex = Regex(
        "^(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}(?::\\d+)?[/?#].+$"
    )

    /**
     * Inspects a pasted [rawUrl] and returns an [ExtractionResult] if it is a real search URL
     * without `%s` from which a search keyword and `%s` template can be extracted.
     * Returns `null` if [rawUrl] already contains `%s`, is blank, or has no recognizable search slot.
     */
    fun extract(rawUrl: String): ExtractionResult? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.contains("%s") || trimmed.contains("%S")) return null
        if (trimmed.contains(' ') || trimmed.contains('\n')) return null

        val normalized = when {
            schemeRegex.matches(trimmed) -> trimmed
            bareDomainUrlRegex.matches(trimmed) -> "https://$trimmed"
            else -> return null
        }

        val suggested = suggestEngineName(normalized)

        val hashIdx = normalized.indexOf('#')
        val beforeHash = if (hashIdx >= 0) normalized.substring(0, hashIdx) else normalized
        val hashPart = if (hashIdx >= 0) normalized.substring(hashIdx) else ""

        val qIdx = beforeHash.indexOf('?')
        val basePart = if (qIdx >= 0) beforeHash.substring(0, qIdx) else beforeHash
        val queryPart = if (qIdx >= 0) beforeHash.substring(qIdx + 1) else null

        // 1. Standard URL query parameters (`?type=content&q=测试`)
        if (!queryPart.isNullOrEmpty()) {
            extractFromQueryString(queryPart)?.let { qMatch ->
                val template = "$basePart?${qMatch.replacedQuery}$hashPart"
                return ExtractionResult(
                    originalUrl = trimmed,
                    templateUrl = template,
                    detectedKeyword = qMatch.decodedKeyword,
                    matchedParameterOrSegment = qMatch.paramName,
                    matchSource = MatchSource.QUERY_PARAM,
                    suggestedName = suggested,
                )
            }
        }

        // 2. SPA hash-fragment query parameters (`#/search?query=木漏れ日`)
        if (hashPart.isNotEmpty()) {
            val hqIdx = hashPart.indexOf('?')
            if (hqIdx >= 0 && hqIdx < hashPart.lastIndex) {
                val hashPrefix = hashPart.substring(0, hqIdx)
                val hashQuery = hashPart.substring(hqIdx + 1)
                extractFromQueryString(hashQuery)?.let { hMatch ->
                    val template = "$beforeHash$hashPrefix?${hMatch.replacedQuery}"
                    return ExtractionResult(
                        originalUrl = trimmed,
                        templateUrl = template,
                        detectedKeyword = hMatch.decodedKeyword,
                        matchedParameterOrSegment = hMatch.paramName,
                        matchSource = MatchSource.FRAGMENT_QUERY_PARAM,
                        suggestedName = suggested,
                    )
                }
            }
        }

        // 3. Trailing path search segments (`/wiki/Kotlin`, `/dictionary/english-chinese-simplified/cat`)
        extractFromPathSegments(basePart, queryPart, hashPart)?.let { pMatch ->
            return ExtractionResult(
                originalUrl = trimmed,
                templateUrl = pMatch.templateUrl,
                detectedKeyword = pMatch.decodedKeyword,
                matchedParameterOrSegment = pMatch.markerSegment,
                matchSource = MatchSource.TRAILING_PATH_SEGMENT,
                suggestedName = suggested,
            )
        }

        return null
    }

    private data class QueryParamMatch(
        val paramName: String,
        val decodedKeyword: String,
        val replacedQuery: String,
    )

    private fun extractFromQueryString(rawQuery: String): QueryParamMatch? {
        val tokens = rawQuery.split('&')
        if (tokens.isEmpty()) return null

        val parsed = tokens.map { tok ->
            val eq = tok.indexOf('=')
            if (eq > 0) {
                val key = tok.substring(0, eq)
                val value = tok.substring(eq + 1)
                Triple(tok, key, value)
            } else {
                Triple(tok, tok, "")
            }
        }

        for (candidateKey in SEARCH_QUERY_KEYS) {
            val matchIndex = parsed.indexOfFirst { (_, key, value) ->
                key.equals(candidateKey, ignoreCase = true) && value.isNotBlank()
            }
            if (matchIndex >= 0) {
                val (_, matchedKey, rawValue) = parsed[matchIndex]
                val decoded = safeDecodeQueryComponent(rawValue).trim()
                if (decoded.isEmpty()) continue
                val rebuilt = tokens.mapIndexed { idx, originalTok ->
                    if (idx == matchIndex) "$matchedKey=%s" else originalTok
                }.joinToString("&")
                return QueryParamMatch(
                    paramName = matchedKey,
                    decodedKeyword = decoded,
                    replacedQuery = rebuilt,
                )
            }
        }
        return null
    }

    private data class PathSegmentMatch(
        val markerSegment: String,
        val decodedKeyword: String,
        val templateUrl: String,
    )

    private fun extractFromPathSegments(
        basePart: String,
        queryPart: String?,
        hashPart: String,
    ): PathSegmentMatch? {
        val schemeSep = basePart.indexOf("://")
        if (schemeSep <= 0) return null
        val scheme = basePart.substring(0, schemeSep)
        val afterScheme = basePart.substring(schemeSep + 3)

        val firstSlash = afterScheme.indexOf('/')
        if (firstSlash < 0) return null

        val authority = afterScheme.substring(0, firstSlash)
        val rawPath = afterScheme.substring(firstSlash)
        val hasTrailingSlash = rawPath.length > 1 && rawPath.endsWith("/")
        val segments = rawPath.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty()) return null

        val isWebScheme = scheme.equals("http", ignoreCase = true) ||
            scheme.equals("https", ignoreCase = true)
        val querySuffix = if (queryPart != null) "?$queryPart" else ""

        // Custom deep-link authority marker (`bilibili://search/极客湾`)
        if (!isWebScheme && segments.size == 1 && authority.lowercase(Locale.ROOT) in PATH_SEARCH_MARKERS) {
            val kw = safeDecodePathComponent(segments[0]).trim()
            if (kw.isNotEmpty()) {
                val trailing = if (hasTrailingSlash) "/" else ""
                val template = "$scheme://$authority/%s$trailing$querySuffix$hashPart"
                return PathSegmentMatch(
                    markerSegment = authority,
                    decodedKeyword = kw,
                    templateUrl = template,
                )
            }
        }

        if (segments.size < 2) return null

        // Goo dictionary pattern: `/srch/all/<keyword>/m0u`
        if (segments.size >= 4 &&
            segments.last().equals("m0u", ignoreCase = true) &&
            segments.dropLast(2).any { normalizeSegmentKey(it) in PATH_SEARCH_MARKERS }
        ) {
            val targetIdx = segments.lastIndex - 1
            val kw = safeDecodePathComponent(segments[targetIdx]).trim()
            if (kw.isNotEmpty()) {
                val rebuiltPath = segments.mapIndexed { idx, seg ->
                    if (idx == targetIdx) "%s" else seg
                }.joinToString(
                    separator = "/",
                    prefix = "/",
                    postfix = if (hasTrailingSlash) "/" else "",
                )
                return PathSegmentMatch(
                    markerSegment = "srch",
                    decodedKeyword = kw,
                    templateUrl = "$scheme://$authority$rebuiltPath$querySuffix$hashPart",
                )
            }
        }

        val lastSeg = segments.last()
        if (lastSeg.lowercase(Locale.ROOT) in IGNORED_TERMINAL_SEGMENTS) return null
        if (normalizeSegmentKey(lastSeg) in PATH_SEARCH_MARKERS) return null

        val marker = segments.dropLast(1).lastOrNull { seg ->
            normalizeSegmentKey(seg) in PATH_SEARCH_MARKERS
        } ?: return null

        val decoded = safeDecodePathComponent(lastSeg).trim()
        if (decoded.isEmpty()) return null

        val rebuiltPath = segments.mapIndexed { idx, seg ->
            if (idx == segments.lastIndex) "%s" else seg
        }.joinToString(
            separator = "/",
            prefix = "/",
            postfix = if (hasTrailingSlash) "/" else "",
        )

        return PathSegmentMatch(
            markerSegment = marker,
            decodedKeyword = decoded,
            templateUrl = "$scheme://$authority$rebuiltPath$querySuffix$hashPart",
        )
    }

    private fun normalizeSegmentKey(segment: String): String {
        return segment.lowercase(Locale.ROOT)
            .removeSuffix(".html")
            .removeSuffix(".htm")
            .removeSuffix(".php")
            .removeSuffix(".action")
    }

    /**
     * Derives a friendly localized or brand engine name from a URL's scheme or host.
     */
    fun suggestEngineName(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null

        val normalized = when {
            schemeRegex.matches(trimmed) -> trimmed
            bareDomainUrlRegex.matches(trimmed) -> "https://$trimmed"
            else -> return null
        }

        val schemeSep = normalized.indexOf("://")
        if (schemeSep <= 0) return null
        val scheme = normalized.substring(0, schemeSep).lowercase(Locale.ROOT)

        when (scheme) {
            "bilibili" -> return "哔哩哔哩"
            "taobao", "tbopen" -> return "淘宝"
            "xhsdiscover" -> return "小红书"
            "zhihu" -> return "知乎"
            "openapp.jdmobile", "jdmobile" -> return "京东"
            "snssdk1128" -> return "抖音"
            "sinaweibo", "weibo" -> return "微博"
            "qsb" -> return "系统搜索"
        }

        if (scheme != "http" && scheme != "https") {
            return scheme.replaceFirstChar { it.titlecase(Locale.ROOT) }
        }

        val afterScheme = normalized.substring(schemeSep + 3)
        val hostEnd = afterScheme.indexOfFirst { it == '/' || it == '?' || it == '#' || it == ':' }
        val host = (if (hostEnd >= 0) afterScheme.substring(0, hostEnd) else afterScheme)
            .lowercase(Locale.ROOT)
            .trim('.')
        if (host.isEmpty()) return null

        return KNOWN_HOST_BRANDS.entries.firstOrNull { (domainSuffix, _) ->
            host == domainSuffix || host.endsWith(".$domainSuffix")
        }?.value ?: deriveGenericHostLabel(host)
    }

    private val KNOWN_HOST_BRANDS: LinkedHashMap<String, String> = linkedMapOf(
        "zhihu.com" to "知乎",
        "youtube.com" to "YouTube",
        "youtu.be" to "YouTube",
        "xiaohongshu.com" to "小红书",
        "xhslink.com" to "小红书",
        "bilibili.com" to "哔哩哔哩",
        "b23.tv" to "哔哩哔哩",
        "baidu.com" to "百度",
        "google.com" to "Google",
        "google.com.hk" to "Google",
        "google.co.jp" to "Google",
        "google.co.uk" to "Google",
        "bing.com" to "Bing",
        "duckduckgo.com" to "DuckDuckGo",
        "github.com" to "GitHub",
        "perplexity.ai" to "Perplexity",
        "taobao.com" to "淘宝",
        "tmall.com" to "天猫",
        "jd.com" to "京东",
        "douban.com" to "豆瓣",
        "weibo.com" to "微博",
        "weibo.cn" to "微博",
        "douyin.com" to "抖音",
        "wikipedia.org" to "维基百科",
        "moegirl.org.cn" to "萌娘百科",
        "reddit.com" to "Reddit",
        "stackoverflow.com" to "Stack Overflow",
        "cambridge.org" to "Cambridge",
        "collinsdictionary.com" to "Collins",
        "weblio.jp" to "Weblio",
        "goo.ne.jp" to "goo 词典",
        "naver.com" to "Naver",
        "iciba.com" to "金山词霸",
        "youdao.com" to "有道词典",
        "bkrs.info" to "BKRS",
        "jisho.org" to "Jisho",
        "smzdm.com" to "什么值得买",
        "v2ex.com" to "V2EX",
        "npmjs.com" to "npm",
    )

    private val MULTI_PART_TLDS = listOf(
        ".com.cn", ".org.cn", ".net.cn", ".gov.cn",
        ".co.jp", ".ne.jp", ".or.jp",
        ".co.uk", ".org.uk",
        ".com.hk", ".com.tw",
    )

    private val NOISY_SUBDOMAINS = setOf(
        "www", "m", "wap", "mobile", "search", "so", "s", "h5",
    )

    private fun deriveGenericHostLabel(host: String): String? {
        var cleaned = host
        for (multiTld in MULTI_PART_TLDS) {
            if (cleaned.endsWith(multiTld) && cleaned.length > multiTld.length) {
                cleaned = cleaned.removeSuffix(multiTld)
                break
            }
        }
        if (cleaned == host) {
            val lastDot = cleaned.lastIndexOf('.')
            if (lastDot > 0) {
                cleaned = cleaned.substring(0, lastDot)
            }
        }
        val parts = cleaned.split('.').filter { it.isNotBlank() }
        if (parts.isEmpty()) return null
        val meaningful = parts.lastOrNull { it !in NOISY_SUBDOMAINS } ?: parts.last()
        return meaningful.replaceFirstChar { it.titlecase(Locale.ROOT) }
    }

    /**
     * Formats a compact human-readable preview target for `搜「猫咪」-> zhihu.com/...q=猫咪`.
     */
    fun formatReadablePreviewTarget(
        urlOrTemplate: String,
        sampleWord: String = "猫咪",
    ): String? {
        val trimmed = urlOrTemplate.trim()
        if (trimmed.isEmpty() || trimmed.contains(' ')) return null
        val looksValid = schemeRegex.matches(trimmed) || bareDomainUrlRegex.matches(trimmed) ||
            (trimmed.contains('.') && trimmed.contains("%s", ignoreCase = true))
        if (!looksValid) return null

        val hasPlaceholder = trimmed.contains("%s") || trimmed.contains("%S")
        val substituted = when {
            trimmed.contains("%s") -> trimmed.replace("%s", sampleWord)
            trimmed.contains("%S") -> trimmed.replace("%S", sampleWord)
            else -> trimmed + sampleWord
        }

        val display = substituted
            .removePrefix("https://")
            .removePrefix("HTTPS://")
            .removePrefix("http://")
            .removePrefix("HTTP://")
            .removePrefix("www.")

        val wordIdx = display.indexOf(sampleWord)
        if (wordIdx < 0) return display.take(36)

        val prefixEnd = if (display.contains("://")) {
            display.indexOf("://") + 3
        } else {
            val slashIdx = display.indexOf('/')
            if (slashIdx > 0) slashIdx + 1 else display.length
        }

        val afterWordIdx = wordIdx + sampleWord.length
        val trailingRaw = display.substring(afterWordIdx)
        val trailingCompact = when {
            trailingRaw.isEmpty() || trailingRaw == "/" -> trailingRaw
            trailingRaw.length <= 5 -> trailingRaw
            else -> ""
        }

        if (!hasPlaceholder || wordIdx <= prefixEnd) {
            val raw = display.substring(0, afterWordIdx) + trailingCompact
            return if (raw.length > 36) raw.take(33) + "..." else raw
        }

        val prefix = display.substring(0, prefixEnd)
        val middle = display.substring(prefixEnd, wordIdx)
        if (middle.length <= 15) {
            return prefix + middle + sampleWord + trailingCompact
        }

        // Keep the immediate parameter assignment (`q=`, `keyword=`, `search_query=`) or slash before sampleWord
        val sepIdx = middle.lastIndexOfAny(charArrayOf('&', '?', '/'))
        val tailKey = if (sepIdx >= 0) {
            val candidate = middle.substring(sepIdx + 1)
            if (candidate.isEmpty() && middle[sepIdx] == '/') "/" else candidate
        } else {
            middle.takeLast(10)
        }
        return "$prefix...$tailKey$sampleWord$trailingCompact"
    }

    private fun safeDecodeQueryComponent(raw: String): String {
        return runCatching { URLDecoder.decode(raw, "UTF-8") }
            .getOrElse { raw.replace('+', ' ') }
    }

    private fun safeDecodePathComponent(raw: String): String {
        val escapedPlus = raw.replace("+", "%2B")
        return runCatching { URLDecoder.decode(escapedPlus, "UTF-8") }
            .getOrElse { raw }
    }
}
