package com.sunami.supersearch.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SearchUrlTemplateExtractorTest {

    @Test
    fun extractsZhihuSearchUrlAndPreservesOtherParams() {
        val result = SearchUrlTemplateExtractor.extract(
            "https://www.zhihu.com/search?type=content&q=测试"
        )
        assertNotNull(result)
        assertEquals("https://www.zhihu.com/search?type=content&q=%s", result!!.templateUrl)
        assertEquals("测试", result.detectedKeyword)
        assertEquals("q", result.matchedParameterOrSegment)
        assertEquals(SearchUrlTemplateExtractor.MatchSource.QUERY_PARAM, result.matchSource)
        assertEquals("知乎", result.suggestedName)
    }

    @Test
    fun extractsYoutubeSearchQueryParam() {
        val result = SearchUrlTemplateExtractor.extract(
            "https://m.youtube.com/results?search_query=cat"
        )
        assertNotNull(result)
        assertEquals("https://m.youtube.com/results?search_query=%s", result!!.templateUrl)
        assertEquals("cat", result.detectedKeyword)
        assertEquals("search_query", result.matchedParameterOrSegment)
        assertEquals("YouTube", result.suggestedName)
    }

    @Test
    fun extractsXiaohongshuRawAndPercentEncodedKeyword() {
        val rawResult = SearchUrlTemplateExtractor.extract(
            "https://www.xiaohongshu.com/search_result?keyword=露营"
        )
        assertNotNull(rawResult)
        assertEquals("https://www.xiaohongshu.com/search_result?keyword=%s", rawResult!!.templateUrl)
        assertEquals("露营", rawResult.detectedKeyword)
        assertEquals("小红书", rawResult.suggestedName)

        val encodedResult = SearchUrlTemplateExtractor.extract(
            "https://www.xiaohongshu.com/search_result?keyword=%E9%9C%B2%E8%90%A5&source=web_search"
        )
        assertNotNull(encodedResult)
        assertEquals(
            "https://www.xiaohongshu.com/search_result?keyword=%s&source=web_search",
            encodedResult!!.templateUrl,
        )
        assertEquals("露营", encodedResult.detectedKeyword)
    }

    @Test
    fun extractsBaiduDesktopWdAndMobileWordParams() {
        val desktop = SearchUrlTemplateExtractor.extract(
            "https://www.baidu.com/s?ie=utf-8&wd=极客湾"
        )
        assertNotNull(desktop)
        assertEquals("https://www.baidu.com/s?ie=utf-8&wd=%s", desktop!!.templateUrl)
        assertEquals("极客湾", desktop.detectedKeyword)
        assertEquals("百度", desktop.suggestedName)

        val mobile = SearchUrlTemplateExtractor.extract(
            "https://m.baidu.com/s?word=%E5%AE%89%E5%8D%93&ts=12345"
        )
        assertNotNull(mobile)
        assertEquals("https://m.baidu.com/s?word=%s&ts=12345", mobile!!.templateUrl)
        assertEquals("安卓", mobile.detectedKeyword)
        assertEquals("百度", mobile.suggestedName)
    }

    @Test
    fun extractsGoogleSearchParamPrioritizingQOverShortTrackingKeys() {
        val result = SearchUrlTemplateExtractor.extract(
            "https://www.google.com/search?q=kotlin+compose&s=web&oq=kotlin"
        )
        assertNotNull(result)
        assertEquals("https://www.google.com/search?q=%s&s=web&oq=kotlin", result!!.templateUrl)
        assertEquals("kotlin compose", result.detectedKeyword)
        assertEquals("q", result.matchedParameterOrSegment)
        assertEquals("Google", result.suggestedName)
    }

    @Test
    fun extractsTrailingPathSegmentsAndSpaFragmentQueries() {
        val cambridge = SearchUrlTemplateExtractor.extract(
            "https://dictionary.cambridge.org/dictionary/english-chinese-simplified/serendipity"
        )
        assertNotNull(cambridge)
        assertEquals(
            "https://dictionary.cambridge.org/dictionary/english-chinese-simplified/%s",
            cambridge!!.templateUrl,
        )
        assertEquals("serendipity", cambridge.detectedKeyword)
        assertEquals("Cambridge", cambridge.suggestedName)

        val goo = SearchUrlTemplateExtractor.extract(
            "https://dictionary.goo.ne.jp/srch/all/木漏れ日/m0u/"
        )
        assertNotNull(goo)
        assertEquals("https://dictionary.goo.ne.jp/srch/all/%s/m0u/", goo!!.templateUrl)
        assertEquals("木漏れ日", goo.detectedKeyword)
        assertEquals("goo 词典", goo.suggestedName)

        val naverHash = SearchUrlTemplateExtractor.extract(
            "https://zh.dict.naver.com/#/search?query=안녕"
        )
        assertNotNull(naverHash)
        assertEquals("https://zh.dict.naver.com/#/search?query=%s", naverHash!!.templateUrl)
        assertEquals("안녕", naverHash.detectedKeyword)
        assertEquals("Naver", naverHash.suggestedName)
    }

    @Test
    fun extractsCustomDeepLinkAndIgnoresAlreadyTemplatedUrls() {
        val bili = SearchUrlTemplateExtractor.extract("bilibili://search?keyword=极客湾")
        assertNotNull(bili)
        assertEquals("bilibili://search?keyword=%s", bili!!.templateUrl)
        assertEquals("极客湾", bili.detectedKeyword)
        assertEquals("哔哩哔哩", bili.suggestedName)

        assertNull(SearchUrlTemplateExtractor.extract("https://www.google.com/search?q=%s"))
        assertNull(SearchUrlTemplateExtractor.extract("bilibili://search?keyword=%s"))
        assertNull(SearchUrlTemplateExtractor.extract("https://www.zhihu.com/search"))
        assertNull(SearchUrlTemplateExtractor.extract(""))
    }

    @Test
    fun formatsReadableLivePreviewAndHandlesMalformedPercentSafely() {
        assertEquals(
            "zhihu.com/...q=猫咪",
            SearchUrlTemplateExtractor.formatReadablePreviewTarget(
                "https://www.zhihu.com/search?type=content&q=%s",
                sampleWord = "猫咪",
            ),
        )
        assertEquals(
            "google.com/search?q=猫咪",
            SearchUrlTemplateExtractor.formatReadablePreviewTarget(
                "https://www.google.com/search?q=%s",
                sampleWord = "猫咪",
            ),
        )
        assertEquals(
            "bilibili://search?keyword=猫咪",
            SearchUrlTemplateExtractor.formatReadablePreviewTarget(
                "bilibili://search?keyword=%s",
                sampleWord = "猫咪",
            ),
        )

        val malformed = SearchUrlTemplateExtractor.extract("https://example.com/search?q=100%")
        assertNotNull(malformed)
        assertEquals("100%", malformed!!.detectedKeyword)
        assertEquals("Example", malformed.suggestedName)
    }

    @Test
    fun supportsAllCommonSearchParameterNamesAndWikiPathPlusSigns() {
        val paramCases = listOf(
            "https://www.iciba.com/word?w=apple" to ("https://www.iciba.com/word?w=%s" to "apple"),
            "https://blog.example.org/?s=android" to ("https://blog.example.org/?s=%s" to "android"),
            "https://shop.example.com/find?keywords=耳机" to ("https://shop.example.com/find?keywords=%s" to "耳机"),
            "https://site.example.com/lookup?k=switch" to ("https://site.example.com/lookup?k=%s" to "switch"),
            "https://site.example.com/translate?text=hello" to ("https://site.example.com/translate?text=%s" to "hello"),
            "https://site.example.com/dict?term=pixel" to ("https://site.example.com/dict?term=%s" to "pixel"),
        )
        for ((input, expected) in paramCases) {
            val res = SearchUrlTemplateExtractor.extract(input)
            assertNotNull("Expected match for $input", res)
            assertEquals(expected.first, res!!.templateUrl)
            assertEquals(expected.second, res.detectedKeyword)
        }

        val wikiCpp = SearchUrlTemplateExtractor.extract("https://zh.wikipedia.org/wiki/C++")
        assertNotNull(wikiCpp)
        assertEquals("https://zh.wikipedia.org/wiki/%s", wikiCpp!!.templateUrl)
        assertEquals("C++", wikiCpp.detectedKeyword)
        assertEquals("维基百科", wikiCpp.suggestedName)
    }
}
