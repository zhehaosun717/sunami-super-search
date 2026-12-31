package com.sunami.supersearch

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.sunami.supersearch.ui.search.OutgoingLaunchAutoClosePolicy
import com.sunami.supersearch.ui.search.sanitizeSingleLineSearchInput
import com.sunami.supersearch.util.LauncherHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchExecutionHardeningTest {

    @Test
    fun outgoingLaunchAutoCloseNeverBuriesSameTaskHyperOsConfirmPromptOrCustomTab() {
        // HyperOS ConfirmStartActivity (or same-task CustomTab) pushed onto SearchActivity's own task:
        // NEVER moveTaskToBack even if onStop fires!
        assertFalse(
            OutgoingLaunchAutoClosePolicy.shouldMoveTaskToBackAfterStop(
                pendingAutoClose = true,
                isAtLeastStarted = false,
                ownTaskHasChildActivity = true,
            )
        )
        // Still visible / PAUSED behind floating ConfirmStartActivity: NEVER moveTaskToBack!
        assertFalse(
            OutgoingLaunchAutoClosePolicy.shouldMoveTaskToBackAfterStop(
                pendingAutoClose = true,
                isAtLeastStarted = true,
                ownTaskHasChildActivity = false,
            )
        )
        // External browser task (Edge / Chrome / Via) covered screen cleanly (`onStop`, no same-task child):
        // moveTaskToBack tucks overlay behind home launcher while preserving resident PID!
        assertTrue(
            OutgoingLaunchAutoClosePolicy.shouldMoveTaskToBackAfterStop(
                pendingAutoClose = true,
                isAtLeastStarted = false,
                ownTaskHasChildActivity = false,
            )
        )
    }

    @Test
    fun outgoingLaunchFallbackAndDialogCancelGuardsProtectFloatingPromptsAndTrampolines() {
        // While HyperOS ConfirmStartActivity is visible, SearchActivity is not resumed, lacks focus, and has child:
        assertFalse(
            OutgoingLaunchAutoClosePolicy.shouldFallbackDismissStillResumed(
                pendingAutoClose = true,
                isResumed = false,
                hasWindowFocus = false,
                ownTaskHasChildActivity = true,
            )
        )
        // If user taps "Deny / Cancel" on floating prompt after >= 180 ms and returns to SearchActivity:
        assertTrue(
            OutgoingLaunchAutoClosePolicy.shouldCancelPendingAutoCloseOnResume(
                pendingAutoClose = true,
                isTrampolineLaunch = false,
                pausedDurationMs = 420L,
                ownTaskHasChildActivity = false,
            )
        )
        // IceBox / Hail NoDisplay trampoline flash (< 180 ms or trampoline flag) is NOT cancelled prematurely:
        assertFalse(
            OutgoingLaunchAutoClosePolicy.shouldCancelPendingAutoCloseOnResume(
                pendingAutoClose = true,
                isTrampolineLaunch = true,
                pausedDurationMs = 300L,
                ownTaskHasChildActivity = false,
            )
        )
        // True NoDisplay target that finished immediately leaving SearchActivity RESUMED + focused:
        assertTrue(
            OutgoingLaunchAutoClosePolicy.shouldFallbackDismissStillResumed(
                pendingAutoClose = true,
                isResumed = true,
                hasWindowFocus = true,
                ownTaskHasChildActivity = false,
            )
        )
    }

    @Test
    fun singleLineImeNewlineInsertionTriggersEnterActionWhileMultilinePasteCollapsesSpaces() {
        // Chinese IME sending commitText("\n") after composing/committing "猫咪"
        val imeEnter = sanitizeSingleLineSearchInput(
            previousText = "猫咪",
            incoming = TextFieldValue(
                text = "猫咪\n",
                selection = TextRange(3),
                composition = TextRange(0, 2),
            ),
        )
        assertTrue(imeEnter.triggeredEnterAction)
        assertEquals("猫咪", imeEnter.sanitizedValue.text)
        assertNull(imeEnter.sanitizedValue.composition)

        // Pressing Enter on blank input strips newline without triggering empty search
        val blankEnter = sanitizeSingleLineSearchInput(
            previousText = "",
            incoming = TextFieldValue("\n", TextRange(1)),
        )
        assertFalse(blankEnter.triggeredEnterAction)
        assertEquals("", blankEnter.sanitizedValue.text)

        // Pasting multi-line text from clipboard sanitizes newlines to spaces without auto-submitting
        val pasted = sanitizeSingleLineSearchInput(
            previousText = "",
            incoming = TextFieldValue("骁龙8\r\n至尊版", TextRange(8)),
        )
        assertFalse(pasted.triggeredEnterAction)
        assertEquals("骁龙8 至尊版", pasted.sanitizedValue.text)
    }

    @Test
    fun browserCandidateWaterfallSkipsFrozenTargetAndSuspendedDefaultBrowser() {
        val selfPkg = "com.sunami.supersearch"

        // Normal mi14 case: no explicit target, Edge is default and enabled
        val normal = LauncherHelper.selectBrowserPackageCandidates(
            configuredTargetPackage = "",
            defaultResolvedPackage = "com.microsoft.emmx",
            activeBrowserPackages = listOf("com.microsoft.emmx", "mark.via"),
            selfPackage = selfPkg,
            isFrozen = { false },
        )
        assertEquals(listOf(null, "com.microsoft.emmx", "mark.via"), normal)

        // Explicit target browser frozen in IceBox -> falls back cleanly to active default/secondary browser
        val frozenTarget = LauncherHelper.selectBrowserPackageCandidates(
            configuredTargetPackage = "mark.via",
            defaultResolvedPackage = "com.microsoft.emmx",
            activeBrowserPackages = listOf("com.microsoft.emmx"),
            selfPackage = selfPkg,
            isFrozen = { it == "mark.via" },
        )
        assertFalse(frozenTarget.contains("mark.via"))
        assertEquals(listOf(null, "com.microsoft.emmx"), frozenTarget)

        // Default browser suspended via Hail (FLAG_SUSPENDED) -> skips implicit `null` AND suspended default!
        val suspendedDefault = LauncherHelper.selectBrowserPackageCandidates(
            configuredTargetPackage = "",
            defaultResolvedPackage = "com.microsoft.emmx",
            activeBrowserPackages = listOf("com.microsoft.emmx", "mark.via"),
            selfPackage = selfPkg,
            isFrozen = { it == "com.microsoft.emmx" },
        )
        assertEquals(listOf("mark.via"), suspendedDefault)

        // All browsers frozen -> empty active candidates list (triggers freezer rescue + clear toast)
        val allFrozen = LauncherHelper.selectBrowserPackageCandidates(
            configuredTargetPackage = "com.microsoft.emmx",
            defaultResolvedPackage = "com.microsoft.emmx",
            activeBrowserPackages = emptyList(),
            selfPackage = selfPkg,
            isFrozen = { true },
        )
        assertTrue(allFrozen.isEmpty())
    }

    @Test
    fun deepLinkWebFallbackCoversBuiltInPlayableSearchSchemes() {
        assertEquals(
            "https://m.bilibili.com/search?keyword=%E6%9E%81%E5%AE%A2%E6%B9%BE",
            LauncherHelper.resolveDeepLinkWebFallbackUrl("bilibili://search?keyword=%E6%9E%81%E5%AE%A2%E6%B9%BE")
        )
        assertEquals(
            "https://s.m.taobao.com/h5?q=机械键盘",
            LauncherHelper.resolveDeepLinkWebFallbackUrl("taobao://s.m.taobao.com/h5?q=机械键盘")
        )
        assertEquals(
            "https://www.xiaohongshu.com/search_result?keyword=露营",
            LauncherHelper.resolveDeepLinkWebFallbackUrl("xhsdiscover://search/result?keyword=露营")
        )
        assertNull(LauncherHelper.resolveDeepLinkWebFallbackUrl("qsb://query?words=test"))
    }
}
