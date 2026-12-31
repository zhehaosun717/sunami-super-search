package com.sunami.supersearch.util

import com.sunami.supersearch.data.PresetRegion
import com.sunami.supersearch.data.RegionalPresets
import com.sunami.supersearch.i18n.AppLanguage
import com.sunami.supersearch.i18n.AppLocaleManager
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.model.SearchSuggestion
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class DictionarySenseRow(
    val posBadge: String?,
    val meaningText: String,
)

object OnlineSuggestClient {
    private val json = Json { ignoreUnknownKeys = true }

    private val cjkTranslateSuffixRegex = Regex(
        "^(.+?)\\s*(英语|英文|英語|中文|汉语|漢語|释义|釋義|翻译|翻譯|意思|意味|翻訳|和訳|英訳|日本語訳|뜻|번역|의미|영어로|한국어로)$",
        RegexOption.IGNORE_CASE,
    )
    private val asciiTranslateSuffixRegex = Regex(
        "^(.+?)\\s+(translate|translation|meaning|define|definition|fy|fanyi)$",
        RegexOption.IGNORE_CASE,
    )
    private val englishTargetSuffixes = setOf("英语", "英文", "英語", "英訳", "영어로")
    private val englishWordRegex = Regex("^[A-Za-z]{4,}$")

    private val posAliasToBadge: Map<String, String> = mapOf(
        "noun" to "n.",
        "n" to "n.",
        "n." to "n.",
        "名词" to "n.",
        "名詞" to "n.",
        "명사" to "n.",
        "verb" to "v.",
        "v" to "v.",
        "v." to "v.",
        "动词" to "v.",
        "動詞" to "v.",
        "동사" to "v.",
        "transitive verb" to "vt.",
        "vt" to "vt.",
        "vt." to "vt.",
        "及物动词" to "vt.",
        "及物動詞" to "vt.",
        "他動詞" to "vt.",
        "타동사" to "vt.",
        "intransitive verb" to "vi.",
        "vi" to "vi.",
        "vi." to "vi.",
        "不及物动词" to "vi.",
        "不及物動詞" to "vi.",
        "自動詞" to "vi.",
        "자동사" to "vi.",
        "auxiliary verb" to "aux.",
        "aux" to "aux.",
        "aux." to "aux.",
        "助动词" to "aux.",
        "助動詞" to "aux.",
        "조동사" to "aux.",
        "adjective" to "adj.",
        "adj" to "adj.",
        "adj." to "adj.",
        "a." to "adj.",
        "形容词" to "adj.",
        "形容詞" to "adj.",
        "형용사" to "adj.",
        "adverb" to "adv.",
        "adv" to "adv.",
        "adv." to "adv.",
        "ad." to "adv.",
        "副词" to "adv.",
        "副詞" to "adv.",
        "부사" to "adv.",
        "pronoun" to "pron.",
        "pron" to "pron.",
        "pron." to "pron.",
        "代词" to "pron.",
        "代詞" to "pron.",
        "代名詞" to "pron.",
        "대명사" to "pron.",
        "preposition" to "prep.",
        "prep" to "prep.",
        "prep." to "prep.",
        "介词" to "prep.",
        "介詞" to "prep.",
        "前置詞" to "prep.",
        "전치사" to "prep.",
        "conjunction" to "conj.",
        "conj" to "conj.",
        "conj." to "conj.",
        "连词" to "conj.",
        "連詞" to "conj.",
        "接続詞" to "conj.",
        "접속사" to "conj.",
        "interjection" to "int.",
        "exclamation" to "int.",
        "interj" to "int.",
        "interj." to "int.",
        "int" to "int.",
        "int." to "int.",
        "感叹词" to "int.",
        "感嘆詞" to "int.",
        "感動詞" to "int.",
        "감탄사" to "int.",
        "abbreviation" to "abbr.",
        "abbr" to "abbr.",
        "abbr." to "abbr.",
        "缩写" to "abbr.",
        "縮寫" to "abbr.",
        "略語" to "abbr.",
        "약어" to "abbr.",
        "numeral" to "num.",
        "num" to "num.",
        "num." to "num.",
        "数词" to "num.",
        "數詞" to "num.",
        "数詞" to "num.",
        "수사" to "num.",
        "article" to "art.",
        "art" to "art.",
        "art." to "art.",
        "冠词" to "art.",
        "冠詞" to "art.",
        "관사" to "art.",
    )

