package com.sunami.supersearch.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import com.sunami.supersearch.data.PresetProviders
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.ui.search.InlineSyntaxKind
import com.sunami.supersearch.ui.search.InlineSyntaxVisualTransformation
import com.sunami.supersearch.ui.search.InlineTagPillParser
import com.sunami.supersearch.ui.search.PullThresholdLogic
import com.sunami.supersearch.ui.search.PullThresholdStage
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineFactVisualizerTest {

    @Test
    fun emptyAndOrdinarySearchQueriesKeepIdleAndSearchClean() {
        assertNull(InlineFactVisualizer.detect(""))
        assertNull(InlineFactVisualizer.detect("   "))
        assertNull(InlineFactVisualizer.detect("kotlin coroutines flow"))
        assertNull(InlineFactVisualizer.detect("13800138000")) // 11-digit mobile number is not a timestamp
        assertNull(InlineFactVisualizer.detect("#12345")) // invalid 5-digit hex
        assertNull(InlineFactVisualizer.detect("rgb(300, 10, 20)")) // channel > 255
    }

    @Test
    fun parsesHexRgbAndHslColorsWithAccurateWcag21ContrastGrades() {
        // 3-digit shorthand #F53 -> #FF5533
        val shortHex = InlineFactVisualizer.detect("#f53") as? InlineFactVisualizer.InlineFactVisual.ColorFact
        assertNotNull(shortHex)
        assertEquals("#FF5533", shortHex!!.normalizedHex)
        assertEquals(255, shortHex.red)
        assertEquals(85, shortHex.green)
        assertEquals(51, shortHex.blue)
        assertEquals(255, shortHex.alpha)
        assertEquals("rgb(255, 85, 51)", shortHex.rgbCss)

        // Pure black #000000 -> 21:1 AAA against white, 1:1 LOW against black
        val black = InlineFactVisualizer.detect("#000000") as? InlineFactVisualizer.InlineFactVisual.ColorFact
        assertNotNull(black)
        assertEquals(21.0, black!!.contrastOnWhite, 0.02)
        assertEquals(InlineFactVisualizer.WcagGrade.AAA, black.gradeOnWhite)
        assertEquals(1.0, black.contrastOnBlack, 0.02)
        assertEquals(InlineFactVisualizer.WcagGrade.LOW, black.gradeOnBlack)
        assertEquals(0f, black.hslLightness, 0.001f)

        // Pure white rgb(255, 255, 255) -> 1:1 LOW against white, 21:1 AAA against black
        val white = InlineFactVisualizer.detect("rgb(255, 255, 255)") as? InlineFactVisualizer.InlineFactVisual.ColorFact
        assertNotNull(white)
        assertEquals("#FFFFFF", white!!.normalizedHex)
        assertEquals(InlineFactVisualizer.WcagGrade.LOW, white.gradeOnWhite)
        assertEquals(InlineFactVisualizer.WcagGrade.AAA, white.gradeOnBlack)
        assertEquals(1f, white.hslLightness, 0.001f)

        // Accessible blue #1A73E8 -> AA on white (~4.6:1) and AA on black (~4.56:1)
        val blue = InlineFactVisualizer.detect("#1A73E8") as? InlineFactVisualizer.InlineFactVisual.ColorFact
        assertNotNull(blue)
        assertTrue(blue!!.contrastOnWhite >= 4.5)
        assertEquals(InlineFactVisualizer.WcagGrade.AA, blue.gradeOnWhite)
        assertEquals("AA", blue.gradeOnWhite.badgeLabel)

        // Android 8-digit #AARRGGBB translucent color
        val argb = InlineFactVisualizer.detect("#80FF5733") as? InlineFactVisualizer.InlineFactVisual.ColorFact
        assertNotNull(argb)
        assertEquals(0x80, argb!!.alpha)
        assertEquals("#80FF5733", argb.normalizedHex)
        assertTrue(argb.rgbCss.startsWith("rgba(255, 87, 51,"))

        // CSS hsl(...)
        val hsl = InlineFactVisualizer.detect("hsl(120, 100%, 25%)") as? InlineFactVisualizer.InlineFactVisual.ColorFact
        assertNotNull(hsl)
        assertEquals(0, hsl!!.red)
        assertTrue(hsl.green in 127..128)
        assertEquals(0, hsl.blue)
        assertEquals(0.25f, hsl.hslLightness, 0.01f)
        assertEquals(InlineFactVisualizer.WcagGrade.AA, hsl.gradeOnWhite)
    }

    @Test
    fun parses10DigitAnd13DigitUnixTimestampsWithUtcLocalAnd24hProgress() {
        val zoneUtc8 = ZoneOffset.ofHours(8)
        // 2025-01-01T00:00:00Z = 1735689600s -> 2025-01-01 08:00:00 in UTC+08:00 (8/24 = 0.3333 day progress)
        val secFact = InlineFactVisualizer.detect(
            rawQuery = "1735689600",
            localZone = zoneUtc8,
            nowEpochMs = 1_735_689_600_000L + 3_600_000L,
        ) as? InlineFactVisualizer.InlineFactVisual.UnixTimestampFact
        assertNotNull(secFact)
        assertFalse(secFact!!.isMillisecondsInput)
        assertEquals(1_735_689_600L, secFact.epochSeconds)
        assertEquals(1_735_689_600_000L, secFact.epochMillis)
        assertEquals("2025-01-01 08:00:00", secFact.localFormatted)
        assertEquals("2025-01-01 00:00:00 UTC", secFact.utcFormatted)
        assertEquals("2025-01-01T00:00:00Z", secFact.iso8601Utc)
        assertEquals(8f / 24f, secFact.localDayProgress, 0.001f)
        assertEquals(0f, secFact.utcDayProgress, 0.001f)
        assertEquals("1 小时前", secFact.relativeLabel)

        // 13-digit milliseconds at local noon (1735704000000 = 2025-01-01T04:00:00Z = 12:00:00 UTC+8 -> 0.5 day progress)
        val msFact = InlineFactVisualizer.detect(
            rawQuery = "1735704000000",
            localZone = zoneUtc8,
            nowEpochMs = 1_735_704_000_000L,
        ) as? InlineFactVisualizer.InlineFactVisual.UnixTimestampFact
        assertNotNull(msFact)
        assertTrue(msFact!!.isMillisecondsInput)
        assertEquals("2025-01-01 12:00:00", msFact.localFormatted)
        assertEquals(0.5f, msFact.localDayProgress, 0.001f)
        assertEquals("刚刚", msFact.relativeLabel)
    }

    @Test
    fun analyzesExactLongIntegerHexAndBinaryBaseStripForCalculator() {
        val base1000 = InlineFactVisualizer.analyzeIntegerBases("1000")
        assertNotNull(base1000)
        assertEquals(1000L, base1000!!.exactLong)
        assertEquals("0x3E8", base1000.hexFormatted)
        assertEquals("0b1111101000", base1000.binFormatted)
        assertEquals("HEX 0x3E8 · BIN 0b1111101000", base1000.combinedStrip)

        val baseZero = InlineFactVisualizer.analyzeIntegerBases("0")
        assertNotNull(baseZero)
        assertEquals("0x0", baseZero!!.hexFormatted)
        assertEquals("0b0", baseZero.binFormatted)

        val baseNeg = InlineFactVisualizer.analyzeIntegerBases("-12")
        assertNotNull(baseNeg)
        assertEquals("-0xC", baseNeg!!.hexFormatted)
        assertEquals("-0b1100", baseNeg.binFormatted)

        val trailingZeroDecimal = InlineFactVisualizer.analyzeIntegerBases("255.000")
        assertNotNull(trailingZeroDecimal)
        assertEquals("0xFF", trailingZeroDecimal!!.hexFormatted)
        assertEquals("0b11111111", trailingZeroDecimal.binFormatted)

        // Fractional and out-of-Long values must suppress integer base strip
        assertNull(InlineFactVisualizer.analyzeIntegerBases("2.5"))
        assertNull(InlineFactVisualizer.analyzeIntegerBases("99999999999999999999999999"))
    }

    @Test
    fun computesDualTickConversionScalesAcrossLengthTemperatureStorageAndCurrency() {
        // Length metric vs imperial dual-unit ruler
        val milesToKm = InlineFactVisualizer.detect("100英里等于多少公里") as? InlineFactVisualizer.InlineFactVisual.ConversionFact
        assertNotNull(milesToKm)
        assertEquals(InlineFactVisualizer.ConversionDimension.LENGTH, milesToKm!!.dimension)
        assertEquals(InlineFactVisualizer.ScaleKind.DUAL_UNIT_RULER, milesToKm.scaleModel.kind)
        assertEquals(160.93, milesToKm.targetAmount, 0.05)
        assertTrue(milesToKm.scaleModel.topTicks.size >= 3)
        assertTrue(milesToKm.scaleModel.bottomTicks.size >= 3)
        assertTrue(milesToKm.scaleModel.markerFraction in 0.5f..0.95f)

        // Compound feet + inches shorthand (explicit target & bare implicit cm target)
        val ftIn = InlineFactVisualizer.detect("5 ft 11 in to cm") as? InlineFactVisualizer.InlineFactVisual.ConversionFact
        assertNotNull(ftIn)
        assertEquals(180.34, ftIn!!.targetAmount, 0.02)

        val bareFtIn = InlineFactVisualizer.detect("5 ft 11 in") as? InlineFactVisualizer.InlineFactVisual.ConversionFact
        assertNotNull(bareFtIn)
        assertEquals(180.34, bareFtIn!!.targetAmount, 0.02)

        val bareTempF = InlineFactVisualizer.detect("350 F") as? InlineFactVisualizer.InlineFactVisual.ConversionFact
        assertNotNull(bareTempF)
        assertEquals(176.67, bareTempF!!.targetAmount, 0.05)

        // Temperature anchors (freezing/body/boiling/baking) across C / F / K
        val tempF = InlineFactVisualizer.detect("72华氏度是多少摄氏度") as? InlineFactVisualizer.InlineFactVisual.ConversionFact
        assertNotNull(tempF)
        assertEquals(InlineFactVisualizer.ScaleKind.TEMPERATURE_ANCHORS, tempF!!.scaleModel.kind)
        assertEquals(22.2222, tempF.targetAmount, 0.01)
        assertTrue(tempF.scaleModel.topTicks.any { it.label.contains("冰点") })
        assertTrue(tempF.scaleModel.topTicks.any { it.label.contains("沸点") })

        val tempK = InlineFactVisualizer.detect("310.15 K to °C") as? InlineFactVisualizer.InlineFactVisual.ConversionFact
        assertNotNull(tempK)
        assertEquals(37.0, tempK!!.targetAmount, 0.01)

        // Storage GiB -> MB proportional bar
        val storage = InlineFactVisualizer.detect("16 GiB to MB") as? InlineFactVisualizer.InlineFactVisual.ConversionFact
        assertNotNull(storage)
        assertEquals(InlineFactVisualizer.ConversionDimension.DATA_STORAGE, storage!!.dimension)
        assertEquals(InlineFactVisualizer.ScaleKind.PROPORTIONAL_BAR, storage.scaleModel.kind)
        assertTrue(storage.primaryReadout.contains("16384 MiB"))

        // Offline reference currency
        val jpy = InlineFactVisualizer.detect("15800日元多少人民币") as? InlineFactVisualizer.InlineFactVisual.ConversionFact
        assertNotNull(jpy)
        assertTrue(jpy!!.isReferenceRate)
        assertEquals(758.4, jpy.targetAmount, 0.05)
    }

    @Test
    fun liveInlineTagPillSupportsUnicodeSingleCharTagsAndPreserves1To1CursorOffsets() {
        val allProviders = PresetProviders.MERGED_USER_DEFAULTS + PresetProviders.MODERN_EXTRAS
        val matchTag: (String) -> SearchProviderEntity? = { tag ->
            allProviders.firstOrNull { p ->
                p.tags.split(Regex("\\s+")).any { tok -> tok.equals(tag, ignoreCase = true) }
            }
        }
        val filterProv: (String) -> List<SearchProviderEntity> = { f ->
            if (f.isEmpty()) allProviders else allProviders.filter {
                it.name.contains(f, ignoreCase = true) || it.tags.contains(f, ignoreCase = true)
            }
        }

        // Unicode single-char tags right after space (`ご `, `ㅈ `, `б `) and with keyword (`bl 极客湾`, `ai 架构`)
        val jpTagOnly = InlineTagPillParser.detect("ご ", true, matchTag, filterProv)
        assertNotNull(jpTagOnly)
        assertEquals(InlineSyntaxKind.PREFIX_QUICK_TAG, jpTagOnly!!.kind)
        assertEquals(0, jpTagOnly.highlightStart)
        assertEquals(1, jpTagOnly.highlightEndExclusive)
        assertEquals("goo 日语", jpTagOnly.targetProvider?.name)

        val krTag = InlineTagPillParser.detect("ㅈ 안녕", true, matchTag, filterProv)
        assertNotNull(krTag)
        assertEquals("Naver 中韩", krTag!!.targetProvider?.name)
        assertEquals("안녕", krTag.effectiveCompletionQuery)

        val ruTag = InlineTagPillParser.detect("б привет", true, matchTag, filterProv)
        assertNotNull(ruTag)
        assertEquals("BKRS 中俄", ruTag!!.targetProvider?.name)

        val biliTag = InlineTagPillParser.detect("bl 极客湾评测", true, matchTag, filterProv)
        assertNotNull(biliTag)
        assertEquals(0, biliTag!!.highlightStart)
        assertEquals(2, biliTag.highlightEndExclusive)
        assertEquals("哔哩哔哩", biliTag.targetProvider?.name)

        // Verify strict 1:1 OffsetMapping.Identity so cursor and single-backspace never shift
        val vt = InlineSyntaxVisualTransformation(biliTag, Color(0xFFD43F72), overflowFallbackBg = false)
        val rawAnnotated = AnnotatedString("bl 极客湾评测")
        val transformed = vt.filter(rawAnnotated)
        assertEquals(rawAnnotated.text, transformed.text.text)
        for (offset in 0..rawAnnotated.length) {
            assertEquals(offset, transformed.offsetMapping.originalToTransformed(offset))
            assertEquals(offset, transformed.offsetMapping.transformedToOriginal(offset))
        }

        // Suffix engine switcher `{keyword}-{filter}`
        val suffixMatch = InlineTagPillParser.detect("骁龙8至尊版-bl", true, matchTag, filterProv)
        assertNotNull(suffixMatch)
        assertEquals(InlineSyntaxKind.SUFFIX_PROVIDER_FILTER, suffixMatch!!.kind)
        assertEquals(6, suffixMatch.highlightStart)
        assertEquals(9, suffixMatch.highlightEndExclusive)
        assertEquals("哔哩哔哩", suffixMatch.targetProvider?.name)

        // Arithmetic subtraction must NOT be hijacked as an inline suffix filter
        assertNull(InlineTagPillParser.detect("2^10 - 24", true, matchTag, filterProv))
    }

    @Test
    fun pullThresholdStagesAndCompletionSubstringHighlightingMatchSpec() {
        assertEquals(PullThresholdStage.IDLE, PullThresholdLogic.classifyStage(1.5f, 68f, 145f))
        assertEquals(PullThresholdStage.PULL_HINT, PullThresholdLogic.classifyStage(24f, 68f, 145f))
        assertEquals("下拉隐藏建议", PullThresholdLogic.stageLabel(PullThresholdStage.PULL_HINT, isPureModeActive = false))
        assertEquals(PullThresholdStage.TOGGLE_PURE_MODE, PullThresholdLogic.classifyStage(68f, 68f, 145f))
        assertEquals("松手切换纯净模式", PullThresholdLogic.stageLabel(PullThresholdStage.TOGGLE_PURE_MODE, isPureModeActive = false))
        assertEquals(PullThresholdStage.DISMISS_OVERLAY, PullThresholdLogic.classifyStage(145f, 68f, 145f))
        assertEquals("松手收起浮层", PullThresholdLogic.stageLabel(PullThresholdStage.DISMISS_OVERLAY, isPureModeActive = false))

        val segs = InlineFactVisualizer.computeCompletionHighlightSegments("kotlin coroutines", "kotlin")
        assertEquals(2, segs.size)
        assertEquals("kotlin", segs[0].text)
        assertFalse(segs[0].isNovelCompletion) // already typed -> onSurfaceVariant
        assertEquals(" coroutines", segs[1].text)
        assertTrue(segs[1].isNovelCompletion) // novel completion suffix -> onSurface + SemiBold
    }

    @Test
    fun functionPlotterEnforcesZeroFalseHijackAndSamplesSingularitiesCleanly() {
        // 1. Strict 0.0% false-hijack guardrail on words, apps, tags, models, and dimensions containing 'x'
        val nonMathWordsWithX = listOf(
            "linux",
            "box",
            "pixel",
            "matrix",
            "max",
            "xhs",
            "next",
            "x-ray",
            "x",
            "X",
            "(x)",
            "fx",
            "xbox",
            "excel",
            "latex",
            "regex",
            "spacex",
            "index",
            "x86",
            "x64",
            "0xFF",
            "0x10",
            "1920x1080",
            "3x4",
            "2 x",
            "x 100",
            "bl xhs",
            "极客湾-x",
            "https://x.com/explore",
            "sin(30)",
            "exp(1)",
        )
        for (query in nonMathWordsWithX) {
            val detected = InlineFactVisualizer.detect(query)
            assertFalse(
                "Expected zero false function-plot trigger on '$query', got $detected",
                detected is InlineFactVisualizer.InlineFactVisual.FunctionPlotFact,
            )
        }

        // MathEvaluator must return null whenever unbound variable 'x' is present, while keeping 3x4 = 12
        assertNull(MathEvaluator.evaluateOrNull("sin(x)"))
        assertNull(MathEvaluator.evaluateOrNull("2x + 1"))
        assertNull(MathEvaluator.evaluateOrNull("x^2 - 4"))
        assertNull(MathEvaluator.evaluateOrNull("1/x"))
        assertEquals("12", MathEvaluator.evaluateOrNull("3x4")?.second)

        // 2. Smooth periodic function: sin(x)
        val sinFact = InlineFactVisualizer.detect("sin(x)") as? InlineFactVisualizer.InlineFactVisual.FunctionPlotFact
        assertNotNull(sinFact)
        assertEquals("f(x) = sin(x)", sinFact!!.displayFormula)
        assertEquals(1, sinFact.segments.size)
        assertEquals(1.0, sinFact.evaluateAt(Math.PI / 2.0)!!, 1e-6)
        assertTrue(sinFact.featurePoints.any { it.kind == InlineFactVisualizer.PlotFeatureKind.ROOT && kotlin.math.abs(it.x) < 1e-3 })
        assertTrue(sinFact.featurePoints.any { it.kind == InlineFactVisualizer.PlotFeatureKind.ROOT && kotlin.math.abs(it.x - Math.PI) < 0.02 })
        assertTrue(sinFact.featurePoints.any { it.kind == InlineFactVisualizer.PlotFeatureKind.EXTREMUM && kotlin.math.abs(it.x - Math.PI / 2.0) < 0.02 && kotlin.math.abs(it.y - 1.0) < 0.01 })

        // 3. Implicit multiplication, prefixes, and ln(x) normalization
        val quadFact = InlineFactVisualizer.detect("f(x) = (x-2)(x+2)") as? InlineFactVisualizer.InlineFactVisual.FunctionPlotFact
        assertNotNull(quadFact)
        assertTrue(quadFact!!.featurePoints.any { it.kind == InlineFactVisualizer.PlotFeatureKind.ROOT && kotlin.math.abs(it.x + 2.0) < 0.01 })
        assertTrue(quadFact.featurePoints.any { it.kind == InlineFactVisualizer.PlotFeatureKind.ROOT && kotlin.math.abs(it.x - 2.0) < 0.01 })
        assertTrue(quadFact.featurePoints.any { it.kind == InlineFactVisualizer.PlotFeatureKind.EXTREMUM && kotlin.math.abs(it.x) < 0.01 && kotlin.math.abs(it.y + 4.0) < 0.01 })

        val linearFact = InlineFactVisualizer.detect("2x + 1") as? InlineFactVisualizer.InlineFactVisual.FunctionPlotFact
        assertNotNull(linearFact)
        assertTrue(linearFact!!.featurePoints.any { it.kind == InlineFactVisualizer.PlotFeatureKind.ROOT && kotlin.math.abs(it.x + 0.5) < 0.01 })

        val identityFact = InlineFactVisualizer.detect("y = x") as? InlineFactVisualizer.InlineFactVisual.FunctionPlotFact
        assertNotNull(identityFact)
        assertEquals(3.5, identityFact!!.evaluateAt(3.5)!!, 1e-6)

        val trigImplicit = InlineFactVisualizer.detect("3sin(x) + 2(x+1)") as? InlineFactVisualizer.InlineFactVisual.FunctionPlotFact
        assertNotNull(trigImplicit)
        assertEquals(2.0, trigImplicit!!.evaluateAt(0.0)!!, 1e-6)

        val lnFact = InlineFactVisualizer.detect("ln(x)") as? InlineFactVisualizer.InlineFactVisual.FunctionPlotFact
        assertNotNull(lnFact)
        assertNull(lnFact!!.evaluateAt(-1.0))
        assertEquals(1.0, lnFact.evaluateAt(Math.E)!!, 1e-5)
        assertTrue(lnFact.featurePoints.any { it.kind == InlineFactVisualizer.PlotFeatureKind.ROOT && kotlin.math.abs(it.x - 1.0) < 0.01 })

        // 4. Vertical asymptote splitting & smart y-clamping on 1/x and tan(x)
        val invFact = InlineFactVisualizer.detect("1/x") as? InlineFactVisualizer.InlineFactVisual.FunctionPlotFact
        assertNotNull(invFact)
        assertTrue(invFact!!.hasAsymptoteOrDiscontinuity)
        assertEquals(2, invFact.segments.size)
        // Verify zero false connecting segment crosses x = 0
        for (seg in invFact.segments) {
            val allNeg = seg.all { it.x < 0.0 }
            val allPos = seg.all { it.x > 0.0 }
            assertTrue("Expected segment of 1/x not to bridge across pole x=0", allNeg || allPos)
        }
        assertTrue("Expected smart clamped yMax for 1/x, got ${invFact.yMax}", invFact.yMax in 5.0..10.5)
        assertTrue("Expected smart clamped yMin for 1/x, got ${invFact.yMin}", invFact.yMin in -10.5..-5.0)
        assertTrue("Expected 1/x to have zero false roots", invFact.featurePoints.none { it.kind == InlineFactVisualizer.PlotFeatureKind.ROOT })

        val tanFact = InlineFactVisualizer.detect("tan(x)") as? InlineFactVisualizer.InlineFactVisual.FunctionPlotFact
        assertNotNull(tanFact)
        assertTrue(tanFact!!.hasAsymptoteOrDiscontinuity)
        assertTrue("Expected tan(x) on [-6, 6] to split across 4 vertical asymptotes into 5 branches, got ${tanFact.segments.size}", tanFact.segments.size >= 5)
        val halfPi = Math.PI / 2.0
        for (seg in tanFact.segments) {
            for (k in 0 until seg.lastIndex) {
                val a = seg[k].x
                val b = seg[k + 1].x
                assertFalse("tan(x) segment must not connect across +pi/2", a < halfPi && b > halfPi)
                assertFalse("tan(x) segment must not connect across -pi/2", a < -halfPi && b > -halfPi)
            }
        }
        assertTrue(tanFact.featurePoints.any { it.kind == InlineFactVisualizer.PlotFeatureKind.ROOT && kotlin.math.abs(it.x) < 1e-3 })
    }

    @Test
    fun parsesPureOfflineWorldTimeAndSpecificTimezoneConversions() {
        val zoneUtc8 = ZoneOffset.ofHours(8)
        // 2025-01-15T06:20:00Z -> 14:20 in UTC+8 (Beijing), 15:20 in UTC+9 (Tokyo), 01:20 in UTC-5 (New York)
        val refEpochMs = 1_736_922_000_000L

        val tokyo = InlineFactVisualizer.detect("东京时间", zoneUtc8, refEpochMs) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(tokyo)
        assertEquals("东京", tokyo!!.cityLabel)
        assertEquals("15:20", tokyo.targetClockHm)
        assertEquals("14:20", tokyo.localClockHm)
        assertEquals("+1h", tokyo.offsetBadge)
        assertEquals("今天", tokyo.relativeDayBadge)
        assertEquals(InlineFactVisualizer.WorldDayPhase.DAYLIGHT, tokyo.dayPhase)

        val london = InlineFactVisualizer.detect("伦敦几点", zoneUtc8, refEpochMs) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(london)
        assertEquals("伦敦", london!!.cityLabel)
        assertEquals("06:20", london.targetClockHm)
        assertEquals("-8h", london.offsetBadge)
        assertEquals(InlineFactVisualizer.WorldDayPhase.DAWN, london.dayPhase)

        // New York at 2025-01-15T02:00:00Z -> Local UTC+8 is 10:00 Jan 15, NY EST (UTC-5) is 21:00 Jan 14 (昨天, 深夜)
        val jan15MorningUtc8 = 1_736_906_400_000L
        val ny = InlineFactVisualizer.detect("ny time", zoneUtc8, jan15MorningUtc8) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(ny)
        assertEquals("纽约", ny!!.cityLabel)
        assertEquals("21:00", ny.targetClockHm)
        assertEquals("-13h", ny.offsetBadge)
        assertEquals("昨天", ny.relativeDayBadge)
        assertEquals(InlineFactVisualizer.WorldDayPhase.NIGHT, ny.dayPhase)

        // Same-zone check: 北京时间 on UTC+8 device -> "同为 UTC+8"
        val bj = InlineFactVisualizer.detect("北京时间", zoneUtc8, refEpochMs) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(bj)
        assertEquals("同为 UTC+8", bj!!.offsetBadge)
        assertEquals("今天", bj.relativeDayBadge)

        // Natural city coverage check
        val coveredQueries = listOf(
            "旧金山时间", "硅谷时间", "洛杉矶时间", "西雅图时间", "巴黎时间",
            "柏林时间", "莫斯科时间", "迪拜时间", "新加坡时间", "首尔时间",
            "悉尼时间", "香港时间", "台北时间", "UTC时间",
            "tokyo time", "london time", "sf time", "utc now",
        )
        for (q in coveredQueries) {
            assertTrue("Expected WorldTimeFact for '$q'", InlineFactVisualizer.detect(q, zoneUtc8, refEpochMs) is InlineFactVisualizer.InlineFactVisual.WorldTimeFact)
        }

        // Specific time conversions: "14:00 PST", "9:30 UTC", "东京 15:00", "纽约 09:00"
        val pstConv = InlineFactVisualizer.detect("14:00 PST", zoneUtc8, refEpochMs) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(pstConv)
        assertTrue(pstConv!!.isExplicitTimeConversion)
        assertEquals("14:00", pstConv.targetClockHm)
        assertEquals("06:00", pstConv.localClockHm) // 14:00 UTC-8 + 16h = 06:00 next day in UTC+8
        assertEquals("-16h", pstConv.offsetBadge)
        assertEquals("明天", pstConv.localRelativeDayBadge)

        val utcConv = InlineFactVisualizer.detect("9:30 UTC", zoneUtc8, refEpochMs) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(utcConv)
        assertEquals("09:30", utcConv!!.targetClockHm)
        assertEquals("17:30", utcConv.localClockHm)
        assertEquals(InlineFactVisualizer.WorldDayPhase.DUSK, utcConv.localDayPhase)

        val tokyoConv = InlineFactVisualizer.detect("东京 15:00", zoneUtc8, refEpochMs) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(tokyoConv)
        assertEquals("15:00", tokyoConv!!.targetClockHm)
        assertEquals("14:00", tokyoConv.localClockHm)

        val nyConv = InlineFactVisualizer.detect("纽约 09:00", zoneUtc8, refEpochMs) as? InlineFactVisualizer.InlineFactVisual.WorldTimeFact
        assertNotNull(nyConv)
        assertEquals("09:00", nyConv!!.targetClockHm)
        assertEquals("22:00", nyConv.localClockHm)

        // Ordinary place queries without time intent must NOT trigger WorldTimeFact
        assertNull(InlineFactVisualizer.detect("东京", zoneUtc8, refEpochMs))
        assertNull(InlineFactVisualizer.detect("东京攻略", zoneUtc8, refEpochMs))
        assertNull(InlineFactVisualizer.detect("16:9", zoneUtc8, refEpochMs))
    }

    @Test
    fun inlineFactDetectionRunsWellUnderPointFourMilliseconds() {
        val sampleQueries = listOf(
            "",
            "kotlin compose graphicsLayer",
            "matrix pixel linux box xhs",
            "#FF5733",
            "#801A73E8",
            "rgb(24, 160, 88)",
            "hsl(210, 85%, 52%)",
            "1735689600",
            "1735704000000",
            "100英里等于多少公里",
            "72华氏度是多少摄氏度",
            "16 GiB to MB",
            "15800日元多少人民币",
            "东京时间",
            "14:00 PST",
            "sin(x)",
            "1/x",
            "tan(x)",
            "f(x) = (x-2)(x+2)",
        )
        val zone = ZoneOffset.UTC
        val now = 1_735_689_600_000L

        // Warmup JIT
        repeat(40) {
            for (q in sampleQueries) {
                InlineFactVisualizer.detect(q, zone, now)
            }
        }

        val iterations = 200
        val t0 = System.nanoTime()
        repeat(iterations) {
            for (q in sampleQueries) {
                InlineFactVisualizer.detect(q, zone, now)
            }
        }
        val avgMs = ((System.nanoTime() - t0) / 1_000_000.0) / (iterations * sampleQueries.size)
        assertTrue("Expected mean InlineFactVisualizer latency < 0.4 ms, got $avgMs ms", avgMs < 0.4)
    }
}
