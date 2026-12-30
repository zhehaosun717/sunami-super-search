package com.sunami.supersearch.util

import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.model.SearchSuggestion
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object OnlineSuggestClient {
    private val json = Json { ignoreUnknownKeys = true }

    private val translateSuffixRegex = Regex("^(.+?)\\s*(英语|英文|中文|汉语|释义|翻译|意思|fy|fanyi)$", RegexOption.IGNORE_CASE)
    private val englishWordRegex = Regex("^[A-Za-z]{4,}$")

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

    /**
     * Fetches HTTPS search autocomplete suggestions matching the active engine (with automatic fallback).
     */
    suspend fun fetchAutocomplete(
        query: String,
        activeProvider: SearchProviderEntity,
        limit: Int = 5,
    ): List<SearchSuggestion.NetAutocompleteSuggestion> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        val encoded = URLEncoder.encode(q, "UTF-8")

        val endpoints: List<Pair<String, String>> = when (activeProvider.type) {
            SearchProviderEntity.TYPE_GOOGLE -> listOf(
                "Google" to "https://suggestqueries.google.com/complete/search?client=firefox&hl=zh-CN&q=$encoded",
                "Bing" to "https://api.bing.com/osjson.aspx?query=$encoded",
            )
            SearchProviderEntity.TYPE_BING -> listOf(
                "Bing" to "https://api.bing.com/osjson.aspx?query=$encoded",
            )
            SearchProviderEntity.TYPE_BAIDU -> listOf(
                "百度" to "https://suggestion.baidu.com/su?wd=$encoded&action=opensearch&ie=UTF-8",
                "Bing" to "https://api.bing.com/osjson.aspx?query=$encoded",
            )
            else -> listOf(
                "Bing" to "https://api.bing.com/osjson.aspx?query=$encoded",
                "百度" to "https://suggestion.baidu.com/su?wd=$encoded&action=opensearch&ie=UTF-8",
            )
        }

        for ((label, url) in endpoints) {
            val parsed = runCatching {
                val body = httpGet(url, timeoutMs = 1600, charsetName = if (url.contains("baidu.com")) "GBK" else "UTF-8")
                val arr = json.parseToJsonElement(body).jsonArray
                if (arr.size >= 2) {
                    arr[1].jsonArray
                        .mapNotNull { it.jsonPrimitive.content.takeIf { s -> s.isNotBlank() } }
                        .distinct()
                        .take(limit)
                        .map { SearchSuggestion.NetAutocompleteSuggestion(it, label) }
                } else {
                    emptyList()
                }
            }.getOrNull()

            if (!parsed.isNullOrEmpty()) return@withContext parsed
        }
        emptyList()
    }

    /**
     * Checks whether the input triggers realtime translation (4+ English letters, or query ending in 翻译/意思/fy/etc.)
     * and queries HTTPS Google Translate GTX with automatic HTTPS Youdao dictionary fallback.
     */
    suspend fun fetchTranslationIfTriggered(rawQuery: String): SearchSuggestion.TranslationSuggestion? =
        withContext(Dispatchers.IO) {
            val trimmed = rawQuery.trim()
            if (trimmed.isEmpty()) return@withContext null

            val suffixMatch = translateSuffixRegex.matchEntire(trimmed)
            val targetText = when {
                suffixMatch != null -> suffixMatch.groupValues[1].trim()
                englishWordRegex.matches(trimmed) -> trimmed
                else -> return@withContext null
            }
            if (targetText.isEmpty()) return@withContext null

            // 1. Primary: HTTPS Google Translate GTX endpoint
            fetchGoogleTranslateHttps(targetText)?.let { return@withContext it }

            // 2. Fallback: HTTPS Youdao dictionary suggest (works directly in mainland China without proxy)
            fetchYoudaoFallbackHttps(targetText)
        }

    private fun fetchGoogleTranslateHttps(text: String): SearchSuggestion.TranslationSuggestion? {
        return runCatching {
            val isAsciiAlpha = text.all { it.isLetter() || it.isWhitespace() || it == '-' }
            val targetLang = if (isAsciiAlpha) "zh-CN" else "en"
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
                providerLabel = "Google 翻译",
            )
        }.getOrNull()
    }

    private fun fetchYoudaoFallbackHttps(text: String): SearchSuggestion.TranslationSuggestion? {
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
                providerLabel = "词典释义",
            )
        }.getOrNull()
    }

    private fun httpGet(urlStr: String, timeoutMs: Int = 1800, charsetName: String = "UTF-8"): String {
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
            BufferedReader(InputStreamReader(conn.inputStream, charsetName)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
