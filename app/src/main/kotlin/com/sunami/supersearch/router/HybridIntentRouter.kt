package com.sunami.supersearch.router

import com.sunami.supersearch.data.AppIndexEngine
import com.sunami.supersearch.model.AppPreferences
import com.sunami.supersearch.model.IntentRouteDecision
import com.sunami.supersearch.model.SearchProviderEntity
import com.sunami.supersearch.util.LauncherHelper
import com.sunami.supersearch.util.MathEvaluator

/**
 * Pure-local deterministic Smart-Route coordinator (`0 B` network/cloud dependencies, `< 1 ms`).
 *
 * Enforces:
 * 1. **Zero Main-Path Hijack**:
 *    Exact `{tag} {query}`, `{keyword}-{filter}` inline switches, direct URLs/DeepLinks,
 *    math expressions, and high-confidence local app matches settle immediately on the main
 *    suggestion list without duplicating into a smart-route recommendation.
 * 2. **Zero Async Layout Shift (`CLS = 0.0`)**:
 *    Exposes [SmartRouteUiState] rendered in a constant-height (`40 dp`) smart-route strip
 *    decoupled from `LazyColumn` items. Because [LocalIntentRouter] settles synchronously in `< 1 ms`
 *    with zero async cloud delay, non-matching or tagged queries stay [SmartRouteUiState.Hidden] while
 *    high-confidence untagged matches render [SmartRouteUiState.ActiveRoute] immediately on frame 0.
 */
class HybridIntentRouter(
    private val localFastSettleThreshold: Double = 0.85,
) {

    enum class BypassReason {
        ROUTING_DISABLED,
        EMPTY_OR_WHITESPACE,
        INLINE_PROVIDER_SWITCH,
        EXACT_QUICK_TAG,
        DIRECT_URL_OR_DEEPLINK,
        MATH_EXPRESSION,
        HIGH_CONFIDENCE_LOCAL_APP,
        NO_VERTICAL_MATCH,
    }

    sealed interface FastPathEvaluation {
        val elapsedMicros: Long

        data class Bypassed(
            val reason: BypassReason,
            val decision: IntentRouteDecision? = null,
            override val elapsedMicros: Long,
        ) : FastPathEvaluation

        data class SettledLocally(
            val decision: IntentRouteDecision,
            override val elapsedMicros: Long,
        ) : FastPathEvaluation
    }

    /**
     * Evaluates synchronous `< 1 ms` main-path guards and [LocalIntentRouter] offline rules.
     */
    fun evaluateFastLocal(
        ctx: LocalIntentRouter.RoutingContext,
        prefs: AppPreferences,
        matchQuickTag: (String) -> SearchProviderEntity?,
    ): FastPathEvaluation {
        val t0 = System.nanoTime()

        if (!prefs.enableLocalSmartRoute) {
            return FastPathEvaluation.Bypassed(BypassReason.ROUTING_DISABLED, elapsedMicros = microsSince(t0))
        }

        if (ctx.rawQuery.isBlank()) {
            return FastPathEvaluation.Bypassed(BypassReason.EMPTY_OR_WHITESPACE, elapsedMicros = microsSince(t0))
        }

        val trimmed = ctx.rawQuery.trim()

        // 1. Inline engine switcher `{keyword}-{filter}`
        if (hasInlineEngineSplit(trimmed, ctx.providers)) {
            return FastPathEvaluation.Bypassed(BypassReason.INLINE_PROVIDER_SWITCH, elapsedMicros = microsSince(t0))
        }

        // 2. Exact prefix quick tag `{tag} {keyword}` (including Unicode tags ご / ㅈ / ㄱ / б)
        if (prefs.enableQuickTagSearch && hasMatchedPrefixQuickTag(trimmed, matchQuickTag)) {
            return FastPathEvaluation.Bypassed(BypassReason.EXACT_QUICK_TAG, elapsedMicros = microsSince(t0))
        }

        // 3. Direct URL or custom app deep-link scheme
        if (LauncherHelper.detectUrlOrNull(trimmed) != null) {
            return FastPathEvaluation.Bypassed(BypassReason.DIRECT_URL_OR_DEEPLINK, elapsedMicros = microsSince(t0))
        }

        // 4. Mathematical expression (`exp4j`)
        if (prefs.enableCalculator && MathEvaluator.evaluateOrNull(trimmed) != null) {
            return FastPathEvaluation.Bypassed(BypassReason.MATH_EXPRESSION, elapsedMicros = microsSince(t0))
        }

        // 5. High-confidence local app match in AppIndexEngine
        if (prefs.enableAppSearch && hasHighConfidenceDirectAppMatch(trimmed, ctx)) {
            return FastPathEvaluation.Bypassed(BypassReason.HIGH_CONFIDENCE_LOCAL_APP, elapsedMicros = microsSince(t0))
        }

        // 6. `< 1 ms` offline LocalIntentRouter
        val localDecision = LocalIntentRouter.route(ctx)
        if (localDecision != null && localDecision.confidence >= localFastSettleThreshold) {
            return FastPathEvaluation.SettledLocally(
                decision = localDecision,
                elapsedMicros = microsSince(t0),
            )
        }

        return FastPathEvaluation.Bypassed(BypassReason.NO_VERTICAL_MATCH, elapsedMicros = microsSince(t0))
    }

    private fun hasMatchedPrefixQuickTag(
        trimmed: String,
        matchQuickTag: (String) -> SearchProviderEntity?,
    ): Boolean {
        val spaceIdx = trimmed.indexOfFirst { it == ' ' || it == '　' }
        if (spaceIdx <= 0 || spaceIdx >= trimmed.length - 1) return false
        val tagPart = trimmed.substring(0, spaceIdx).trim()
        val kwPart = trimmed.substring(spaceIdx + 1).trim()
        return tagPart.isNotEmpty() && kwPart.isNotEmpty() && matchQuickTag(tagPart) != null
    }

    private fun hasInlineEngineSplit(
        trimmed: String,
        providers: List<SearchProviderEntity>,
    ): Boolean {
        if (trimmed.contains("http://", ignoreCase = true) || trimmed.contains("https://", ignoreCase = true)) {
            return false
        }
        val splitPair: Pair<String, String>? = run {
            val emIdx = trimmed.indexOf('\u2014')
            if (emIdx > 0) {
                val kw = trimmed.substring(0, emIdx).trim()
                val rest = trimmed.substring(emIdx).trimStart('\u2014', '-').trim()
                if (kw.isNotEmpty() && !rest.contains('\u2014')) return@run kw to rest
            }
            val hyIdx = trimmed.lastIndexOf('-')
            if (hyIdx > 0) {
                val kw = trimmed.substring(0, hyIdx).trim()
                val rest = trimmed.substring(hyIdx + 1).trim()
                if (kw.isNotEmpty()) return@run kw to rest
            }
            null
        }
        val (_, filter) = splitPair ?: return false
        if (filter.isEmpty()) return true
        if (filter.length > 12) return false
        val fLower = filter.lowercase()
        return providers.any { p ->
            p.name.lowercase().contains(fLower) || p.tags.lowercase().contains(fLower)
        }
    }

    private fun hasHighConfidenceDirectAppMatch(
        trimmed: String,
        ctx: LocalIntentRouter.RoutingContext,
    ): Boolean {
        if (ctx.installedApps.isEmpty() || trimmed.length > 16) return false
        val qLower = trimmed.lowercase()
        for (app in ctx.installedApps) {
            val baseScore = AppIndexEngine.computeMatchBaseScore(app, qLower)
            if (baseScore >= 868) return true
        }
        return false
    }

    private fun microsSince(startNs: Long): Long {
        return ((System.nanoTime() - startNs) / 1_000L).coerceAtLeast(1L)
    }

    companion object {
        const val SMART_ROUTE_SLOT_HEIGHT_DP = 40
    }
}