    // Matches Google GTX ("noun: ...", "形容詞: ...", "형용사: ...") and Youdao inline multi-POS ("n. ...；vt. ...")
    private val inlinePosMarkerRegex = Regex(
        "(?:^|[；;\\n]\\s*|(?<=[\\u4e00-\\u9fff\\u3040-\\u30ff\\uac00-\\ud7af）)】\\]])\\s+)" +
            "(" +
            "(?:transitive\\s+verb|intransitive\\s+verb|auxiliary\\s+verb|noun|verb|adjective|adverb|pronoun|preposition|conjunction|interjection|exclamation|abbreviation|numeral|article|" +
            "名词|名詞|명사|动词|動詞|동사|及物动词|及物動詞|他動詞|타동사|不及物动词|不及物動詞|自動詞|자동사|助动词|助動詞|조동사|" +
            "形容词|形容詞|형용사|副词|副詞|부사|代词|代詞|代名詞|대명사|介词|介詞|前置詞|전치사|连词|連詞|接続詞|접속사|" +
            "感叹词|感嘆詞|感動詞|감탄사|缩写|縮寫|略語|약어|数词|數詞|数詞|수사|冠词|冠詞|관사)\\s*[:：]" +
            "|" +
            "(?:vt|vi|adj|adv|pron|prep|conj|interj|int|abbr|num|art|aux|n|v|a|ad)\\.(?=\\s|[\\u4e00-\\u9fff\\u3040-\\u30ff\\uac00-\\ud7af\\[【（(])" +
            "|" +
            "(?:vt|vi|adj|adv|pron|prep|conj|interj|int|abbr|num|art|aux|n|v)\\s*[:：]" +
            ")",
        RegexOption.IGNORE_CASE,
    )

    private val meaningItemDelimiterRegex = Regex("[；;,，/]")

    /**
     * Parses [SearchSuggestion.TranslationSuggestion] from Google GTX or Youdao into structured,
     * aligned `(posBadge, meaningText)` rows so the UI renders clean POS keycaps instead of raw gray lines.
     */
    fun parseStructuredDictionarySenses(
        suggestion: SearchSuggestion.TranslationSuggestion,
    ): List<DictionarySenseRow> {
        val headlineRows = parseSenseSegmentsFromLine(suggestion.translatedText)
        val headlineHasPos = headlineRows.any { it.posBadge != null }

        val extraPosRows = ArrayList<DictionarySenseRow>()
        for (line in suggestion.extraDefinitions) {
            val trimmedLine = line.trim()
            if (trimmedLine.isEmpty()) continue
            val parsed = parseSenseSegmentsFromLine(trimmedLine)
            if (parsed.any { it.posBadge != null }) {
                extraPosRows.addAll(parsed.filter { it.posBadge != null || parsed.size == 1 })
            }
        }

        val combined = ArrayList<DictionarySenseRow>(6)

        when {
            headlineHasPos -> {
                combined.addAll(headlineRows)
                for (row in extraPosRows) {
                    if (combined.none { it.posBadge == row.posBadge && it.meaningText == row.meaningText }) {
                        combined.add(row)
                    }
                }
            }
            extraPosRows.isNotEmpty() -> {
                val plainHeadline = suggestion.translatedText.trim()
                val coveredByExtra = plainHeadline.isEmpty() || extraPosRows.any { row ->
                    meaningCoversHeadline(row.meaningText, plainHeadline)
                }
                if (!coveredByExtra) {
                    combined.add(DictionarySenseRow(posBadge = null, meaningText = compactGlosses(plainHeadline)))
                }
                for (row in extraPosRows) {
                    if (combined.none { it.posBadge == row.posBadge && it.meaningText == row.meaningText }) {
                        combined.add(row)
                    }
                }
            }
            else -> {
                val plainHeadline = suggestion.translatedText.trim()
                if (plainHeadline.isNotEmpty()) {
                    combined.add(DictionarySenseRow(posBadge = null, meaningText = compactGlosses(plainHeadline)))
                }
            }
        }

        return combined
            .filter { it.meaningText.isNotBlank() }
            .take(5)
    }

    internal fun parseSenseSegmentsFromLine(rawLine: String): List<DictionarySenseRow> {
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) return emptyList()

        val matches = inlinePosMarkerRegex.findAll(trimmed).toList()
        if (matches.isEmpty()) {
            return listOf(DictionarySenseRow(posBadge = null, meaningText = compactGlosses(trimmed)))
        }

