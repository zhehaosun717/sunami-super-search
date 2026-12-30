package com.sunami.supersearch

import com.sunami.supersearch.data.PresetProviders
import com.sunami.supersearch.util.VisualTargetRanker
import java.io.File
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenBoxFocusBenchmarkTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    data class EvalScreenCase(
        val id: String,
        val filename: String,
        val width: Int,
        val height: Int,
        val primaryText: String,
        val expectedPayload: String,
        val idealAction: String,
        val primaryNormalized: VisualTargetRanker.NormalizedBox,
        val boxes: List<VisualTargetRanker.InputOcrBox>,
    )

    private fun resolveEvalDirOrNull(): File? {
        val userDir = File(System.getProperty("user.dir") ?: ".")
        val candidates = listOf(
            File(userDir, "../../benchmarks/screen_box_eval"),
            File(userDir, "../benchmarks/screen_box_eval"),
            File(userDir, "benchmarks/screen_box_eval"),
        )
        return candidates.firstOrNull { File(it, "ground_truth.json").isFile }
    }

    private fun loadTwelveScreenSuite(): List<EvalScreenCase> {
        val evalDir = resolveEvalDirOrNull()
        if (evalDir != null) {
            val raw = File(evalDir, "ground_truth.json").readText(Charsets.UTF_8)
            val root = json.parseToJsonElement(raw).jsonObject
            val arr = root["cases"]!!.jsonArray
            return arr.map { elem ->
                val obj = elem.jsonObject
                val id = obj["id"]!!.jsonPrimitive.content
                val filename = obj["filename"]!!.jsonPrimitive.content
                val w = obj["width"]!!.jsonPrimitive.int
                val h = obj["height"]!!.jsonPrimitive.int
                val pt = obj["primary_target"]!!.jsonObject
                val normObj = pt["normalized_box"]!!.jsonObject
                val norm = VisualTargetRanker.NormalizedBox(
                    top = normObj["top"]!!.jsonPrimitive.double,
                    bottom = normObj["bottom"]!!.jsonPrimitive.double,
                    left = normObj["left"]!!.jsonPrimitive.double,
                    right = normObj["right"]!!.jsonPrimitive.double,
                )
                val ocrArr = obj["ocr_boxes"]!!.jsonArray
                val boxes = ocrArr.map { bEl ->
                    val bObj = bEl.jsonObject
                    VisualTargetRanker.InputOcrBox(
                        index = bObj["index"]!!.jsonPrimitive.int,
                        text = bObj["text"]!!.jsonPrimitive.content,
                        bounds = VisualTargetRanker.PixelBounds(
                            left = bObj["left"]!!.jsonPrimitive.int,
                            top = bObj["top"]!!.jsonPrimitive.int,
                            right = bObj["right"]!!.jsonPrimitive.int,
                            bottom = bObj["bottom"]!!.jsonPrimitive.int,
                        )
                    )
                }
                EvalScreenCase(
                    id = id,
                    filename = filename,
                    width = w,
                    height = h,
                    primaryText = pt["text"]!!.jsonPrimitive.content,
                    expectedPayload = pt["expected_payload"]!!.jsonPrimitive.content,
                    idealAction = pt["ideal_action"]!!.jsonPrimitive.content,
                    primaryNormalized = norm,
                    boxes = boxes,
                )
            }
        }
        return buildEmbeddedFallbackSuite()
    }

    @Test
    fun offlineVisualTargetRankerHitsAllTwelveClutteredScreensInSubMillisecond() {
        val suite = loadTwelveScreenSuite()
        assertEquals(12, suite.size)

        // Warmup JVM JIT (300 passes = 3,600 rankings)
        repeat(300) {
            for (c in suite) {
                VisualTargetRanker.rank(
                    boxes = c.boxes,
                    screenWidth = c.width,
                    screenHeight = c.height,
                    providers = PresetProviders.MERGED_USER_DEFAULTS,
                )
            }
        }

        var top1Hits = 0
        var top3Hits = 0
        var actionHits = 0
        var payloadHits = 0

        val perCaseTimingsUs = DoubleArray(suite.size)
        val iterations = 500
        for ((caseIdx, c) in suite.withIndex()) {
            assertTrue("Expected >= 30 cluttered boxes in ${c.id}, got ${c.boxes.size}", c.boxes.size >= 30)

            val t0 = System.nanoTime()
            var lastRes: VisualTargetRanker.RankResult? = null
            repeat(iterations) {
                lastRes = VisualTargetRanker.rank(
                    boxes = c.boxes,
                    screenWidth = c.width,
                    screenHeight = c.height,
                    providers = PresetProviders.MERGED_USER_DEFAULTS,
                )
            }
            val avgUs = ((System.nanoTime() - t0) / 1_000.0) / iterations
            perCaseTimingsUs[caseIdx] = avgUs

            val res = lastRes!!
            assertTrue("Expected at least 1 focus target for ${c.id}", res.targets.isNotEmpty())
            val top1 = res.targets.first()
            val hitTop1 = top1.rawText == c.primaryText
            val hitTop3 = res.targets.any { it.rawText == c.primaryText }
            val hitAction = top1.actionKind.wireChoiceKey == c.idealAction
            val hitPayload = top1.actionPayload == c.expectedPayload

            if (hitTop1) top1Hits++
            if (hitTop3) top3Hits++
            if (hitAction) actionHits++
            if (hitPayload) payloadHits++

            println(
                String.format(
                    Locale.US,
                    "[VisualTargetRanker] %-8s boxes=%2d->%2d avg_us=%6.2f top1_hit=%b action=%-8s chip=%-7s payload=%s",
                    c.id,
                    res.totalInputCount,
                    res.survivingCandidateCount,
                    avgUs,
                    hitTop1,
                    top1.actionKind.wireChoiceKey,
                    top1.actionChipLabel,
                    top1.actionPayload,
                )
            )

            assertTrue(
                "Case ${c.id} expected Top-1 '${c.primaryText}', got '${top1.rawText}' (all=${res.targets.map { it.rawText }})",
                hitTop1
            )
            assertEquals("Case ${c.id} action mismatch", c.idealAction, top1.actionKind.wireChoiceKey)
            assertEquals("Case ${c.id} payload mismatch", c.expectedPayload, top1.actionPayload)
            assertTrue(
                "Case ${c.id} ranker latency ${avgUs / 1000.0} ms exceeded 1.0 ms budget",
                avgUs < 1_000.0
            )
        }

        val sortedUs = perCaseTimingsUs.sorted()
        val medianMs = sortedUs[sortedUs.size / 2] / 1_000.0
        val maxMs = sortedUs.last() / 1_000.0
        val meanMs = sortedUs.average() / 1_000.0
        println(
            String.format(
                Locale.US,
                "[VisualTargetRanker Summary] Top1=%d/12 Top3=%d/12 Action=%d/12 Payload=%d/12 mean=%.4f ms median=%.4f ms max=%.4f ms",
                top1Hits,
                top3Hits,
                actionHits,
                payloadHits,
                meanMs,
                medianMs,
                maxMs,
            )
        )

        assertEquals(12, top1Hits)
        assertEquals(12, top3Hits)
        assertEquals(12, actionHits)
        assertEquals(12, payloadHits)
        assertTrue("Expected median latency < 1.0 ms, got $medianMs ms", medianMs < 1.0)
    }

    @Test
    fun statusBarGestureBarAndUiChromeAreStrictlyFiltered() {
        val noisy = listOf(
            VisualTargetRanker.InputOcrBox(0, "12:45", VisualTargetRanker.PixelBounds(48, 36, 120, 72)),
            VisualTargetRanker.InputOcrBox(1, "5G", VisualTargetRanker.PixelBounds(868, 38, 910, 70)),
            VisualTargetRanker.InputOcrBox(2, "100%", VisualTargetRanker.PixelBounds(930, 38, 1010, 70)),
            VisualTargetRanker.InputOcrBox(3, "返回", VisualTargetRanker.PixelBounds(44, 136, 100, 174)),
            VisualTargetRanker.InputOcrBox(4, "首页", VisualTargetRanker.PixelBounds(90, 2220, 150, 2260)),
            VisualTargetRanker.InputOcrBox(5, "我的", VisualTargetRanker.PixelBounds(920, 2220, 980, 2260)),
            VisualTargetRanker.InputOcrBox(6, "上滑返回桌面", VisualTargetRanker.PixelBounds(440, 2318, 640, 2348)),
            VisualTargetRanker.InputOcrBox(
                7,
                "凭取件码 8-3-2046 到菜鸟驿站领取",
                VisualTargetRanker.PixelBounds(88, 892, 760, 944)
            ),
        )
        val res = VisualTargetRanker.rank(noisy, screenWidth = 1080, screenHeight = 2400)
        assertEquals(1, res.survivingCandidateCount)
        assertEquals(1, res.targets.size)
        assertEquals("8-3-2046", res.targets[0].actionPayload)
        assertEquals("复制取件码", res.targets[0].actionChipLabel)
    }

    @Test
    fun qhdResolutionScalingAndProviderMappingWorkCleanly() {
        val qhdBoxes = listOf(
            VisualTargetRanker.InputOcrBox(
                index = 0,
                text = "名物 牛タン炭火焼き定食（期間限定）",
                bounds = VisualTargetRanker.PixelBounds(100, 1240, 1180, 1325),
            )
        )
        val res = VisualTargetRanker.rank(
            boxes = qhdBoxes,
            screenWidth = 1440,
            screenHeight = 3200,
            providers = PresetProviders.MERGED_USER_DEFAULTS,
        )
        assertEquals(1, res.targets.size)
        val target = res.targets.first()
        assertEquals("名物 牛タン炭火焼き定食（期間限定）", target.rawText)
        assertEquals(VisualTargetRanker.FocusActionKind.JP_DICT, target.actionKind)
        assertEquals("goo 日语", target.matchedProvider?.name)
        assertTrue(target.normalizedBox.isValid())
    }

    private fun buildEmbeddedFallbackSuite(): List<EvalScreenCase> {
        fun makeClutteredCase(
            id: String,
            targetText: String,
            payload: String,
            action: String,
            targetBounds: VisualTargetRanker.PixelBounds,
        ): EvalScreenCase {
            val list = ArrayList<VisualTargetRanker.InputOcrBox>(34)
            val statusItems = listOf("12:45", "NFC", "42.8 KB/s", "HD", "5G", "87%")
            statusItems.forEachIndexed { i, s ->
                list.add(VisualTargetRanker.InputOcrBox(list.size, s, VisualTargetRanker.PixelBounds(40 + i * 150, 38, 120 + i * 150, 68)))
            }
            val chromeItems = listOf(
                "返回" to 140, "详情" to 140, "分享" to 140, "更多" to 140,
                "广告" to 260, "精选赞助内容 · 点击了解活动规则" to 300, "立即抢购" to 275,
                "昨天 17:18" to 390, "已读" to 580, "查看全部 >" to 580,
                "今天 12:41" to 700, "点赞 1842" to 1320, "收藏 942" to 1320, "评论 126" to 1320,
                "展开全文" to 1320, "回复" to 1420, "2小时前" to 350, "评分 4.8" to 350,
                "关注" to 310, "1/6" to 690, "客服" to 2210, "首页" to 2220, "发现" to 2220,
                "消息" to 2220, "购物车" to 2220, "我的" to 2220, "上滑返回桌面" to 2330,
            )
            for ((txt, y) in chromeItems) {
                list.add(VisualTargetRanker.InputOcrBox(list.size, txt, VisualTargetRanker.PixelBounds(64, y, 240, y + 26)))
            }
            list.add(VisualTargetRanker.InputOcrBox(list.size, targetText, targetBounds))
            return EvalScreenCase(
                id = id,
                filename = "$id.png",
                width = 1080,
                height = 2400,
                primaryText = targetText,
                expectedPayload = payload,
                idealAction = action,
                primaryNormalized = targetBounds.toNormalized(1080, 2400),
                boxes = list,
            )
        }

        return listOf(
            makeClutteredCase("case_01", "凭取件码 8-3-2046 到菜鸟驿站领取", "8-3-2046", "copy", VisualTargetRanker.PixelBounds(88, 892, 760, 944)),
            makeClutteredCase("case_02", "索尼 WH-1000XM5 头戴式无线降噪耳机 券后 ¥1,999", "索尼 WH-1000XM5 头戴式无线降噪耳机", "taobao", VisualTargetRanker.PixelBounds(68, 956, 980, 1002)),
            makeClutteredCase("case_03", "名物 牛タン炭火焼き定食（期間限定）", "名物 牛タン炭火焼き定食（期間限定）", "jp_dict", VisualTargetRanker.PixelBounds(76, 938, 820, 990)),
            makeClutteredCase("case_04", "성수동 수제 바닐라 라떼 맛집", "성수동 수제 바닐라 라떼 맛집", "kr_dict", VisualTargetRanker.PixelBounds(76, 894, 700, 948)),
            makeClutteredCase("case_05", "Осторожно, двери закрываются!", "Осторожно, двери закрываются!", "ru_dict", VisualTargetRanker.PixelBounds(76, 874, 830, 926)),
            makeClutteredCase("case_06", "【极客湾】骁龙8至尊版深度评测：能效全面爆发 BV1xx411c7mD", "极客湾 骁龙8至尊版深度评测：能效全面爆发 BV1xx411c7mD", "bili", VisualTargetRanker.PixelBounds(64, 974, 990, 1012)),
            makeClutteredCase("case_07", "InvalidRegistrarException: HTTP 502 Bad Gateway", "InvalidRegistrarException: HTTP 502 Bad Gateway", "web", VisualTargetRanker.PixelBounds(108, 974, 960, 1012)),
            makeClutteredCase("case_08", "东方航空 MU5107 北京首都T2 → 上海虹桥T2", "MU5107", "web", VisualTargetRanker.PixelBounds(76, 846, 910, 896)),
            makeClutteredCase("case_09", "北京市海淀区中关村南大街5号院3号楼", "北京市海淀区中关村南大街5号院3号楼", "copy", VisualTargetRanker.PixelBounds(76, 782, 820, 832)),
            makeClutteredCase("case_10", "主节点地址 192.168.31.188:8080 (v1.14.2-rc1)", "192.168.31.188:8080", "copy", VisualTargetRanker.PixelBounds(76, 704, 930, 752)),
            makeClutteredCase("case_11", "ephemeral", "ephemeral", "en_dict", VisualTargetRanker.PixelBounds(385, 682, 695, 754)),
            makeClutteredCase("case_12", "【顺丰速运】快件 SF1628394051234 派送中，请电联 138-0013-8000", "SF1628394051234", "copy", VisualTargetRanker.PixelBounds(72, 976, 980, 1012)),
        )
    }
}
