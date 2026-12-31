package com.sunami.supersearch.data

import com.sunami.supersearch.i18n.AppLanguage
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.model.SearchProviderEntity
import java.util.Locale
import kotlinx.serialization.json.Json

enum class PresetRegion {
    MAINLAND_CN,
    TRADITIONAL_ZH,
    JAPAN,
    KOREA,
    GLOBAL_EN,
}

data class RegionalSeedPack(
    val region: PresetRegion,
    val defaultProviderId: Long,
    val translationProviderId: Long,
    val providers: List<SearchProviderEntity>,
) {
    val defaultProvider: SearchProviderEntity
        get() = providers.first { it.id == defaultProviderId }

    val translationProvider: SearchProviderEntity
        get() = providers.first { it.id == translationProviderId }
}

data class InitializedStoreState(
    val providers: List<SearchProviderEntity>,
    val preferences: AppPreferences,
    val shouldPersistProviders: Boolean,
    val shouldPersistPreferences: Boolean,
)

object RegionalPresets {

    private val TRADITIONAL_COUNTRIES = setOf("TW", "HK", "MO")

    val MAINLAND_CN_PACK = RegionalSeedPack(
        region = PresetRegion.MAINLAND_CN,
        defaultProviderId = 3L,
        translationProviderId = 4L,
        providers = listOf(
            SearchProviderEntity(
                id = 3L,
                name = "Bing",
                url = "https://cn.bing.com/search?q=%s",
                tags = "b bing",
                type = SearchProviderEntity.TYPE_BING,
            ),
            SearchProviderEntity(
                id = 1L,
                name = "百度",
                url = "https://m.baidu.com/s?word=%s",
                tags = "bd baidu",
                type = SearchProviderEntity.TYPE_BAIDU,
            ),
            SearchProviderEntity(
                id = 2L,
                name = "Google",
                url = "https://www.google.com/search?q=%s",
                tags = "g gg google",
                type = SearchProviderEntity.TYPE_GOOGLE,
            ),
            SearchProviderEntity(
                id = 7L,
                name = "哔哩哔哩",
                url = "bilibili://search?keyword=%s",
                tags = "bl bili",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 8L,
                name = "淘宝",
                url = "taobao://s.m.taobao.com/h5?q=%s",
                tags = "tb",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 202L,
                name = "知乎",
                url = "https://www.zhihu.com/search?type=content&q=%s",
                tags = "zh",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 201L,
                name = "小红书",
                url = "xhsdiscover://search/result?keyword=%s",
                tags = "xhs",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 4L,
                name = "金山词霸",
                url = "https://www.iciba.com/word?w=%s",
                tags = "ic jscb",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 101L,
                name = "Collins",
                url = "https://www.collinsdictionary.com/search/?dictCode=english&q=%s",
                tags = "co",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 104L,
                name = "goo 日语",
                url = "https://dictionary.goo.ne.jp/srch/all/%s/m0u/",
                tags = "ご",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 106L,
                name = "Naver 韩语",
                url = "https://ko.dict.naver.com/#/search?query=%s",
                tags = "ㄱ",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 107L,
                name = "BKRS",
                url = "https://bkrs.info/slovo.php?ch=%s",
                tags = "б",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 203L,
                name = "GitHub",
                url = "https://github.com/search?q=%s",
                tags = "gh",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 204L,
                name = "Perplexity AI",
                url = "https://www.perplexity.ai/search?q=%s",
                tags = "ai",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
        ),
    )

    val KOREA_PACK = RegionalSeedPack(
        region = PresetRegion.KOREA,
        defaultProviderId = 301L,
        translationProviderId = 306L,
        providers = listOf(
            SearchProviderEntity(
                id = 301L,
                name = "NAVER",
                url = "https://m.search.naver.com/search.naver?query=%s",
                tags = "n naver",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 2L,
                name = "Google",
                url = "https://www.google.com/search?q=%s",
                tags = "g gg google",
                type = SearchProviderEntity.TYPE_GOOGLE,
            ),
            SearchProviderEntity(
                id = 302L,
                name = "Daum",
                url = "https://m.search.daum.net/search?q=%s",
                tags = "d daum",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 206L,
                name = "YouTube",
                url = "https://m.youtube.com/results?search_query=%s",
                tags = "yt",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 303L,
                name = "Coupang",
                url = "https://m.coupang.com/nm/search?q=%s",
                tags = "cp",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 304L,
                name = "Wikipedia",
                url = "https://ko.m.wikipedia.org/wiki/%s",
                tags = "wk",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 306L,
                name = "Naver 어학사전",
                url = "https://dict.naver.com/search.dict?dicQuery=%s",
                tags = "ㄱ",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 205L,
                name = "DuckDuckGo",
                url = "https://duckduckgo.com/?q=%s",
                tags = "ddg",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 203L,
                name = "GitHub",
                url = "https://github.com/search?q=%s",
                tags = "gh",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 204L,
                name = "Perplexity AI",
                url = "https://www.perplexity.ai/search?q=%s",
                tags = "ai",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
        ),
    )

    val JAPAN_PACK = RegionalSeedPack(
        region = PresetRegion.JAPAN,
        defaultProviderId = 2L,
        translationProviderId = 403L,
        providers = listOf(
            SearchProviderEntity(
                id = 2L,
                name = "Google",
                url = "https://www.google.com/search?q=%s",
                tags = "g gg google",
                type = SearchProviderEntity.TYPE_GOOGLE,
            ),
            SearchProviderEntity(
                id = 401L,
                name = "Yahoo! JAPAN",
                url = "https://search.yahoo.co.jp/search?p=%s",
                tags = "yj",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 3L,
                name = "Bing",
                url = "https://www.bing.com/search?q=%s",
                tags = "b bing",
                type = SearchProviderEntity.TYPE_BING,
            ),
            SearchProviderEntity(
                id = 205L,
                name = "DuckDuckGo",
                url = "https://duckduckgo.com/?q=%s",
                tags = "ddg",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 206L,
                name = "YouTube",
                url = "https://m.youtube.com/results?search_query=%s",
                tags = "yt",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 402L,
                name = "Amazon.co.jp",
                url = "https://www.amazon.co.jp/s?k=%s",
                tags = "amz",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 404L,
                name = "Wikipedia",
                url = "https://ja.m.wikipedia.org/wiki/%s",
                tags = "wk",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 403L,
                name = "Weblio 英和",
                url = "https://ejje.weblio.jp/content/%s",
                tags = "wb",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 104L,
                name = "goo 辞書",
                url = "https://dictionary.goo.ne.jp/srch/all/%s/m0u/",
                tags = "ご",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 203L,
                name = "GitHub",
                url = "https://github.com/search?q=%s",
                tags = "gh",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 204L,
                name = "Perplexity AI",
                url = "https://www.perplexity.ai/search?q=%s",
                tags = "ai",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
        ),
    )

    val TRADITIONAL_ZH_PACK = RegionalSeedPack(
        region = PresetRegion.TRADITIONAL_ZH,
        defaultProviderId = 2L,
        translationProviderId = 502L,
        providers = listOf(
            SearchProviderEntity(
                id = 2L,
                name = "Google",
                url = "https://www.google.com/search?q=%s",
                tags = "g gg google",
                type = SearchProviderEntity.TYPE_GOOGLE,
            ),
            SearchProviderEntity(
                id = 3L,
                name = "Bing",
                url = "https://www.bing.com/search?q=%s",
                tags = "b bing",
                type = SearchProviderEntity.TYPE_BING,
            ),
            SearchProviderEntity(
                id = 205L,
                name = "DuckDuckGo",
                url = "https://duckduckgo.com/?q=%s",
                tags = "ddg",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 206L,
                name = "YouTube",
                url = "https://m.youtube.com/results?search_query=%s",
                tags = "yt",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 501L,
                name = "Wikipedia",
                url = "https://zh.m.wikipedia.org/wiki/%s",
                tags = "wk",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 502L,
                name = "Cambridge 詞典",
                url = "https://dictionary.cambridge.org/dictionary/english-chinese-traditional/%s",
                tags = "ca",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 104L,
                name = "goo 日語",
                url = "https://dictionary.goo.ne.jp/srch/all/%s/m0u/",
                tags = "ご",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 106L,
                name = "Naver 韓語",
                url = "https://ko.dict.naver.com/#/search?query=%s",
                tags = "ㄱ",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 203L,
                name = "GitHub",
                url = "https://github.com/search?q=%s",
                tags = "gh",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 204L,
                name = "Perplexity AI",
                url = "https://www.perplexity.ai/search?q=%s",
                tags = "ai",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
        ),
    )

    val GLOBAL_EN_PACK = RegionalSeedPack(
        region = PresetRegion.GLOBAL_EN,
        defaultProviderId = 2L,
        translationProviderId = 101L,
        providers = listOf(
            SearchProviderEntity(
                id = 2L,
                name = "Google",
                url = "https://www.google.com/search?q=%s",
                tags = "g gg google",
                type = SearchProviderEntity.TYPE_GOOGLE,
            ),
            SearchProviderEntity(
                id = 205L,
                name = "DuckDuckGo",
                url = "https://duckduckgo.com/?q=%s",
                tags = "ddg",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 3L,
                name = "Bing",
                url = "https://www.bing.com/search?q=%s",
                tags = "b bing",
                type = SearchProviderEntity.TYPE_BING,
            ),
            SearchProviderEntity(
                id = 204L,
                name = "Perplexity AI",
                url = "https://www.perplexity.ai/search?q=%s",
                tags = "ai",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 206L,
                name = "YouTube",
                url = "https://m.youtube.com/results?search_query=%s",
                tags = "yt",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 601L,
                name = "Wikipedia",
                url = "https://en.m.wikipedia.org/wiki/Special:Search?search=%s",
                tags = "wk",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 602L,
                name = "Reddit",
                url = "https://www.reddit.com/search/?q=%s",
                tags = "rd",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 603L,
                name = "Amazon",
                url = "https://www.amazon.com/s?k=%s",
                tags = "amz",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 203L,
                name = "GitHub",
                url = "https://github.com/search?q=%s",
                tags = "gh",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
            SearchProviderEntity(
                id = 101L,
                name = "Collins Dictionary",
                url = "https://www.collinsdictionary.com/search/?dictCode=english&q=%s",
                tags = "co",
                type = SearchProviderEntity.TYPE_CUSTOM,
            ),
        ),
    )

    val ALL_PACKS: List<RegionalSeedPack> = listOf(
        MAINLAND_CN_PACK,
        TRADITIONAL_ZH_PACK,
        JAPAN_PACK,
        KOREA_PACK,
        GLOBAL_EN_PACK,
    )

    fun forRegion(region: PresetRegion): RegionalSeedPack {
        return when (region) {
            PresetRegion.MAINLAND_CN -> MAINLAND_CN_PACK
            PresetRegion.TRADITIONAL_ZH -> TRADITIONAL_ZH_PACK
            PresetRegion.JAPAN -> JAPAN_PACK
            PresetRegion.KOREA -> KOREA_PACK
            PresetRegion.GLOBAL_EN -> GLOBAL_EN_PACK
        }
    }

    fun forLanguage(language: AppLanguage): PresetRegion {
        return when (language) {
            AppLanguage.ZH_CN -> PresetRegion.MAINLAND_CN
            AppLanguage.ZH_TW -> PresetRegion.TRADITIONAL_ZH
            AppLanguage.JA -> PresetRegion.JAPAN
            AppLanguage.KO -> PresetRegion.KOREA
            AppLanguage.EN -> PresetRegion.GLOBAL_EN
            AppLanguage.SYSTEM -> resolveRegionForLocale(Locale.getDefault())
        }
    }

    fun resolveRegionForLocale(locale: Locale): PresetRegion {
        val lang = locale.language.lowercase(Locale.ROOT)
        val country = locale.country.uppercase(Locale.ROOT)
        val script = runCatching { locale.script.lowercase(Locale.ROOT) }.getOrDefault("")
        val fullTag = runCatching { locale.toLanguageTag().lowercase(Locale.ROOT) }.getOrDefault("")

        return when {
            lang == "zh" -> {
                if (script == "hant" || country in TRADITIONAL_COUNTRIES || fullTag.contains("hant")) {
                    PresetRegion.TRADITIONAL_ZH
                } else {
                    PresetRegion.MAINLAND_CN
                }
            }
            lang == "ko" || country == "KR" -> PresetRegion.KOREA
            lang == "ja" || country == "JP" -> PresetRegion.JAPAN
            else -> PresetRegion.GLOBAL_EN
        }
    }

    fun resolveForLocale(locale: Locale = Locale.getDefault()): RegionalSeedPack {
        return forRegion(resolveRegionForLocale(locale))
    }

    /**
     * Non-destructive store bootstrap:
     * - Seeds regional providers and regional default/translation IDs ONLY when `KEY_PROVIDERS` is absent/blank (fresh install).
     * - Preserves existing saved providers and `defaultProviderId` untouched on in-place upgrades.
     */
    fun resolveInitialStoreState(
        rawProvidersJson: String?,
        rawPrefsJson: String?,
        locale: Locale,
        json: Json,
    ): InitializedStoreState {
        val isFreshInstall = rawProvidersJson.isNullOrBlank()
        if (isFreshInstall) {
            val seed = resolveForLocale(locale)
            val decodedPrefs = if (!rawPrefsJson.isNullOrBlank()) {
                runCatching { json.decodeFromString<AppPreferences>(rawPrefsJson) }.getOrNull()
            } else {
                null
            }
            val initialPrefs = decodedPrefs ?: AppPreferences(
                defaultProviderId = seed.defaultProviderId,
                translationProviderId = seed.translationProviderId,
            )
            return InitializedStoreState(
                providers = seed.providers,
                preferences = initialPrefs,
                shouldPersistProviders = true,
                shouldPersistPreferences = decodedPrefs == null,
            )
        }

        // In-place upgrade: keep existing user's saved providers and saved defaultProviderId untouched
        val existingProviders = runCatching {
            json.decodeFromString<List<SearchProviderEntity>>(rawProvidersJson)
                .ifEmpty { PresetProviders.MERGED_USER_DEFAULTS }
        }.getOrDefault(PresetProviders.MERGED_USER_DEFAULTS)

        val hadSavedPrefs = !rawPrefsJson.isNullOrBlank()
        val existingPrefs = if (rawPrefsJson != null && hadSavedPrefs) {
            runCatching { json.decodeFromString<AppPreferences>(rawPrefsJson) }
                .getOrDefault(AppPreferences())
        } else {
            AppPreferences()
        }

        return InitializedStoreState(
            providers = existingProviders,
            preferences = existingPrefs,
            shouldPersistProviders = false,
            shouldPersistPreferences = !hadSavedPrefs,
        )
    }
}
