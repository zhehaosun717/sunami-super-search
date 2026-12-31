package com.sunami.supersearch.data

import com.sunami.supersearch.i18n.AppLanguage
import com.sunami.supersearch.i18n.AppLocaleManager
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.model.SearchSuggestion
import com.sunami.supersearch.router.LocalIntentRouter
import com.sunami.supersearch.util.InlineFactVisualizer
import com.sunami.supersearch.util.OnlineSuggestClient
import java.time.ZoneOffset
import java.util.Locale
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionalPresetsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun mainlandChinaSeedsCnBingAsDefaultAndIncludesLocalAndDictEngines() {
        val seed = RegionalPresets.resolveForLocale(Locale.forLanguageTag("zh-CN"))
        assertEquals(PresetRegion.MAINLAND_CN, seed.region)
        assertEquals(3L, seed.defaultProviderId)
        assertEquals("Bing", seed.defaultProvider.name)
        assertEquals("https://cn.bing.com/search?q=%s", seed.defaultProvider.url)
        assertEquals("b bing", seed.defaultProvider.tags)

        assertEquals(4L, seed.translationProviderId)
        assertEquals("金山词霸", seed.translationProvider.name)
        assertEquals("ic jscb", seed.translationProvider.tags)

        val names = seed.providers.map { it.name }.toSet()
        assertTrue(names.containsAll(listOf("Bing", "百度", "Google", "哔哩哔哩", "淘宝", "知乎", "小红书", "金山词霸", "Collins", "goo 日语", "Naver 韩语", "BKRS", "GitHub", "Perplexity AI")))
        assertEquals(seed.providers.size, seed.providers.map { it.id }.distinct().size)
    }

    @Test
    fun koreaSeedsNaverAsDefaultAndNaverDictAsTranslation() {
        val seed = RegionalPresets.resolveForLocale(Locale.forLanguageTag("ko-KR"))
        assertEquals(PresetRegion.KOREA, seed.region)
        assertEquals("NAVER", seed.defaultProvider.name)
        assertEquals("https://m.search.naver.com/search.naver?query=%s", seed.defaultProvider.url)
        assertEquals("n naver", seed.defaultProvider.tags)

        assertEquals("Naver 어학사전", seed.translationProvider.name)
        assertEquals("https://dict.naver.com/search.dict?dicQuery=%s", seed.translationProvider.url)
        assertEquals("ㄱ", seed.translationProvider.tags)

        val byName = seed.providers.associateBy { it.name }
        assertEquals("https://m.search.daum.net/search?q=%s", byName["Daum"]?.url)
        assertEquals("https://m.coupang.com/nm/search?q=%s", byName["Coupang"]?.url)
        assertEquals("https://ko.m.wikipedia.org/wiki/%s", byName["Wikipedia"]?.url)
        assertNotNull(byName["Google"])
        assertNotNull(byName["YouTube"])
        assertNotNull(byName["DuckDuckGo"])
        assertNotNull(byName["GitHub"])
        assertNotNull(byName["Perplexity AI"])
        assertEquals(seed.providers.size, seed.providers.map { it.id }.distinct().size)
    }

    @Test
    fun japanSeedsGoogleAsDefaultWithYahooJapanAndWeblio() {
        val seed = RegionalPresets.resolveForLocale(Locale.forLanguageTag("ja-JP"))
        assertEquals(PresetRegion.JAPAN, seed.region)
        assertEquals(2L, seed.defaultProviderId)
        assertEquals("Google", seed.defaultProvider.name)

        assertEquals("Weblio 英和", seed.translationProvider.name)
        assertEquals("https://ejje.weblio.jp/content/%s", seed.translationProvider.url)
        assertEquals("wb", seed.translationProvider.tags)

        val byName = seed.providers.associateBy { it.name }
        assertEquals("https://search.yahoo.co.jp/search?p=%s", byName["Yahoo! JAPAN"]?.url)
        assertEquals("yj", byName["Yahoo! JAPAN"]?.tags)
        assertEquals("https://www.bing.com/search?q=%s", byName["Bing"]?.url)
        assertEquals("https://www.amazon.co.jp/s?k=%s", byName["Amazon.co.jp"]?.url)
        assertEquals("https://ja.m.wikipedia.org/wiki/%s", byName["Wikipedia"]?.url)
        assertNotNull(byName["goo 辞書"])
        assertNotNull(byName["DuckDuckGo"])
        assertNotNull(byName["YouTube"])
        assertNotNull(byName["GitHub"])
        assertNotNull(byName["Perplexity AI"])
        assertEquals(seed.providers.size, seed.providers.map { it.id }.distinct().size)
    }

    @Test
    fun traditionalChineseLocalesSeedGoogleIntlBingAndCambridgeTraditional() {
        val tradLocales = listOf(
            Locale.forLanguageTag("zh-TW"),
            Locale.forLanguageTag("zh-HK"),
            Locale.forLanguageTag("zh-MO"),
            Locale.forLanguageTag("zh-Hant"),
        )
        for (loc in tradLocales) {
            val seed = RegionalPresets.resolveForLocale(loc)
            assertEquals("Failed region for $loc", PresetRegion.TRADITIONAL_ZH, seed.region)
            assertEquals(2L, seed.defaultProviderId)
            assertEquals("Google", seed.defaultProvider.name)
            assertEquals("Cambridge 詞典", seed.translationProvider.name)
            assertEquals(
                "https://dictionary.cambridge.org/dictionary/english-chinese-traditional/%s",
                seed.translationProvider.url,
            )
            val byName = seed.providers.associateBy { it.name }
            assertEquals("https://www.bing.com/search?q=%s", byName["Bing"]?.url)
            assertEquals("https://zh.m.wikipedia.org/wiki/%s", byName["Wikipedia"]?.url)
            assertNotNull(byName["DuckDuckGo"])
            assertNotNull(byName["YouTube"])
            assertNotNull(byName["goo 日語"])
            assertNotNull(byName["Naver 韓語"])
            assertNotNull(byName["GitHub"])
            assertNotNull(byName["Perplexity AI"])
        }
    }

    @Test
    fun globalEnglishAndOtherLocalesSeedGoogleDuckDuckGoAndCollins() {
        for (tag in listOf("en-US", "en-GB", "fr-FR", "de-DE")) {
            val seed = RegionalPresets.resolveForLocale(Locale.forLanguageTag(tag))
            assertEquals("Failed region for $tag", PresetRegion.GLOBAL_EN, seed.region)
            assertEquals(2L, seed.defaultProviderId)
            assertEquals("Google", seed.defaultProvider.name)
            assertEquals("Collins Dictionary", seed.translationProvider.name)
            assertEquals("co", seed.translationProvider.tags)

            val byName = seed.providers.associateBy { it.name }
            assertNotNull(byName["DuckDuckGo"])
            assertEquals("https://www.bing.com/search?q=%s", byName["Bing"]?.url)
            assertEquals("https://en.m.wikipedia.org/wiki/Special:Search?search=%s", byName["Wikipedia"]?.url)
            assertEquals("https://www.reddit.com/search/?q=%s", byName["Reddit"]?.url)
            assertEquals("https://www.amazon.com/s?k=%s", byName["Amazon"]?.url)
            assertNotNull(byName["Perplexity AI"])
            assertNotNull(byName["YouTube"])
            assertNotNull(byName["GitHub"])
        }
    }

    @Test
    fun nonDestructiveStoreInitializationSeedsFreshInstallsAndPreservesExistingUpgrades() {
        // 1. Fresh install on ko-KR -> NAVER default persisted immediately
        val freshKo = RegionalPresets.resolveInitialStoreState(
            rawProvidersJson = null,
            rawPrefsJson = null,
            locale = Locale.forLanguageTag("ko-KR"),
            json = json,
        )
        assertTrue(freshKo.shouldPersistProviders)
        assertTrue(freshKo.shouldPersistPreferences)
        assertEquals(301L, freshKo.preferences.defaultProviderId)
        assertEquals(306L, freshKo.preferences.translationProviderId)
        assertEquals("NAVER", freshKo.providers.first { it.id == freshKo.preferences.defaultProviderId }.name)

        // 2. Fresh install on zh-CN -> cn.bing.com (id = 3L) default persisted immediately
        val freshCn = RegionalPresets.resolveInitialStoreState(
            rawProvidersJson = "",
            rawPrefsJson = null,
            locale = Locale.forLanguageTag("zh-CN"),
            json = json,
        )
        assertTrue(freshCn.shouldPersistProviders)
        assertTrue(freshCn.shouldPersistPreferences)
        assertEquals(3L, freshCn.preferences.defaultProviderId)
        assertEquals(4L, freshCn.preferences.translationProviderId)

        // 3. Existing user upgrading in-place with saved custom providers & saved defaultProviderId
        val customSavedProviders = listOf(
            SearchProviderEntity(id = 42L, name = "My Kagi", url = "https://kagi.com/search?q=%s", tags = "kg"),
            SearchProviderEntity(id = 2L, name = "Google", url = "https://www.google.com/search?q=%s", tags = "g", type = SearchProviderEntity.TYPE_GOOGLE),
        )
        val customSavedPrefs = AppPreferences(
            defaultProviderId = 42L,
            translationProviderId = 2L,
            useCustomTabs = true,
            darkThemeMode = 2,
        )
        val upgradedCustom = RegionalPresets.resolveInitialStoreState(
            rawProvidersJson = json.encodeToString(customSavedProviders),
            rawPrefsJson = json.encodeToString(customSavedPrefs),
            locale = Locale.forLanguageTag("zh-CN"),
            json = json,
        )
        assertFalse(upgradedCustom.shouldPersistProviders)
        assertFalse(upgradedCustom.shouldPersistPreferences)
        assertEquals(customSavedProviders, upgradedCustom.providers)
        assertEquals(42L, upgradedCustom.preferences.defaultProviderId)
        assertEquals(2L, upgradedCustom.preferences.translationProviderId)
        assertTrue(upgradedCustom.preferences.useCustomTabs)

        // 4. Existing user upgrading in-place who had saved providers from v1.4 but never touched Settings (rawPrefsJson == null)
        val upgradedUntouchedPrefs = RegionalPresets.resolveInitialStoreState(
            rawProvidersJson = json.encodeToString(PresetProviders.MERGED_USER_DEFAULTS),
            rawPrefsJson = null,
            locale = Locale.forLanguageTag("zh-CN"),
            json = json,
        )
        assertFalse(upgradedUntouchedPrefs.shouldPersistProviders)
        assertTrue(upgradedUntouchedPrefs.shouldPersistPreferences)
        assertEquals(PresetProviders.MERGED_USER_DEFAULTS, upgradedUntouchedPrefs.providers)
        assertEquals(2L, upgradedUntouchedPrefs.preferences.defaultProviderId)
    }

    @Test
    fun appLocaleManagerResolvesPreferenceThenSystemAppLocaleThenDeviceFallback() {
        // 1. Explicit in-app preference wins over everything
        assertEquals(
            AppLanguage.JA,
            AppLocaleManager.resolveEffectiveLanguage(
                appLanguageTag = "ja",
                systemAppLocale = Locale.KOREA,
                deviceLocale = Locale.SIMPLIFIED_CHINESE,
            )
        )
        assertEquals(
            AppLanguage.ZH_TW,
            AppLocaleManager.resolveEffectiveLanguage(
                appLanguageTag = "zh-TW",
                systemAppLocale = Locale.US,
                deviceLocale = Locale.US,
            )
        )

        // 2. When appLanguageTag is "" (Follow System), Android 13+ per-app locale wins over device locale
        assertEquals(
            AppLanguage.KO,
            AppLocaleManager.resolveEffectiveLanguage(
                appLanguageTag = "",
                systemAppLocale = Locale.forLanguageTag("ko-KR"),
                deviceLocale = Locale.US,
            )
        )

        // 3. Device locale resolution across zh-CN, zh-TW/HK/Hant, ja, ko, and non-CJK fallback to EN
        assertEquals(AppLanguage.ZH_CN, AppLocaleManager.resolveEffectiveLanguage("", null, Locale.forLanguageTag("zh-CN")))
        assertEquals(AppLanguage.ZH_CN, AppLocaleManager.resolveEffectiveLanguage("", null, Locale.forLanguageTag("zh-SG")))
        assertEquals(AppLanguage.ZH_TW, AppLocaleManager.resolveEffectiveLanguage("", null, Locale.forLanguageTag("zh-TW")))
        assertEquals(AppLanguage.ZH_TW, AppLocaleManager.resolveEffectiveLanguage("", null, Locale.forLanguageTag("zh-HK")))
        assertEquals(AppLanguage.ZH_TW, AppLocaleManager.resolveEffectiveLanguage("", null, Locale.forLanguageTag("zh-Hant")))
        assertEquals(AppLanguage.JA, AppLocaleManager.resolveEffectiveLanguage("", null, Locale.forLanguageTag("ja-JP")))
        assertEquals(AppLanguage.KO, AppLocaleManager.resolveEffectiveLanguage("", null, Locale.forLanguageTag("ko-KR")))
        assertEquals(AppLanguage.EN, AppLocaleManager.resolveEffectiveLanguage("", null, Locale.forLanguageTag("en-US")))
        assertEquals(AppLanguage.EN, AppLocaleManager.resolveEffectiveLanguage("", null, Locale.forLanguageTag("fr-FR")))
    }

    @Test
    fun localeAwareAutocompleteParsesDdgNaverOpenSearchAndRestrictsBaiduFallbackToMainland() {
        val google = RegionalPresets.GLOBAL_EN_PACK.defaultProvider
        val ddg = RegionalPresets.GLOBAL_EN_PACK.providers.first { it.name == "DuckDuckGo" }
        val naver = RegionalPresets.KOREA_PACK.defaultProvider
        val youtube = RegionalPresets.GLOBAL_EN_PACK.providers.first { it.name == "YouTube" }
        val bili = RegionalPresets.MAINLAND_CN_PACK.providers.first { it.name == "哔哩哔哩" }

        // Google hl matches active UI language
        val jaEndpoints = OnlineSuggestClient.buildAutocompleteEndpoints("kotlin", google, AppLanguage.JA, PresetRegion.JAPAN)
        assertTrue(jaEndpoints.first().second.contains("hl=ja&q=kotlin"))
        assertTrue(jaEndpoints.none { it.second.contains("baidu.com") })

        val twEndpoints = OnlineSuggestClient.buildAutocompleteEndpoints("kotlin", google, AppLanguage.ZH_TW, PresetRegion.TRADITIONAL_ZH)
        assertTrue(twEndpoints.first().second.contains("hl=zh-TW&q=kotlin"))
        assertTrue(twEndpoints.none { it.second.contains("baidu.com") })

        // DuckDuckGo primary endpoint & zero Baidu fallback
        val ddgEndpoints = OnlineSuggestClient.buildAutocompleteEndpoints("coroutines", ddg, AppLanguage.EN, PresetRegion.GLOBAL_EN)
        assertEquals("DuckDuckGo", ddgEndpoints.first().first)
        assertEquals("https://duckduckgo.com/ac/?q=coroutines&type=list", ddgEndpoints.first().second)
        assertTrue(ddgEndpoints.none { it.second.contains("baidu.com") })

        // NAVER primary endpoint & zero Baidu fallback
        val naverEndpoints = OnlineSuggestClient.buildAutocompleteEndpoints("맛집", naver, AppLanguage.KO, PresetRegion.KOREA)
        assertEquals("NAVER", naverEndpoints.first().first)
        assertEquals("https://ac.search.naver.com/nx/ac?q=맛집&st=100&r_format=json&r_enc=UTF-8", naverEndpoints.first().second)
        assertTrue(naverEndpoints.none { it.second.contains("baidu.com") })

        // Custom engine outside Mainland never falls back to Baidu; Mainland custom engine keeps Bing + Baidu
        val globalCustomEndpoints = OnlineSuggestClient.buildAutocompleteEndpoints("music", youtube, AppLanguage.EN, PresetRegion.GLOBAL_EN)
        assertTrue(globalCustomEndpoints.none { it.second.contains("baidu.com") })
        val mainlandCustomEndpoints = OnlineSuggestClient.buildAutocompleteEndpoints("评测", bili, AppLanguage.ZH_CN, PresetRegion.MAINLAND_CN)
        assertTrue(mainlandCustomEndpoints.any { it.second.contains("baidu.com") })

        // JSON response parsing for DuckDuckGo (type=list & phrase array) and NAVER nx/ac
        val ddgListBody = """["kotlin",["kotlin flow","kotlin multiplatform","kotlin compose"]]"""
        assertEquals(
            listOf("kotlin flow", "kotlin multiplatform", "kotlin compose"),
            OnlineSuggestClient.parseAutocompleteSuggestions(ddgListBody, limit = 5),
        )
        val ddgObjBody = """[{"phrase":"duckduckgo bang"},{"phrase":"duckduckgo privacy"}]"""
        assertEquals(
            listOf("duckduckgo bang", "duckduckgo privacy"),
            OnlineSuggestClient.parseAutocompleteSuggestions(ddgObjBody, limit = 5),
        )
        val naverBody = """{"query":["성수"],"answer":[],"intend":[],"items":[[["성수동 맛집","0"],["성수 카페","0"],["성수 날씨","0"]]]}"""
        assertEquals(
            listOf("성수동 맛집", "성수 카페", "성수 날씨"),
            OnlineSuggestClient.parseAutocompleteSuggestions(naverBody, limit = 5),
        )
    }

    @Test
    fun localeAwareTranslationAndWorldTimeSupportTraditionalChineseJapaneseKoreanAndEnglish() {
        // Translation triggers & target language routing across 5 languages
        assertEquals("serendipity" to "ja", OnlineSuggestClient.resolveTranslationTrigger("serendipity", AppLanguage.JA))
        assertEquals("ephemeral" to "ja", OnlineSuggestClient.resolveTranslationTrigger("ephemeral 意味", AppLanguage.JA))
        assertEquals("木漏れ日" to "en", OnlineSuggestClient.resolveTranslationTrigger("木漏れ日 翻訳", AppLanguage.JA))

        assertEquals("serendipity" to "ko", OnlineSuggestClient.resolveTranslationTrigger("serendipity", AppLanguage.KO))
        assertEquals("ephemeral" to "ko", OnlineSuggestClient.resolveTranslationTrigger("ephemeral 뜻", AppLanguage.KO))
        assertEquals("설렘" to "en", OnlineSuggestClient.resolveTranslationTrigger("설렘 영어로", AppLanguage.KO))

        assertEquals("serendipity" to "zh-TW", OnlineSuggestClient.resolveTranslationTrigger("serendipity", AppLanguage.ZH_TW))
        assertEquals("ephemeral" to "zh-TW", OnlineSuggestClient.resolveTranslationTrigger("ephemeral 翻譯", AppLanguage.ZH_TW))

        assertEquals("木漏れ日" to "en", OnlineSuggestClient.resolveTranslationTrigger("木漏れ日 meaning", AppLanguage.EN))
        assertEquals("감사합니다" to "en", OnlineSuggestClient.resolveTranslationTrigger("감사합니다 translate", AppLanguage.EN))
        // Bare English words like "redefine" must not split on "define" suffix or self-translate on EN UI
        assertEquals(null, OnlineSuggestClient.resolveTranslationTrigger("redefine", AppLanguage.EN))
        assertEquals("redefine" to "ja", OnlineSuggestClient.resolveTranslationTrigger("redefine", AppLanguage.JA))

        // Multilingual Google GTX POS normalization (Traditional Chinese, Japanese, Korean)
        val koDictSug = SearchSuggestion.TranslationSuggestion(
            sourceText = "ephemeral",
            translatedText = "덧없는",
            phonetic = null,
            extraDefinitions = listOf("형용사: 덧없는；단명하는", "명사: 하루살이"),
            providerLabel = "Google 번역",
        )
        val parsedKoSenses = OnlineSuggestClient.parseStructuredDictionarySenses(koDictSug)
        assertEquals("adj.", parsedKoSenses[0].posBadge)
        assertEquals("n.", parsedKoSenses[1].posBadge)

        // Multilingual WorldTimeFact queries (zh-TW, ja, ko)
        val zoneUtc8 = ZoneOffset.ofHours(8)
        val refEpochMs = 1_736_922_000_000L // 14:20 UTC+8 -> 15:20 Tokyo (UTC+9), 06:20 London (UTC+0), 01:20 NY (UTC-5)

        val twTokyo = InlineFactVisualizer.detect("東京時間", zoneUtc8, refEpochMs, AppLanguage.ZH_TW) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(twTokyo)
        assertEquals("東京", twTokyo!!.cityLabel)
        assertEquals("15:20", twTokyo.targetClockHm)

        val twLondon = InlineFactVisualizer.detect("倫敦幾點", zoneUtc8, refEpochMs, AppLanguage.ZH_TW) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(twLondon)
        assertEquals("倫敦", twLondon!!.cityLabel)
        assertEquals("06:20", twLondon.targetClockHm)

        val jaLondon = InlineFactVisualizer.detect("ロンドン時間", zoneUtc8, refEpochMs, AppLanguage.JA) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(jaLondon)
        assertEquals("ロンドン", jaLondon!!.cityLabel)
        assertEquals("06:20", jaLondon.targetClockHm)

        val jaNy = InlineFactVisualizer.detect("ニューヨーク時間", zoneUtc8, refEpochMs, AppLanguage.JA) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(jaNy)
        assertEquals("ニューヨーク", jaNy!!.cityLabel)
        assertEquals("01:20", jaNy.targetClockHm)

        val koTokyo = InlineFactVisualizer.detect("도쿄 시간", zoneUtc8, refEpochMs, AppLanguage.KO) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(koTokyo)
        assertEquals("도쿄", koTokyo!!.cityLabel)
        assertEquals("15:20", koTokyo.targetClockHm)

        val koLondon = InlineFactVisualizer.detect("런던 시간", zoneUtc8, refEpochMs, AppLanguage.KO) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(koLondon)
        assertEquals("런던", koLondon!!.cityLabel)
        assertEquals("06:20", koLondon.targetClockHm)

        val koNy = InlineFactVisualizer.detect("뉴욕 시간", zoneUtc8, refEpochMs, AppLanguage.KO) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(koNy)
        assertEquals("뉴욕", koNy!!.cityLabel)
        assertEquals("01:20", koNy.targetClockHm)

        // Regional dictionary routing on Japan & Korea packs
        val jpRoute = LocalIntentRouter.route(
            LocalIntentRouter.RoutingContext(
                rawQuery = "ephemeral meaning",
                providers = RegionalPresets.JAPAN_PACK.providers,
                installedApps = emptyList(),
                language = AppLanguage.JA,
            )
        )
        assertNotNull(jpRoute)
        assertEquals("Weblio 英和", jpRoute!!.provider?.name)

        val krRoute = LocalIntentRouter.route(
            LocalIntentRouter.RoutingContext(
                rawQuery = "성수동 뜻",
                providers = RegionalPresets.KOREA_PACK.providers,
                installedApps = emptyList(),
                language = AppLanguage.KO,
            )
        )
        assertNotNull(krRoute)
        assertEquals("Naver 어학사전", krRoute!!.provider?.name)
        assertEquals("성수동", krRoute.effectiveQuery)
    }
}
