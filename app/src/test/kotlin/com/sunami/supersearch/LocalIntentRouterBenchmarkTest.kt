package com.sunami.supersearch

import com.sunami.supersearch.data.PresetProviders
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.model.AppUsageStat
import com.sunami.supersearch.model.InstalledAppEntry
import com.sunami.supersearch.model.IntentRouteDecision
import com.sunami.supersearch.model.QueryInputSource
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.router.HybridIntentRouter
import com.sunami.supersearch.router.LocalIntentRouter
import com.sunami.supersearch.router.SmartRouteSlotMetrics
import com.sunami.supersearch.router.SmartRouteUiState
import com.sunami.supersearch.util.PinyinHelper
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalIntentRouterBenchmarkTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Serializable
    data class GoldenProviderDto(
        val id: Long,
        val name: String,
        val url: String,
        val tags: String = "",
        val type: Int = SearchProviderEntity.TYPE_CUSTOM,
    )

    @Serializable
    data class GoldenAppDto(
        val packageName: String,
        val label: String,
        val isSystem: Boolean = false,
        val isEnabled: Boolean = true,
        val isSuspended: Boolean = false,
        val launchCount: Int = 0,
    )

    @Serializable
    data class GoldenBenchmarkCaseDto(
        val id: Int,
        val query: String,
        val source: String = "input",
        val category: String,
        val shouldRoute: Boolean,
        val expectedTargetId: String,
        val expectedCleanQuery: String? = null,
        val difficulty: String = "structured",
        val note: String = "",
    )

    @Serializable
    data class GoldenEvalDatasetDto(
        val schemaVersion: Int,
        val benchmarkName: String,
        val providers: List<GoldenProviderDto>,
        val apps: List<GoldenAppDto>,
        val items: List<GoldenBenchmarkCaseDto>,
    )

    private fun locateGoldenEvalFile(): File? {
        val customDir = System.getProperty("sss.benchmarks.dir")
        if (!customDir.isNullOrBlank()) {
            val candidate = File(customDir, "golden_router_eval_100.json")
            if (candidate.isFile) return candidate
        }
        var cursor: File? = File(System.getProperty("user.dir") ?: ".").canonicalFile
        repeat(5) {
            val candidate = File(cursor, "benchmarks/golden_router_eval_100.json")
            if (candidate.isFile) return candidate
            cursor = cursor?.parentFile
        }
        return null
    }

    private fun buildIndexedApps(appDtos: List<GoldenAppDto>): Pair<List<InstalledAppEntry>, Map<String, AppUsageStat>> {
        val entries = appDtos.map { dto ->
            val forms = PinyinHelper.buildForms(dto.label)
            InstalledAppEntry(
                packageName = dto.packageName,
                label = dto.label,
                labelLower = dto.label.lowercase(Locale.ROOT),
                pinyinFullSet = forms.fullSet,
                pinyinInitialsSet = forms.initialsSet,
                isSystem = dto.isSystem,
                isEnabled = dto.isEnabled,
                isSuspended = dto.isSuspended,
            )
        }
        val usage = appDtos
            .filter { it.launchCount > 0 }
            .associate { it.packageName to AppUsageStat(launchCount = it.launchCount, lastLaunchEpochMs = 1_750_000_000_000L) }
        return entries to usage
    }

    @Test
    fun goldenEval100LocalMicroRouterSubMillisecondBenchmark() {
        val evalFile = locateGoldenEvalFile()
        val isFullExternalSuite = evalFile != null
        val dataset = if (evalFile != null) {
            json.decodeFromString<GoldenEvalDatasetDto>(evalFile.readText(StandardCharsets.UTF_8))
        } else {
            buildStandaloneFallbackDataset()
        }

        val expectedTotal = if (isFullExternalSuite) 100 else 28
        val expectedPositives = if (isFullExternalSuite) 70 else 20
        val expectedNegatives = if (isFullExternalSuite) 30 else 8
        assertEquals(expectedTotal, dataset.items.size)
        assertEquals(expectedTotal, dataset.items.map { it.query }.distinct().size)
        val positives = dataset.items.filter { it.shouldRoute }
        val negatives = dataset.items.filter { !it.shouldRoute }
        assertEquals(expectedPositives, positives.size)
        assertEquals(expectedNegatives, negatives.size)

        val providers = dataset.providers.map {
            SearchProviderEntity(id = it.id, name = it.name, url = it.url, tags = it.tags, type = it.type)
        }
        val providerIds = providers.map { "prov:${it.id}" }.toSet()
        val (installedApps, usageStats) = buildIndexedApps(dataset.apps)
        val appIds = installedApps.map { "app:${it.packageName}" }.toSet()

        for (pos in positives) {
            val exp = pos.expectedTargetId
            val validTarget = exp in providerIds || exp in appIds || exp == "fact:conversion" || exp == "action:url"
            assertTrue("Unrecognized expectedTargetId=$exp on item #${pos.id}", validTarget)
        }

        // Warmup JVM JIT
        repeat(20) {
            for (item in dataset.items) {
                LocalIntentRouter.route(
                    LocalIntentRouter.RoutingContext(
                        rawQuery = item.query,
                        source = if (item.source == "clipboard") QueryInputSource.CLIPBOARD else QueryInputSource.INPUT,
                        providers = providers,
                        installedApps = installedApps,
                        appUsageStats = usageStats,
                        nowEpochMs = 1_750_000_360_000L,
                    )
                )
            }
        }

        val perCallMicros = ArrayList<Double>(5_000)
        val decisionsById = HashMap<Int, IntentRouteDecision?>()

        repeat(50) { pass ->
            for (item in dataset.items) {
                val ctx = LocalIntentRouter.RoutingContext(
                    rawQuery = item.query,
                    source = if (item.source == "clipboard") QueryInputSource.CLIPBOARD else QueryInputSource.INPUT,
                    providers = providers,
                    installedApps = installedApps,
                    appUsageStats = usageStats,
                    nowEpochMs = 1_750_000_360_000L,
                )
                val t0 = System.nanoTime()
                val decision = LocalIntentRouter.route(ctx)
                val elapsedUs = (System.nanoTime() - t0) / 1_000.0
                perCallMicros.add(elapsedUs)
                if (pass == 0) {
                    decisionsById[item.id] = decision
                }
            }
        }

        perCallMicros.sort()
        val meanUs = perCallMicros.average()
        val p50Us = perCallMicros[(perCallMicros.size * 0.50).toInt()]
        val p95Us = perCallMicros[(perCallMicros.size * 0.95).toInt()]
        val p99Us = perCallMicros[(perCallMicros.size * 0.99).toInt()]

        var tpExact = 0
        var wrongTarget = 0
        var fnAbstain = 0
        var fpHijack = 0
        var tnClean = 0

        for (item in dataset.items) {
            val pred = decisionsById[item.id]
            if (item.shouldRoute) {
                if (pred == null) {
                    fnAbstain++
                } else if (pred.targetId == item.expectedTargetId) {
                    tpExact++
                    if (item.expectedCleanQuery != null) {
                        assertEquals(
                            "Clean query extraction mismatch on item #${item.id}",
                            item.expectedCleanQuery,
                            pred.effectiveQuery,
                        )
                    }
                } else {
                    wrongTarget++
                }
            } else {
                if (pred == null) {
                    tnClean++
                } else {
                    fpHijack++
                }
            }
        }

        val fpr = fpHijack.toDouble() / negatives.size.toDouble()
        val precision = if (tpExact + fpHijack + wrongTarget > 0) {
            tpExact.toDouble() / (tpExact + fpHijack + wrongTarget).toDouble()
        } else {
            0.0
        }
        val recall = tpExact.toDouble() / positives.size.toDouble()
        val f1 = if (precision + recall > 0) 2.0 * precision * recall / (precision + recall) else 0.0

        println(
            String.format(
                Locale.US,
                "LOCAL_MICRO_ROUTER_BENCHMARK: TP=%d/%d WrongTarget=%d FN=%d FP=%d/%d TN=%d/%d | Precision=%.2f%% Recall=%.2f%% F1=%.2f%% FPR=%.2f%% | Latency mean=%.2f us p50=%.2f us p95=%.2f us p99=%.2f us",
                tpExact,
                expectedPositives,
                wrongTarget,
                fnAbstain,
                fpHijack,
                expectedNegatives,
                tnClean,
                expectedNegatives,
                precision * 100.0,
                recall * 100.0,
                f1 * 100.0,
                fpr * 100.0,
                meanUs,
                p50Us,
                p95Us,
                p99Us,
            )
        )

        assertTrue("Expected mean latency < 1000 us (< 1 ms), got $meanUs us", meanUs < 1_000.0)
        assertTrue("Expected p99 latency < 2000 us (< 2 ms), got $p99Us us", p99Us < 2_000.0)
        assertTrue("Expected False Positive Rate <= 2.0%, got ${fpr * 100}%", fpr <= 0.02)
        assertEquals("Expected 0 false positives on hard negatives", 0, fpHijack)
        assertEquals("Expected 0 wrong-target hijacks on positive queries", 0, wrongTarget)
        assertTrue("Expected Precision >= 98%, got ${precision * 100}%", precision >= 0.98)
        assertTrue("Expected Recall >= 88%, got ${recall * 100}%", recall >= 0.88)
    }

    @Test
    fun fastPathGuardsSettleTagsInlineSwitchUrlsMathAndDirectAppsInSubMillisecond() {
        val providers = PresetProviders.MERGED_USER_DEFAULTS + PresetProviders.MODERN_EXTRAS
        val apps = listOf(
            "微信" to "com.tencent.mm",
            "小红书" to "com.xingin.xhs",
            "冰箱 IceBox" to "com.catchingnow.icebox",
        ).map { (label, pkg) ->
            val f = PinyinHelper.buildForms(label)
            InstalledAppEntry(pkg, label, label.lowercase(), f.fullSet, f.initialsSet, false, true, false)
        }

        val prefs = AppPreferences(enableLocalSmartRoute = true)
        val router = HybridIntentRouter()
        val tagMatcher: (String) -> SearchProviderEntity? = { tag ->
            providers.firstOrNull { p ->
                p.tags.split(Regex("\\s+")).any { it.equals(tag, ignoreCase = true) }
            }
        }

        // Disabled switch must bypass immediately
        val disabledEval = router.evaluateFastLocal(
            LocalIntentRouter.RoutingContext(rawQuery = "BV1xx411c7mD", providers = providers, installedApps = apps),
            prefs = AppPreferences(enableLocalSmartRoute = false),
            matchQuickTag = tagMatcher,
        )
        assertEquals(
            HybridIntentRouter.BypassReason.ROUTING_DISABLED,
            (disabledEval as HybridIntentRouter.FastPathEvaluation.Bypassed).reason
        )

        val fastPathQueries = listOf(
            "bl 极客湾",
            "tb 索尼耳罩",
            "ai 量子计算",
            "ご 食べる",
            "ㅈ 안녕",
            "ㄱ 강남",
            "б привет",
            "co ephemeral",
            "极客湾-bl",
            "https://github.com/example/repo",
            "bilibili://video/12345",
            "（128+256）×0.85",
            "2^10 - 24",
            "微信",
            "wx",
            "weixin",
            "小红书",
            "xhs",
            "BV1xx411c7mD",
            "15800日元多少人民币",
        )

        // Warm up JIT across all fast-path branches before timing under parallel R8 CPU load
        repeat(30) {
            for (q in fastPathQueries) {
                val warmCtx = LocalIntentRouter.RoutingContext(rawQuery = q, providers = providers, installedApps = apps)
                router.evaluateFastLocal(warmCtx, prefs, tagMatcher)
            }
        }

        val samplesPerQuery = 20
        for (q in fastPathQueries) {
            val ctx = LocalIntentRouter.RoutingContext(
                rawQuery = q,
                providers = providers,
                installedApps = apps,
            )
            var lastEval: HybridIntentRouter.FastPathEvaluation? = null
            val t0 = System.nanoTime()
            repeat(samplesPerQuery) {
                lastEval = router.evaluateFastLocal(ctx, prefs, tagMatcher)
            }
            val avgElapsedMs = ((System.nanoTime() - t0) / 1_000_000.0) / samplesPerQuery
            assertTrue("Expected < 1.0 ms mean settle time for '$q', got $avgElapsedMs ms (eval=$lastEval)", avgElapsedMs < 1.0)
        }
    }

    @Test
    fun zeroLayoutShiftClsZeroAcrossAllSmartRouteStripTransitions() {
        val providers = PresetProviders.MERGED_USER_DEFAULTS
        val router = HybridIntentRouter()
        val prefs = AppPreferences(
            enableLocalSmartRoute = true,
            enableQuickTagSearch = true,
            enableCalculator = true,
            enableAppSearch = true,
        )
        val tagMatcher: (String) -> com.sunami.supersearch.model.SearchProviderEntity? = { tag ->
            val tLower = tag.lowercase()
            providers.firstOrNull { p ->
                p.tags.split(' ', ',').any { it.isNotBlank() && it.lowercase() == tLower }
            }
        }

        fun resolveUiState(rawQuery: String): SmartRouteUiState {
            val eval = router.evaluateFastLocal(
                ctx = LocalIntentRouter.RoutingContext(
                    rawQuery = rawQuery,
                    providers = providers,
                    installedApps = emptyList(),
                ),
                prefs = prefs,
                matchQuickTag = tagMatcher,
            )
            return when (eval) {
                is HybridIntentRouter.FastPathEvaluation.SettledLocally ->
                    SmartRouteUiState.ActiveRoute(eval.decision)
                is HybridIntentRouter.FastPathEvaluation.Bypassed ->
                    eval.decision?.let { SmartRouteUiState.ActiveRoute(it) } ?: SmartRouteUiState.Hidden
            }
        }

        // Tagged, inline-filtered, math, and plain non-vertical queries must stay Hidden (zero redundant engine pills)
        val hiddenQueries = listOf(
            "",
            "ご 木漏れ日",
            "bl 极客湾",
            "极客湾-bl",
            "(128+256)*16",
            "kotlin",
            "5 ft 11 in",
            "#FF6B4A",
        )
        for (q in hiddenQueries) {
            val uiState = resolveUiState(q)
            assertEquals("Expected Hidden smart-route strip for '$q'", SmartRouteUiState.Hidden, uiState)
            val snap = SmartRouteSlotMetrics.measureLayout(uiState)
            assertTrue("Expected hidden slot for '$q'", !snap.slotVisible)
            assertEquals(0, snap.slotHeightDp)
            assertEquals(56 + 8, snap.suggestionListTopOffsetDp)
            // Zero async layout shift while online suggestions stream in for a hidden-strip query
            assertEquals(
                0.0,
                SmartRouteSlotMetrics.computeCumulativeLayoutShift(listOf(uiState, uiState), viewportHeightDp = 840),
                0.0,
            )
        }

        // High-confidence untagged smart routes settle synchronously on frame 0 to ActiveRoute
        val bvState = resolveUiState("BV1xx411c7mD")
        val jpState = resolveUiState("東京タワー")
        assertTrue("Expected ActiveRoute for BV1xx411c7mD", bvState is SmartRouteUiState.ActiveRoute)
        assertTrue("Expected ActiveRoute for 東京タワー", jpState is SmartRouteUiState.ActiveRoute)

        val activeTransitions = listOf(bvState, jpState, bvState)
        val cls = SmartRouteSlotMetrics.computeCumulativeLayoutShift(activeTransitions, viewportHeightDp = 840)
        assertEquals(0.0, cls, 0.0)

        for (state in activeTransitions) {
            val snap = SmartRouteSlotMetrics.measureLayout(state)
            assertTrue(snap.slotVisible)
            assertEquals(HybridIntentRouter.SMART_ROUTE_SLOT_HEIGHT_DP, snap.slotHeightDp)
            assertEquals(56 + 6 + 40 + 6, snap.suggestionListTopOffsetDp)
        }
    }

    @Test
    fun baselineProfileDescriptorsAllMatchCompiledProjectClasses() {
        val profFile = sequenceOf(
            File("src/main/baseline-prof.txt"),
            File("app/src/main/baseline-prof.txt"),
        ).firstOrNull { it.isFile }
        assertNotNull("Expected baseline-prof.txt to exist", profFile)

        val descriptorLines = profFile!!.readLines(StandardCharsets.UTF_8)
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }

        assertTrue("Expected non-empty baseline profile descriptors", descriptorLines.isNotEmpty())
        val classLoader = javaClass.classLoader!!

        for (line in descriptorLines) {
            val rawDesc = when {
                line.startsWith("HSPL") || line.startsWith("SPL") || line.startsWith("PL") -> {
                    val lIdx = line.indexOf('L')
                    line.substring(lIdx, line.indexOf(';'))
                }
                line.startsWith("L") && line.endsWith(";") -> {
                    line.removeSuffix(";")
                }
                else -> error("Unexpected baseline-prof.txt rule syntax: $line")
            }
            val fqcn = rawDesc.removePrefix("L").replace('/', '.')
            val resolved = runCatching { Class.forName(fqcn, false, classLoader) }.getOrNull()
            assertNotNull("Stale descriptor in baseline-prof.txt does not match compiled class: $fqcn (rule: $line)", resolved)
        }
    }

    @Test
    fun standaloneFallbackDatasetPassesWithoutExternalBenchmarks() {
        val dataset = buildStandaloneFallbackDataset()
        assertEquals(28, dataset.items.size)
        val providers = dataset.providers.map {
            SearchProviderEntity(id = it.id, name = it.name, url = it.url, tags = it.tags, type = it.type)
        }
        val (installedApps, usageStats) = buildIndexedApps(dataset.apps)
        var tp = 0
        var fp = 0
        for (item in dataset.items) {
            val pred = LocalIntentRouter.route(
                LocalIntentRouter.RoutingContext(
                    rawQuery = item.query,
                    source = if (item.source == "clipboard") QueryInputSource.CLIPBOARD else QueryInputSource.INPUT,
                    providers = providers,
                    installedApps = installedApps,
                    appUsageStats = usageStats,
                    nowEpochMs = 1_750_000_360_000L,
                )
            )
            if (item.shouldRoute) {
                if (pred != null && pred.targetId == item.expectedTargetId) tp++
            } else if (pred != null) {
                fp++
            }
        }
        assertEquals(18, tp)
        assertEquals(0, fp)

        // Ensure AppPreferences JSON remains 100% pure local without any API keys or cloud fields
        val encodedPrefs = json.encodeToString(AppPreferences.serializer(), AppPreferences())
        assertTrue(encodedPrefs.contains("\"enableLocalSmartRoute\":true"))
        assertFalse(encodedPrefs.contains("apiKey", ignoreCase = true))
    }

    private fun buildStandaloneFallbackDataset(): GoldenEvalDatasetDto {
        val providers = PresetProviders.MERGED_USER_DEFAULTS.map {
            GoldenProviderDto(id = it.id, name = it.name, url = it.url, tags = it.tags, type = it.type)
        }
        val apps = listOf(
            GoldenAppDto("com.tencent.mm", "微信", launchCount = 120),
            GoldenAppDto("com.catchingnow.icebox", "冰箱 IceBox", launchCount = 40),
            GoldenAppDto("com.aistra.hail", "雹", launchCount = 10),
            GoldenAppDto("com.xingin.xhs", "小红书", launchCount = 5),
            GoldenAppDto("ctrip.android.view", "携程旅行", isEnabled = false, launchCount = 0),
            GoldenAppDto("com.microsoft.appmanager", "连接至 Windows", launchCount = 0),
        )
        val items = listOf(
            GoldenBenchmarkCaseDto(1, "索尼XM5耳罩价格", "input", "SHOPPING", true, "prov:8"),
            GoldenBenchmarkCaseDto(2, "绿联140W氮化镓充电头多少钱", "input", "SHOPPING", true, "prov:8"),
            GoldenBenchmarkCaseDto(3, "想添置一个放工位桌面的静音小风扇", "input", "SHOPPING", true, "prov:8", difficulty = "semantic_hard"),
            GoldenBenchmarkCaseDto(4, "极客湾骁龙8至尊版功耗", "input", "VIDEO_BILI", true, "prov:7"),
            GoldenBenchmarkCaseDto(5, "BV1xx411c7mD", "input", "VIDEO_BILI", true, "prov:7"),
            GoldenBenchmarkCaseDto(6, "独立游戏开发者两年全职做游戏心路历程长视频", "input", "VIDEO_BILI", true, "prov:7", difficulty = "semantic_hard"),
            GoldenBenchmarkCaseDto(7, "食べる 过去式", "input", "DICT_MULTILINGUAL", true, "prov:104", "食べる"),
            GoldenBenchmarkCaseDto(8, "강남 맛집", "input", "DICT_MULTILINGUAL", true, "prov:106", "강남 맛집"),
            GoldenBenchmarkCaseDto(9, "привет 意思", "input", "DICT_MULTILINGUAL", true, "prov:107", "привет"),
            GoldenBenchmarkCaseDto(10, "ephemeral synonym", "input", "DICT_MULTILINGUAL", true, "prov:101", "ephemeral"),
            GoldenBenchmarkCaseDto(
                11,
                "【淘宝】限时礼金 券后¥289 「索尼WH-1000XM5原装耳罩替换海绵垫」复制整段打开手淘 ￥8kLm92PqW￥",
                "clipboard",
                "MESSY_CLIPBOARD",
                true,
                "prov:8",
                "索尼WH-1000XM5原装耳罩替换海绵垫"
            ),
            GoldenBenchmarkCaseDto(
                12,
                "【顺丰速运】您的快件 SF1428573910284 已由深圳集散中心发出，请保持电话畅通",
                "clipboard",
                "MESSY_CLIPBOARD",
                true,
                "prov:1",
                "SF1428573910284"
            ),
            GoldenBenchmarkCaseDto(
                13,
                "参考这篇官方文档 https://developer.android.com/guide/topics/ui/accessibility/service 里的配置说明。",
                "clipboard",
                "MESSY_CLIPBOARD",
                true,
                "action:url",
                "https://developer.android.com/guide/topics/ui/accessibility/service"
            ),
            GoldenBenchmarkCaseDto(14, "冻结的冰盒应用", "input", "APP_ALIAS", true, "app:com.catchingnow.icebox"),
            GoldenBenchmarkCaseDto(15, "打开雹冻结管理", "input", "APP_ALIAS", true, "app:com.aistra.hail"),
            GoldenBenchmarkCaseDto(16, "解冻携程旅行", "input", "APP_ALIAS", true, "app:ctrip.android.view"),
            GoldenBenchmarkCaseDto(17, "15800日元多少人民币", "input", "CONVERSION_FACT", true, "fact:conversion"),
            GoldenBenchmarkCaseDto(18, "299美元折合多少人民币", "input", "CONVERSION_FACT", true, "fact:conversion"),
            GoldenBenchmarkCaseDto(19, "100英里等于多少公里", "input", "CONVERSION_FACT", true, "fact:conversion"),
            GoldenBenchmarkCaseDto(20, "72华氏度是多少摄氏度", "input", "CONVERSION_FACT", true, "fact:conversion"),
            GoldenBenchmarkCaseDto(21, "kotlin Flow stateIn vs shareIn 区别", "input", "NEGATIVE_WEB", false, "none"),
            GoldenBenchmarkCaseDto(22, "recyclerview notifydatasetchanged 闪烁原因", "input", "NEGATIVE_WEB", false, "none"),
            GoldenBenchmarkCaseDto(23, "adb shell dumpsys meminfo 参数含义", "input", "NEGATIVE_WEB", false, "none"),
            GoldenBenchmarkCaseDto(24, "docker compose network host 端口映射失效", "input", "NEGATIVE_WEB", false, "none"),
            GoldenBenchmarkCaseDto(25, "rust borrow checker 生命周期怎么理解", "input", "NEGATIVE_WEB", false, "none"),
            GoldenBenchmarkCaseDto(26, "索尼XM5连接Windows11断连怎么解决", "input", "NEGATIVE_WEB", false, "none"),
            GoldenBenchmarkCaseDto(27, "小红书商业化广告投放ROI怎么算", "input", "NEGATIVE_WEB", false, "none"),
            GoldenBenchmarkCaseDto(28, "微信聊天记录迁移到新手机失败怎么办", "input", "NEGATIVE_WEB", false, "none"),
        )
        return GoldenEvalDatasetDto(
            schemaVersion = 1,
            benchmarkName = "Sunami Super Search Standalone Router Fixture",
            providers = providers,
            apps = apps,
            items = items,
        )
    }
}