        val rows = ArrayList<DictionarySenseRow>(matches.size + 1)
        val firstMatchStart = matches.first().groups[1]?.range?.first ?: matches.first().range.first
        if (firstMatchStart > 0) {
            val leading = cleanMeaningText(trimmed.substring(0, firstMatchStart))
            // Only keep leading text if it isn't a different headword prefix ("recorder:") from Youdao
            if (leading.isNotEmpty() && !trimmed.substring(0, firstMatchStart).trimEnd().endsWith(":")) {
                rows.add(DictionarySenseRow(posBadge = null, meaningText = compactGlosses(leading)))
            } else if (trimmed.substring(0, firstMatchStart).trimEnd().endsWith(":")) {
                // Line like "recorder: n. 录音机" belongs to another headword, not a POS line for sourceText
                return emptyList()
            }
        }

        for (i in matches.indices) {
            val tokenGroup = matches[i].groups[1] ?: continue
            val rawPos = tokenGroup.value
                .trim()
                .trimEnd(':', '：')
                .trim()
                .replace(Regex("\\s+"), " ")
                .lowercase(Locale.ROOT)
            val normalizedBadge = normalizePosBadge(rawPos) ?: continue

            val contentStart = tokenGroup.range.last + 1
            val contentEnd = if (i + 1 < matches.size) {
                matches[i + 1].range.first
            } else {
                trimmed.length
            }
            if (contentStart <= contentEnd && contentStart < trimmed.length) {
                val meaning = cleanMeaningText(trimmed.substring(contentStart, contentEnd))
                if (meaning.isNotEmpty()) {
                    rows.add(DictionarySenseRow(posBadge = normalizedBadge, meaningText = compactGlosses(meaning)))
                }
            }
        }