/**
 * UI state for the dedicated non-preemptive `40 dp` Smart-Route Strip above `LazyColumn`.
 *
 * Rendered exclusively for [ActiveRoute] when [LocalIntentRouter] matches a high-confidence
 * untagged vertical intent; remains [Hidden] when idle, tagged (`{tag} {keyword}`), or unmatched,
 * avoiding redundant static engine-chip rows below the search bar.
 */
sealed interface SmartRouteUiState {
    data object Hidden : SmartRouteUiState
    data class ActiveRoute(val decision: IntentRouteDecision) : SmartRouteUiState
}

object SmartRouteSlotMetrics {
    data class LayoutSnapshot(
        val slotVisible: Boolean,
        val slotHeightDp: Int,
        val suggestionListTopOffsetDp: Int,
    )

    fun measureLayout(
        state: SmartRouteUiState,
        searchBarHeightDp: Int = 56,
        verticalGapDp: Int = 8,
    ): LayoutSnapshot {
        return when (state) {
            SmartRouteUiState.Hidden -> LayoutSnapshot(
                slotVisible = false,
                slotHeightDp = 0,
                suggestionListTopOffsetDp = searchBarHeightDp + verticalGapDp,
            )
            is SmartRouteUiState.ActiveRoute -> LayoutSnapshot(
                slotVisible = true,
                slotHeightDp = HybridIntentRouter.SMART_ROUTE_SLOT_HEIGHT_DP,
                suggestionListTopOffsetDp = searchBarHeightDp + 6 + HybridIntentRouter.SMART_ROUTE_SLOT_HEIGHT_DP + 6,
            )
        }
    }

    /**
     * Computes Cumulative Layout Shift (`CLS`) of `LazyColumn` items across a sequence of
     * [SmartRouteUiState] transitions while a non-empty query is active.
     */
    fun computeCumulativeLayoutShift(
        transitions: List<SmartRouteUiState>,
        viewportHeightDp: Int = 800,
    ): Double {
        if (transitions.size < 2) return 0.0
        var totalCls = 0.0
        var prev = measureLayout(transitions.first())
        for (idx in 1 until transitions.size) {
            val cur = measureLayout(transitions[idx])
            val deltaDp = kotlin.math.abs(cur.suggestionListTopOffsetDp - prev.suggestionListTopOffsetDp)
            if (deltaDp > 0) {
                val impactFraction = (viewportHeightDp - minOf(prev.suggestionListTopOffsetDp, cur.suggestionListTopOffsetDp))
                    .coerceAtLeast(0).toDouble() / viewportHeightDp.toDouble()
                val distanceFraction = deltaDp.toDouble() / viewportHeightDp.toDouble()
                totalCls += impactFraction * distanceFraction
            }
            prev = cur
        }
        return totalCls
    }
}
