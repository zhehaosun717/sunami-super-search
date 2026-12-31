package com.sunami.supersearch.data

import com.sunami.supersearch.model.SearchProviderEntity
import java.util.Locale

object PresetProviders {

    fun regionalRecommendedPack(locale: Locale = Locale.getDefault()): RegionalSeedPack {
        return RegionalPresets.resolveForLocale(locale)
    }

    /**
     * Built-in web search engines and common app DeepLink schemes (`bilibili://`, `taobao://`, `qsb://`).
     */
    val USER_BACKUP_2026: List<SearchProviderEntity> = listOf(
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
            id = 3L,
            name = "Bing",
            url = "https://cn.bing.com/search?q=%s",
            tags = "b bing",
            type = SearchProviderEntity.TYPE_BING,
        ),
        SearchProviderEntity(
            id = 4L,
            name = "金山词霸",
            url = "https://www.iciba.com/word?w=%s",
            tags = "ic jscb",
            type = SearchProviderEntity.TYPE_CUSTOM,
        ),
        SearchProviderEntity(
            id = 5L,
            name = "MIUI",
            url = "qsb://query?words=%s",
            tags = "MIUI",
            type = SearchProviderEntity.TYPE_CUSTOM,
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
    )

    /**
     * Built-in multilingual dictionary presets with shorthand and Unicode single-character tags (`co`, `ca`, `wb`, `ご`, `ㅈ`, `ㄱ`, `б`).
     */
    val USER_DICT_BACKUP_2022: List<SearchProviderEntity> = listOf(
        SearchProviderEntity(
            id = 101L,
            name = "Collins 英语",
            url = "https://www.collinsdictionary.com/search/?dictCode=english&q=%s",
            tags = "co",
            type = SearchProviderEntity.TYPE_CUSTOM,
        ),
        SearchProviderEntity(
            id = 102L,
            name = "Cambridge 英语",
            url = "https://dictionary.cambridge.org/dictionary/english-chinese-simplified/%s",
            tags = "ca",
            type = SearchProviderEntity.TYPE_CUSTOM,
        ),
        SearchProviderEntity(
            id = 103L,
            name = "Weblio 中日",
            url = "https://cjjc.weblio.jp/content_find/contains/0/%s",
            tags = "wb",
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
            id = 105L,
            name = "Naver 中韩",
            url = "https://zh.dict.naver.com/#/search?query=%s",
            tags = "ㅈ",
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
            name = "BKRS 中俄",
            url = "https://bkrs.info/slovo.php?ch=%s",
            tags = "б",
            type = SearchProviderEntity.TYPE_CUSTOM,
        ),
    )

    /**
     * Default search provider set combining core search engines, app deep links, and multilingual dictionaries.
     */
    val MERGED_USER_DEFAULTS: List<SearchProviderEntity> = USER_BACKUP_2026 + USER_DICT_BACKUP_2022

    /**
     * Optional modern web & deep-link templates for quick adding in Engine Editor / Preset Picker.
     */
    val MODERN_EXTRAS: List<SearchProviderEntity> = listOf(
        SearchProviderEntity(
            id = 201L,
            name = "小红书",
            url = "xhsdiscover://search/result?keyword=%s",
            tags = "xhs",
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
            id = 207L,
            name = "京东",
            url = "https://so.m.jd.com/ware/search.action?keyword=%s",
            tags = "jd",
            type = SearchProviderEntity.TYPE_CUSTOM,
        ),
        SearchProviderEntity(
            id = 208L,
            name = "豆瓣",
            url = "https://m.douban.com/search/?query=%s",
            tags = "db",
            type = SearchProviderEntity.TYPE_CUSTOM,
        ),
    )
}
