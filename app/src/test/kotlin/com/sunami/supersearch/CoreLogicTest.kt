package com.sunami.supersearch

import androidx.compose.ui.unit.dp
import com.sunami.supersearch.data.PresetProviders
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.model.ExternalWakeQueryBehavior
import com.sunami.supersearch.model.FreezerMode
import com.sunami.supersearch.model.HistoryItem
import com.sunami.supersearch.model.PinItem
import com.sunami.supersearch.model.PinKind
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.ui.search.SearchActivity
import com.sunami.supersearch.ui.search.WakeIntentPolicy
import com.sunami.supersearch.ui.search.WakeQueryResolution
import com.sunami.supersearch.ui.theme.AppIcons
import com.sunami.supersearch.widget.BaseSearchWidgetProvider
import com.sunami.supersearch.util.LauncherHelper
import com.sunami.supersearch.util.MathEvaluator
import com.sunami.supersearch.util.OnlineSuggestClient
import com.sunami.supersearch.util.PinyinHelper
import com.sunami.supersearch.util.WordSegmenter
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun parseAndRoundTripSpBackupArrays() {
        val spWebAndDeepLinks = """
            [{"icon":2130837637,"id":1,"name":"百度","type":2001,"url":"https://m.baidu.com/s?word\u003d%s"},{"icon":2130837637,"id":2,"name":"Google","type":2002,"url":"https://www.google.com.hk/search?q\u003d%s"},{"icon":2130837637,"id":3,"name":"Bing","type":2004,"url":"https://cn.bing.com/search?q\u003d%s"},{"icon":2130837637,"id":4,"name":"金山词霸","type":2005,"url":"http://www.iciba.com/%s"},{"icon":2130837637,"id":5,"name":"MIUI","tags":"MIUI","type":2005,"url":"qsb://query?words\u003d%s"},{"icon":2130837637,"id":7,"name":"哔哩哔哩","tags":"bl","type":2005,"url":"bilibili://search?keyword\u003d%s"},{"icon":2130837637,"id":8,"name":"淘宝","tags":"tb","type":2005,"url":"taobao://s.m.taobao.com/h5?q\u003d%s"}]
        """.trimIndent()
        val parsedWeb = json.decodeFromString<List<SearchProviderEntity>>(spWebAndDeepLinks)
        assertEquals(7, parsedWeb.size)
        assertEquals("", parsedWeb[0].tags)
        assertEquals("bl", parsedWeb[5].tags)
        assertEquals("bilibili://search?keyword=%s", parsedWeb[5].url)

        val exportedWeb = json.encodeToString(parsedWeb)
        val reimportedWeb = json.decodeFromString<List<SearchProviderEntity>>(exportedWeb)
        assertEquals(parsedWeb, reimportedWeb)

        val spMultilingualDicts = """
            [{"icon":2130837637,"id":2,"name":"Google","type":2002,"url":"https://www.google.com.hk/search?q\u003d%s"},{"icon":2130837637,"id":3,"name":"Bing","tags":"b","type":2004,"url":"https://cn.bing.com/search?q\u003d%s"},{"icon":2130837637,"id":4,"name":"金山词霸","tags":"ic","type":2005,"url":"http://www.iciba.com/%s"},{"icon":2130837637,"id":5,"name":"Collins 英语","tags":"co","type":2005,"url":"https://www.collinsdictionary.com/search/?dictCode\u003denglish\u0026q\u003d%s"},{"icon":2130837637,"id":6,"name":"Cambridge 英语","tags":"ca","type":2005,"url":"https://dictionary.cambridge.org/dictionary/english-chinese-simplified/%s"},{"icon":2130837637,"id":7,"name":"Weblio 中日","tags":"wb","type":2005,"url":"https://cjjc.weblio.jp/content_find/contains/0/%s"},{"icon":2130837637,"id":8,"name":"goo 日语","tags":"ご","type":2005,"url":"https://dictionary.goo.ne.jp/srch/all/%s/m0u/"},{"icon":2130837637,"id":9,"name":"Naver 中韩","tags":"ㅈ","type":2005,"url":"https://zh.dict.naver.com/#/search?query\u003d%s"},{"icon":2130837637,"id":10,"name":"Naver 韩语","tags":"ㄱ","type":2005,"url":"https://ko.dict.naver.com/#/search?query\u003d%s"},{"icon":2130837637,"id":11,"name":"BKRS 中俄","tags":"б","type":2005,"url":"https://bkrs.info/slovo.php?ch\u003d%s"}]
        """.trimIndent()
        val parsedDicts = json.decodeFromString<List<SearchProviderEntity>>(spMultilingualDicts)
        assertEquals(10, parsedDicts.size)
        assertEquals("", parsedDicts[0].tags)
        assertEquals("ご", parsedDicts[6].tags)
        assertEquals("ㅈ", parsedDicts[7].tags)
        assertEquals("ㄱ", parsedDicts[8].tags)
        assertEquals("б", parsedDicts[9].tags)

        val exportedDicts = json.encodeToString(parsedDicts)
        val reimportedDicts = json.decodeFromString<List<SearchProviderEntity>>(exportedDicts)
        assertEquals(parsedDicts, reimportedDicts)
    }

    @Test
    fun serializableModelsRoundTripWithEnumsAndDefaults() {
        val prefs = AppPreferences(
            defaultProviderId = 7L,
            freezerMode = FreezerMode.HAIL,
            onExternalWakeQueryBehavior = ExternalWakeQueryBehavior.SELECT_ALL,
            preferZeroPopupCapture = true,
            darkThemeMode = 2,
            useCustomTabs = true,
        )
        val prefsJson = json.encodeToString(prefs)
        assertTrue(prefsJson.contains("\"HAIL\""))
        assertTrue(prefsJson.contains("\"SELECT_ALL\""))
        assertEquals(prefs, json.decodeFromString<AppPreferences>(prefsJson))

        val minimalPrefs = json.decodeFromString<AppPreferences>("""{"defaultProviderId":104,"unknownFutureKey":true}""")
        assertEquals(104L, minimalPrefs.defaultProviderId)
        assertEquals(FreezerMode.AUTO, minimalPrefs.freezerMode)
        assertEquals(ExternalWakeQueryBehavior.CLEAR, minimalPrefs.onExternalWakeQueryBehavior)

        val pins = listOf(
            PinItem(id = 1L, kind = PinKind.APP, value = "tv.danmaku.bili", label = "哔哩哔哩"),
            PinItem(id = 2L, kind = PinKind.TEXT, value = "ご 辞書"),
        )
        assertEquals(pins, json.decodeFromString<List<PinItem>>(json.encodeToString(pins)))

        val history = listOf(HistoryItem(text = "bl 极客湾", timestamp = 1_700_000_000_000L))
        assertEquals(history, json.decodeFromString<List<HistoryItem>>(json.encodeToString(history)))
    }

    @Test
    fun allAppIconsBuildValidVectorNodes() {
        val allIcons = listOf(
            AppIcons.AcUnit,
            AppIcons.Add,
            AppIcons.ArrowBack,
            AppIcons.ArrowDownward,
            AppIcons.ArrowUpward,
            AppIcons.AutoAwesome,
            AppIcons.Bolt,
            AppIcons.Calculate,
            AppIcons.Clear,
            AppIcons.Close,
            AppIcons.ContentCopy,
            AppIcons.ContentPaste,
            AppIcons.Delete,
            AppIcons.DeleteSweep,
            AppIcons.DocumentScanner,
            AppIcons.Edit,
            AppIcons.FileDownload,
            AppIcons.FileUpload,
            AppIcons.FlashOff,
            AppIcons.FlashOn,
            AppIcons.History,
            AppIcons.Info,
            AppIcons.Language,
            AppIcons.MoreVert,
            AppIcons.NorthWest,
            AppIcons.OpenInBrowser,
            AppIcons.OpenInNew,
            AppIcons.PhotoLibrary,
            AppIcons.PlayArrow,
            AppIcons.PushPin,
            AppIcons.QrCodeScanner,
            AppIcons.Refresh,
            AppIcons.Search,
            AppIcons.SelectAll,
            AppIcons.Settings,
            AppIcons.TextFields,
            AppIcons.Translate,
        )
        assertEquals(37, allIcons.size)
        for (icon in allIcons) {
            assertEquals(24.dp, icon.defaultWidth)
            assertEquals(24.dp, icon.defaultHeight)
            assertTrue("Expected vector nodes in ${icon.name}", icon.root.size > 0)
        }
        assertTrue(AppIcons.ArrowBack.autoMirror)
        assertTrue(AppIcons.OpenInNew.autoMirror)
        assertFalse(AppIcons.Search.autoMirror)
    }

    @Test
    fun mathEvaluatorHandlesChineseSymbolsAndRejectsHyphenWords() {
        val res1 = MathEvaluator.evaluateOrNull("（12+8）×3÷4")
        assertNotNull(res1)
        assertEquals("15", res1?.second)

        val res2 = MathEvaluator.evaluateOrNull("2^10 - 24")
        assertEquals("1000", res2?.second)

        assertNull(MathEvaluator.evaluateOrNull("super-search"))
        assertNull(MathEvaluator.evaluateOrNull("42"))
    }

    @Test
    fun pinyinHelperHandlesPolyphonicChinese() {
        val wechat = PinyinHelper.buildForms("微信")
        assertTrue(wechat.fullSet.contains("weixin"))
        assertTrue(wechat.initialsSet.contains("wx"))

        val music = PinyinHelper.buildForms("网易云音乐")
        assertTrue(music.initialsSet.contains("wyyyy"))

        val chongqing = PinyinHelper.buildForms("重庆")
        assertTrue(chongqing.initialsSet.contains("cq"))
    }

    @Test
    fun urlDetectionHandlesDomainsSchemesAndChineseDot() {
        assertEquals("https://github.com/example", LauncherHelper.detectUrlOrNull("github.com/example"))
        assertEquals("https://google.com", LauncherHelper.detectUrlOrNull("google。com"))
        assertEquals("bilibili://search?keyword=test", LauncherHelper.detectUrlOrNull("bilibili://search?keyword=test"))
        assertNull(LauncherHelper.detectUrlOrNull("bl 极客湾"))
    }

    @Test
    fun wordSegmenterKeepsUrlsAndSplitsCjk() {
        val tokens = WordSegmenter.segment("访问 https://example.com/a 查看版本14详情", fineGrained = false)
        assertTrue(tokens.contains("https://example.com/a"))
        assertTrue(tokens.contains("14"))
    }

    @Test
    fun perplexityAiPresetExistsInModernExtrasWithAiQuickTag() {
        val perplexity = PresetProviders.MODERN_EXTRAS.firstOrNull { it.name == "Perplexity AI" }
        assertNotNull("Expected Perplexity AI in MODERN_EXTRAS", perplexity)
        assertEquals("ai", perplexity?.tags)
        assertEquals("https://www.perplexity.ai/search?q=%s", perplexity?.url)
        // Confirm default .sp presets stay clean
        assertFalse(PresetProviders.MERGED_USER_DEFAULTS.any { it.name == "Perplexity AI" })
    }

    @Test
    fun widgetCustomProviderAccentAndEngineSwitchIntentContracts() {
        val bili = SearchProviderEntity(id = 7L, name = "哔哩哔哩", tags = "bl", url = "bilibili://search?keyword=%s")
        val taobao = SearchProviderEntity(id = 8L, name = "淘宝", tags = "tb", url = "taobao://s.m.taobao.com/h5?q=%s")
        val zhihu = SearchProviderEntity(id = 9L, name = "知乎", tags = "zh", url = "https://www.zhihu.com/search?q=%s")
        val biliColor = BaseSearchWidgetProvider.resolveWidgetProviderAccentArgb(bili, isDarkSurface = true)
        val taobaoColor = BaseSearchWidgetProvider.resolveWidgetProviderAccentArgb(taobao, isDarkSurface = true)
        val zhihuColor = BaseSearchWidgetProvider.resolveWidgetProviderAccentArgb(zhihu, isDarkSurface = true)
        assertTrue(biliColor != taobaoColor && taobaoColor != zhihuColor)

        assertEquals(
            WakeQueryResolution.Keep,
            WakeIntentPolicy.resolve(
                action = SearchActivity.ACTION_WIDGET_ENGINE_SWITCH,
                extractedQuery = null,
                behavior = ExternalWakeQueryBehavior.KEEP,
            )
        )

        // When both Hail & IceBox are installed and IceBox has an active work_mode != 0, AUTO selects IceBox first!
        assertEquals(
            listOf(FreezerMode.ICEBOX, FreezerMode.HAIL),
            LauncherHelper.chooseAutoFreezerOrder(
                iceboxUsable = true,
                hailUsable = true,
                iceboxWorkMode = 4,
                iceboxIsDeviceOwner = false,
                hailIsDeviceOwner = false,
                iceboxLaunchCount = 0,
                hailLaunchCount = 0,
            )
        )
        // When IceBox is installed but unconfigured (work_mode == 0) and Hail is Device Owner / used more, AUTO selects Hail first!
        assertEquals(
            listOf(FreezerMode.HAIL, FreezerMode.ICEBOX),
            LauncherHelper.chooseAutoFreezerOrder(
                iceboxUsable = true,
                hailUsable = true,
                iceboxWorkMode = 0,
                iceboxIsDeviceOwner = false,
                hailIsDeviceOwner = true,
                iceboxLaunchCount = 0,
                hailLaunchCount = 5,
            )
        )
    }

    @Test
    fun onlineSuggestDecodeHandlesUtf8AndGb18030Cleanly() {
        val sample = "[\"350f\",[\"350f是什么\",\"350f等于多少摄氏度\"]]"
        val utf8Bytes = sample.toByteArray(StandardCharsets.UTF_8)
        val gbkBytes = sample.toByteArray(Charset.forName("GB18030"))

        assertEquals(sample, OnlineSuggestClient.decodeResponseBytes(utf8Bytes, "application/json; charset=utf-8"))
        assertEquals(sample, OnlineSuggestClient.decodeResponseBytes(utf8Bytes, "text/javascript; charset=gbk"))
        assertEquals(sample, OnlineSuggestClient.decodeResponseBytes(gbkBytes, "text/javascript; charset=gbk"))
        assertEquals(sample, OnlineSuggestClient.decodeResponseBytes(gbkBytes, null))
    }
}
