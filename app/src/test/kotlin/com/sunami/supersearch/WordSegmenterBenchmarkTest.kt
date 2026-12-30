package com.sunami.supersearch

import com.sunami.supersearch.util.WordSegmenter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordSegmenterBenchmarkTest {

    data class SampleCase(
        val id: Int,
        val category: String,
        val input: String,
        val requiredTokens: List<String>,
        val forbiddenTokens: List<String> = emptyList(),
    )

    private val twentyRealisticSamples: List<SampleCase> = listOf(
        SampleCase(
            id = 1,
            category = "Even-offset CJK + Model",
            input = "查看骁龙8详情",
            requiredTokens = listOf("查看", "骁龙", "8", "详情"),
        ),
        SampleCase(
            id = 2,
            category = "Odd-offset CJK + Model",
            input = "请查看骁龙8详情",
            requiredTokens = listOf("请", "查看", "骁龙", "8", "详情"),
            forbiddenTokens = listOf("请查", "看骁"),
        ),
        SampleCase(
            id = 3,
            category = "Multi-char Proper Noun",
            input = "中华人民共和国中央人民政府门户网站",
            requiredTokens = listOf("中华人民共和国", "中央人民政府", "门户", "网站"),
            forbiddenTokens = listOf("国中", "央人", "民政府"),
        ),
        SampleCase(
            id = 4,
            category = "Bilibili Brand + Creator",
            input = "在哔哩哔哩看极客湾骁龙8Gen3深度评测",
            requiredTokens = listOf("哔哩哔哩", "极客湾", "骁龙", "Gen3", "深度评测"),
            forbiddenTokens = listOf("哔哩", "看极", "客湾"),
        ),
        SampleCase(
            id = 5,
            category = "Bilibili Title + BV ID",
            input = "【极客湾】iPhone 16 Pro深度评测：A18芯片功耗实测 BV1xx411c7mD",
            requiredTokens = listOf("极客湾", "iPhone", "16", "Pro", "A18", "BV1xx411c7mD"),
        ),
        SampleCase(
            id = 6,
            category = "WeChat URL Glued to CJK",
            input = "戳链接https://b23.tv/AbCdEfG看视频，详情见(https://example.com/path?id=42)。",
            requiredTokens = listOf("https://b23.tv/AbCdEfG", "视频", "https://example.com/path?id=42"),
            forbiddenTokens = listOf("https://b23.tv/AbCdEfG看视频，详情见(https://example.com/path?id=42)。"),
        ),
        SampleCase(
            id = 7,
            category = "App Deep-Link Schemes",
            input = "打开bilibili://search?keyword=kotlin或taobao://s.m.taobao.com/h5?q=phone直达应用",
            requiredTokens = listOf(
                "打开",
                "bilibili://search?keyword=kotlin",
                "taobao://s.m.taobao.com/h5?q=phone",
                "应用"
            ),
        ),
        SampleCase(
            id = 8,
            category = "WeChat Express + Mobile",
            input = "【顺丰速运】您的快件SF1628394051234派送中，请电联138-0013-8000",
            requiredTokens = listOf("顺丰速运", "快件", "SF1628394051234", "派送中", "138-0013-8000"),
        ),
        SampleCase(
            id = 9,
            category = "Cainiao 14-digit Waybill + Time",
            input = "【菜鸟驿站】圆通速递75829104837261已到站，请在19:30前凭取件码领取",
            requiredTokens = listOf("菜鸟驿站", "圆通速递", "75829104837261", "19:30", "取件码"),
        ),
        SampleCase(
            id = 10,
            category = "Shopping Product + Price + Specs",
            input = "【官方旗舰店】骁龙旗舰 Ultra 16GB+512GB 券后¥5,499.00包邮 支持90W快充",
            requiredTokens = listOf("官方旗舰店", "骁龙", "Ultra", "16GB", "512GB", "¥5,499.00", "90W", "快充"),
        ),
        SampleCase(
            id = 11,
            category = "JD Hyphenated Tech Specs",
            input = "京东自营Type-C数据线支持Wi-Fi连接与120Hz刷新率传输",
            requiredTokens = listOf("京东", "自营", "Type-C", "数据线", "Wi-Fi", "120Hz", "刷新率"),
        ),
        SampleCase(
            id = 12,
            category = "GitHub Bare Domain + SemVer + ABI",
            input = "访问github.com/sunami/super-search下载v1.12.4-beta版arm64-v8a安装包",
            requiredTokens = listOf("访问", "github.com/sunami/super-search", "下载", "v1.12.4-beta", "arm64-v8a"),
        ),
        SampleCase(
            id = 13,
            category = "LAN IPv4:Port + Email",
            input = "本地服务地址192.168.31.1:8080，反馈邮箱dev.team+ocr@sunami.io",
            requiredTokens = listOf("本地", "服务", "地址", "192.168.31.1:8080", "dev.team+ocr@sunami.io"),
        ),
        SampleCase(
            id = 14,
            category = "English Contraction + Metrics",
            input = "Don't worry，离线识别安装包仅22.9MB，准确率99.5%",
            requiredTokens = listOf("Don't", "worry", "离线识别", "22.9MB", "99.5%"),
        ),
        SampleCase(
            id = 15,
            category = "Japanese Kanji + Katakana + Hiragana",
            input = "東京タワーへ行きたいです",
            requiredTokens = listOf("東京", "タワー", "へ", "です"),
            forbiddenTokens = listOf("タワーへ行きたいです"),
        ),
        SampleCase(
            id = 16,
            category = "Japanese Particle Separation",
            input = "日本語の辞書で調べる",
            requiredTokens = listOf("の", "で"),
        ),
        SampleCase(
            id = 17,
            category = "Korean Hangul + English",
            input = "서울특별시 강남구 맛집 Top 10",
            requiredTokens = listOf("서울특별시", "강남구", "맛집", "Top", "10"),
        ),
        SampleCase(
            id = 18,
            category = "Multilingual 4-Script Line",
            input = "支持中文、日本語、한국어与English离线取词",
            requiredTokens = listOf("支持", "中文", "한국어", "English"),
        ),
        SampleCase(
            id = 19,
            category = "System Accessibility & Tile Flow",
            input = "开启无障碍服务后点击控制中心快捷磁贴即可触发屏幕搜索",
            requiredTokens = listOf("开启", "无障碍服务", "控制中心", "快捷磁贴", "屏幕搜索"),
        ),
        SampleCase(
            id = 20,
            category = "Order Date + 400 Hotline",
            input = "订单将于2026-12-29发货，客服热线400-820-8820",
            requiredTokens = listOf("订单", "2026-12-29", "400-820-8820"),
        ),
    )

    @Test
    fun twentySampleRealisticSuitePassesAllBoundariesAndEntities() {
        assertEquals(20, twentyRealisticSamples.size)
        for (sample in twentyRealisticSamples) {
            val upgradedTokens = WordSegmenter.segment(sample.input, fineGrained = false)
            for (req in sample.requiredTokens) {
                assertTrue(
                    "Sample #${sample.id} (${sample.input}) missing required token '$req' in $upgradedTokens",
                    upgradedTokens.contains(req)
                )
            }
            for (forb in sample.forbiddenTokens) {
                assertFalse(
                    "Sample #${sample.id} (${sample.input}) contained forbidden broken token '$forb' in $upgradedTokens",
                    upgradedTokens.contains(forb)
                )
            }
        }
    }

    @Test
    fun fineGrainedModePreservesAtomicEntitiesAndSplitsSingleHan() {
        val tokens = WordSegmenter.segment("访问https://b23.tv/xyz看极客湾", fineGrained = true)
        assertEquals(listOf("访", "问", "https://b23.tv/xyz", "看", "极", "客", "湾"), tokens)
    }

    @Test
    fun detectEntitiesExtractsAllStructuredCategories() {
        val text = "链接https://b23.tv/abc 深链bilibili://video/BV1xx411c7mD 单号SF1628394051234 手机138-0013-8000 邮箱hi@sunami.io 地址192.168.1.1:8080"
        val entities = WordSegmenter.detectEntities(text)
        val byKind = entities.associate { it.kind to it.text }
        assertEquals("https://b23.tv/abc", byKind[WordSegmenter.EntityKind.URL])
        assertEquals("bilibili://video/BV1xx411c7mD", byKind[WordSegmenter.EntityKind.DEEP_LINK])
        assertEquals("SF1628394051234", byKind[WordSegmenter.EntityKind.TRACKING_CODE])
        assertEquals("138-0013-8000", byKind[WordSegmenter.EntityKind.PHONE])
        assertEquals("hi@sunami.io", byKind[WordSegmenter.EntityKind.EMAIL])
        assertEquals("192.168.1.1:8080", byKind[WordSegmenter.EntityKind.VERSION_OR_IP])
    }
}
