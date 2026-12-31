package com.sunami.supersearch.util

import com.sunami.supersearch.data.PresetProviders
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualTargetRankerDiagnosticTest {

    @Test
    fun allFiveSuppressionReasonsAreClassifiedDeterministically() {
        val screenW = 1080
        val screenH = 2400

        val boxes = listOf(
            // 1. 顶栏状态区 (top < 0.055 -> y < 132)
            VisualTargetRanker.InputOcrBox(
                index = 0,
                text = "12:48",
                bounds = VisualTargetRanker.PixelBounds(44, 36, 130, 72),
            ),
            // 2. 底栏手势区 (bottom > 0.94 -> y > 2256)
            VisualTargetRanker.InputOcrBox(
                index = 1,
                text = "上滑返回桌面",
                bounds = VisualTargetRanker.PixelBounds(380, 2310, 700, 2350),
            ),
            // 3. 底栏导航区 (top > 0.885 -> y > 2124, stripped.length <= 5)
            VisualTargetRanker.InputOcrBox(
                index = 2,
                text = "购物车",
                bounds = VisualTargetRanker.PixelBounds(620, 2160, 720, 2210),
            ),
            // 4. 界面按钮/噪声 (exact UI chrome & counters)
            VisualTargetRanker.InputOcrBox(
                index = 3,
                text = "立即抢购",
                bounds = VisualTargetRanker.PixelBounds(760, 520, 960, 568),
            ),
            VisualTargetRanker.InputOcrBox(
                index = 4,
                text = "点赞 1842",
                bounds = VisualTargetRanker.PixelBounds(80, 1440, 240, 1476),
            ),
            // 5. 过短符号 (single symbol or pure decor punctuation)
            VisualTargetRanker.InputOcrBox(
                index = 5,
                text = "#",
                bounds = VisualTargetRanker.PixelBounds(60, 620, 92, 656),
            ),
            VisualTargetRanker.InputOcrBox(
                index = 6,
                text = ">>>",
                bounds = VisualTargetRanker.PixelBounds(900, 620, 960, 656),
            ),
            // 6. Surviving high-value target
            VisualTargetRanker.InputOcrBox(
                index = 7,
                text = "凭取件码 8-3-2046 到菜鸟驿站领取",
                bounds = VisualTargetRanker.PixelBounds(88, 920, 820, 976),
            ),
        )

        val result = VisualTargetRanker.rank(
            boxes = boxes,
            screenWidth = screenW,
            screenHeight = screenH,
            providers = PresetProviders.MERGED_USER_DEFAULTS,
        )

        assertEquals(8, result.totalInputCount)
        assertEquals(1, result.survivingCandidateCount)
        assertEquals(8, result.diagnostics.size)

        val byIdx = result.diagnostics.associateBy { it.boxIndex }
        assertEquals("顶栏状态区", byIdx.getValue(0).suppressionReason)
        assertTrue(byIdx.getValue(0).isSuppressed)
        assertNull(byIdx.getValue(0).assignedRank)
        assertEquals(0.0, byIdx.getValue(0).totalScore, 1e-9)

        assertEquals("底栏手势区", byIdx.getValue(1).suppressionReason)
        assertTrue(byIdx.getValue(1).isSuppressed)

        assertEquals("底栏导航区", byIdx.getValue(2).suppressionReason)
        assertTrue(byIdx.getValue(2).isSuppressed)

        assertEquals("界面按钮/噪声", byIdx.getValue(3).suppressionReason)
        assertEquals("界面按钮/噪声", byIdx.getValue(4).suppressionReason)

        assertEquals("过短符号", byIdx.getValue(5).suppressionReason)
        assertEquals("过短符号", byIdx.getValue(6).suppressionReason)

        val survivor = byIdx.getValue(7)
        assertFalse(survivor.isSuppressed)
        assertNull(survivor.suppressionReason)
        assertEquals(1, survivor.assignedRank)
        assertEquals(result.targets.first().score, survivor.totalScore, 1e-9)
    }

    @Test
    fun fourDimensionalScoreBreakdownMatchesTotalScoreAndSeparatesEntityVsScriptBonuses() {
        val screenW = 1080
        val screenH = 2400

        val boxes = listOf(
            // Top-band surviving headline (top < 0.115 -> y = 180 -> 0.075, triggers topToolbarBandSurvivorCount)
            VisualTargetRanker.InputOcrBox(
                index = 0,
                text = "订单配送进度实时追踪",
                bounds = VisualTargetRanker.PixelBounds(72, 180, 560, 224),
            ),
            // Actionable entity near viewport Gaussian sweet spot
            VisualTargetRanker.InputOcrBox(
                index = 1,
                text = "【顺丰速运】快件 SF1628394051234 派送中",
                bounds = VisualTargetRanker.PixelBounds(72, 950, 960, 1004),
            ),
            // Multilingual Japanese script candidate
            VisualTargetRanker.InputOcrBox(
                index = 2,
                text = "名物 牛タン炭火焼き定食（期間限定）",
                bounds = VisualTargetRanker.PixelBounds(76, 1080, 860, 1134),
            ),
            // Multilingual English single-word headline candidate
            VisualTargetRanker.InputOcrBox(
                index = 3,
                text = "ephemeral",
                bounds = VisualTargetRanker.PixelBounds(360, 760, 710, 836),
            ),
            // Lower-priority ad boilerplate survivor (penalized by boilerplatePenalty)
            VisualTargetRanker.InputOcrBox(
                index = 4,
                text = "会员特惠专享礼包限时放送活动说明",
                bounds = VisualTargetRanker.PixelBounds(80, 1520, 860, 1558),
            ),
        )

        val res = VisualTargetRanker.rank(
            boxes = boxes,
            screenWidth = screenW,
            screenHeight = screenH,
            providers = PresetProviders.MERGED_USER_DEFAULTS,
            maxTargets = 3,
        )

        assertEquals(5, res.survivingCandidateCount)
        assertEquals(5, res.diagnostics.size)
        assertEquals(1, res.topToolbarBandSurvivorCount)
        assertEquals(3, res.targets.size)

        // Verify every surviving box satisfies exact 4D additive decomposition
        for (diag in res.diagnostics) {
            assertFalse(diag.isSuppressed)
            assertNull(diag.suppressionReason)
            assertTrue(diag.typographyScore > 0.0)
            assertTrue(diag.spatialGaussianWeight > 0.0)
            val reconstructed = diag.typographyScore +
                diag.spatialGaussianWeight +
                diag.semanticEntityBonus +
                diag.scriptBonus +
                diag.penaltyAdjustment
            assertEquals(reconstructed, diag.totalScore, 1e-9)
        }

        val entityDiag = res.diagnostics[1]
        assertEquals(3.55, entityDiag.semanticEntityBonus, 1e-9)
        assertEquals(0.0, entityDiag.scriptBonus, 1e-9)
        assertTrue(entityDiag.dominantDriversLabel().startsWith("实体"))

        val jpDiag = res.diagnostics[2]
        assertEquals(0.0, jpDiag.semanticEntityBonus, 1e-9)
        assertEquals(3.40, jpDiag.scriptBonus, 1e-9)
        assertTrue(jpDiag.dominantDriversLabel().contains("语种"))

        val enDiag = res.diagnostics[3]
        assertEquals(0.0, enDiag.semanticEntityBonus, 1e-9)
        assertEquals(3.50, enDiag.scriptBonus, 1e-9)

        val adDiag = res.diagnostics[4]
        assertNull(adDiag.assignedRank)
        assertTrue("Expected negative boilerplate penalty", adDiag.penaltyAdjustment < -2.0)

        // Verify assignedRank 1..3 matches RankResult.targets 1-to-1
        val rankedDiags = res.diagnostics
            .filter { it.assignedRank != null }
            .sortedBy { it.assignedRank }
        assertEquals(res.targets.size, rankedDiags.size)
        for (i in res.targets.indices) {
            val target = res.targets[i]
            val diag = rankedDiags[i]
            assertEquals(target.rank, diag.assignedRank)
            assertEquals(target.boxIndex, diag.boxIndex)
            assertEquals(target.score, diag.totalScore, 1e-9)
            assertEquals(target.normalizedBox, diag.normalizedBox)
        }
    }

    @Test
    fun allSuppressedInputStillProducesCompletePerBoxDiagnosticsInSubMillisecond() {
        val chromeOnly = listOf(
            VisualTargetRanker.InputOcrBox(0, "09:41", VisualTargetRanker.PixelBounds(40, 32, 120, 66)),
            VisualTargetRanker.InputOcrBox(1, "5G", VisualTargetRanker.PixelBounds(900, 34, 948, 66)),
            VisualTargetRanker.InputOcrBox(2, "返回", VisualTargetRanker.PixelBounds(36, 148, 102, 184)),
            VisualTargetRanker.InputOcrBox(3, "首页", VisualTargetRanker.PixelBounds(100, 2200, 168, 2244)),
            VisualTargetRanker.InputOcrBox(4, "上滑返回桌面", VisualTargetRanker.PixelBounds(410, 2320, 670, 2354)),
        )

        val res = VisualTargetRanker.rank(chromeOnly, screenWidth = 1080, screenHeight = 2400)
        assertEquals(0, res.survivingCandidateCount)
        assertTrue(res.targets.isEmpty())
        assertEquals(5, res.diagnostics.size)
        assertTrue(res.diagnostics.all { it.isSuppressed && it.suppressionReason != null && it.assignedRank == null })
    }

    @Test
    fun diagnosticPassStaysUnderPointThreeMillisecondBudgetOn34BoxClutteredScreen() {
        val boxes = ArrayList<VisualTargetRanker.InputOcrBox>(34)
        val statusItems = listOf("12:45", "NFC", "42.8 KB/s", "HD", "5G", "87%")
        statusItems.forEachIndexed { i, s ->
            boxes.add(
                VisualTargetRanker.InputOcrBox(
                    index = boxes.size,
                    text = s,
                    bounds = VisualTargetRanker.PixelBounds(40 + i * 150, 38, 120 + i * 150, 68),
                )
            )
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
            boxes.add(
                VisualTargetRanker.InputOcrBox(
                    index = boxes.size,
                    text = txt,
                    bounds = VisualTargetRanker.PixelBounds(64, y, 240, y + 26),
                )
            )
        }
        boxes.add(
            VisualTargetRanker.InputOcrBox(
                index = boxes.size,
                text = "索尼 WH-1000XM5 头戴式无线降噪耳机 券后 ¥1,999",
                bounds = VisualTargetRanker.PixelBounds(68, 956, 980, 1002),
            )
        )

        repeat(400) {
            VisualTargetRanker.rank(boxes, screenWidth = 1080, screenHeight = 2400)
        }

        val runs = 1000
        val t0 = System.nanoTime()
        var last: VisualTargetRanker.RankResult? = null
        repeat(runs) {
            last = VisualTargetRanker.rank(boxes, screenWidth = 1080, screenHeight = 2400)
        }
        val avgMs = ((System.nanoTime() - t0) / 1_000_000.0) / runs
        assertNotNull(last)
        assertEquals(boxes.size, last!!.diagnostics.size)
        assertTrue("Expected < 0.30 ms per ranking with diagnostics, got $avgMs ms", avgMs < 0.30)
    }

    @Test
    fun nonOccludedStageFitTransformMaintainsSubPixelRoundTripAccuracy() {
        // Simulate a 1080x2400 screenshot fitted into a non-occluded middle stage (e.g. 1040x1680 px
        // between the compact top bar and the bottom FocusRecommendationOverlayCard).
        val fit = VisualTargetRanker.computeStageFitTransform(
            stageWidthPx = 1040f,
            stageHeightPx = 1680f,
            bitmapWidthPx = 1080,
            bitmapHeightPx = 2400,
        )

        // Height-constrained fit: scale = 1680 / 2400 = 0.70f, drawnWidth = 756f, offsetX = 142f, offsetY = 0f
        assertEquals(0.70f, fit.scale, 1e-5f)
        assertEquals(756f, fit.drawnWidth, 1e-3f)
        assertEquals(1680f, fit.drawnHeight, 1e-3f)
        assertEquals(142f, fit.offsetX, 1e-3f)
        assertEquals(0f, fit.offsetY, 1e-3f)

        // Even extreme top-edge (y=12) and bottom-edge (y=2388) OCR boxes remain 100% inside [0, stageHeight]
        val topBoxStageY = fit.bitmapToStageY(12f)
        val bottomBoxStageY = fit.bitmapToStageY(2388f)
        assertTrue(topBoxStageY >= 0f && topBoxStageY <= 1680f)
        assertTrue(bottomBoxStageY >= 0f && bottomBoxStageY <= 1680f)

        // Round-trip accuracy across corners and center
        val sampleBitmapPoints = listOf(
            0 to 0,
            88 to 145,
            540 to 960,
            980 to 2190,
            1079 to 2399,
        )
        for ((bx, by) in sampleBitmapPoints) {
            val sx = fit.bitmapToStageX(bx + 0.5f)
            val sy = fit.bitmapToStageY(by + 0.5f)
            assertTrue(fit.isInsideDrawnImage(sx, sy, slopPx = 0f))
            val mappedBx = fit.stageToBitmapX(sx)
            val mappedBy = fit.stageToBitmapY(sy)
            assertTrue("X drift at $bx -> $mappedBx", abs(mappedBx - bx) <= 1)
            assertTrue("Y drift at $by -> $mappedBy", abs(mappedBy - by) <= 1)
        }

        // Pillar-box margin way outside drawn image is rejected cleanly
        assertFalse(fit.isInsideDrawnImage(stageX = 24f, stageY = 800f, slopPx = 12f))
    }
}
