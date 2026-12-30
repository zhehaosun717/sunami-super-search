package com.sunami.supersearch

import android.content.ComponentCallbacks2
import com.sunami.supersearch.data.MemoryTrimAction
import com.sunami.supersearch.data.MemoryTrimPolicy
import com.sunami.supersearch.model.ExternalWakeQueryBehavior
import com.sunami.supersearch.model.PinItem
import com.sunami.supersearch.model.PinKind
import com.sunami.supersearch.ui.search.WakeIntentPolicy
import com.sunami.supersearch.ui.search.WakeQueryResolution
import com.sunami.supersearch.util.ColdPathAuditState
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstantOverlayResidencyTest {

    @Test
    fun memoryTrimPolicyEvictsTransientIconsOnUiHiddenAndAllIconsOnBackground() {
        val pins = listOf(
            PinItem(id = 1L, kind = PinKind.APP, value = "com.tencent.mm", label = "微信"),
            PinItem(id = 2L, kind = PinKind.APP, value = "tv.danmaku.bili", label = "哔哩哔哩"),
            PinItem(id = 3L, kind = PinKind.TEXT, value = "bl 极客湾"),
        )
        val cachedPackages = setOf(
            "com.tencent.mm",
            "tv.danmaku.bili",
            "com.taobao.taobao",
            "com.jingdong.app.mall",
            "com.xingin.xhs",
        )

        assertEquals(
            MemoryTrimAction.KeepAll,
            MemoryTrimPolicy.classify(level = 5, pins = pins)
        )

        val uiHiddenAction = MemoryTrimPolicy.classify(
            level = ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN,
            pins = pins
        )
        assertTrue(uiHiddenAction is MemoryTrimAction.RetainPinnedOnly)
        val retainAction = uiHiddenAction as MemoryTrimAction.RetainPinnedOnly
        assertEquals(setOf("com.tencent.mm", "tv.danmaku.bili"), retainAction.pinnedPackages)
        assertEquals(12, retainAction.maxRetainedIcons)
        val surviving = cachedPackages.filter { it in retainAction.pinnedPackages }.toSet()
        assertEquals(setOf("com.tencent.mm", "tv.danmaku.bili"), surviving)

        assertEquals(
            MemoryTrimAction.EvictAll,
            MemoryTrimPolicy.classify(level = ComponentCallbacks2.TRIM_MEMORY_BACKGROUND, pins = pins)
        )
        assertEquals(
            MemoryTrimAction.EvictAll,
            MemoryTrimPolicy.classify(level = 80, pins = pins)
        )
    }

    @Test
    fun overlayHiddenPreClearRespectsExternalWakeQueryBehavior() {
        assertTrue(MemoryTrimPolicy.shouldPreClearQueryOnDismiss(ExternalWakeQueryBehavior.CLEAR))
        assertFalse(MemoryTrimPolicy.shouldPreClearQueryOnDismiss(ExternalWakeQueryBehavior.SELECT_ALL))
        assertFalse(MemoryTrimPolicy.shouldPreClearQueryOnDismiss(ExternalWakeQueryBehavior.KEEP))

        assertEquals(
            WakeQueryResolution.SelectAll,
            WakeIntentPolicy.resolve(
                action = "com.sunami.supersearch.ACTION_WIDGET_SEARCH",
                extractedQuery = null,
                behavior = ExternalWakeQueryBehavior.SELECT_ALL,
            )
        )
        assertEquals(
            WakeQueryResolution.Prefill("骁龙8至尊版"),
            WakeIntentPolicy.resolve(
                action = "com.sunami.supersearch.ACTION_QUERY_PREFILL",
                extractedQuery = "骁龙8至尊版",
                behavior = ExternalWakeQueryBehavior.CLEAR,
            )
        )
    }

    @Test
    fun coldPathAuditAndManifestEnforceZeroEagerMlKitProviderAndSingleTaskRecentsExclusion() {
        assertFalse(ColdPathAuditState.isMlKitInitialized())
        assertEquals(0, ColdPathAuditState.networkRequestCount())

        val manifestCandidates = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml"),
        )
        val manifestFile = manifestCandidates.firstOrNull { it.isFile }
        assertTrue("Expected AndroidManifest.xml to exist", manifestFile != null)
        val xml = manifestFile!!.readText()

        assertTrue(xml.contains("com.google.mlkit.common.internal.MlKitInitProvider"))
        assertTrue(xml.contains("tools:node=\"remove\""))
        assertTrue(xml.contains("android:excludeFromRecents=\"true\""))
        assertTrue(xml.contains("android:launchMode=\"singleTask\""))
        assertTrue(xml.contains("android:taskAffinity=\"\""))
    }
}