        return if (rows.isEmpty()) {
            listOf(DictionarySenseRow(posBadge = null, meaningText = compactGlosses(trimmed)))
        } else {
            rows
        }
    }

    internal fun normalizePosBadge(rawPosLower: String): String? {
        posAliasToBadge[rawPosLower]?.let { return it }
        posAliasToBadge["$rawPosLower."]?.let { return it }
        return null
    }

    private fun cleanMeaningText(raw: String): String {
        return raw.trim().trim('；', ';', '，', ',', ' ').trim()
    }

    private fun compactGlosses(meaning: String): String {
        val parts = meaning.split('；', ';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return if (parts.size <= 4) {
            if (parts.size >= 2) parts.joinToString("；") else meaning.trim()
        } else {
            parts.take(4).joinToString("；")
        }
    }

    private fun meaningCoversHeadline(meaningText: String, headline: String): Boolean {
        if (meaningText.equals(headline, ignoreCase = true)) return true
        return meaningText
            .split(meaningItemDelimiterRegex)
            .any { item -> item.trim().equals(headline, ignoreCase = true) }
    }

    suspend fun isGoogleReachable(): Boolean = withContext(Dispatchers.IO) {
        ColdPathAuditState.recordNetworkRequest()
        runCatching {
            val conn = (URL("https://www.google.com/generate_204").openConnection() as HttpURLConnection).apply {
                connectTimeout = 900
                readTimeout = 900
                instanceFollowRedirects = false
            }
            val code = conn.responseCode
            conn.disconnect()
            code == 204
        }.getOrDefault(false)
    }

    internal fun buildAutocompleteEndpoints(
        encoded: String,
        activeProvider: SearchProviderEntity,
        language: AppLanguage,
        region: PresetRegion = RegionalPresets.forLanguage(language),
    ): List<Pair<String, String>> {
        val concreteLang = if (language.isConcrete) language else AppLocaleManager.currentEffectiveLanguage()
        val hl = concreteLang.googleHl
        val googleEndpoint = "Google" to "https://suggestqueries.google.com/complete/search?client=firefox&hl=$hl&q=$encoded"
        val bingEndpoint = "Bing" to "https://api.bing.com/osjson.aspx?query=$encoded"
        val ddgEndpoint = "DuckDuckGo" to "https://duckduckgo.com/ac/?q=$encoded&type=list"
        val naverEndpoint = "NAVER" to "https://ac.search.naver.com/nx/ac?q=$encoded&st=100&r_format=json&r_enc=UTF-8"
        val baiduEndpoint = "百度" to "https://suggestion.baidu.com/su?wd=$encoded&action=opensearch&ie=UTF-8"

        val urlLower = activeProvider.url.lowercase(Locale.ROOT)
        val nameLower = activeProvider.name.lowercase(Locale.ROOT)

        val isBaidu = activeProvider.type == SearchProviderEntity.TYPE_BAIDU || urlLower.contains("baidu.com")
        val isGoogle = activeProvider.type == SearchProviderEntity.TYPE_GOOGLE ||
            urlLower.contains("google.") ||
            nameLower == "google"
        val isBing = activeProvider.type == SearchProviderEntity.TYPE_BING || urlLower.contains("bing.com")
        val isDuckDuckGo = urlLower.contains("duckduckgo.com") || nameLower == "duckduckgo"
        val isNaver = urlLower.contains("search.naver.com") || nameLower == "naver"

        return when {
            isBaidu -> listOf(baiduEndpoint, bingEndpoint)
            isGoogle -> listOf(googleEndpoint, bingEndpoint)
            isDuckDuckGo -> listOf(ddgEndpoint, googleEndpoint, bingEndpoint)
            isNaver -> listOf(naverEndpoint, googleEndpoint, bingEndpoint)
            isBing -> if (region == PresetRegion.MAINLAND_CN) {
                listOf(bingEndpoint, baiduEndpoint)
            } else {
                listOf(bingEndpoint, googleEndpoint)
            }
            region == PresetRegion.MAINLAND_CN -> listOf(bingEndpoint, baiduEndpoint)
            region == PresetRegion.KOREA -> listOf(naverEndpoint, googleEndpoint, bingEndpoint)
            else -> listOf(googleEndpoint, ddgEndpoint, bingEndpoint)
        }
    }

    internal fun parseAutocompleteSuggestions(
        body: String,
        limit: Int = 5,
    ): List<String> {
        val trimmed = body.trim()
        if (trimmed.isEmpty() || limit <= 0) return emptyList()
        val root = runCatching { json.parseToJsonElement(trimmed) }.getOrNull() ?: return emptyList()

        val rawCandidates = ArrayList<String>(limit * 2)
        when (root) {
            is JsonObject -> {
                // NAVER nx/ac format: {"query":["..."],"items":[[["추천어1","0"],["추천어2","0"]]]}
                val itemsGroups = root["items"] as? JsonArray
                itemsGroups?.forEach { groupElem ->
                    val groupArr = groupElem as? JsonArray ?: return@forEach
                    groupArr.forEach { entryElem ->
                        val text = when (entryElem) {
                            is JsonArray -> (entryElem.firstOrNull() as? JsonPrimitive)?.content
                            is JsonPrimitive -> entryElem.content
                            is JsonObject -> (entryElem["phrase"] as? JsonPrimitive)?.content
                        }
                        if (!text.isNullOrBlank()) {
                            rawCandidates.add(text.trim())
                        }
                    }
                }
            }
            is JsonArray -> {
                if (root.isNotEmpty() && root[0] is JsonObject) {
                    // DuckDuckGo object array format: [{"phrase":"..."}, ...]
                    root.forEach { elem ->
                        val phrase = ((elem as? JsonObject)?.get("phrase") as? JsonPrimitive)?.content
                        if (!phrase.isNullOrBlank()) {
                            rawCandidates.add(phrase.trim())
                        }
                    }
                } else if (root.size >= 2 && root[1] is JsonArray) {
                    // OpenSearch array format (Google, Bing, Baidu, DuckDuckGo type=list): ["q", ["s1", "s2"]]
                    root[1].jsonArray.forEach { elem ->
                        val text = when (elem) {
                            is JsonPrimitive -> elem.content
                            is JsonObject -> (elem["phrase"] as? JsonPrimitive)?.content
                            else -> null
                        }
                        if (!text.isNullOrBlank()) {
                            rawCandidates.add(text.trim())
                        }
                    }
                }
            }
            is JsonPrimitive -> Unit
        }

        return rawCandidates.distinct().take(limit)
    }

    /**
     * Fetches HTTPS search autocomplete suggestions matching the active engine and locale (with regional fallback).
     */
    suspend fun fetchAutocomplete(
        query: String,
        activeProvider: SearchProviderEntity,
        limit: Int = 5,
        language: AppLanguage = AppLocaleManager.currentEffectiveLanguage(),
        region: PresetRegion = RegionalPresets.forLanguage(language),
    ): List<SearchSuggestion.NetAutocompleteSuggestion> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        val encoded = URLEncoder.encode(q, "UTF-8")

        val endpoints = buildAutocompleteEndpoints(
            encoded = encoded,
            activeProvider = activeProvider,
            language = language,
            region = region,
        )

        for ((label, url) in endpoints) {
            val parsed = runCatching {
                val body = httpGet(url, timeoutMs = 1600)
                parseAutocompleteSuggestions(body, limit)
                    .map { SearchSuggestion.NetAutocompleteSuggestion(it, label) }
            }.getOrNull()

            if (!parsed.isNullOrEmpty()) return@withContext parsed
        }
        emptyList()
    }

    internal fun resolveTranslationTrigger(
        rawQuery: String,
        language: AppLanguage,
    ): Pair<String, String>? {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return null
        val concreteLang = if (language.isConcrete) language else AppLocaleManager.currentEffectiveLanguage()

        val cjkMatch = cjkTranslateSuffixRegex.matchEntire(trimmed)
        val asciiMatch = if (cjkMatch == null) asciiTranslateSuffixRegex.matchEntire(trimmed) else null
        val matchedSuffix = (cjkMatch ?: asciiMatch)?.groupValues?.getOrNull(2)?.lowercase(Locale.ROOT)

        val targetText = when {
            cjkMatch != null -> cjkMatch.groupValues[1].trim()
            asciiMatch != null -> asciiMatch.groupValues[1].trim()
            concreteLang != AppLanguage.EN && englishWordRegex.matches(trimmed) -> trimmed
            else -> return null
        }
        if (targetText.isEmpty()) return null

        val explicitEnglishRequested = matchedSuffix != null && matchedSuffix in englishTargetSuffixes
        val isAsciiLatin = targetText.all { it.code < 0x80 && (it.isLetter() || it.isWhitespace() || it == '-' || it == '\'') }
        val hasKana = targetText.any { it.code in 0x3040..0x30FF || it.code in 0x31F0..0x31FF }
        val hasHangul = targetText.any { it.code in 0xAC00..0xD7AF || it.code in 0x3130..0x318F }
        val hasHan = targetText.any { it.code in 0x4E00..0x9FFF || it.code in 0x3400..0x4DBF }

        val targetLang = when {
            explicitEnglishRequested -> "en"
            concreteLang == AppLanguage.EN -> if (isAsciiLatin) return null else "en"
            concreteLang == AppLanguage.JA -> if (hasKana || (hasHan && !isAsciiLatin && !hasHangul)) "en" else "ja"
            concreteLang == AppLanguage.KO -> if (hasHangul) "en" else "ko"
            concreteLang == AppLanguage.ZH_TW -> if (hasHan && !hasKana) "en" else "zh-TW"
            else -> if (hasHan && !hasKana) "en" else "zh-CN"
        }

        return targetText to targetLang
    }

    /**
     * Checks whether the input triggers realtime translation (4+ English letters on CJK/JP/KR UI, or
     * multilingual translation/meaning suffixes across all 5 languages) and queries HTTPS Google GTX
     * (with HTTPS Youdao fallback for Simplified Chinese).
     */
    suspend fun fetchTranslationIfTriggered(
        rawQuery: String,
        language: AppLanguage = AppLocaleManager.currentEffectiveLanguage(),
    ): SearchSuggestion.TranslationSuggestion? =
        withContext(Dispatchers.IO) {
            val concreteLang = if (language.isConcrete) language else AppLocaleManager.currentEffectiveLanguage()
            val (targetText, targetLang) = resolveTranslationTrigger(rawQuery, concreteLang) ?: return@withContext null
            val strings = AppLocaleManager.stringsFor(concreteLang)

            // 1. Primary: HTTPS Google Translate GTX endpoint routed to active target language
            fetchGoogleTranslateHttps(
                text = targetText,
                targetLang = targetLang,
                providerLabel = strings.googleTranslateLabel,
            )?.let { return@withContext it }

            // 2. Fallback: HTTPS Youdao dictionary suggest (Simplified Chinese mainland fallback)
            if (concreteLang == AppLanguage.ZH_CN) {
                fetchYoudaoFallbackHttps(
                    text = targetText,
                    providerLabel = strings.dictionaryMeaningLabel,
                )
            } else {
                null
            }
        }

    private fun fetchGoogleTranslateHttps(
        text: String,
        targetLang: String,
        providerLabel: String,
    ): SearchSuggestion.TranslationSuggestion? {
        return runCatching {
            val encoded = URLEncoder.encode(text, "UTF-8")
            val url =
                "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$targetLang&dt=t&dt=bd&dt=rm&q=$encoded"
            val body = httpGet(url, timeoutMs = 1500)
            val root = json.parseToJsonElement(body).jsonArray

            val sentences = root.getOrNull(0)?.jsonArray ?: return null
            val translatedBuilder = StringBuilder()
            var phonetic: String? = null
            for (elem in sentences) {
                val seg = elem as? JsonArray ?: continue
                val part = seg.getOrNull(0)?.takeIf { it.toString() != "null" }?.jsonPrimitive?.content
                if (!part.isNullOrEmpty()) translatedBuilder.append(part)
                val rom = seg.getOrNull(3)?.takeIf { it.toString() != "null" }?.jsonPrimitive?.content
                if (!rom.isNullOrBlank() && phonetic == null) phonetic = rom
            }
            val translated = translatedBuilder.toString().trim()
            if (translated.isEmpty() || translated.equals(text, ignoreCase = true)) return null

            val defs = ArrayList<String>()
            val dictBlock = root.getOrNull(1) as? JsonArray
            dictBlock?.forEach { posElem ->
                val posArr = posElem as? JsonArray ?: return@forEach
                val pos = posArr.getOrNull(0)?.jsonPrimitive?.content.orEmpty()
                val words = (posArr.getOrNull(1) as? JsonArray)
                    ?.take(4)
                    ?.mapNotNull { it.jsonPrimitive.content }
                    .orEmpty()
                if (words.isNotEmpty()) {
                    defs.add(if (pos.isNotBlank()) "$pos: ${words.joinToString("；")}" else words.joinToString("；"))
                }
            }

            SearchSuggestion.TranslationSuggestion(
                sourceText = text,
                translatedText = translated,
                phonetic = phonetic,
                extraDefinitions = defs.take(3),
                providerLabel = providerLabel,
            )
        }.getOrNull()
    }

    private fun fetchYoudaoFallbackHttps(
        text: String,
        providerLabel: String,
    ): SearchSuggestion.TranslationSuggestion? {
        return runCatching {
            val encoded = URLEncoder.encode(text, "UTF-8")
            val url = "https://dict.youdao.com/suggest?num=3&ver=3.0&doctype=json&cache=false&le=en&q=$encoded"
            val body = httpGet(url, timeoutMs = 1500)
            val root = json.parseToJsonElement(body).jsonObject
            val entries = root["data"]?.jsonObject?.get("entries") as? JsonArray ?: return null
            if (entries.isEmpty()) return null
            val first = entries[0] as? JsonObject ?: return null
            val explain = first["explain"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (explain.isEmpty()) return null
            val extra = entries.drop(1).mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val entryWord = obj["entry"]?.jsonPrimitive?.content.orEmpty()
                val exp = obj["explain"]?.jsonPrimitive?.content.orEmpty()
                if (entryWord.isNotBlank() && exp.isNotBlank()) "$entryWord: $exp" else null
            }
            SearchSuggestion.TranslationSuggestion(
                sourceText = text,
                translatedText = explain,
                phonetic = null,
                extraDefinitions = extra,
                providerLabel = providerLabel,
            )
        }.getOrNull()
    }

    internal fun decodeResponseBytes(bytes: ByteArray, contentType: String?): String {
        if (bytes.isEmpty()) return ""
        val declaredCharset = contentType
            ?.split(';')
            ?.firstNotNullOfOrNull { part ->
                val trimmed = part.trim()
                if (trimmed.startsWith("charset=", ignoreCase = true)) {
                    trimmed.substringAfter('=').trim().trim('"', '\'').takeIf { it.isNotEmpty() }
                } else {
                    null
                }
            }
        val strictUtf8 = runCatching {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        }.getOrNull()
        if (strictUtf8 != null) {
            val isGbDeclared = declaredCharset?.startsWith("gb", ignoreCase = true) == true
            if (!isGbDeclared || strictUtf8.all { it.code < 0x80 } || strictUtf8.any { it.code >= 0x3000 }) {
                return strictUtf8
            }
        }
        if (declaredCharset != null) {
            runCatching { return String(bytes, Charset.forName(declaredCharset)) }
        }
        return runCatching { String(bytes, Charset.forName("GB18030")) }
            .getOrElse { String(bytes, StandardCharsets.UTF_8) }
    }

    private fun httpGet(urlStr: String, timeoutMs: Int = 1800): String {
        ColdPathAuditState.recordNetworkRequest()
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 16) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            )
        }
        return try {
            val bytes = conn.inputStream.use { it.readBytes() }
            decodeResponseBytes(bytes, conn.contentType)
        } finally {
            conn.disconnect()
        }
    }
}
