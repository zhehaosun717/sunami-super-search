package com.sunami.supersearch

import android.content.Intent
import com.sunami.supersearch.data.AppIndexEngine
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.model.AppUsageStat
import com.sunami.supersearch.model.ExternalWakeQueryBehavior
import com.sunami.supersearch.model.InstalledAppEntry
import com.sunami.supersearch.model.PersistedAppIndex
import com.sunami.supersearch.ui.search.SearchActivity
import com.sunami.supersearch.ui.search.WakeIntentPolicy
import com.sunami.supersearch.ui.search.WakeQueryResolution
import com.sunami.supersearch.util.PinyinHelper
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LatencyOptimizationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    @Test
    fun persistentIncrementalAppIndexSkipsPinyin4jOnSecondColdBootAndHandlesDeltas() {
        val tempDir = Files.createTempDirectory("supersearch_index_test").toFile()
        try {
            val indexFile = tempDir.resolve(AppIndexEngine.APP_INDEX_FILE_NAME)
            val labels = mutableMapOf(
                "com.tencent.mm" to "微信",
                "com.netease.cloudmusic" to "网易云音乐",
                "tv.danmaku.bili" to "哔哩哔哩",
                "com.cqbank.mobile" to "重庆银行",
                "com.taobao.idlefish" to "闲鱼", // frozen non-system app
            )
            val baseSnapshots = listOf(
                AppIndexEngine.PackageSnapshot("com.tencent.mm", 1001L, isSystem = false, isEnabled = true, isSuspended = false, isLaunchable = true),
                AppIndexEngine.PackageSnapshot("com.netease.cloudmusic", 1002L, isSystem = false, isEnabled = true, isSuspended = false, isLaunchable = true),
                AppIndexEngine.PackageSnapshot("tv.danmaku.bili", 1003L, isSystem = false, isEnabled = true, isSuspended = false, isLaunchable = true),
                AppIndexEngine.PackageSnapshot("com.cqbank.mobile", 1004L, isSystem = false, isEnabled = true, isSuspended = false, isLaunchable = true),
                AppIndexEngine.PackageSnapshot("com.taobao.idlefish", 1005L, isSystem = false, isEnabled = false, isSuspended = false, isLaunchable = false),
                AppIndexEngine.PackageSnapshot("com.android.providers.telephony", 900L, isSystem = true, isEnabled = true, isSuspended = false, isLaunchable = false),
            )

            val labelCalls = AtomicInteger(0)
            val pinyinCalls = AtomicInteger(0)

            val (emptyCache, emptyLoadMs) = AppIndexEngine.loadPersistedIndex(indexFile, json)
            assertEquals(null, emptyCache)
            assertEquals(0.0, emptyLoadMs, 0.001)

            val firstReport = AppIndexEngine.syncDelta(
                snapshots = baseSnapshots,
                selfPackageName = "com.sunami.supersearch",
                currentLocaleTag = "zh-CN",
                cachedIndex = emptyCache,
                loadLabel = { pkg ->
                    labelCalls.incrementAndGet()
                    labels.getValue(pkg)
                },
                buildPinyin = { label ->
                    pinyinCalls.incrementAndGet()
                    PinyinHelper.buildForms(label)
                },
            )
            assertTrue(firstReport.changed)
            assertEquals(5, firstReport.totalPackagesIndexed)
            assertEquals(0, firstReport.cacheHits)
            assertEquals(5, firstReport.recomputedCount)
            assertEquals(5, labelCalls.get())
            assertEquals(5, pinyinCalls.get())

            AppIndexEngine.savePersistedIndexAtomically(
                indexFile = indexFile,
                index = PersistedAppIndex(localeTag = "zh-CN", entries = firstReport.entries),
                json = json,
            )
            assertTrue(indexFile.isFile)

            // Second cold start: load persisted index + delta check -> ZERO label or Pinyin4j calls!
            labelCalls.set(0)
            pinyinCalls.set(0)
            val (loadedCache, cacheLoadMs) = AppIndexEngine.loadPersistedIndex(indexFile, json)
            assertNotNull(loadedCache)
            assertTrue(cacheLoadMs >= 0.0)
            assertEquals(5, loadedCache!!.entries.size)

            val secondReport = AppIndexEngine.syncDelta(
                snapshots = baseSnapshots,
                selfPackageName = "com.sunami.supersearch",
                currentLocaleTag = "zh-CN",
                cachedIndex = loadedCache,
                loadLabel = { pkg ->
                    labelCalls.incrementAndGet()
                    labels.getValue(pkg)
                },
                buildPinyin = { label ->
                    pinyinCalls.incrementAndGet()
                    PinyinHelper.buildForms(label)
                },
            )
            assertFalse(secondReport.changed)
            assertEquals(5, secondReport.cacheHits)
            assertEquals(0, secondReport.recomputedCount)
            assertEquals(0, labelCalls.get())
            assertEquals(0, pinyinCalls.get())

            // Single package update + single new package -> only 2 Pinyin4j calls
            labels["com.aistra.hail"] = "雹"
            val deltaSnapshots = baseSnapshots.map {
                if (it.packageName == "tv.danmaku.bili") it.copy(lastUpdateTime = 2003L) else it
            } + AppIndexEngine.PackageSnapshot(
                packageName = "com.aistra.hail",
                lastUpdateTime = 3001L,
                isSystem = false,
                isEnabled = true,
                isSuspended = false,
                isLaunchable = true,
            )

            val thirdReport = AppIndexEngine.syncDelta(
                snapshots = deltaSnapshots,
                selfPackageName = "com.sunami.supersearch",
                currentLocaleTag = "zh-CN",
                cachedIndex = loadedCache,
                loadLabel = { pkg ->
                    labelCalls.incrementAndGet()
                    labels.getValue(pkg)
                },
                buildPinyin = { label ->
                    pinyinCalls.incrementAndGet()
                    PinyinHelper.buildForms(label)
                },
            )
            assertTrue(thirdReport.changed)
            assertEquals(6, thirdReport.totalPackagesIndexed)
            assertEquals(4, thirdReport.cacheHits)
            assertEquals(2, thirdReport.recomputedCount)
            assertEquals(2, labelCalls.get())
            assertEquals(2, pinyinCalls.get())

            val persistedAfterAdd = PersistedAppIndex(localeTag = "zh-CN", entries = thirdReport.entries)

            // Freezing an app (isSuspended toggled true) recomputes only that 1 package
            labelCalls.set(0)
            pinyinCalls.set(0)
            val suspendedSnapshots = deltaSnapshots.map {
                if (it.packageName == "com.netease.cloudmusic") it.copy(isSuspended = true) else it
            }
            val fourthReport = AppIndexEngine.syncDelta(
                snapshots = suspendedSnapshots,
                selfPackageName = "com.sunami.supersearch",
                currentLocaleTag = "zh-CN",
                cachedIndex = persistedAfterAdd,
                loadLabel = { pkg ->
                    labelCalls.incrementAndGet()
                    labels.getValue(pkg)
                },
                buildPinyin = { label ->
                    pinyinCalls.incrementAndGet()
                    PinyinHelper.buildForms(label)
                },
            )
            assertTrue(fourthReport.changed)
            assertEquals(5, fourthReport.cacheHits)
            assertEquals(1, fourthReport.recomputedCount)
            assertEquals(1, pinyinCalls.get())
            assertTrue(fourthReport.entries.first { it.packageName == "com.netease.cloudmusic" }.isFrozen)

            // System Locale change invalidates cache and rebuilds all entries
            labelCalls.set(0)
            pinyinCalls.set(0)
            val localeReport = AppIndexEngine.syncDelta(
                snapshots = suspendedSnapshots,
                selfPackageName = "com.sunami.supersearch",
                currentLocaleTag = "en-US",
                cachedIndex = PersistedAppIndex(localeTag = "zh-CN", entries = fourthReport.entries),
                loadLabel = { pkg ->
                    labelCalls.incrementAndGet()
                    labels.getValue(pkg)
                },
                buildPinyin = { label ->
                    pinyinCalls.incrementAndGet()
                    PinyinHelper.buildForms(label)
                },
            )
            assertTrue(localeReport.changed)
            assertTrue(localeReport.localeChanged)
            assertEquals(0, localeReport.cacheHits)
            assertEquals(6, localeReport.recomputedCount)
            assertEquals(6, pinyinCalls.get())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun polyphonicMatchingSupportsChongqingNeteaseMusicWechatAndFrozenApps() {
        fun entry(pkg: String, label: String, enabled: Boolean = true, suspended: Boolean = false): InstalledAppEntry {
            val forms = PinyinHelper.buildForms(label)
            return InstalledAppEntry(
                packageName = pkg,
                label = label,
                labelLower = label.lowercase(),
                pinyinFullSet = forms.fullSet,
                pinyinInitialsSet = forms.initialsSet,
                isSystem = false,
                isEnabled = enabled,
                isSuspended = suspended,
            )
        }

        val cqApp = entry("com.cq.citizen", "重庆市民通")
        val cqBank = entry("com.cq.bank", "重庆银行")
        val music = entry("com.netease.cloudmusic", "网易云音乐")
        val wechat = entry("com.tencent.mm", "微信")
        val frozenTaobao = entry("com.taobao.taobao", "淘宝", enabled = false)
        val suspendedHailTarget = entry("com.jingdong.app.mall", "京东", enabled = true, suspended = true)
        val corpus = listOf(cqApp, cqBank, music, wechat, frozenTaobao, suspendedHailTarget)

        val cqInitialRes = AppIndexEngine.searchApps(corpus, "cq", emptyMap())
        assertTrue(cqInitialRes.any { it.packageName == "com.cq.citizen" })
        assertTrue(cqInitialRes.any { it.packageName == "com.cq.bank" })

        val cqyhRes = AppIndexEngine.searchApps(corpus, "cqyh", emptyMap())
        assertEquals("com.cq.bank", cqyhRes.firstOrNull()?.packageName)

        val chongqingFullRes = AppIndexEngine.searchApps(corpus, "chongqing", emptyMap())
        assertTrue(chongqingFullRes.any { it.packageName == "com.cq.citizen" })

        assertEquals("com.netease.cloudmusic", AppIndexEngine.searchApps(corpus, "wyyyy", emptyMap()).firstOrNull()?.packageName)
        assertEquals("com.netease.cloudmusic", AppIndexEngine.searchApps(corpus, "wyyyl", emptyMap()).firstOrNull()?.packageName)
        assertEquals("com.netease.cloudmusic", AppIndexEngine.searchApps(corpus, "wangyiyunyinyue", emptyMap()).firstOrNull()?.packageName)

        assertEquals("com.tencent.mm", AppIndexEngine.searchApps(corpus, "wx", emptyMap()).firstOrNull()?.packageName)
        assertEquals("com.tencent.mm", AppIndexEngine.searchApps(corpus, "weixin", emptyMap()).firstOrNull()?.packageName)

        val tbRes = AppIndexEngine.searchApps(corpus, "tb", emptyMap())
        assertEquals("com.taobao.taobao", tbRes.firstOrNull()?.packageName)
        assertTrue(tbRes.first().isFrozen)

        val jdRes = AppIndexEngine.searchApps(corpus, "jd", emptyMap())
        assertEquals("com.jingdong.app.mall", jdRes.firstOrNull()?.packageName)
        assertTrue(jdRes.first().isFrozen)
    }

    @Test
    fun frecencyRankingPromotesFrequentlyAndRecentlyUsedAppsOnShortQueriesWithoutSubstringHijack() {
        fun entry(pkg: String, label: String, enabled: Boolean = true): InstalledAppEntry {
            val forms = PinyinHelper.buildForms(label)
            return InstalledAppEntry(
                packageName = pkg,
                label = label,
                labelLower = label.lowercase(),
                pinyinFullSet = forms.fullSet,
                pinyinInitialsSet = forms.initialsSet,
                isSystem = false,
                isEnabled = enabled,
                isSuspended = false,
            )
        }

        val apps = listOf(
            entry("cn.wps.moffice_eng", "WPS Office"),
            entry("com.wind.mobile", "万得"),
            entry("com.sina.weibo", "微博"),
            entry("com.android.fileexplorer", "文件管理"),
            entry("com.tencent.mm", "微信"),
            entry("com.netease.cloudmusic", "网易云音乐"),
            entry("com.aistra.hail", "雹"),
            entry("com.baidu.searchbox", "百度"),
            entry("tv.danmaku.bili", "哔哩哔哩"),
            entry("com.xingin.xhs", "小红书"),
            entry("com.taobao.idlefish", "闲鱼"),
        )

        val now = 1_800_000_000_000L
        val hourMs = 3_600_000L

        val coldOrderW = AppIndexEngine.searchApps(apps, "w", emptyMap(), now)
        assertEquals("cn.wps.moffice_eng", coldOrderW.first().packageName)

        val stats = mapOf(
            "com.tencent.mm" to AppUsageStat(launchCount = 420, lastLaunchEpochMs = now - 1 * hourMs),
            "com.netease.cloudmusic" to AppUsageStat(launchCount = 85, lastLaunchEpochMs = now - 6 * hourMs),
            "com.sina.weibo" to AppUsageStat(launchCount = 12, lastLaunchEpochMs = now - 96 * hourMs),
            "tv.danmaku.bili" to AppUsageStat(launchCount = 260, lastLaunchEpochMs = now - 2 * hourMs),
            "com.aistra.hail" to AppUsageStat(launchCount = 4, lastLaunchEpochMs = now - 72 * hourMs),
        )

        val warmOrderW = AppIndexEngine.searchApps(apps, "w", stats, now)
        assertEquals("com.tencent.mm", warmOrderW[0].packageName)
        assertEquals("com.netease.cloudmusic", warmOrderW[1].packageName)

        val warmOrderB = AppIndexEngine.searchApps(apps, "b", stats, now)
        assertEquals("tv.danmaku.bili", warmOrderB[0].packageName)

        val exactHail = AppIndexEngine.searchApps(apps, "雹", stats, now)
        assertEquals("com.aistra.hail", exactHail[0].packageName)

        val orderX = AppIndexEngine.searchApps(apps, "x", stats, now)
        assertTrue(orderX[0].packageName == "com.xingin.xhs" || orderX[0].packageName == "com.taobao.idlefish")
        assertTrue(orderX[1].packageName == "com.xingin.xhs" || orderX[1].packageName == "com.taobao.idlefish")

        val recencyTieStats = mapOf(
            "com.xingin.xhs" to AppUsageStat(launchCount = 15, lastLaunchEpochMs = now - 120 * hourMs),
            "com.taobao.idlefish" to AppUsageStat(launchCount = 15, lastLaunchEpochMs = now - 1 * hourMs),
        )
        val recencyOrderX = AppIndexEngine.searchApps(apps, "x", recencyTieStats, now)
        assertEquals("com.taobao.idlefish", recencyOrderX[0].packageName)
        assertEquals("com.xingin.xhs", recencyOrderX[1].packageName)
    }

    @Test
    fun warmWakeupQueryPolicyClearsStaleQueryByDefaultWhilePreservingExplicitPrefills() {
        val legacyDecoded = json.decodeFromString<AppPreferences>("""{"defaultProviderId":2}""")
        assertEquals(ExternalWakeQueryBehavior.CLEAR, legacyDecoded.onExternalWakeQueryBehavior)

        val externalActions = listOf(
            SearchActivity.ACTION_WIDGET_SEARCH,
            SearchActivity.ACTION_TILE_SEARCH,
            Intent.ACTION_MAIN,
            Intent.ACTION_ASSIST,
        )

        for (action in externalActions) {
            assertEquals(
                WakeQueryResolution.Clear,
                WakeIntentPolicy.resolve(action, extractedQuery = null, behavior = ExternalWakeQueryBehavior.CLEAR)
            )
        }

        for (action in externalActions) {
            assertEquals(
                WakeQueryResolution.SelectAll,
                WakeIntentPolicy.resolve(action, extractedQuery = null, behavior = ExternalWakeQueryBehavior.SELECT_ALL)
            )
        }

        for (action in externalActions) {
            assertEquals(
                WakeQueryResolution.Keep,
                WakeIntentPolicy.resolve(action, extractedQuery = null, behavior = ExternalWakeQueryBehavior.KEEP)
            )
        }

        val prefillActions = listOf(
            Intent.ACTION_WEB_SEARCH,
            Intent.ACTION_PROCESS_TEXT,
            Intent.ACTION_SEND,
            SearchActivity.ACTION_QUERY_PREFILL,
        )
        for (behavior in ExternalWakeQueryBehavior.entries) {
            for (action in prefillActions) {
                assertEquals(
                    WakeQueryResolution.Prefill("kotlin coroutines"),
                    WakeIntentPolicy.resolve(action, extractedQuery = "kotlin coroutines", behavior = behavior)
                )
            }
        }

        assertEquals(
            WakeQueryResolution.Keep,
            WakeIntentPolicy.resolve(
                action = SearchActivity.ACTION_WIDGET_SEARCH,
                extractedQuery = null,
                behavior = ExternalWakeQueryBehavior.CLEAR,
                isRecreatingConfigChange = true,
            )
        )
    }

    @Test
    fun syntheticLargeCorpusIncrementalIndexAndFrecencyTest() {
        val tempDir = Files.createTempDirectory("supersearch_large_corpus").toFile()
        try {
            val indexFile = tempDir.resolve(AppIndexEngine.APP_INDEX_FILE_NAME)
            val namedApps = listOf(
                Triple("com.tencent.mm", "微信", 177),
                Triple("com.whatsapp", "WhatsApp", 19),
                Triple("com.netease.mail", "网易邮箱大师", 1),
                Triple("com.catchingnow.icebox", "冰箱 IceBox", 59),
                Triple("tv.danmaku.bili", "哔哩哔哩", 50),
                Triple("com.aistra.hail", "雹", 0),
                Triple("com.ss.android.ugc.aweme", "抖音", 62),
                Triple("com.discord", "Discord", 27),
                Triple("com.duolingo", "多邻国", 14),
                Triple("com.dd.doordash", "DoorDash", 11),
            )
            val fillerApps = (1..130).map { i ->
                Triple("com.example.tool$i", "效率工具$i", 0)
            }
            val allCorpus = namedApps + fillerApps
            val labelByPkg = allCorpus.associate { it.first to it.second }
            val snapshots = allCorpus.mapIndexed { idx, (pkg, _, _) ->
                AppIndexEngine.PackageSnapshot(
                    packageName = pkg,
                    lastUpdateTime = 1_700_000_000_000L + idx,
                    isSystem = false,
                    isEnabled = true,
                    isSuspended = false,
                    isLaunchable = true,
                )
            }

            val pinyinCalls = AtomicInteger(0)
            val coldBuildReport = AppIndexEngine.syncDelta(
                snapshots = snapshots,
                selfPackageName = "com.sunami.supersearch",
                currentLocaleTag = "zh-CN",
                cachedIndex = null,
                loadLabel = { pkg -> labelByPkg.getValue(pkg) },
                buildPinyin = { label ->
                    pinyinCalls.incrementAndGet()
                    PinyinHelper.buildForms(label)
                },
            )
            AppIndexEngine.savePersistedIndexAtomically(
                indexFile = indexFile,
                index = PersistedAppIndex(localeTag = "zh-CN", entries = coldBuildReport.entries),
                json = json,
            )
            assertEquals(140, pinyinCalls.get())
            assertEquals(140, coldBuildReport.recomputedCount)

            pinyinCalls.set(0)
            val (persisted, _) = AppIndexEngine.loadPersistedIndex(indexFile, json)
            assertNotNull(persisted)
            val warmDeltaReport = AppIndexEngine.syncDelta(
                snapshots = snapshots,
                selfPackageName = "com.sunami.supersearch",
                currentLocaleTag = "zh-CN",
                cachedIndex = persisted,
                loadLabel = { pkg -> labelByPkg.getValue(pkg) },
                buildPinyin = { label ->
                    pinyinCalls.incrementAndGet()
                    PinyinHelper.buildForms(label)
                },
            )
            assertEquals(0, pinyinCalls.get())
            assertEquals(0, warmDeltaReport.recomputedCount)
            assertFalse(warmDeltaReport.changed)

            val usageStats = allCorpus
                .filter { it.third > 0 }
                .associate { it.first to AppUsageStat(launchCount = it.third, lastLaunchEpochMs = 0L) }

            val indexedApps = warmDeltaReport.entries
            assertEquals("com.tencent.mm", AppIndexEngine.searchApps(indexedApps, "w", usageStats).first().packageName)
            val topB = AppIndexEngine.searchApps(indexedApps, "b", usageStats)
            assertEquals("com.catchingnow.icebox", topB[0].packageName)
            assertEquals("tv.danmaku.bili", topB[1].packageName)
            assertEquals("com.ss.android.ugc.aweme", AppIndexEngine.searchApps(indexedApps, "d", usageStats).first().packageName)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
