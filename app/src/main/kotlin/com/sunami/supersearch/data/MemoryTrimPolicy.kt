package com.sunami.supersearch.data

import android.content.ComponentCallbacks2
import com.sunami.supersearch.model.ExternalWakeQueryBehavior
import com.sunami.supersearch.model.PinItem
import com.sunami.supersearch.model.PinKind

sealed interface MemoryTrimAction {
    data object KeepAll : MemoryTrimAction
    data class RetainPinnedOnly(
        val pinnedPackages: Set<String>,
        val maxRetainedIcons: Int = 12,
    ) : MemoryTrimAction
    data object EvictAll : MemoryTrimAction
}

/**
 * Background memory trim policy for instant overlay residency (`moveTaskToBack`).
 * Uses modern non-deprecated [ComponentCallbacks2] thresholds (`TRIM_MEMORY_UI_HIDDEN` and
 * `TRIM_MEMORY_BACKGROUND`).
 */
object MemoryTrimPolicy {
    private const val MAX_PINNED_ICONS_WHEN_HIDDEN = 12

    fun classify(level: Int, pins: List<PinItem>): MemoryTrimAction {
        return when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> MemoryTrimAction.EvictAll
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                val pinnedApps = pins
                    .asSequence()
                    .filter { it.kind == PinKind.APP }
                    .map { it.value }
                    .toSet()
                MemoryTrimAction.RetainPinnedOnly(
                    pinnedPackages = pinnedApps,
                    maxRetainedIcons = MAX_PINNED_ICONS_WHEN_HIDDEN,
                )
            }
            else -> MemoryTrimAction.KeepAll
        }
    }

    fun shouldPreClearQueryOnDismiss(behavior: ExternalWakeQueryBehavior): Boolean {
        return behavior == ExternalWakeQueryBehavior.CLEAR
    }
}
